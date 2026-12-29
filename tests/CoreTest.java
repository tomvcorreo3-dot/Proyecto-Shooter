import com.vertex.shooter.ai.NavGrid;
import com.vertex.shooter.audio.Synth;
import com.vertex.shooter.combat.Soldier;
import com.vertex.shooter.controls.HudLayout;
import com.vertex.shooter.controls.TouchController;
import com.vertex.shooter.core.GameState;
import com.vertex.shooter.core.InputState;
import com.vertex.shooter.core.SoundQueue;
import com.vertex.shooter.levels.Arena;
import com.vertex.shooter.physics.Box;
import com.vertex.shooter.systems.Difficulty;
import com.vertex.shooter.systems.Game;
import com.vertex.shooter.systems.GameMode;
import com.vertex.shooter.systems.Menu;
import com.vertex.shooter.ui.HudState;
import com.vertex.shooter.weapons.Arsenal;
import com.vertex.shooter.weapons.WeaponType;

/** Pruebas de la lógica, sin dependencias. */
public final class CoreTest {
    private static int passed, failed;

    private static void check(String name, boolean ok) {
        if (ok) passed++; else failed++;
        System.out.println((ok ? "  ok    " : "  FALLO ") + name);
    }

    private static void run(Game g, int frames) {
        for (int i = 0; i < frames; i++) g.update(1f / 60f);
    }

    /** Partida recién empezada con los bots fuera de juego, para probar al jugador solo. */
    private static Game solo() {
        Game g = new Game(1);
        g.restart();
        for (int i = 1; i < 8; i++) { g.soldiers[i].health = 0; g.soldiers[i].respawnTimer = 1e9f; }
        g.player.x = 0; g.player.z = 17; g.player.protection = 0;
        return g;
    }

    private static float travel(Game g, boolean sprintThenSlide, float push, int frames) {
        g.player.x = -18; g.player.z = 17; g.player.yaw = (float) -Math.PI / 2;
        g.input.setMove(0, -push);
        run(g, 3);
        float x = g.player.x;
        if (sprintThenSlide) g.input.pressCrouch();
        run(g, frames);
        g.input.setMove(0, 0);
        return g.player.x - x;
    }

    private static Soldier foe(Game g, float x, float z) {
        Soldier e = g.soldiers[4];
        e.spawn(x, z, 0, 100);
        e.protection = 0;
        g.brains[3].reset();
        return e;
    }

    public static void main(String[] args) {
        Game g = solo();
        float z = g.player.z;
        g.input.setMove(0, -0.7f);
        run(g, 30);
        check("avanza hacia -Z", g.player.z < z - 1.2f);
        g.input.setMove(0, 1);
        run(g, 400);
        boolean clear = true;
        for (Box b : g.arena.boxes) clear &= !g.player.overlaps(b);
        check("no atraviesa muros", clear && g.player.z <= Arena.HALF);
        g.input.setMove(0, 0);
        g.input.pressJump();
        run(g, 15);
        check("salta", g.player.y > 0.5f);
        run(g, 60);
        check("aterriza", g.player.y == 0 && g.player.grounded);

        float walk = travel(g, false, 0.7f, 30), sprint = travel(g, false, 1f, 30);
        check("corre al empujar el joystick a fondo", sprint > walk * 1.3f);
        float slide = travel(g, true, 1f, 30);
        check("se desliza más rápido de lo que corre", slide > sprint && g.player.crouching);
        g.input.pressCrouch();
        run(g, 2);
        check("se levanta", !g.player.crouching && g.player.height == Soldier.STAND);

        Arsenal a = new Arsenal();
        a.update(0.02f, true, false);
        a.current().startReload();
        for (int i = 0; i < 130; i++) a.update(1f / 60f, false, false);
        check("recarga conserva la munición total", a.current().ammo == 30 && a.current().reserve == 149);
        a.swap();
        for (int i = 0; i < 60; i++) a.update(1f / 60f, true, false);
        check("pistola semiautomática: una bala por pulsación", a.current().ammo == 11);

        g = solo();
        Soldier e = foe(g, 0, 14);
        g.input.setFire(true);
        g.update(1f / 60f);
        check("el disparo daña al enemigo", e.health < 100);
        g.config.primary = WeaponType.SHOTGUN;
        g.profile.xp = 100000;
        g = prepare(g);
        e = foe(g, 0, 14);
        g.input.setFire(true);
        g.update(1f / 60f);
        check("la escopeta elimina de cerca", !e.alive() && g.player.kills == 1);

        g = solo();
        g.config.autoFire = true;
        e = foe(g, 0, 13);
        g.player.pitch = -0.09f;
        g.update(1f / 60f);
        check("el disparo automático dispara solo", g.shotsFired == 1);

        g = solo();
        e = foe(g, 0, 7);
        g.player.z = 10.5f;
        g.input.pressGrenade();
        for (int i = 0; i < 200; i++) { e.x = 0; e.z = 7; g.brains[3].reset(); e.health = Math.min(e.health, 100); g.update(1f / 60f); }
        check("la granada explota y hiere", g.grenadeCount == 1 && (e.health < 100 || g.player.kills == 1));

        g = solo();
        for (int i = 0; i < 3; i++) g.damage(foe(g, 5, -5), 500, g.player, false);
        check("tres bajas dan el radar", g.uavReady && !g.strikeReady);
        for (int i = 0; i < 2; i++) g.damage(foe(g, 5, -5), 500, g.player, false);
        check("cinco bajas dan el ataque aéreo", g.strikeReady);
        e = foe(g, 5, -5);
        g.input.pressStrike();
        g.update(1f / 60f);
        e.protection = 0;
        for (int i = 0; i < 90; i++) { e.x = 5; e.z = -5; g.update(1f / 60f); }
        check("el ataque aéreo alcanza al enemigo", !e.alive() || e.health < 100);

        NavGrid grid = new NavGrid(new Arena(), 0.45f);
        int[] path = new int[NavGrid.N * NavGrid.N];
        int len = grid.findPath(0, -17, 0, 17, path);
        boolean free = len > 0;
        for (int i = 0; i < len; i++) free &= !grid.isBlocked(path[i] % NavGrid.N, path[i] / NavGrid.N);
        check("A* cruza el mapa rodeando obstáculos", free);

        // Partidas completas jugadas solo por los bots.
        for (GameMode mode : GameMode.values()) {
            for (Difficulty diff : Difficulty.values()) simulate(mode, diff);
        }

        g = new Game(3);
        g.config.primary = WeaponType.SMG;
        g.profile.xp = 4321;
        String saved = g.profile.encode(g.config);
        Game other = new Game(4);
        other.profile.decode(saved, other.config);
        check("guarda y recupera el progreso", other.profile.xp == 4321 && other.config.primary == WeaponType.SMG);
        other.profile.decode("basura", other.config);
        check("un guardado dañado no rompe nada", other.profile.xp == 4321);

        g = new Game(5);
        g.menu.select(g, 2);
        g.menu.select(g, 0);
        check("las armas bloqueadas no se pueden elegir", g.menu.page == Menu.Page.LOADOUT && g.config.primary == WeaponType.RIFLE);
        g.back();
        g.menu.select(g, 0);
        check("el menú empieza la partida", g.state == GameState.PLAYING);
        g.back();
        check("atrás pausa", g.state == GameState.PAUSED);
        HudState hud = new HudState();
        hud.copy(g);
        check("la interfaz recibe el menú de pausa", hud.buttons == 3 && hud.title.equals("PAUSA"));

        HudLayout l = new HudLayout();
        int[][] screens = {{1280, 720}, {2400, 1080}, {3200, 1440}, {2048, 1536}};
        boolean inside = true, menu = true;
        float[] a1 = new float[4], a2 = new float[4];
        for (int[] s : screens) {
            l.resize(s[0], s[1], 80, 0, 80, 40);
            HudLayout.Circle[] c = {l.stick, l.fire, l.fireLeft, l.aim, l.jump, l.crouch, l.reload,
                    l.swap, l.grenade, l.uav, l.strike, l.pause};
            for (int i = 0; i < c.length; i++) {
                inside &= c[i].x - c[i].r >= 0 && c[i].x + c[i].r <= s[0] && c[i].y - c[i].r >= 0 && c[i].y + c[i].r <= s[1];
                for (int j = i + 1; j < c.length; j++) {
                    inside &= Math.hypot(c[i].x - c[j].x, c[i].y - c[j].y) >= c[i].r + c[j].r;
                }
            }
            for (int i = 0; i < Menu.MAX; i++) {
                l.menuButton(i, a1);
                menu &= a1[0] >= 0 && a1[1] >= 0 && a1[2] <= s[0] && a1[3] <= s[1];
                for (int j = i + 1; j < Menu.MAX; j++) {
                    l.menuButton(j, a2);
                    menu &= a1[2] <= a2[0] || a2[2] <= a1[0] || a1[3] <= a2[1] || a2[3] <= a1[1];
                }
            }
        }
        check("botones dentro de pantalla y sin solaparse", inside);
        check("menú dentro de la pantalla", menu);

        l.resize(2400, 1080, 80, 0, 80, 40);
        InputState in = new InputState();
        InputState.Frame f = new InputState.Frame();
        TouchController t = new TouchController(l, in);
        t.down(0, l.stick.x, l.stick.y - l.stick.r);
        t.down(1, l.fire.x, l.fire.y);
        t.move(1, l.fire.x + 100, l.fire.y);
        in.drainInto(f);
        check("multitáctil: moverse, disparar y girar a la vez", f.moveY < -0.9f && f.fire && f.lookX > 0);
        t.up(0);
        t.up(1);
        in.drainInto(f);
        check("al soltar se detiene", f.moveY == 0 && !f.fire);

        boolean audible = true;
        for (int i = 0; i < SoundQueue.COUNT; i++) {
            int peak = 0;
            for (short v : Synth.make(i)) peak = Math.max(peak, Math.abs(v));
            audible &= peak > 2000;
        }
        check("todos los sonidos suenan", audible);

        System.out.println(passed + " correctas, " + failed + " fallidas");
        if (failed > 0) System.exit(1);
    }

    /** Reinicia con el equipamiento actual y deja al jugador solo. */
    private static Game prepare(Game g) {
        g.restart();
        for (int i = 1; i < 8; i++) { g.soldiers[i].health = 0; g.soldiers[i].respawnTimer = 1e9f; }
        g.player.x = 0; g.player.z = 17; g.player.protection = 0;
        return g;
    }

    private static void simulate(GameMode mode, Difficulty diff) {
        Game g = new Game(11);
        g.config.mode = mode;
        g.config.difficulty = diff;
        g.restart();
        boolean clean = true;
        int captures = 0, frames = 0;
        for (; frames < 60 * 320 && g.state == GameState.PLAYING; frames++) {
            g.update(1f / 60f);
            g.sounds.clear();
            if (frames % 20 != 0) continue;
            for (Soldier s : g.soldiers) {
                if (!s.alive()) continue;
                clean &= Math.abs(s.x) <= Arena.HALF && Math.abs(s.z) <= Arena.HALF;
                for (Box b : g.arena.boxes) clean &= !s.overlaps(b);
            }
            for (int i = 0; i < 3; i++) if (g.zones[i].owner >= 0) captures++;
        }
        int allies = 0, enemies = 0;
        for (Soldier s : g.soldiers) {
            if (s == g.player) continue;
            if (s.team == Soldier.ALLY) allies += s.kills;
            else enemies += s.kills;
        }
        System.out.println("        " + mode.label + " / " + diff.label + ": " + (int) g.teamScore[0] + "-"
                + (int) g.teamScore[1] + " en " + frames / 60 + " s, bajas de bots " + allies + "/" + enemies);
        check("la partida termina, con combate y sin atravesar muros",
                g.state == GameState.ENDED && allies > 0 && enemies > 0 && allies + enemies > 10 && clean
                        && (mode != GameMode.ZONES || captures > 0));
    }
}
