package com.vertex.shooter.core;

import com.vertex.shooter.optimization.QualityProfile;
import com.vertex.shooter.systems.Difficulty;
import com.vertex.shooter.systems.GameMode;
import com.vertex.shooter.weapons.Perk;
import com.vertex.shooter.weapons.WeaponType;
import java.util.Locale;

/** Progreso del jugador. Se guarda junto con los ajustes en una sola cadena de texto. */
public final class Profile {
    public int xp, wins, matches, kills;

    private static final int FORMAT = 2;

    public static int xpForLevel(int level) {
        int n = level - 1;
        return 300 * n + 100 * n * n;
    }

    public int level() {
        int level = 1;
        while (level < 50 && xp >= xpForLevel(level + 1)) level++;
        return level;
    }

    /** Avance dentro del nivel actual, de 0 a 1. */
    public float levelProgress() {
        int l = level();
        return Math.min(1f, (xp - xpForLevel(l)) / (float) (xpForLevel(l + 1) - xpForLevel(l)));
    }

    public String encode(GameConfig c) {
        return String.format(Locale.ROOT, "%d;%d;%d;%d;%d;%d;%d;%d;%d;%.2f;%d;%d;%d;%d;%d",
                xp, wins, matches, kills, c.primary.ordinal(), c.perk.ordinal(), c.mode.ordinal(),
                c.difficulty.ordinal(), c.quality.ordinal(), c.sensitivity, c.fpsCap,
                c.autoFire ? 1 : 0, c.sound ? 1 : 0, c.showMonitor ? 1 : 0, FORMAT);
    }

    /** Un texto ausente o dañado deja los valores por defecto. */
    public void decode(String text, GameConfig c) {
        if (text == null) return;
        String[] p = text.split(";");
        if (p.length != 14 && p.length != 15) return;
        try {
            xp = Integer.parseInt(p[0]);
            wins = Integer.parseInt(p[1]);
            matches = Integer.parseInt(p[2]);
            kills = Integer.parseInt(p[3]);
            c.primary = WeaponType.values()[Integer.parseInt(p[4])];
            c.perk = Perk.values()[Integer.parseInt(p[5])];
            c.mode = GameMode.values()[Integer.parseInt(p[6])];
            c.difficulty = Difficulty.values()[Integer.parseInt(p[7])];
            c.quality = QualityProfile.values()[Integer.parseInt(p[8])];
            c.sensitivity = Float.parseFloat(p[9]);
            c.fpsCap = Integer.parseInt(p[10]);
            c.autoFire = p[11].equals("1");
            c.sound = p[12].equals("1");
            c.showMonitor = p[13].equals("1");
            // Guardado anterior al arma nueva: se equipa una vez para que se vea.
            if (p.length == 14) c.primary = WeaponType.WINGS;
        } catch (RuntimeException ignored) {
            // Guardado de otra versión: se conserva lo que se pudo leer.
        }
    }
}
