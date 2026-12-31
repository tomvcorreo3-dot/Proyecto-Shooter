package com.vertex.shooter.systems;

import com.vertex.shooter.core.GameConfig;
import com.vertex.shooter.core.GameState;
import com.vertex.shooter.core.SoundQueue;
import com.vertex.shooter.optimization.QualityProfile;
import com.vertex.shooter.weapons.Perk;
import com.vertex.shooter.weapons.WeaponType;
import java.util.Locale;

/** Textos y acciones de los menús; la vista solo los dibuja. */
public final class Menu {
    public enum Page { MAIN, LOADOUT, SETTINGS }

    public static final int MAX = 8;
    public Page page = Page.MAIN;

    public void open(Page p) { page = p; }

    public String title(Game g) {
        if (page == Page.LOADOUT) return "EQUIPAMIENTO";
        if (page == Page.SETTINGS) return "AJUSTES";
        if (g.state == GameState.PAUSED) return "PAUSA";
        if (g.state == GameState.ENDED) {
            return g.winner < 0 ? "EMPATE" : g.winner == 0 ? "VICTORIA" : "DERROTA";
        }
        return "VÉRTICE";
    }

    public String subtitle(Game g) {
        int level = g.profile.level();
        if (page == Page.LOADOUT) {
            for (int l = level + 1; l <= 5; l++) {
                for (WeaponType w : WeaponType.values()) {
                    if (w.unlockLevel == l) return "Nivel " + level + " · " + w.label + " al nivel " + l;
                }
                for (Perk p : Perk.values()) {
                    if (p.unlockLevel == l) return "Nivel " + level + " · " + p.label + " al nivel " + l;
                }
            }
            return "Nivel " + level + " · todo desbloqueado";
        }
        if (page == Page.SETTINGS) return "";
        if (g.state == GameState.ENDED && g.mode == GameMode.SOLO) {
            String head = g.winner == 0 ? "¡Primero!" : "Puesto " + g.rank() + " de " + g.soldiers.length
                    + " · " + g.leader().name + " hizo " + g.leader().kills;
            return String.format(Locale.ROOT, "%s · Bajas %d / Muertes %d · +%d XP",
                    head, g.player.kills, g.player.deaths, g.matchXp);
        }
        if (g.state == GameState.ENDED) {
            return String.format(Locale.ROOT, "%d - %d · Bajas %d / Muertes %d · +%d XP · Nivel %d",
                    (int) g.teamScore[0], (int) g.teamScore[1], g.player.kills, g.player.deaths,
                    g.matchXp, level);
        }
        if (g.state == GameState.PAUSED) return g.mode.label;
        return "Nivel " + level + " · " + g.profile.xp + " XP · " + g.profile.wins + " victorias";
    }

    /** Rellena {@code out} y devuelve cuántos botones hay. */
    public int labels(Game g, String[] out) {
        GameConfig c = g.config;
        int n = 0;
        if (page == Page.LOADOUT) {
            out[n++] = "Arma: " + c.primary.label;
            out[n++] = "Ventaja: " + c.perk.label;
            out[n++] = "Volver";
        } else if (page == Page.SETTINGS) {
            out[n++] = "Dificultad: " + c.difficulty.label;
            out[n++] = "Gráficos: " + c.quality.label;
            out[n++] = String.format(Locale.ROOT, "Sensibilidad: %.2f", c.sensitivity);
            out[n++] = "Límite FPS: " + (c.fpsCap == 0 ? "pantalla" : String.valueOf(c.fpsCap));
            out[n++] = "Disparo automático: " + (c.autoFire ? "sí" : "no");
            out[n++] = "Sonido: " + (c.sound ? "sí" : "no");
            out[n++] = "Monitor: " + (c.showMonitor ? "visible" : "oculto");
            out[n++] = "Volver";
        } else if (g.state == GameState.PAUSED) {
            out[n++] = "Continuar";
            out[n++] = "Ajustes";
            out[n++] = "Salir al menú";
        } else if (g.state == GameState.ENDED) {
            out[n++] = "Jugar de nuevo";
            out[n++] = "Menú principal";
        } else {
            out[n++] = "JUGAR";
            out[n++] = "Modo: " + c.mode.label;
            out[n++] = "Equipamiento";
            out[n++] = "Ajustes";
        }
        return n;
    }

    public void select(Game g, int i) {
        GameConfig c = g.config;
        if (page == Page.LOADOUT) {
            int level = g.profile.level();
            if (i == 0) {
                do { c.primary = next(WeaponType.values(), c.primary.ordinal()); }
                while (c.primary == WeaponType.PISTOL || c.primary.unlockLevel > level);
            } else if (i == 1) {
                do { c.perk = next(Perk.values(), c.perk.ordinal()); }
                while (c.perk.unlockLevel > level);
            } else if (i == 2) page = Page.MAIN;
        } else if (page == Page.SETTINGS) {
            switch (i) {
                case 0: c.difficulty = next(Difficulty.values(), c.difficulty.ordinal()); break;
                case 1: c.quality = next(QualityProfile.values(), c.quality.ordinal()); break;
                case 2: c.sensitivity = c.sensitivity >= 2f ? 0.5f : c.sensitivity + 0.25f; break;
                case 3: c.fpsCap = c.fpsCap == 30 ? 60 : c.fpsCap == 60 ? 0 : 30; break;
                case 4: c.autoFire = !c.autoFire; break;
                case 5: c.sound = !c.sound; break;
                case 6: c.showMonitor = !c.showMonitor; break;
                case 7: page = Page.MAIN; break;
                default: return;
            }
        } else if (g.state == GameState.PAUSED) {
            if (i == 0) g.resume();
            else if (i == 1) page = Page.SETTINGS;
            else if (i == 2) g.state = GameState.MENU;
        } else if (g.state == GameState.ENDED) {
            if (i == 0) g.restart();
            else if (i == 1) g.state = GameState.MENU;
        } else {
            if (i == 0) g.restart();
            else if (i == 1) c.mode = next(GameMode.values(), c.mode.ordinal());
            else if (i == 2) page = Page.LOADOUT;
            else if (i == 3) page = Page.SETTINGS;
        }
        g.sounds.push(SoundQueue.CLICK, 0.7f);
        g.profileDirty = true;
    }

    private static <T> T next(T[] values, int i) { return values[(i + 1) % values.length]; }
}
