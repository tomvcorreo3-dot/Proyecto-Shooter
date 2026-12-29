import com.vertex.shooter.ai.EnemyBrain;
import com.vertex.shooter.ai.NavGrid;
import com.vertex.shooter.controls.HudLayout;
import com.vertex.shooter.controls.TouchController;
import com.vertex.shooter.core.GameState;
import com.vertex.shooter.core.InputState;
import com.vertex.shooter.levels.Arena;
import com.vertex.shooter.physics.Box;
import com.vertex.shooter.systems.Game;
import com.vertex.shooter.weapons.Arsenal;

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

    public static void main(String[] args) {
        Game g = new Game(1);
        g.restart();

        float z = g.player.z;
        g.input.setMove(0, -1);
        run(g, 30);
        check("avanza hacia -Z", g.player.z < z - 1.5f);

        g.restart();
        g.input.setMove(0, 1);
        run(g, 300);
        boolean clear = true;
        for (Box b : g.arena.boxes) clear &= !g.player.overlaps(b);
        check("no atraviesa muros", clear && g.player.z <= Arena.HALF);

        g.restart();
        run(g, 5);
        g.input.pressJump();
        run(g, 15);
        check("salta", g.player.y > 0.5f);
        run(g, 60);
        check("aterriza", g.player.y == 0 && g.player.grounded);

        Arsenal a = new Arsenal();
        for (int i = 0; i < 600; i++) a.update(1f / 60f, true);
        check("vacía cargadores y recarga sola", a.current().reserve < 120);
        a.reset();
        a.update(0.02f, true);
        a.current().startReload();
        for (int i = 0; i < 130; i++) a.update(1f / 60f, false);
        check("recarga conserva la munición total", a.current().ammo == 30 && a.current().reserve == 119);
        a.swap();
        for (int i = 0; i < 60; i++) a.update(1f / 60f, true);
        check("pistola semiautomática: una bala por pulsación", a.current().ammo == 11);

        check("el muro central tapa la visión", !g.arena.lineOfSight(0, 1.6f, 9, 0, 1.55f, -8));

        NavGrid grid = new NavGrid(g.arena, 0.45f);
        int[] path = new int[NavGrid.N * NavGrid.N];
        int len = grid.findPath(0, -8, 0, 9, path);
        boolean free = len > 0;
        for (int i = 0; i < len; i++) free &= !grid.isBlocked(path[i] % NavGrid.N, path[i] / NavGrid.N);
        check("A* rodea los obstáculos", free);

        // Jugador quieto: la IA debe encontrarlo y atacar.
        g.restart();
        boolean attacked = false;
        for (int i = 0; i < 60 * 90 && g.state == GameState.PLAYING; i++) {
            g.update(1f / 60f);
            attacked |= g.brain.state == EnemyBrain.State.ATTACK;
        }
        check("la IA llega a atacar", attacked);
        check("un jugador pasivo acaba perdiendo", g.state == GameState.LOST);

        // Disparo directo al enemigo en terreno despejado.
        g.restart();
        g.player.x = -10; g.player.z = 9;
        g.enemy.x = -10; g.enemy.z = 3;
        g.input.setFire(true);
        boolean covered = false;
        for (int i = 0; i < 30; i++) {
            g.update(1f / 60f);
            covered |= g.brain.state == EnemyBrain.State.COVER;
        }
        check("los disparos dañan al enemigo", g.enemy.health < g.enemy.maxHealth && g.score > 0);
        g.enemy.health = 1;
        for (int i = 0; i < 300 && g.state == GameState.PLAYING; i++) {
            g.player.health = 100;
            g.player.yaw = (float) Math.atan2(-(g.enemy.x - g.player.x), -(g.enemy.z - g.player.z));
            g.player.pitch = -0.08f;
            if (g.arena.lineOfSight(g.player.x, g.player.eyeY(), g.player.z, g.enemy.x, 1.4f, g.enemy.z)) {
                g.update(1f / 60f);
            } else {
                g.enemy.x = -10; g.enemy.z = 3;
            }
        }
        check("eliminar al enemigo da la victoria", g.state == GameState.WON);

        HudLayout l = new HudLayout();
        int[][] screens = {{1280, 720}, {2400, 1080}, {3200, 1440}, {2048, 1536}};
        boolean inside = true;
        for (int[] s : screens) {
            l.resize(s[0], s[1], 80, 0, 80, 40);
            HudLayout.Circle[] c = {l.stick, l.fire, l.aim, l.jump, l.reload, l.swap, l.pause};
            for (int i = 0; i < c.length; i++) {
                inside &= c[i].x - c[i].r >= 0 && c[i].x + c[i].r <= s[0] && c[i].y + c[i].r <= s[1];
                for (int j = i + 1; j < c.length; j++) {
                    inside &= Math.hypot(c[i].x - c[j].x, c[i].y - c[j].y) >= c[i].r + c[j].r;
                }
            }
        }
        check("botones dentro de pantalla y sin solaparse", inside);

        boolean menu = true;
        float[] a1 = new float[4], a2 = new float[4];
        for (int[] s : screens) {
            l.resize(s[0], s[1], 80, 0, 80, 40);
            for (int i = 0; i < 6; i++) {
                l.menuButton(i, a1);
                menu &= a1[0] >= 0 && a1[1] >= 0 && a1[2] <= s[0] && a1[3] <= s[1];
                for (int j = i + 1; j < 6; j++) {
                    l.menuButton(j, a2);
                    menu &= a1[2] <= a2[0] || a2[2] <= a1[0] || a1[3] <= a2[1] || a2[3] <= a1[1];
                }
            }
        }
        check("menú dentro de la pantalla horizontal", menu);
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

        System.out.println(passed + " correctas, " + failed + " fallidas");
        if (failed > 0) System.exit(1);
    }
}
