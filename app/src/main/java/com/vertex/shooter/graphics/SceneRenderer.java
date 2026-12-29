package com.vertex.shooter.graphics;

import android.opengl.GLES30;
import android.opengl.Matrix;
import com.vertex.shooter.enemies.Enemy;
import com.vertex.shooter.levels.Arena;
import com.vertex.shooter.optimization.Frustum;
import com.vertex.shooter.optimization.QualityProfile;
import com.vertex.shooter.physics.Box;
import com.vertex.shooter.player.Player;
import com.vertex.shooter.systems.Game;
import com.vertex.shooter.systems.Particles;

/** Dibuja el mundo, el enemigo, los efectos y el arma en primera persona. */
public final class SceneRenderer {
    private final CubeBatch batch = new CubeBatch();
    private final Frustum frustum = new Frustum();
    private final float[] proj = new float[16], view = new float[16], viewProj = new float[16];
    private float aspect = 9f / 16f;

    public int visibleObjects, drawCalls;

    public void create() {
        batch.create();
        GLES30.glEnable(GLES30.GL_DEPTH_TEST);
        GLES30.glEnable(GLES30.GL_CULL_FACE);
        GLES30.glClearColor(0.09f, 0.12f, 0.18f, 1f);
    }

    public void resize(int w, int h) {
        aspect = w / (float) h;
        GLES30.glViewport(0, 0, w, h);
    }

    public void draw(Game game) {
        Player p = game.player;
        QualityProfile q = game.config.quality;
        batch.resetStats();
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT | GLES30.GL_DEPTH_BUFFER_BIT);
        batch.use();

        // En vertical el campo visual vertical es amplio; al apuntar se cierra.
        float fov = game.aiming ? 55f : 85f;
        Matrix.perspectiveM(proj, 0, fov, aspect, 0.05f, 80f);
        Matrix.setIdentityM(view, 0);
        Matrix.rotateM(view, 0, (float) Math.toDegrees(-p.pitch), 1, 0, 0);
        Matrix.rotateM(view, 0, (float) Math.toDegrees(-p.yaw), 0, 1, 0);
        Matrix.translateM(view, 0, -p.x, -p.eyeY(), -p.z);
        Matrix.multiplyMM(viewProj, 0, proj, 0, view, 0);
        frustum.set(viewProj);

        float fx = p.x - (float) Math.sin(p.yaw), fz = p.z - (float) Math.cos(p.yaw);
        GLES30.glUniformMatrix4fv(batch.uViewProj, 1, false, viewProj, 0);
        GLES30.glUniform3f(batch.uEye, p.x, p.eyeY(), p.z);
        GLES30.glUniform3f(batch.uFlashPos, fx, p.eyeY(), fz);
        GLES30.glUniform1f(batch.uFlash, game.muzzleFlash > 0 ? 1.2f : 0f);
        GLES30.glUniform1f(batch.uFog, q.fog ? 1f : 0f);
        GLES30.glUniform1f(batch.uSpecular, q.specular ? 1f : 0f);

        // Suelo
        batch.add(0, -0.25f, 0, Arena.HALF * 2, 0.5f, Arena.HALF * 2, 0, 0, 0.20f, 0.23f, 0.28f, 0);
        for (int i = 0; i < game.arena.boxes.size(); i++) {
            Box b = game.arena.boxes.get(i);
            float sx = b.maxX - b.minX, sy = b.maxY - b.minY, sz = b.maxZ - b.minZ;
            float cx = b.minX + sx / 2, cy = b.minY + sy / 2, cz = b.minZ + sz / 2;
            float radius = 0.5f * (float) Math.sqrt(sx * sx + sy * sy + sz * sz);
            if (!frustum.sphereVisible(cx, cy, cz, radius)) continue;
            batch.add(cx, cy, cz, sx, sy, sz, 0, 0, b.r, b.g, b.b, 0);
            if (q.blobShadows && sx < 10 && sz < 10) {
                batch.add(cx + 0.25f, 0.005f, cz + 0.2f, sx + 0.3f, 0.01f, sz + 0.3f, 0, 0,
                        0.08f, 0.09f, 0.12f, 1);
            }
        }

        drawEnemy(game.enemy, p, q);

        for (Particles.P part : game.particles.pool) {
            if (!part.active) continue;
            float radius = part.tracer ? part.length / 2 : part.size;
            if (!frustum.sphereVisible(part.x, part.y, part.z, radius)) continue;
            if (part.tracer) {
                batch.add(part.x, part.y, part.z, part.size, part.size, part.length,
                        part.yaw, part.pitch, part.r, part.g, part.b, 1);
            } else {
                float s = part.size * (part.life / part.maxLife);
                batch.add(part.x, part.y, part.z, s, s, s, 0, 0, part.r, part.g, part.b, 1);
            }
        }
        batch.flush();
        visibleObjects = batch.instances;

        drawViewModel(game);
        visibleObjects = batch.instances;
        drawCalls = batch.drawCalls;
    }

    private void drawEnemy(Enemy e, Player p, QualityProfile q) {
        if (!frustum.sphereVisible(e.x, e.y + 1f, e.z, 1.4f)) return;
        if (!e.alive() && e.deathTime > 1.5f) return;
        float flash = e.hitFlash > 0 ? 1f : 0f;
        float sink = e.alive() ? 0 : Math.min(1.7f, e.deathTime * 1.7f);
        float r = flash > 0 ? 1f : 0.75f, g = flash > 0 ? 0.9f : 0.16f, b = flash > 0 ? 0.9f : 0.14f;
        if (q.blobShadows) batch.add(e.x, 0.006f, e.z, 0.9f, 0.01f, 0.9f, e.yaw, 0, 0.07f, 0.08f, 0.1f, 1);

        float dist2 = (e.x - p.x) * (e.x - p.x) + (e.z - p.z) * (e.z - p.z);
        part(e, 0, 1.12f - sink, 0, 0.62f, 0.68f, 0.34f, 0, r, g, b, flash);       // torso
        part(e, 0, 1.64f - sink, 0, 0.34f, 0.34f, 0.34f, 0, 0.85f, 0.65f, 0.5f, flash); // cabeza
        float swing = (float) Math.sin(e.walkPhase) * 0.5f;
        part(e, -0.17f, 0.40f - sink, 0, 0.22f, 0.80f, 0.24f, swing, 0.18f, 0.2f, 0.26f, 0);
        part(e, 0.17f, 0.40f - sink, 0, 0.22f, 0.80f, 0.24f, -swing, 0.18f, 0.2f, 0.26f, 0);
        if (dist2 > 15f * 15f) return; // LOD: de lejos se omiten brazos, visor y arma
        part(e, -0.41f, 1.15f - sink, 0, 0.16f, 0.60f, 0.18f, -swing * 0.5f, r, g, b, flash);
        part(e, 0.41f, 1.20f - sink, -0.18f, 0.16f, 0.18f, 0.55f, 0, r, g, b, flash);
        part(e, 0, 1.67f - sink, -0.18f, 0.26f, 0.09f, 0.02f, 0, 0.2f, 0.9f, 1f, 1);
        part(e, 0.36f, 1.20f - sink, -0.58f, 0.09f, 0.12f, 0.55f, 0, 0.08f, 0.08f, 0.09f, 0);
    }

    /** Pieza en coordenadas locales del enemigo (frente = -Z). */
    private void part(Enemy e, float lx, float ly, float lz, float sx, float sy, float sz,
                      float pitch, float r, float g, float b, float emissive) {
        float c = (float) Math.cos(e.yaw), s = (float) Math.sin(e.yaw);
        float x = e.x + lx * c + lz * s, z = e.z - lx * s + lz * c;
        batch.add(x, e.y + ly, z, sx, sy, sz, e.yaw, pitch, r, g, b, emissive);
    }

    private void drawViewModel(Game game) {
        // Espacio de cámara: se limpia la profundidad para que el arma no atraviese muros.
        GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT);
        Matrix.perspectiveM(proj, 0, 60f, aspect, 0.02f, 10f);
        GLES30.glUniformMatrix4fv(batch.uViewProj, 1, false, proj, 0);
        GLES30.glUniform3f(batch.uEye, 0, 0, 0);
        GLES30.glUniform3f(batch.uFlashPos, 0, 0, -1f);
        GLES30.glUniform1f(batch.uFog, 0);

        boolean rifle = game.arsenal.index() == 0;
        float x = game.aiming ? 0f : 0.14f;
        float y = game.aiming ? -0.13f : -0.22f;
        float z = -0.55f + game.recoil * 0.04f;
        float tilt = game.recoil * 0.06f;
        if (game.arsenal.current().isReloading()) { y -= 0.08f; tilt = -0.6f; }
        float len = rifle ? 0.42f : 0.22f;
        batch.add(x, y, z, 0.07f, 0.09f, len, 0, tilt, 0.16f, 0.17f, 0.2f, 0);
        batch.add(x, y + 0.015f, z - len * 0.7f, 0.035f, 0.035f, len * 0.6f, 0, tilt, 0.09f, 0.09f, 0.1f, 0);
        batch.add(x, y - 0.09f, z + len * 0.25f, 0.05f, 0.12f, 0.06f, 0, tilt - 0.25f, 0.24f, 0.2f, 0.17f, 0);
        batch.add(x, y + 0.065f, z, 0.012f, 0.03f, 0.012f, 0, tilt, 0.2f, 1f, 0.5f, 1);
        if (rifle) batch.add(x, y - 0.1f, z - 0.06f, 0.045f, 0.14f, 0.08f, 0, tilt + 0.2f, 0.22f, 0.24f, 0.27f, 0);
        if (game.muzzleFlash > 0) {
            batch.add(x, y + 0.015f, z - len * 1.05f, 0.08f, 0.08f, 0.08f, 0.7f, 0.7f, 1f, 0.8f, 0.3f, 1);
        }
        batch.flush();
    }
}
