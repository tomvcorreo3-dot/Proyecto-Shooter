package com.vertex.shooter.graphics;

import com.vertex.shooter.combat.Soldier;
import com.vertex.shooter.core.GameState;
import com.vertex.shooter.levels.Arena;
import com.vertex.shooter.optimization.Frustum;
import com.vertex.shooter.player.Player;
import com.vertex.shooter.systems.Decals;
import com.vertex.shooter.systems.Game;
import com.vertex.shooter.systems.GameMode;
import com.vertex.shooter.systems.Menu;
import com.vertex.shooter.systems.Particles;
import com.vertex.shooter.systems.Zone;
import com.vertex.shooter.weapons.Bolt;
import com.vertex.shooter.weapons.Grenade;
import com.vertex.shooter.weapons.Weapon;
import com.vertex.shooter.weapons.WeaponType;
import java.util.Arrays;

/**
 * Qué se dibuja en cada fotograma: cámara e instancias por malla. No usa OpenGL, así que
 * se puede comprobar en un PC.
 */
public final class Scene {
    public static final int WORLD = 0, CUBE = 1, SPHERE = 2, DISC = 3, FLASH = 4, HEAD = 5, TORSO = 6,
            HIPS = 7, THIGH = 8, SHIN = 9, UPPER_ARM = 10, FOREARM = 11, VIEW_ARM = 12, MAGAZINE = 13,
            GRENADE = 14, BOMB = 15, WEAPON = 16;
    public static final int MESHES = WEAPON + WeaponType.values().length;
    /** Pasadas: sólido, translúcido, luz aditiva y lo mismo para el arma en primera persona. */
    public static final int SOLID = 0, ALPHA = 1, GLOW = 2, VIEW = 3, VIEW_GLOW = 4, PASSES = 5;
    public static final int INSTANCE = 20;

    public static final class Batch {
        public float[] data = new float[INSTANCE * 4];
        public int count;
    }

    public final Batch[][] batches = new Batch[PASSES][MESHES];
    public final Mat4 viewProj = new Mat4(), viewModelProj = new Mat4();
    public final float[] eye = new float[3], right = new float[3], up = new float[3], forward = new float[3],
            flashPos = new float[3], flashColor = new float[3];

    /** Cámara del sol para las sombras de lo que se mueve, centrada donde mira el jugador. */
    public final Mat4 dynamicLight = new Mat4();
    private static final float DYNAMIC_HALF = 18f;

    private final Mat4 proj = new Mat4(), view = new Mat4(), a = new Mat4(), b = new Mat4(), c = new Mat4(),
            id = new Mat4(), sunView = new Mat4(), sunProj = new Mat4();
    private final SoldierRig rig = new SoldierRig(this);
    private float slideBlend;
    private final float[] casingAge = new float[8];
    private int lastShots, nextCasing;
    private float lastClock;

    private static final float VIEW_FOV = 55f;
    /** Lo que queda fuera de la cámara no se envía a la GPU. */
    public final Frustum frustum = new Frustum();
    /** Boca del arma en coordenadas del mundo: de ahí salen las balas. */
    public final float[] muzzle = new float[3];
    private float fovTan = 1, aspect = 1;
    // Animación del arma en primera persona.
    private float bobPhase, walkBlend, sprintBlend;
    private final float[] hand = new float[3];
    private final int[] boltSerial = new int[12];
    private final float[][] boltOffset = new float[12][3];

    public Scene() {
        for (Batch[] pass : batches) for (int i = 0; i < pass.length; i++) pass[i] = new Batch();
        Arrays.fill(casingAge, 10f);
    }

    /** Mallas que proyectan sombra móvil. */
    public static boolean castsShadow(int mesh) {
        return (mesh >= HEAD && mesh <= FOREARM) || mesh == GRENADE || mesh == BOMB
                || mesh == WEAPON + WeaponType.RIFLE.ordinal();
    }

    public static Mesh[] buildMeshes(Arena arena, Mesh wings) {
        Mesh[] m = new Mesh[MESHES];
        m[WORLD] = ArenaMesh.build(arena);
        m[CUBE] = Models.cube();
        m[SPHERE] = Models.sphere();
        m[DISC] = Models.disc();
        m[FLASH] = Models.flash();
        m[HEAD] = Models.head();
        m[TORSO] = Models.torso();
        m[HIPS] = Models.hips();
        m[THIGH] = Models.thigh();
        m[SHIN] = Models.shin();
        m[UPPER_ARM] = Models.upperArm();
        m[FOREARM] = Models.forearm();
        m[VIEW_ARM] = Models.viewArm();
        m[MAGAZINE] = Models.magazine();
        m[GRENADE] = Models.grenade();
        m[BOMB] = Models.bomb();
        for (WeaponType t : WeaponType.values()) {
            m[WEAPON + t.ordinal()] = t == WeaponType.WINGS ? wings : Models.weapon(t);
        }
        return m;
    }

    void add(int pass, int mesh, Mat4 model, float r, float g, float bl, float extra) {
        Batch batch = batches[pass][mesh];
        if ((batch.count + 1) * INSTANCE > batch.data.length) {
            batch.data = Arrays.copyOf(batch.data, batch.data.length * 2);
        }
        int i = batch.count++ * INSTANCE;
        System.arraycopy(model.m, 0, batch.data, i, 16);
        batch.data[i + 16] = r;
        batch.data[i + 17] = g;
        batch.data[i + 18] = bl;
        batch.data[i + 19] = extra;
    }

    /** Caja, esfera o disco sueltos. */
    void shape(int pass, int mesh, float x, float y, float z, float sx, float sy, float sz,
                       float yaw, float pitch, float r, float g, float bl, float extra) {
        c.identity().translate(x, y, z).rotateY(yaw).rotateX(pitch).scale(sx, sy, sz);
        add(pass, mesh, c, r, g, bl, extra);
    }

    public void compose(Game game, float aspect) {
        for (Batch[] pass : batches) for (Batch batch : pass) batch.count = 0;
        boolean menu = game.state == GameState.MENU;
        float dt = Math.max(0, Math.min(0.05f, game.clock - lastClock));
        lastClock = game.clock;

        camera(game, aspect, menu);
        frustum.set(viewProj.m);
        add(SOLID, WORLD, id.identity(), 1, 1, 1, 0);
        if (game.mode == GameMode.ZONES && !menu) for (int i = 0; i < 3; i++) zone(game, game.zones[i]);
        boolean over = game.state == GameState.ENDED;
        for (int i = 0; i < game.soldiers.length; i++) {
            Soldier s = game.soldiers[i];
            if (s != game.player || over) rig.draw(game, s, i);
        }
        // El arma va antes que las balas porque decide dónde está su boca.
        if (menu) {
            if (game.menu.page == Menu.Page.LOADOUT) preview(game);
        } else if (!over) viewModel(game, dt);
        else for (int i = 0; i < 3; i++) muzzle[i] = eye[i] + forward[i];
        decals(game);
        projectiles(game);
        particles(game);
        if (game.jetTime > 0 && !menu) jet(game);
        sunCamera(menu);
    }

    private void camera(Game game, float aspect, boolean menu) {
        Player p = game.player;
        float fov, yaw, pitch, roll = 0;
        if (menu) {
            float angle = game.clock * 0.07f + 0.9f;
            eye[0] = (float) Math.cos(angle) * 18;
            eye[1] = 8.5f;
            eye[2] = (float) Math.sin(angle) * 18;
            yaw = (float) Math.atan2(eye[0], eye[2]);
            pitch = -0.36f;
            fov = 58;
        } else if (game.state == GameState.ENDED && game.focus != null) {
            // Final: la cámara rodea al protagonista y lo deja a la derecha de la tabla.
            Soldier f = game.focus;
            float angle = f.viewYaw + 0.5f - game.endTime * 0.16f;
            float dx = (float) -Math.sin(angle), dz = (float) -Math.cos(angle);
            float back = 3.6f + 0.8f * (float) Math.exp(-game.endTime * 1.4f);
            float distance = Math.max(1.2f, game.arena.raycast(f.x, f.y + 1.5f, f.z, dx, 0.12f, dz, back + 0.3f) - 0.3f);
            eye[0] = f.x + dx * distance;
            eye[1] = f.y + 1.5f + 0.12f * distance;
            eye[2] = f.z + dz * distance;
            fov = 52;
            yaw = (float) (Math.atan2(dx, dz) + Math.atan(Math.tan(Math.toRadians(fov) / 2) * aspect * 0.46));
            pitch = (float) -Math.atan2(eye[1] - f.y - 1.05f, distance);
        } else {
            eye[0] = p.x;
            eye[1] = p.alive() ? p.eyeY() - game.landKick * 0.11f
                    : Math.max(0.35f, p.eyeY() - p.deathTime * 2.2f);
            eye[2] = p.z;
            yaw = p.yaw;
            pitch = p.pitch;
            if (p.alive()) {
                // Leve vaivén de la cabeza al andar.
                eye[1] += (float) Math.sin(bobPhase * 2) * 0.016f * walkBlend * (1 - game.adsBlend);
            }
            float base;
            // Correr abre el campo de visión de forma gradual.
            base = 62f + 6f * sprintBlend;
            fov = base + (game.arsenal.current().type.aimFov - base) * game.adsBlend;
            // Sacudida por explosiones e inclinación al deslizarse.
            roll = game.shake * (float) Math.sin(game.clock * 60f) * 0.045f - 0.07f * slideBlend;
            if (!p.alive()) {
                // Al caer, la cámara se ladea y busca a quien disparó.
                float turn = smooth(p.deathTime, 0.15f, 1.1f);
                if (game.killer != null) {
                    float to = (float) Math.atan2(p.x - game.killer.x, p.z - game.killer.z);
                    yaw += (float) Math.IEEEremainder(to - yaw, Math.PI * 2) * turn;
                    pitch += (0.02f - pitch) * turn;
                }
                roll += 0.28f * smooth(p.deathTime, 0, 0.45f);
            }
        }
        proj.perspective(fov, aspect, 0.06f, 220f);
        view.identity().rotateZ(roll).rotateX(-pitch).rotateY(-yaw).translate(-eye[0], -eye[1], -eye[2]);
        viewProj.mul(proj, view);
        float tan = (float) Math.tan(Math.toRadians(fov) / 2);
        fovTan = tan;
        this.aspect = aspect;
        for (int i = 0; i < 3; i++) {
            right[i] = view.m[i * 4] * tan * aspect;
            up[i] = view.m[i * 4 + 1] * tan;
            forward[i] = -view.m[i * 4 + 2];
        }
        viewModelProj.perspective(VIEW_FOV, aspect, 0.02f, 10f);

        flashColor[0] = flashColor[1] = flashColor[2] = 0;
        if (!menu && game.muzzleFlash > 0) {
            flashPos[0] = p.x - (float) Math.sin(p.yaw) * 1.1f;
            flashPos[1] = p.eyeY() - 0.2f;
            flashPos[2] = p.z - (float) Math.cos(p.yaw) * 1.1f;
            boolean plasma = game.arsenal.current().type == WeaponType.WINGS;
            flashColor[0] = plasma ? 0.3f : 2.0f;
            flashColor[1] = plasma ? 1.6f : 1.3f;
            flashColor[2] = plasma ? 2.0f : 0.6f;
        }
        for (Bolt bolt : game.bolts) {
            if (!bolt.active) continue;
            flashPos[0] = bolt.x;
            flashPos[1] = bolt.y;
            flashPos[2] = bolt.z;
            flashColor[0] = 0.4f;
            flashColor[1] = 1.8f;
            flashColor[2] = 2.4f;
        }
        if (!menu && game.blastTime > 0) { // fogonazo de la explosión
            float k = game.blastTime / 0.35f;
            System.arraycopy(game.blast, 0, flashPos, 0, 3);
            flashColor[0] = 9f * k;
            flashColor[1] = 5f * k;
            flashColor[2] = 2f * k;
        }
    }

    private void sunCamera(boolean menu) {
        float cx = menu ? 0 : eye[0] + forward[0] * 11f, cz = menu ? 0 : eye[2] + forward[2] * 11f;
        float[] sun = Shaders.SUN;
        sunView.lookAt(cx + sun[0] * 30, sun[1] * 30, cz + sun[2] * 30, cx, 0, cz);
        dynamicLight.mul(sunProj.ortho(menu ? 24 : DYNAMIC_HALF, 4, 62), sunView);
    }

    private void decals(Game game) {
        for (Decals.D d : game.decals.pool) {
            if (!d.active || !frustum.sphereVisible(d.x, d.y, d.z, d.size)) continue;
            float fade = Math.min(1f, d.life / 2f);
            float size = d.size;
            float x = d.x + d.nx * 0.012f, y = d.y + d.ny * 0.012f, z = d.z + d.nz * 0.012f;
            c.identity().translate(x, y, z).rotateZ(-d.nx * 1.5708f).rotateX(d.nz * 1.5708f).scale(size, 1, size);
            if (d.kind == Decals.HOLE) {
                add(ALPHA, DISC, c, 0.06f, 0.05f, 0.04f, 0.42f * fade);
                c.translate(0, 0.002f, 0).scale(0.45f, 1, 0.45f);
                add(ALPHA, DISC, c, 0.01f, 0.01f, 0.01f, 0.9f * fade);
            } else {
                boolean plasma = d.kind == Decals.PLASMA;
                add(ALPHA, DISC, c, 0.05f, plasma ? 0.09f : 0.05f, plasma ? 0.11f : 0.03f, 0.34f * fade);
                c.translate(0, 0.002f, 0).scale(0.55f, 1, 0.55f);
                add(ALPHA, DISC, c, 0.03f, plasma ? 0.06f : 0.03f, plasma ? 0.08f : 0.02f, 0.45f * fade);
                float glow = plasma ? Math.max(0, 1 - (d.maxLife - d.life) / 1.6f) : 0;
                if (glow > 0) add(GLOW, DISC, c, 0.05f * glow, 0.45f * glow, 0.55f * glow, 1);
            }
        }
    }

    /** El avión de apoyo cruza el mapa antes de que caigan las bombas. */
    private void jet(Game game) {
        float x = -75 + 150 * (1 - game.jetTime / 2.6f), y = 17f, z = game.jetZ;
        shape(SOLID, CUBE, x, y, z, 5.2f, 0.7f, 0.8f, 0, 0, 0.42f, 0.46f, 0.52f, 0);
        shape(SOLID, CUBE, x + 2.9f, y, z, 1.2f, 0.4f, 0.45f, 0, 0, 0.35f, 0.38f, 0.44f, 0);
        shape(SOLID, CUBE, x - 0.4f, y - 0.1f, z, 1.6f, 0.14f, 6.4f, 0, 0, 0.36f, 0.40f, 0.46f, 0);
        shape(SOLID, CUBE, x - 2.3f, y + 0.1f, z, 0.8f, 0.1f, 2.8f, 0, 0, 0.36f, 0.40f, 0.46f, 0);
        shape(SOLID, CUBE, x - 2.3f, y + 0.75f, z, 0.9f, 1.3f, 0.12f, 0, 0, 0.30f, 0.34f, 0.40f, 0);
        shape(GLOW, SPHERE, x - 2.9f, y, z, 1.3f, 0.55f, 0.55f, 0, 0, 1f, 0.55f, 0.2f, 1);
        beam(x - 14, y, z, x - 3, y, z, 0.16f, 0.14f, 0.14f, 0.16f);
    }

    private void zone(Game game, Zone z) {
        float r = z.owner == 0 ? 0.2f : z.owner == 1 ? 0.95f : 0.85f;
        float g = z.owner == 0 ? 0.55f : z.owner == 1 ? 0.22f : 0.85f;
        float bl = z.owner == 0 ? 1f : z.owner == 1 ? 0.18f : 0.85f;
        for (int i = 0; i < 24; i++) {
            float ang = (float) (i * Math.PI / 12) + game.clock * 0.25f;
            shape(SOLID, CUBE, z.x + (float) Math.cos(ang) * Zone.RADIUS, 0.025f,
                    z.z + (float) Math.sin(ang) * Zone.RADIUS, 0.5f, 0.03f, 0.12f,
                    -ang + 1.5708f, 0, r, g, bl, 0.6f);
        }
        shape(ALPHA, DISC, z.x, 0.02f, z.z, Zone.RADIUS * 2, 1, Zone.RADIUS * 2, 0, 0, r, g, bl, 0.18f);
        // Bandera en un mástil, a la altura del muro para verse de lejos.
        float side = z.x == 0 ? 1.4f : 0;
        shape(SOLID, CUBE, z.x, 2.4f, z.z + side, 0.07f, 4.8f, 0.07f, 0, 0, 0.6f, 0.62f, 0.66f, 0);
        for (int i = 0; i < 4; i++) {
            float wave = (float) Math.sin(game.clock * 5 + i * 1.2f) * 0.06f * i;
            shape(SOLID, CUBE, z.x + 0.18f + i * 0.26f, 4.4f, z.z + side + wave, 0.27f, 0.65f, 0.03f,
                    0, 0, r, g, bl, 0.35f);
        }
        shape(GLOW, CUBE, z.x, 3f, z.z + side, 0.18f, 6f, 0.18f, game.clock, 0, r * 0.22f, g * 0.22f, bl * 0.22f, 1);
    }

    private void projectiles(Game game) {
        for (Grenade gr : game.grenades) {
            if (!gr.active) continue;
            shape(SOLID, GRENADE, gr.x, gr.y, gr.z, 1.3f, 1.3f, 1.3f, gr.fuse * 9, gr.fuse * 7, 1, 1, 1, 0);
            if (((int) (gr.fuse * 10) & 1) == 0) {
                shape(GLOW, SPHERE, gr.x, gr.y, gr.z, 0.4f, 0.4f, 0.4f, 0, 0, 0.8f, 0.25f, 0.1f, 1);
            }
        }
        for (Game.Strike s : game.strikes) {
            if (!s.active) continue;
            shape(ALPHA, DISC, s.x, 0.04f, s.z, 3f, 1, 3f, 0, 0, 0.9f, 0.1f, 0.05f, 0.35f);
            shape(SOLID, BOMB, s.x, 0.5f + s.timer * 14f, s.z, 1, 1, 1, 0, 0, 1, 1, 1, 0);
            shape(GLOW, CUBE, s.x, 6, s.z, 0.05f, 12, 0.05f, 0, 0, 0.7f, 0.08f, 0.05f, 1);
        }
        for (int i = 0; i < game.bolts.length; i++) bolt(game, i);
    }

    /** Sale visualmente del cañón y va convergiendo con su trayectoria real. */
    private void bolt(Game game, int i) {
        Bolt bolt = game.bolts[i];
        if (!bolt.active) return;
        float[] off = boltOffset[i];
        if (boltSerial[i] != bolt.serial) {
            boltSerial[i] = bolt.serial;
            off[0] = muzzle[0] - bolt.sx;
            off[1] = muzzle[1] - bolt.sy;
            off[2] = muzzle[2] - bolt.sz;
        }
        float converge = Math.max(1.5f, Math.min(8f, bolt.range));
        float k = Math.max(0, 1f - bolt.travelled / converge);
        float x = bolt.x + off[0] * k, y = bolt.y + off[1] * k, z = bolt.z + off[2] * k;
        float size = Math.min(1f, 0.3f + bolt.travelled / 6f); // recién salido es pequeño
        float yaw = (float) Math.atan2(-bolt.vx, -bolt.vz);
        float pitch = (float) Math.asin(Math.max(-1, Math.min(1, bolt.vy / Bolt.SPEED)));
        shape(SOLID, SPHERE, x, y, z, 0.12f * size, 0.12f * size, 0.22f * size, yaw, pitch, 0.9f, 1f, 1f, 1f);
        float pulse = (1f + 0.2f * (float) Math.sin(game.clock * 45)) * size;
        shape(GLOW, SPHERE, x, y, z, 0.3f * pulse, 0.3f * pulse, 0.5f * size, yaw, pitch, 0.15f, 0.75f, 0.95f, 1);
        // Estela que une el proyectil con el arma mientras está cerca.
        if (bolt.travelled < 4.5f && game.player.alive()) {
            float fade = 1f - bolt.travelled / 4.5f;
            beam(muzzle[0], muzzle[1], muzzle[2], x, y, z, 0.035f, 0.1f * fade, 0.55f * fade, 0.8f * fade);
        }
    }

    private void beam(float x0, float y0, float z0, float x1, float y1, float z1, float width,
                      float r, float g, float bl) {
        float dx = x1 - x0, dy = y1 - y0, dz = z1 - z0;
        float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 0.02f) return;
        shape(GLOW, CUBE, x0 + dx / 2, y0 + dy / 2, z0 + dz / 2, width, width, len,
                (float) Math.atan2(-dx, -dz), (float) Math.asin(Math.max(-1, Math.min(1, dy / len))),
                r, g, bl, 1);
    }

    private void bullet(Game game, Particles.P p) {
        boolean gun = p.fromGun;
        float ox = gun ? muzzle[0] : p.vx, oy = gun ? muzzle[1] : p.vy, oz = gun ? muzzle[2] : p.vz;
        float dx = p.x - ox, dy = p.y - oy, dz = p.z - oz;
        float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        // Con la pared más cerca que la boca del arma no se ve la bala.
        if (len < 0.05f || (gun && dx * forward[0] + dy * forward[1] + dz * forward[2] <= 0)) return;
        float front = (p.maxLife - p.life + 0.016f) * Particles.BULLET_SPEED;
        float head = Math.min(len, front), tail = Math.max(0, front - Particles.BULLET_TRAIL);
        if (tail >= head) return;
        float kh = head / len, kt = tail / len;
        beam(ox + dx * kt, oy + dy * kt, oz + dz * kt, ox + dx * kh, oy + dy * kh, oz + dz * kh,
                p.size * 1.6f, p.r, p.g, p.b);
        if (front < len) { // la punta
            shape(GLOW, SPHERE, ox + dx * kh, oy + dy * kh, oz + dz * kh, 0.06f, 0.06f, 0.06f, 0, 0,
                    p.r, p.g, p.b, 1);
        }
    }

    private void particles(Game game) {
        for (Particles.P p : game.particles.pool) {
            if (!p.active) continue;
            if (p.kind != Particles.SHOT
                    && !frustum.sphereVisible(p.x, p.y, p.z, p.kind == Particles.RING ? p.size + 0.5f : 1.5f)) continue;
            float k = p.life / p.maxLife;
            switch (p.kind) {
                case Particles.SHOT:
                    bullet(game, p);
                    break;
                case Particles.SMOKE: {
                    float s = p.size * (1.8f - k);
                    shape(ALPHA, SPHERE, p.x, p.y, p.z, s, s, s, 0, 0, p.r, p.g, p.b, 0.55f * k);
                    break;
                }
                case Particles.FIRE: {
                    float s = p.size * (0.4f + k);
                    shape(GLOW, SPHERE, p.x, p.y, p.z, s, s, s, 0, 0, p.r * k, p.g * k * k, p.b * k * k, 1);
                    break;
                }
                case Particles.RING: {
                    float radius = p.size * (1 - k * k), glow = k * k;
                    for (int i = 0; i < 18; i++) {
                        float angle = i * 0.349066f;
                        shape(GLOW, CUBE, p.x + (float) Math.cos(angle) * radius, p.y,
                                p.z + (float) Math.sin(angle) * radius, radius * 0.36f, 0.05f + 0.1f * k, 0.09f,
                                1.5708f - angle, 0, p.r * glow, p.g * glow, p.b * glow, 1);
                    }
                    break;
                }
                case Particles.SPARK:
                    beam(p.x, p.y, p.z, p.x - p.vx * 0.035f, p.y - p.vy * 0.035f, p.z - p.vz * 0.035f,
                            p.size, p.r * k, p.g * k, p.b * k);
                    break;
                case Particles.CONFETTI:
                    shape(SOLID, CUBE, p.x, p.y, p.z, p.size, p.size * 0.18f, p.size * 0.7f, p.life * 5,
                            p.life * 9, p.r, p.g, p.b, 0);
                    break;
                default: {
                    float s = p.size * k;
                    shape(SOLID, CUBE, p.x, p.y, p.z, s, s, s, p.life * 11, p.life * 7, p.r, p.g, p.b, 0.5f);
                }
            }
        }
    }

    /** Arma girando en la pantalla de equipamiento. */
    private void preview(Game game) {
        WeaponType type = game.config.primary;
        float scale = type == WeaponType.WINGS ? 2.7f : type == WeaponType.SNIPER ? 0.82f : 1.05f;
        a.identity().translate(0, 0.02f, -1.15f).rotateX(0.12f).rotateY(1.57f + (float) Math.sin(game.clock * 0.7f) * 0.9f)
                .scale(scale, scale, scale).translate(0, -0.03f, type == WeaponType.WINGS ? 0.055f : 0.18f);
        add(VIEW, WEAPON + type.ordinal(), a, 1, 1, 1, 0);
        if (type != WeaponType.SHOTGUN && type != WeaponType.WINGS && type != WeaponType.PISTOL) {
            b.set(a).translate(0, 0, magazineZ(type));
            add(VIEW, MAGAZINE, b, 1, 1, 1, 0);
        }
    }

    private static float magazineZ(WeaponType t) {
        return t == WeaponType.RIFLE ? -0.11f : t == WeaponType.SMG ? -0.09f : t == WeaponType.SNIPER ? -0.1f : 0.02f;
    }

    private static float smooth(float t, float from, float to) {
        float k = Math.max(0, Math.min(1, (t - from) / (to - from)));
        return k * k * (3 - 2 * k);
    }

    /** Pulso de 0 a 1 y de vuelta a 0 entre {@code from} y {@code to}. */
    private static float pulse(float t, float from, float to) {
        if (t <= from || t >= to) return 0;
        return (float) Math.sin(Math.PI * (t - from) / (to - from));
    }

    /** Interpola la mano entre posiciones clave {t, x, y, z}. */
    private void keys(float t, float[]... k) {
        int i = 1;
        while (i < k.length - 1 && t > k[i][0]) i++;
        float w = smooth(t, k[i - 1][0], k[i][0]);
        for (int c = 0; c < 3; c++) hand[c] = k[i - 1][c + 1] + (k[i][c + 1] - k[i - 1][c + 1]) * w;
    }

    private static float muzzleZ(WeaponType t) {
        return t == WeaponType.RIFLE ? -0.58f : t == WeaponType.SMG ? -0.37f
                : t == WeaponType.SHOTGUN ? -0.55f : t == WeaponType.SNIPER ? -0.70f : -0.175f;
    }

    private void viewModel(Game game, float dt) {
        Player p = game.player;
        Weapon weapon = game.arsenal.current();
        WeaponType type = weapon.type;
        if (game.shotsFired != lastShots) {
            if (game.shotsFired > lastShots && type != WeaponType.WINGS) {
                casingAge[nextCasing] = 0;
                nextCasing = (nextCasing + 1) % casingAge.length;
            }
            lastShots = game.shotsFired;
        }
        for (int i = 0; i < casingAge.length; i++) casingAge[i] += dt;

        float ads = game.adsBlend, hip = 1 - ads;
        boolean reloading = weapon.isReloading();
        float t = weapon.reloadProgress();
        float tilt = reloading ? smooth(t, 0, 0.14f) * (1 - smooth(t, 0.86f, 1f)) : 0;

        // Balanceo al andar y correr, siempre continuo.
        boolean onFeet = p.grounded && p.slide <= 0 && p.alive();
        walkBlend += ((onFeet ? p.moving : 0) - walkBlend) * Math.min(1f, dt * 10);
        boolean running = p.sprinting && p.moving > 0.5f && game.recoil <= 0;
        sprintBlend += ((running ? 1 : 0) - sprintBlend) * Math.min(1f, dt * 9);
        // Al disparar el arma apunta al frente de inmediato.
        sprintBlend = Math.min(sprintBlend, Math.max(0, 1 - game.recoil * 3));
        slideBlend += ((p.slide > 0 ? 1 : 0) - slideBlend) * Math.min(1f, dt * 12);
        bobPhase = (bobPhase + dt * (8.5f + 5f * sprintBlend) * walkBlend) % (float) (Math.PI * 200);

        // Sin arma visible (caído o con mira telescópica) las balas salen bajo el centro.
        if (!p.alive() || (type == WeaponType.SNIPER && ads > 0.7f)) {
            for (int i = 0; i < 3; i++) {
                muzzle[i] = eye[i] + forward[i] * 0.8f - up[i] / fovTan * 0.12f;
            }
            return;
        }

        boolean small = type == WeaponType.PISTOL || type == WeaponType.WINGS;
        float scale = type == WeaponType.WINGS ? 1.75f : type == WeaponType.PISTOL ? 1.15f : 1f;
        float sightY = type == WeaponType.WINGS ? 0.08f : type == WeaponType.PISTOL ? 0.088f
                : type == WeaponType.SHOTGUN ? 0.094f : type == WeaponType.SMG ? 0.132f : 0.13f;
        float x = 0.15f * hip;
        float y = -0.19f * hip + (-sightY * scale - 0.006f) * ads;
        float z = (small ? -0.46f : -0.40f) * hip + (small ? -0.40f : -0.30f) * ads;

        float sprint = sprintBlend * (1 - 0.75f * tilt); // recargando se ve el arma aunque corra
        float walk = walkBlend * (1 - ads * 0.85f);
        float step = (float) Math.sin(bobPhase), lift = Math.abs((float) Math.cos(bobPhase));
        x += step * (0.011f + 0.014f * sprint) * walk - game.swayX * 0.014f * hip;
        y += -lift * (0.012f + 0.012f * sprint) * walk + game.swayY * 0.010f * hip
                + (float) Math.sin(game.clock * 1.7f) * 0.0025f * hip;
        y -= Math.max(-0.03f, Math.min(0.03f, p.vy * 0.005f)) * hip; // salto y caída
        z += game.recoil * (type == WeaponType.SHOTGUN || type == WeaponType.SNIPER ? 0.11f : 0.045f);
        float rx = game.recoil * 0.09f * (1 - ads * 0.6f), ry = 0;
        float rz = step * (0.018f + 0.045f * sprint) * walk;

        // Pose de carrera: el arma se cruza hacia el centro sin salirse de la pantalla.
        ry += 0.5f * sprint;
        rx -= 0.1f * sprint;
        rz += 0.12f * sprint;
        x += 0.015f * sprint;
        y += 0.022f * sprint;

        // Pose de recarga: el arma sube y se ladea para que se vean las manos y el cargador.
        x -= 0.035f * tilt * (hip * 0.8f + 0.2f);
        y += (0.095f * hip + 0.02f) * tilt;
        z -= 0.09f * tilt;
        rx += (type == WeaponType.SHOTGUN ? 0.16f : 0.24f) * tilt;
        ry += 0.22f * tilt;
        rz -= (type == WeaponType.SHOTGUN ? 0.7f : 0.42f) * tilt;

        float rack = 0, bump = 0;
        if (reloading) {
            if (type == WeaponType.SHOTGUN) {
                rack = pulse(t, 0.84f, 0.94f);
                for (int i = 0; i < 4; i++) bump += pulse(t, 0.24f + i * 0.15f, 0.30f + i * 0.15f);
            } else {
                bump = pulse(t, 0.68f, 0.78f);
                rack = pulse(t, 0.82f, 0.92f);
            }
        }
        y += 0.014f * bump;
        rx += 0.07f * bump - 0.05f * rack;
        z += 0.025f * rack;

        float swap = game.swapTime / 0.35f;
        y -= 0.3f * swap;
        rx -= 0.8f * swap;

        // Cada disparo se desvía un poco distinto; al aterrizar el arma acusa el golpe.
        float twist = game.recoil * game.kickSide * (1 - ads * 0.75f);
        ry += 0.028f * twist;
        rz += 0.055f * twist;
        y -= 0.045f * game.landKick * (1 - ads * 0.6f);
        rx -= 0.09f * game.landKick * (1 - ads);
        // Al deslizarse el arma se tumba.
        rz += 0.38f * slideBlend * hip;
        x -= 0.02f * slideBlend * hip;
        // Recién aparecido, saca el arma.
        float draw = 1 - smooth(p.age, 0, 0.42f);
        y -= 0.24f * draw;
        rx -= 0.6f * draw;

        a.identity().translate(x, y, z).rotateY(ry).rotateX(rx).rotateZ(rz).scale(scale, scale, scale);
        add(VIEW, WEAPON + type.ordinal(), a, 1, 1, 1, 0);
        float muzzleY = type == WeaponType.SHOTGUN ? 0.062f : 0.05f;
        locateMuzzle(muzzleY, muzzleZ(type));

        // Posición de reposo de la mano de apoyo.
        float hx = -0.025f, hy = 0.0f, hz = -0.26f, turn = -0.65f;
        if (small) { hx = -0.028f; hy = -0.065f; hz = 0.03f; turn = -0.55f; }
        if (type == WeaponType.SMG) hz = -0.2f;
        if (type == WeaponType.SHOTGUN && game.recoil > 0) hz += (float) Math.sin(game.recoil * Math.PI) * 0.09f;
        hand[0] = hx; hand[1] = hy; hand[2] = hz;
        float inv = 1f / scale;
        if (reloading) {
            if (type == WeaponType.SHOTGUN) shells(t, hx, hy, hz, inv);
            else magazineReload(type, t, hx, hy, hz, inv);
        } else if (type != WeaponType.SHOTGUN && type != WeaponType.WINGS && type != WeaponType.PISTOL) {
            magazine(type, 0, 0, 0);
        }

        if (type == WeaponType.WINGS) {
            float charge = weapon.ammo > 0 ? 0.55f + 0.25f * (float) Math.sin(game.clock * 6) : 0.1f;
            if (reloading) charge = t < 0.7f ? 0.08f : 0.08f + 1.3f * pulse(t, 0.7f, 1f);
            b.set(a).translate(0, 0.045f, -0.06f).scale(0.075f, 0.075f, 0.1f);
            add(VIEW_GLOW, SPHERE, b, 0.05f * charge, 0.28f * charge, 0.36f * charge, 1);
        }

        // Manos
        b.set(a).translate(0.004f, -0.05f, 0.035f).rotateY(0.35f).rotateX(0.5f).scale(inv, inv, inv);
        add(VIEW, VIEW_ARM, b, 0.50f, 0.62f, 0.46f, 0);
        // Al montar el arma el antebrazo baja, para no tapar la pantalla.
        float side = reloading && type != WeaponType.SHOTGUN
                ? smooth(t, 0.72f, 0.82f) * (1 - smooth(t, 0.9f, 1f)) : 0;
        b.set(a).translate(hand[0], hand[1], hand[2]).rotateY(turn).rotateX(0.45f + 0.75f * side)
                .scale(inv, inv, inv);
        add(VIEW, VIEW_ARM, b, 0.50f, 0.62f, 0.46f, 0);

        if (game.muzzleFlash > 0) {
            float s = (type == WeaponType.SHOTGUN ? 0.2f : type == WeaponType.PISTOL ? 0.09f : 0.13f) * inv;
            b.set(a).translate(0, muzzleY, muzzleZ(type) - 0.02f).rotateZ(game.clock * 97).scale(s, s, s);
            if (type == WeaponType.WINGS) add(VIEW_GLOW, FLASH, b, 0.25f, 0.85f, 1f, 1);
            else add(VIEW_GLOW, FLASH, b, 1f, 0.75f, 0.32f, 1);
        }
        for (float age : casingAge) {
            if (age > 0.45f) continue;
            float cx = x + 0.04f + age * 0.55f, cy = y + 0.06f + age * 0.5f - age * age * 4f;
            shape(VIEW, CUBE, cx, cy, z - 0.05f + age * 0.1f, 0.012f, 0.012f, 0.032f, age * 25, age * 18,
                    0.95f, 0.72f, 0.28f, 0.25f);
        }
    }

    private void magazine(WeaponType type, float dx, float dy, float dz) {
        b.set(a).translate(dx, dy, magazineZ(type) + dz)
                .rotateX(type == WeaponType.RIFLE ? 0.18f : 0);
        add(VIEW, MAGAZINE, b, 1, 1, 1, 0);
    }

    /** Sacar el cargador (o la celda), traer otro, encajarlo y montar el arma. */
    private void magazineReload(WeaponType type, float t, float hx, float hy, float hz, float inv) {
        boolean cell = type == WeaponType.WINGS;
        float magZ = cell ? -0.04f : magazineZ(type);
        float base = cell ? -0.005f : type == WeaponType.PISTOL ? -0.11f : -0.14f;
        float boltX = type == WeaponType.SNIPER ? 0.05f : 0;
        float boltY = cell ? 0.085f : type == WeaponType.PISTOL ? 0.07f : 0.09f;
        float boltZ = type == WeaponType.SNIPER ? 0.04f : cell || type == WeaponType.PISTOL ? 0.035f : 0;
        keys(t, new float[]{0, hx, hy, hz},
                new float[]{0.16f, 0, base, magZ},
                new float[]{0.34f, -0.02f, base - 0.3f, magZ + 0.05f},
                new float[]{0.44f, -0.14f, base - 0.34f, magZ + 0.12f},
                new float[]{0.52f, -0.02f, base - 0.26f, magZ},
                new float[]{0.66f, 0, base - 0.03f, magZ},
                new float[]{0.73f, 0, base + 0.012f, magZ},
                new float[]{0.82f, boltX - 0.045f, boltY - 0.05f, boltZ - 0.07f},
                new float[]{0.88f, boltX - 0.045f, boltY - 0.05f, boltZ + 0.005f},
                new float[]{1f, hx, hy, hz});
        // El cargador viejo baja con la mano; el nuevo sube con ella y encaja.
        boolean oldMag = t < 0.40f, newMag = t >= 0.47f;
        if (!oldMag && !newMag) return;
        float follow = t < 0.16f || t > 0.66f ? 0 : hand[1] - base;
        float dx = follow == 0 ? 0 : hand[0], dz = follow == 0 ? 0 : hand[2] - magZ;
        if (cell) {
            b.set(a).translate(dx, 0.045f + follow, -0.04f + dz).scale(0.034f, 0.034f, 0.075f);
            add(VIEW, SPHERE, b, 0.55f, 0.95f, 1f, 0.6f);
            b.scale(1.6f, 1.6f, 1.3f);
            float glow = newMag ? 0.3f : 0.08f; // la celda gastada apenas brilla
            add(VIEW_GLOW, SPHERE, b, glow * 0.3f, glow, glow * 1.2f, 1);
        } else if (type != WeaponType.PISTOL || follow != 0) {
            magazine(type, dx, follow, dz);
        }
    }

    /** La escopeta mete los cartuchos uno a uno y al final acciona la corredera. */
    private void shells(float t, float hx, float hy, float hz, float inv) {
        float first = 0.14f, each = 0.15f;
        if (t < first) keys(t, new float[]{0, hx, hy, hz}, new float[]{first, -0.09f, -0.22f, 0.08f});
        else if (t < first + each * 4) {
            float u = ((t - first) % each) / each;
            keys(u, new float[]{0, -0.09f, -0.22f, 0.08f},
                    new float[]{0.5f, -0.01f, -0.045f, 0.01f},
                    new float[]{0.7f, 0, -0.03f, -0.06f},
                    new float[]{1f, -0.09f, -0.22f, 0.08f});
            if (u < 0.68f) {
                b.set(a).translate(hand[0] + 0.012f, hand[1] + 0.038f, hand[2] - 0.02f).scale(0.022f, 0.022f, 0.055f);
                add(VIEW, CUBE, b, 0.85f, 0.14f, 0.1f, 0.15f);
                b.set(a).translate(hand[0] + 0.012f, hand[1] + 0.038f, hand[2] + 0.012f).scale(0.024f, 0.024f, 0.012f);
                add(VIEW, CUBE, b, 0.95f, 0.72f, 0.28f, 0.2f);
            }
        } else {
            keys(t, new float[]{first + each * 4, -0.09f, -0.22f, 0.08f},
                    new float[]{0.83f, -0.02f, 0.0f, -0.27f},
                    new float[]{0.89f, -0.02f, 0.0f, -0.17f},
                    new float[]{0.95f, -0.02f, 0.0f, -0.27f},
                    new float[]{1f, hx, hy, hz});
        }
    }

    /**
     * El arma se dibuja con su propia cámara; aquí se busca el punto del mundo que cae en el mismo
     * sitio de la pantalla que la boca del cañón.
     */
    private void locateMuzzle(float y, float z) {
        float[] m = a.m;
        float mx = m[4] * y + m[8] * z + m[12];
        float my = m[5] * y + m[9] * z + m[13];
        float mz = m[6] * y + m[10] * z + m[14];
        float k = fovTan / (float) Math.tan(Math.toRadians(VIEW_FOV) / 2);
        for (int i = 0; i < 3; i++) {
            muzzle[i] = eye[i] + right[i] / (fovTan * aspect) * mx * k + up[i] / fovTan * my * k - forward[i] * mz;
        }
    }
}
