import com.vertex.shooter.ai.NavGrid;
import com.vertex.shooter.audio.Synth;
import com.vertex.shooter.combat.Soldier;
import com.vertex.shooter.controls.HudLayout;
import com.vertex.shooter.controls.TouchController;
import com.vertex.shooter.core.GameState;
import com.vertex.shooter.core.InputState;
import com.vertex.shooter.core.SoundQueue;
import com.vertex.shooter.graphics.GroundShade;
import com.vertex.shooter.graphics.GunAsset;
import com.vertex.shooter.graphics.IndexedMesh;
import com.vertex.shooter.graphics.Mesh;
import com.vertex.shooter.graphics.Scene;
import com.vertex.shooter.graphics.Textures;
import com.vertex.shooter.levels.Arena;
import com.vertex.shooter.optimization.ResolutionScaler;
import com.vertex.shooter.physics.Box;
import com.vertex.shooter.systems.Decals;
import com.vertex.shooter.systems.Difficulty;
import com.vertex.shooter.systems.Game;
import com.vertex.shooter.systems.GameMode;
import com.vertex.shooter.systems.Menu;
import com.vertex.shooter.ui.HudState;
import com.vertex.shooter.weapons.Arsenal;
import com.vertex.shooter.weapons.ReloadCues;
import com.vertex.shooter.weapons.WeaponType;
import java.io.FileInputStream;
import java.io.IOException;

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
        g.config.primary = WeaponType.RIFLE;
        g = prepare(g);
        Soldier e = foe(g, 0, 14);
        g.input.setFire(true);
        g.update(1f / 60f);
        check("el disparo daña al enemigo", e.health < 100);

        g = solo();
        check("se empieza con las Alas de Libertad", g.arsenal.current().type == WeaponType.WINGS);
        e = foe(g, 0, 13);
        g.input.setFire(true);
        g.update(1f / 60f);
        g.input.setFire(false);
        boolean flying = g.bolts[0].active && e.health == 100;
        for (int i = 0; i < 30; i++) { e.x = 0; e.z = 13; g.brains[3].reset(); g.update(1f / 60f); }
        check("el proyectil de energía viaja y luego daña", flying && e.health < 100 && !g.bolts[0].active);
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
                l.menuButton(i, 0, a1);
                menu &= a1[0] >= 0 && a1[1] >= 0 && a1[2] <= s[0] && a1[3] <= s[1];
                for (int j = i + 1; j < Menu.MAX; j++) {
                    l.menuButton(j, 0, a2);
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

        graphics();
        solitario();
        reaparicion();
        disparos();

        g = new Game(6);
        String[] old = g.profile.encode(g.config).split(",|;|\\|");
        check("el guardado lleva 15 campos", old.length == 15);

        novedades();

        System.out.println(passed + " correctas, " + failed + " fallidas");
        if (failed > 0) System.exit(1);
    }

    /** Sonido sincronizado, marcas, señales en pantalla, resolución automática y final de partida. */
    private static void novedades() {
        boolean ordered = true;
        for (WeaponType t : WeaponType.values()) {
            float[] at = ReloadCues.times(t);
            ordered &= at.length == ReloadCues.sounds(t).length;
            for (int i = 0; i < at.length; i++) ordered &= at[i] > (i == 0 ? 0 : at[i - 1]) && at[i] < 1;
        }
        check("los sonidos de recarga están ordenados", ordered);

        Game g = solo();
        g.config.primary = WeaponType.RIFLE;
        g = prepare(g);
        g.arsenal.current().ammo = 3;
        g.input.pressReload();
        StringBuilder heard = new StringBuilder();
        for (int i = 0; i < 150; i++) {
            g.update(1f / 60f);
            for (int k = 0; k < g.sounds.size; k++) heard.append(g.sounds.ids[k]).append(' ');
            g.sounds.clear();
        }
        check("la recarga suena pieza a pieza (" + heard.toString().trim() + ")", heard.toString().trim()
                .equals(SoundQueue.MAG_OUT + " " + SoundQueue.MAG_IN + " " + SoundQueue.RACK));

        g.player.yaw = 0;
        g.player.pitch = 0;
        g.input.setFire(true);
        run(g, 2);
        g.input.setFire(false);
        Decals.D hole = null;
        for (Decals.D d : g.decals.pool) if (d.active) hole = d;
        check("un disparo a la pared deja marca mirando hacia fuera",
                hole != null && Math.abs(hole.nx * hole.nx + hole.ny * hole.ny + hole.nz * hole.nz - 1) < 0.01f
                        && hole.nz > 0.9f);

        float[] n = new float[3];
        g.arena.normalAt(5, 0.004f, 17, n);
        check("el suelo tiene la normal hacia arriba", n[1] == 1);

        g.soldiers[4].health = 100;
        g.soldiers[4].x = g.player.x + 5;
        g.soldiers[4].z = g.player.z;
        g.damage(g.player, 5, g.soldiers[4], false);
        HudState hud = new HudState();
        hud.copy(g);
        check("la señal de daño apunta a la derecha", Math.abs(hud.hurtAngle[0] - 1.5708f) < 0.01f
                && hud.hurtAlpha[0] > 0.9f);

        HudLayout layout = new HudLayout();
        layout.resize(2400, 1080, 0, 0, 0, 0);
        InputState in = new InputState();
        InputState.Frame f = new InputState.Frame();
        TouchController touch = new TouchController(layout, in);
        float px = layout.stick.x + layout.stick.r * 1.8f, py = layout.stick.y - layout.stick.r;
        touch.down(0, px, py);
        in.drainInto(f);
        boolean still = f.moveX == 0 && f.moveY == 0;
        touch.move(0, px, py - layout.stick.r);
        in.drainInto(f);
        check("fuera del joystick, el centro va bajo el dedo", still && f.moveY < -0.9f);

        ResolutionScaler scaler = new ResolutionScaler();
        for (int i = 0; i < 120; i++) scaler.frame(16.7f, 16.7f);
        boolean steady = scaler.factor() == 1f;
        for (int i = 0; i < 400; i++) scaler.frame(33f, 16.7f);
        boolean lowered = Math.abs(scaler.factor() - ResolutionScaler.MIN) < 0.001f;
        for (int i = 0; i < 4000; i++) scaler.frame(16.7f, 16.7f); // sube un paso cada 12 s
        boolean back = scaler.factor() > 0.99f;
        check("la resolución baja si va lento y se recupera", steady && lowered && back);
        scaler.reset();
        // Un teléfono que solo llega a 0,9: no debe estar subiendo y bajando sin parar.
        int changes = 0;
        float before = 1;
        for (int i = 0; i < 20000; i++) {
            scaler.frame(scaler.factor() > 0.95f ? 25f : 16.7f, 16.7f);
            if (scaler.factor() != before) { changes++; before = scaler.factor(); }
        }
        check("la resolución no oscila (" + changes + " cambios)", changes <= 3);

        byte[] shade = GroundShade.make(g.arena);
        int size = GroundShade.SIZE;
        int open = shade[(int) ((10.5f / 42 + 0.5f) * size) * size + (int) ((0 / 42f + 0.5f) * size)] & 255;
        int wall = shade[(int) ((0.6f / 42 + 0.5f) * size) * size + (int) ((0 / 42f + 0.5f) * size)] & 255;
        check("el suelo se oscurece junto a los muros (" + wall + " / " + open + ")", wall < open - 20);

        endOfMatch(GameMode.TEAM, false);
        endOfMatch(GameMode.SOLO, false);
        endOfMatch(GameMode.ZONES, true);
    }

    private static void endOfMatch(GameMode mode, boolean lose) {
        Game g = new Game(5);
        g.config.mode = mode;
        g.restart();
        Scene scene = new Scene();
        run(g, 300);
        for (Soldier s : g.soldiers) s.protection = 0;
        g.damage(g.soldiers[5], 999, g.soldiers[1], false);
        g.teamScore[lose ? 1 : 0] = 9999;
        g.sounds.clear();
        g.update(1f / 60f);
        boolean jingle = false;
        for (int i = 0; i < g.sounds.size; i++) {
            jingle |= g.sounds.ids[i] == (lose ? SoundQueue.DEFEAT : SoundQueue.VICTORY);
        }
        boolean finite = true;
        for (int frame = 0; frame < 300; frame++) {
            g.update(1f / 60f);
            g.sounds.clear();
            scene.compose(g, 2.2f);
            for (float v : scene.eye) finite &= Float.isFinite(v) && Math.abs(v) < 40;
            for (Scene.Batch[] pass : scene.batches) {
                for (Scene.Batch batch : pass) {
                    for (int i = 0; i < batch.count * Scene.INSTANCE; i++) finite &= Float.isFinite(batch.data[i]);
                }
            }
        }
        HudState hud = new HudState();
        hud.copy(g);
        boolean sorted = hud.board;
        for (int i = 1; i < 8; i++) sorted &= hud.boardKills[i - 1] >= hud.boardKills[i];
        check(mode.label + ": final con música, tabla ordenada y animación sin errores",
                g.state == GameState.ENDED && g.focus != null && jingle && finite && sorted);
    }

    /** Modelos, texturas y composición de la escena, sin necesidad de OpenGL. */
    private static void graphics() {
        Mesh wings;
        try (FileInputStream in = new FileInputStream("app/src/main/assets/wings.bin")) {
            wings = GunAsset.load(in);
        } catch (IOException e) {
            check("se carga el modelo del arma: " + e, false);
            return;
        }
        check("se carga el modelo del arma", wings.vertices == 24772 * 3);

        boolean painted = true;
        for (int i = 0; i < Textures.COUNT; i++) painted &= Textures.make(i).length == Textures.SIZE * Textures.SIZE * 4;
        check("se generan todas las texturas", painted);

        Game g = new Game(7);
        Mesh[] meshes = Scene.buildMeshes(g.arena, wings);
        boolean sound = true;
        for (Mesh m : meshes) {
            sound &= m != null && m.vertices > 0 && m.vertices % 3 == 0;
            for (int i = 0; sound && i < m.vertices * Mesh.STRIDE; i++) sound = Float.isFinite(m.data[i]);
        }
        check("todas las mallas son válidas", sound);
        boolean exact = true;
        int before = 0, after = 0;
        for (int k = 0; k < meshes.length; k++) {
            IndexedMesh m = IndexedMesh.of(meshes[k], k == Scene.WORLD ? 14f : 0);
            before += meshes[k].vertices;
            after += m.vertexCount;
            exact &= m.indices.length == meshes[k].vertices;
            int covered = 0;
            for (int c = 0; c < m.chunkStart.length; c++) {
                exact &= m.chunkStart[c] == covered;
                covered += m.chunkCount[c];
            }
            exact &= covered == m.indices.length;
            if (k != Scene.WORLD) { // sin trozos el orden se conserva y se puede comparar
                for (int i = 0; exact && i < m.indices.length; i++) {
                    for (int f = 0; f < Mesh.STRIDE; f++) {
                        exact &= m.vertices[m.indices[i] * Mesh.STRIDE + f] == meshes[k].data[i * Mesh.STRIDE + f];
                    }
                }
            }
            if (k == Scene.WORLD) {
                System.out.println("        escenario: " + meshes[k].vertices + " -> " + m.vertexCount
                        + " vértices en " + m.chunkStart.length + " trozos");
            }
        }
        System.out.println("        vértices de todas las mallas: " + before + " -> " + after);
        check("las mallas optimizadas son idénticas", exact && after < before);
        // Las caras deben mirar hacia donde apunta su normal o se verían huecas.
        int wrong = 0, total = 0;
        for (int k = 0; k < meshes.length; k++) {
            if (meshes[k] == wings) continue;
            float[] d = meshes[k].data;
            for (int v = 0; v < meshes[k].vertices; v += 3) {
                int a = v * Mesh.STRIDE, b = a + Mesh.STRIDE, c = b + Mesh.STRIDE;
                float ux = d[b] - d[a], uy = d[b + 1] - d[a + 1], uz = d[b + 2] - d[a + 2];
                float vx = d[c] - d[a], vy = d[c + 1] - d[a + 1], vz = d[c + 2] - d[a + 2];
                float nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx;
                if (nx * nx + ny * ny + nz * nz < 1e-16f) continue;
                total++;
                float dot = nx * (d[a + 3] + d[b + 3] + d[c + 3]) + ny * (d[a + 4] + d[b + 4] + d[c + 4])
                        + nz * (d[a + 5] + d[b + 5] + d[c + 5]);
                if (dot < 0) wrong++;
            }
        }
        check("las caras miran hacia fuera (" + wrong + " de " + total + " al revés)", wrong <= total / 500);

        Scene scene = new Scene();
        scene.compose(g, 2f);
        check("el menú muestra el mapa", scene.batches[Scene.SOLID][Scene.WORLD].count == 1
                && scene.batches[Scene.SOLID][Scene.TORSO].count > 0);
        g.menu.select(g, 2);
        scene.compose(g, 2f);
        int wingsMesh = Scene.WEAPON + WeaponType.WINGS.ordinal();
        check("el equipamiento muestra el arma", scene.batches[Scene.VIEW][wingsMesh].count == 1);
        g.restart();
        boolean finite = true;
        for (int frame = 0; frame < 600; frame++) {
            g.input.setFire(frame % 90 < 30);
            g.update(1f / 60f);
            g.sounds.clear();
            scene.compose(g, 2f);
            for (Scene.Batch[] pass : scene.batches) {
                for (Scene.Batch batch : pass) {
                    for (int i = 0; i < batch.count * Scene.INSTANCE; i++) finite &= Float.isFinite(batch.data[i]);
                }
            }
        }
        check("600 fotogramas de partida sin valores rotos", finite);
    }

    private static void solitario() {
        Game g = new Game(8);
        g.config.mode = GameMode.SOLO;
        g.config.primary = WeaponType.RIFLE;
        g.restart();
        boolean alone = true;
        for (Soldier a : g.soldiers) for (Soldier b : g.soldiers) if (a != b) alone &= a.side != b.side;
        check("en solitario todos son rivales", alone && g.soldiers[1].team == Soldier.ENEMY);
        g.damage(g.soldiers[1], 1, g.player, false); // con protección no hace nada
        for (Soldier s : g.soldiers) s.protection = 0;
        for (int i = 0; i < 15; i++) {
            Soldier v = g.soldiers[2];
            v.health = v.maxHealth;
            g.damage(v, 500, g.player, false);
        }
        g.update(1f / 60f);
        check("quien llega a la meta gana", g.state == GameState.ENDED && g.winner == Soldier.ALLY && g.rank() == 1);
        g.config.mode = GameMode.TEAM;
        g.restart();
        check("al volver a equipos se restauran los bandos",
                g.soldiers[1].team == Soldier.ALLY && g.soldiers[1].side == g.player.side);
    }

    private static void reaparicion() {
        Game g = solo();
        g.config.primary = WeaponType.RIFLE;
        g = prepare(g);
        g.arsenal.current().ammo = 0;
        g.arsenal.current().reserve = 0;
        g.player.protection = 0;
        g.damage(g.player, 999, g.soldiers[4], false);
        run(g, 200);
        check("al reaparecer se recupera la munición", g.player.alive() && g.arsenal.current().ammo == 30
                && g.arsenal.current().reserve == 150);
    }

    /** Proyecta un punto con la matriz del mundo o la del arma. */
    private static float[] project(float[] m, float x, float y, float z) {
        float w = m[3] * x + m[7] * y + m[11] * z + m[15];
        return new float[]{(m[0] * x + m[4] * y + m[8] * z + m[12]) / w, (m[1] * x + m[5] * y + m[9] * z + m[13]) / w};
    }

    /** La boca del arma y el origen de las balas deben coincidir en pantalla, quieto o corriendo. */
    private static void disparos() {
        for (WeaponType type : WeaponType.values()) {
            if (type == WeaponType.PISTOL) continue;
            Game g = solo();
            g.profile.xp = 100000;
            g.config.primary = type;
            g = prepare(g);
            g.player.x = -18; g.player.yaw = (float) -Math.PI / 2;
            Scene scene = new Scene();
            g.input.setMove(0, -1);
            float worst = 0, biggestStep = 0;
            float[] last = null;
            for (int frame = 0; frame < 200; frame++) {
                if (frame == 100) g.input.pressReload();
                g.input.setFire(frame >= 60 && frame < 64);
                if (frame % 90 == 0) g.player.x = -18;
                g.update(1f / 60f);
                scene.compose(g, 2.2f);
                float[] onScreen = project(scene.viewProj.m, scene.muzzle[0], scene.muzzle[1], scene.muzzle[2]);
                Scene.Batch gun = scene.batches[Scene.VIEW][Scene.WEAPON + type.ordinal()];
                if (gun.count == 1) {
                    float y = type == WeaponType.SHOTGUN ? 0.062f : 0.05f;
                    float z = type == WeaponType.RIFLE ? -0.58f : type == WeaponType.SMG ? -0.37f
                            : type == WeaponType.SHOTGUN ? -0.55f : type == WeaponType.SNIPER ? -0.70f : -0.175f;
                    float[] m = gun.data;
                    float[] drawn = project(scene.viewModelProj.m, m[4] * y + m[8] * z + m[12],
                            m[5] * y + m[9] * z + m[13], m[6] * y + m[10] * z + m[14]);
                    worst = Math.max(worst, Math.abs(drawn[0] - onScreen[0]) + Math.abs(drawn[1] - onScreen[1]));
                    // Sin saltos bruscos del arma, salvo por el retroceso de disparar.
                    if (last != null && (frame < 58 || frame > 90)) {
                        biggestStep = Math.max(biggestStep, Math.abs(drawn[0] - last[0]) + Math.abs(drawn[1] - last[1]));
                    }
                    last = drawn;
                }
            }
            check(type.label + ": las balas salen del cañón al correr", worst < 0.01f);
            check(type.label + ": recarga y carrera sin saltos (" + biggestStep + ")", biggestStep < 0.2f);
        }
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
                g.state == GameState.ENDED && (allies > 0 || mode == GameMode.SOLO) && enemies > 0
                        && allies + enemies > 10 && clean && (mode != GameMode.ZONES || captures > 0));
    }
}
