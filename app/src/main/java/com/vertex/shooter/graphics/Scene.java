package com.vertex.shooter.graphics;

import com.vertex.shooter.combat.Soldier;
import com.vertex.shooter.core.GameState;
import com.vertex.shooter.levels.Arena;
import com.vertex.shooter.player.Player;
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

    private final Mat4 proj = new Mat4(), view = new Mat4(), a = new Mat4(), b = new Mat4(), c = new Mat4(),
            id = new Mat4();
    private final float[] casingAge = new float[8];
    private int lastShots, nextCasing;
    private float lastClock;

    public Scene() {
        for (Batch[] pass : batches) for (int i = 0; i < pass.length; i++) pass[i] = new Batch();
        Arrays.fill(casingAge, 10f);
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

    private void add(int pass, int mesh, Mat4 model, float r, float g, float bl, float extra) {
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
    private void shape(int pass, int mesh, float x, float y, float z, float sx, float sy, float sz,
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
        add(SOLID, WORLD, id.identity(), 1, 1, 1, 0);
        if (game.mode == GameMode.ZONES && !menu) for (int i = 0; i < 3; i++) zone(game, game.zones[i]);
        for (Soldier s : game.soldiers) if (s != game.player) soldier(game, s);
        projectiles(game);
        particles(game);
        if (menu) {
            if (game.menu.page == Menu.Page.LOADOUT) preview(game);
        } else viewModel(game, dt);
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
        } else {
            eye[0] = p.x;
            eye[1] = p.alive() ? p.eyeY() : Math.max(0.35f, p.eyeY() - p.deathTime * 2.5f);
            eye[2] = p.z;
            yaw = p.yaw;
            pitch = p.pitch;
            float base = p.sprinting ? 68f : 62f;
            fov = base + (game.arsenal.current().type.aimFov - base) * game.adsBlend;
            // Sacudida por explosiones e inclinación al deslizarse.
            roll = game.shake * (float) Math.sin(game.clock * 60f) * 0.045f + (p.slide > 0 ? -0.07f : 0f);
        }
        proj.perspective(fov, aspect, 0.06f, 220f);
        view.identity().rotateZ(roll).rotateX(-pitch).rotateY(-yaw).translate(-eye[0], -eye[1], -eye[2]);
        viewProj.mul(proj, view);
        float tan = (float) Math.tan(Math.toRadians(fov) / 2);
        for (int i = 0; i < 3; i++) {
            right[i] = view.m[i * 4] * tan * aspect;
            up[i] = view.m[i * 4 + 1] * tan;
            forward[i] = -view.m[i * 4 + 2];
        }
        viewModelProj.perspective(55f, aspect, 0.02f, 10f);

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

    private void part(int mesh, Mat4 m, float r, float g, float bl, float flash) {
        add(SOLID, mesh, m, r, g, bl, flash);
    }

    private void soldier(Game game, Soldier s) {
        if (!s.alive() && s.deathTime > 2.2f) return;
        boolean ally = s.team == Soldier.ALLY;
        float r = ally ? 0.30f : 0.92f, g = ally ? 0.55f : 0.30f, bl = ally ? 0.98f : 0.24f;
        float flash = s.hitFlash > 0 ? 0.65f : 0f;
        float fall = s.alive() ? 0 : Math.min(1f, s.deathTime * 2.4f);
        float sink = s.alive() ? 0 : Math.max(0, s.deathTime - 1.4f) * 0.5f;
        float move = s.alive() ? s.moving : 0;
        float phase = s.walkPhase;
        float swing = (float) Math.sin(phase) * 0.65f * move;
        float bob = Math.abs((float) Math.cos(phase)) * 0.04f * move;

        shape(ALPHA, DISC, s.x, 0.015f, s.z, 0.95f, 1, 0.95f, 0, 0, 0, 0, 0, 0.38f * (1 - fall * 0.5f));

        a.identity().translate(s.x, s.y + 0.06f * fall - sink, s.z).rotateY(s.yaw)
                .rotateX(fall * fall * 1.5f).scale(0.93f, 0.93f, 0.93f);
        b.set(a).translate(0, 0.94f + bob, 0);
        part(HIPS, b, r, g, bl, flash);
        b.rotateX(-0.08f * move);
        part(TORSO, b, r, g, bl, flash);
        c.set(b).translate(0, 0.6f, 0);
        part(HEAD, c, r, g, bl, flash);

        for (int side = -1; side <= 1; side += 2) {
            float leg = swing * side;
            float knee = Math.max(0, (float) Math.cos(phase) * side) * 1.1f * move;
            c.set(a).translate(side * 0.115f, 0.93f + bob, 0).rotateX(leg);
            part(THIGH, c, r, g, bl, flash);
            c.translate(0, -0.45f, 0).rotateX(-knee);
            part(SHIN, c, r, g, bl, flash);
        }

        // Brazos sosteniendo el fusil
        c.set(b).translate(0.29f, 0.51f, 0).rotateZ(-0.2f).rotateX(0.6f);
        part(UPPER_ARM, c, r, g, bl, flash);
        c.translate(0, -0.29f, 0).rotateX(1.2f);
        part(FOREARM, c, r, g, bl, flash);
        c.set(b).translate(-0.29f, 0.51f, 0).rotateZ(0.55f).rotateX(1.0f);
        part(UPPER_ARM, c, r, g, bl, flash);
        c.translate(0, -0.29f, 0).rotateX(0.6f);
        part(FOREARM, c, r, g, bl, flash);
        c.set(b).translate(0.13f, 0.36f, -0.36f).rotateX(-fall);
        part(WEAPON + WeaponType.RIFLE.ordinal(), c, 1, 1, 1, 0);

        if (!s.alive()) return;
        if (s.reveal > 1.42f) {
            c.set(b).translate(0.13f, 0.41f, -0.96f).scale(0.3f, 0.3f, 0.3f);
            add(GLOW, FLASH, c, 1f, 0.75f, 0.3f, 1);
        }
        if (ally) {
            shape(GLOW, CUBE, s.x, s.y + 2.12f, s.z, 0.13f, 0.13f, 0.13f, game.clock * 2, 0.78f,
                    0.15f, 0.55f, 0.9f, 1);
        }
        if (s.protection > 0) {
            shape(GLOW, SPHERE, s.x, s.y + 0.95f, s.z, 1.1f, 2.1f, 1.1f, 0, 0, r * 0.14f, g * 0.14f, bl * 0.14f, 1);
        }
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
        for (Bolt bolt : game.bolts) {
            if (!bolt.active) continue;
            float yaw = (float) Math.atan2(-bolt.vx, -bolt.vz);
            float pitch = (float) Math.asin(Math.max(-1, Math.min(1, bolt.vy / Bolt.SPEED)));
            shape(SOLID, SPHERE, bolt.x, bolt.y, bolt.z, 0.12f, 0.12f, 0.22f, yaw, pitch, 0.9f, 1f, 1f, 1f);
            float pulse = 1f + 0.2f * (float) Math.sin(game.clock * 45);
            shape(GLOW, SPHERE, bolt.x, bolt.y, bolt.z, 0.3f * pulse, 0.3f * pulse, 0.5f, yaw, pitch,
                    0.15f, 0.75f, 0.95f, 1);
            shape(GLOW, SPHERE, bolt.x - bolt.vx * 0.015f, bolt.y - bolt.vy * 0.015f, bolt.z - bolt.vz * 0.015f,
                    0.16f, 0.16f, 1.3f, yaw, pitch, 0.1f, 0.45f, 0.7f, 1);
        }
    }

    private void particles(Game game) {
        for (Particles.P p : game.particles.pool) {
            if (!p.active) continue;
            float k = p.life / p.maxLife;
            switch (p.kind) {
                case Particles.TRACER:
                    shape(GLOW, CUBE, p.x, p.y, p.z, p.size * 1.6f, p.size * 1.6f, p.length, p.yaw, p.pitch,
                            p.r, p.g, p.b, 1);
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
        // Con la mira telescópica o al caer no se ve el arma.
        if (!p.alive() || (type == WeaponType.SNIPER && game.adsBlend > 0.7f)) return;

        boolean small = type == WeaponType.PISTOL || type == WeaponType.WINGS;
        float scale = type == WeaponType.WINGS ? 1.75f : type == WeaponType.PISTOL ? 1.15f : 1f;
        float sightY = type == WeaponType.WINGS ? 0.08f : type == WeaponType.PISTOL ? 0.088f
                : type == WeaponType.SHOTGUN ? 0.094f : type == WeaponType.SMG ? 0.132f : 0.13f;
        float ads = game.adsBlend, hip = 1 - ads;
        float x = 0.17f * hip;
        float y = -0.19f * hip + (-sightY * scale - 0.006f) * ads;
        float z = (small ? -0.46f : -0.40f) * hip + (small ? -0.40f : -0.30f) * ads;

        float walk = p.grounded && p.slide <= 0 ? p.moving * (1 - ads * 0.85f) : 0;
        x += (float) Math.sin(p.stride * 2.9f) * 0.011f * walk - game.swayX * 0.014f * hip;
        y += Math.abs((float) Math.cos(p.stride * 2.9f)) * 0.012f * walk + game.swayY * 0.010f * hip
                + (float) Math.sin(game.clock * 1.7f) * 0.0025f * hip;
        z += game.recoil * (type == WeaponType.SHOTGUN || type == WeaponType.SNIPER ? 0.11f : 0.045f);
        float rx = game.recoil * 0.09f * (1 - ads * 0.6f), ry = 0, rz = 0;

        float reload = weapon.reloadProgress();
        float dip = weapon.isReloading() ? (float) Math.sin(Math.PI * Math.min(1, reload)) : 0;
        y -= 0.07f * dip;
        rx += 0.35f * dip;
        rz += 0.55f * dip;
        float swap = game.swapTime / 0.35f;
        y -= 0.3f * swap;
        rx -= 0.8f * swap;
        if (p.sprinting && p.moving > 0.5f) {
            ry += 0.65f;
            rx -= 0.2f;
            x -= 0.05f;
            y -= 0.03f;
        }

        a.identity().translate(x, y, z).rotateY(ry).rotateX(rx).rotateZ(rz).scale(scale, scale, scale);
        add(VIEW, WEAPON + type.ordinal(), a, 1, 1, 1, 0);

        // Cargador: sale hacia abajo y vuelve a entrar.
        float out = 0;
        if (weapon.isReloading()) {
            out = reload < 0.15f ? 0 : reload < 0.42f ? (reload - 0.15f) / 0.27f
                    : reload < 0.55f ? 1 : reload < 0.82f ? 1 - (reload - 0.55f) / 0.27f : 0;
        }
        float inv = 1f / scale;
        if (type == WeaponType.WINGS) {
            float charge = weapon.ammo > 0 ? 0.55f + 0.25f * (float) Math.sin(game.clock * 6) : 0.1f;
            b.set(a).translate(0, 0.045f, -0.06f).scale(0.075f, 0.075f, 0.1f);
            add(VIEW_GLOW, SPHERE, b, 0.05f * charge, 0.28f * charge, 0.36f * charge, 1);
            if (out > 0) { // la celda de energía
                b.set(a).translate(0, 0.045f - out * 0.22f, -0.04f).scale(0.03f, 0.03f, 0.07f);
                add(VIEW, SPHERE, b, 0.55f, 0.95f, 1f, 0.6f);
            }
        } else if (type != WeaponType.SHOTGUN && (type != WeaponType.PISTOL || out > 0)) {
            b.set(a).translate(0, -out * 0.25f, magazineZ(type)).rotateX(type == WeaponType.RIFLE ? 0.18f : 0);
            add(VIEW, MAGAZINE, b, 1, 1, 1, 0);
        }

        // Manos
        b.set(a).translate(0.004f, -0.05f, 0.035f).rotateY(0.35f).rotateX(0.5f).scale(inv, inv, inv);
        add(VIEW, VIEW_ARM, b, 0.50f, 0.62f, 0.46f, 0);
        float hx = -0.025f, hy = 0.0f, hz = -0.26f, turn = -0.65f;
        if (small) { hx = -0.028f; hy = -0.065f; hz = 0.03f; turn = -0.55f; }
        if (type == WeaponType.SMG) hz = -0.2f;
        if (out > 0) { // la mano acompaña al cargador
            float t = Math.min(1, out * 2);
            hx += (0 - hx) * t;
            hy += (-0.1f - out * 0.22f - hy) * t;
            hz += ((type == WeaponType.WINGS ? -0.04f : magazineZ(type)) - hz) * t;
        }
        if (type == WeaponType.SHOTGUN && game.recoil > 0) hz += (float) Math.sin(game.recoil * Math.PI) * 0.09f;
        b.set(a).translate(hx, hy, hz).rotateY(turn).rotateX(0.45f).scale(inv, inv, inv);
        add(VIEW, VIEW_ARM, b, 0.50f, 0.62f, 0.46f, 0);

        float muzzleZ = type == WeaponType.RIFLE ? -0.58f : type == WeaponType.SMG ? -0.37f
                : type == WeaponType.SHOTGUN ? -0.55f : type == WeaponType.SNIPER ? -0.70f : -0.175f;
        float muzzleY = type == WeaponType.SHOTGUN ? 0.062f : 0.05f;
        if (game.muzzleFlash > 0) {
            float s = (type == WeaponType.SHOTGUN ? 0.2f : type == WeaponType.PISTOL ? 0.09f : 0.13f) * inv;
            b.set(a).translate(0, muzzleY, muzzleZ - 0.02f).rotateZ(game.clock * 97).scale(s, s, s);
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
}
