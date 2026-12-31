package com.vertex.shooter.graphics;

import com.vertex.shooter.combat.Soldier;
import com.vertex.shooter.core.GameState;
import com.vertex.shooter.systems.Game;
import com.vertex.shooter.weapons.WeaponType;

/**
 * Esqueleto de un soldado visto desde fuera: andar en cualquier dirección, apuntar, retroceso,
 * sacudida al recibir, lanzar granada, caer según de dónde vino el golpe, celebrar y rendirse.
 */
final class SoldierRig {
    /** Cuánto se sigue viendo un caído. */
    static final float CORPSE = 2.6f;

    private final Scene scene;
    private final Mat4 root = new Mat4(), torso = new Mat4(), m = new Mat4();
    private float r, g, b, flash;

    SoldierRig(Scene scene) { this.scene = scene; }

    private static float smooth(float t, float from, float to) {
        float k = Math.max(0, Math.min(1, (t - from) / (to - from)));
        return k * k * (3 - 2 * k);
    }

    private static float mix(float from, float to, float k) { return from + (to - from) * k; }

    private void part(int mesh, Mat4 matrix) { scene.add(Scene.SOLID, mesh, matrix, r, g, b, flash); }

    void draw(Game game, Soldier s, int index) {
        float dead = s.alive() ? 0 : s.deathTime;
        if (dead > CORPSE) return;
        if (!scene.frustum.sphereVisible(s.x, s.y + 1f, s.z, 2.4f)) return;
        boolean ally = s.team == Soldier.ALLY;
        r = ally ? 0.30f : 0.92f;
        g = ally ? 0.55f : 0.30f;
        b = ally ? 0.98f : 0.24f;
        flash = s.hitFlash > 0 ? 0.65f : 0f;

        boolean over = game.state == GameState.ENDED && s.alive() && game.winner >= 0;
        boolean wins = over && game.onWinningSide(s);
        float cheer = wins ? smooth(game.endTime - index * 0.07f, 0, 0.45f) : 0;
        float slump = over && !wins ? smooth(game.endTime - index * 0.05f, 0.1f, 1.0f) : 0;

        // Caída: primero ceden las rodillas, luego se desploma y rebota un poco.
        float buckle = smooth(dead, 0, 0.2f);
        float fall = Math.max(0, Math.min(1, (dead - 0.08f) / 0.5f));
        fall *= fall;
        if (dead > 0.58f && dead < 0.84f) fall -= (float) Math.sin((dead - 0.58f) / 0.26f * Math.PI) * 0.07f;
        float sink = Math.max(0, dead - 1.9f) * 0.55f;

        float sin = (float) Math.sin(s.viewYaw), cos = (float) Math.cos(s.viewYaw);
        float push = -s.hitX * sin - s.hitZ * cos; // hacia delante respecto a donde mira
        float lateral = s.hitX * cos - s.hitZ * sin;
        boolean sideways = Math.abs(lateral) > Math.abs(push);
        float tipX = sideways ? 0 : push > 0 ? -1.5f : 1.5f;
        float tipZ = sideways ? (lateral > 0 ? -1.45f : 1.45f) : 0;

        float move = s.alive() && !over ? s.moving : 0;
        float ahead = s.alive() ? s.moveForward : 0, side = s.alive() ? s.moveSide : 0;
        float phase = s.walkPhase;
        float bob = Math.abs((float) Math.cos(phase)) * 0.045f * move;
        float breathe = (float) Math.sin(game.clock * 2.1f + index * 1.7f) * 0.009f * (1 - move) * (1 - fall);
        float jump = cheer * Math.max(0, (float) Math.sin(game.endTime * 7f + index * 1.3f)) * 0.2f;
        float drop = buckle * 0.26f * (1 - fall) + slump * 0.38f;
        float appear = smooth(s.age, 0, 0.45f);
        float scale = 0.93f;

        scene.shape(Scene.ALPHA, Scene.DISC, s.x, 0.015f, s.z, 0.95f, 1, 0.95f, 0, 0, 0, 0, 0,
                0.3f * (1 - fall * 0.5f));

        root.identity().translate(s.x, s.y + 0.09f * fall - sink + jump, s.z).rotateY(s.viewYaw)
                .rotateX(tipX * fall).rotateZ(tipZ * fall)
                .scale(scale, scale * (0.35f + 0.65f * appear), scale);

        float height = 0.94f + bob - drop;
        torso.set(root).translate(0, height, 0);
        part(Scene.HIPS, torso);
        float shake = s.alive() ? s.flinch : 0;
        torso.rotateX(-0.11f * ahead - 0.03f * move - push * 0.24f * shake + 0.06f * s.kick - 0.42f * slump
                        + s.aimPitch * 0.6f * (1 - cheer) * (1 - slump) + 0.08f * cheer)
                .rotateZ(-0.07f * side - lateral * 0.2f * shake)
                .scale(1f, 1f + breathe, 1f);
        part(Scene.TORSO, torso);
        m.set(torso).translate(0, 0.6f, 0)
                .rotateX(s.aimPitch * 0.3f - 0.55f * slump + 0.25f * cheer - tipX * 0.22f * fall);
        part(Scene.HEAD, m);

        for (int leg = -1; leg <= 1; leg += 2) {
            float swing = (float) Math.sin(phase) * leg * move;
            float knee = Math.max(0, (float) Math.cos(phase) * leg * (ahead < -0.2f ? -1 : 1)) * 1.15f * move;
            float thigh = swing * 0.64f * ahead + buckle * 0.75f * (1 - fall * 0.8f);
            knee += buckle * 1.4f * (1 - fall * 0.7f);
            // Derrotado: una rodilla en tierra.
            thigh = mix(thigh, leg < 0 ? 1.45f : -0.12f, slump);
            knee = mix(knee, leg < 0 ? 1.5f : 1.65f, slump);
            float spread = swing * 0.34f * side + leg * (0.16f * fall + 0.05f * cheer);
            m.set(root).translate(leg * 0.115f, height - 0.01f, 0).rotateZ(spread).rotateX(thigh);
            part(Scene.THIGH, m);
            m.translate(0, -0.45f, 0).rotateX(-knee);
            part(Scene.SHIN, m);
        }

        float toss = s.throwing > 0 ? (float) Math.sin((1 - s.throwing / 0.5f) * Math.PI) : 0;
        // Brazo derecho
        float rx = mix(0.6f, 2.85f + 0.22f * (float) Math.sin(game.endTime * 7f + index), cheer);
        float fx = mix(1.2f, 0.25f, cheer);
        float rz = mix(-0.2f, 0.12f, cheer);
        rx = mix(mix(rx, 0.12f, slump), 1.5f, fall * 0.8f);
        fx = mix(mix(fx, 0.2f, slump), 0.3f, fall);
        rz = mix(mix(rz, 0.05f, slump), 1.0f, fall);
        m.set(torso).translate(0.29f, 0.51f, 0).rotateZ(rz).rotateX(rx);
        part(Scene.UPPER_ARM, m);
        m.translate(0, -0.29f, 0).rotateX(fx);
        part(Scene.FOREARM, m);
        // Brazo izquierdo
        float lx = mix(1.0f, 2.7f, cheer) + toss * 2.1f;
        float lf = mix(0.6f, 0.35f, cheer) * (1 - toss);
        float lz = mix(0.55f, -0.4f, cheer) * (1 - toss * 0.8f);
        lx = mix(mix(lx, 0.15f, slump), 0.7f, fall);
        lf = mix(mix(lf, 0.25f, slump), 0.4f, fall);
        lz = mix(mix(lz, -0.05f, slump), -1.1f, fall);
        m.set(torso).translate(-0.29f, 0.51f, 0).rotateZ(lz).rotateX(lx);
        part(Scene.UPPER_ARM, m);
        m.translate(0, -0.29f, 0).rotateX(lf);
        part(Scene.FOREARM, m);

        int rifle = Scene.WEAPON + WeaponType.RIFLE.ordinal();
        float letGo = Math.max(smooth(dead, 0.05f, 0.45f), slump);
        if (letGo > 0) {
            // El fusil se le escapa de las manos y queda en el suelo.
            float y = Math.max(0.05f, s.y + 1.2f - (1.2f - 0.05f) * letGo * letGo - sink);
            m.identity().translate(s.x + cos * 0.42f * letGo - sin * 0.3f, y, s.z - sin * 0.42f * letGo - cos * 0.3f)
                    .rotateY(s.viewYaw + letGo * 1.1f).rotateZ(letGo * 1.55f);
        } else {
            m.set(torso).translate(mix(0.13f, 0.34f, cheer), mix(0.36f, 1.03f, cheer),
                    mix(-0.36f, -0.1f, cheer) + 0.07f * s.kick).rotateX(1.3f * cheer + 0.09f * s.kick);
        }
        scene.add(Scene.SOLID, rifle, m, 1, 1, 1, 0);

        if (!s.alive()) return;
        if (s.kick > 0.45f) {
            float size = 0.24f + 0.12f * s.kick;
            m.translate(0, 0.05f, -0.6f).rotateZ(game.clock * 83 + index).scale(size, size, size);
            scene.add(Scene.GLOW, Scene.FLASH, m, 1f, 0.75f, 0.3f, 1);
        }
        if (s.age < 0.8f) { // columna de luz al desplegarse
            float fade = 1 - smooth(s.age, 0.25f, 0.8f);
            scene.shape(Scene.GLOW, Scene.CUBE, s.x, s.y + 1.6f, s.z, 0.5f * fade + 0.05f, 3.2f, 0.5f * fade + 0.05f,
                    game.clock * 3, 0, r * 0.22f * fade, g * 0.22f * fade, b * 0.22f * fade, 1);
        }
        if (ally && !over) {
            scene.shape(Scene.GLOW, Scene.CUBE, s.x, s.y + 2.12f, s.z, 0.13f, 0.13f, 0.13f, game.clock * 2,
                    0.78f, 0.15f, 0.55f, 0.9f, 1);
        }
        if (s.protection > 0 && !over) {
            float pulse = 0.11f + 0.035f * (float) Math.sin(game.clock * 14);
            scene.shape(Scene.GLOW, Scene.SPHERE, s.x, s.y + 0.95f, s.z, 1.1f, 2.1f, 1.1f, 0, 0,
                    r * pulse, g * pulse, b * pulse, 1);
        }
    }
}
