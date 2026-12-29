package com.vertex.shooter.ai;

import com.vertex.shooter.enemies.Enemy;
import com.vertex.shooter.levels.Arena;
import com.vertex.shooter.player.Player;
import com.vertex.shooter.systems.Difficulty;
import java.util.Random;

/**
 * Máquina de estados: patrulla, persigue (A*), ataca moviéndose lateralmente,
 * busca cobertura al recibir daño y revisa la última posición conocida.
 */
public final class EnemyBrain {
    public enum State { PATROL, CHASE, ATTACK, COVER, SEARCH }

    /** Disparo efectuado por el enemigo en el último {@link #update}. */
    public static final class Shot {
        public boolean fired, hit;
    }

    private static final float EYE = 1.55f, VIEW_RANGE = 22f, ATTACK_RANGE = 14f;

    private final Arena arena;
    private final NavGrid grid;
    private final Random random;
    private final int[] path = new int[NavGrid.N * NavGrid.N];
    private int pathLen, pathPos;

    public State state = State.PATROL;
    private float seenTime, repathTimer, shotTimer, strafeTimer, coverTimer, coverCooldown;
    private float strafeDir = 1, lastX, lastZ, goalX, goalZ;
    private int lastHealth;

    public EnemyBrain(Arena arena, Random random) {
        this.arena = arena;
        this.random = random;
        this.grid = new NavGrid(arena, 0.45f);
    }

    public void reset(Enemy e) {
        state = State.PATROL;
        pathLen = pathPos = 0;
        seenTime = repathTimer = strafeTimer = coverTimer = coverCooldown = 0;
        shotTimer = 0.5f;
        lastHealth = e.health;
    }

    public void update(Enemy e, Player p, Difficulty d, float dt, Shot shot) {
        shot.fired = shot.hit = false;
        if (!e.alive()) return;

        float dx = p.x - e.x, dz = p.z - e.z;
        float dist = (float) Math.sqrt(dx * dx + dz * dz);
        boolean sees = dist < VIEW_RANGE
                && arena.lineOfSight(e.x, e.y + EYE, e.z, p.x, p.eyeY(), p.z);
        // En patrulla solo ve un cono frontal de ~140 grados (salvo que estés muy cerca).
        if (sees && state == State.PATROL && dist > 4f) {
            float facing = (float) (-Math.sin(e.yaw) * dx - Math.cos(e.yaw) * dz) / dist;
            sees = facing > 0.34f;
        }
        boolean hurt = e.health < lastHealth;
        lastHealth = e.health;

        if (sees) { seenTime += dt; lastX = p.x; lastZ = p.z; }
        else seenTime = 0;
        coverCooldown -= dt;
        repathTimer -= dt;

        if (hurt) {
            lastX = p.x; lastZ = p.z;
            if (coverCooldown <= 0 && e.health < e.maxHealth * 0.75f && findCover(e, p)) {
                state = State.COVER;
                coverTimer = 2.5f;
                coverCooldown = 6f;
            } else if (state == State.PATROL || state == State.SEARCH) {
                state = State.CHASE;
                repathTimer = 0;
            }
        }

        switch (state) {
            case PATROL:
                if (sees) { state = State.CHASE; repathTimer = 0; }
                else {
                    if (pathPos >= pathLen) pickPatrolPoint(e);
                    follow(e, d.speed * 0.5f, dt);
                }
                break;

            case CHASE:
                if (sees && dist < ATTACK_RANGE) { state = State.ATTACK; break; }
                if (repathTimer <= 0) { pathTo(e, lastX, lastZ); repathTimer = 0.5f; }
                if (!follow(e, d.speed, dt) && !sees) { state = State.SEARCH; coverTimer = 3f; }
                break;

            case ATTACK:
                if (!sees) { state = State.CHASE; repathTimer = 0; break; }
                attack(e, p, d, dist, dx, dz, dt, shot);
                break;

            case COVER:
                if (!follow(e, d.speed * 1.2f, dt)) {
                    coverTimer -= dt;
                    if (coverTimer <= 0) { state = State.CHASE; repathTimer = 0; }
                }
                break;

            case SEARCH:
                if (sees) { state = State.CHASE; repathTimer = 0; break; }
                e.yaw += 2.2f * dt;
                coverTimer -= dt;
                if (coverTimer <= 0) { state = State.PATROL; pathLen = 0; }
                break;
        }
    }

    private void attack(Enemy e, Player p, Difficulty d, float dist, float dx, float dz,
                        float dt, Shot shot) {
        e.yaw = (float) Math.atan2(-dx, -dz);
        strafeTimer -= dt;
        if (strafeTimer <= 0) {
            strafeDir = random.nextBoolean() ? 1 : -1;
            strafeTimer = 0.6f + random.nextFloat();
        }
        float nx = dx / Math.max(dist, 0.01f), nz = dz / Math.max(dist, 0.01f);
        float approach = dist > 9f ? 0.6f : dist < 5f ? -0.7f : 0f;
        float mx = (-nz * strafeDir + nx * approach) * d.speed * 0.6f * dt;
        float mz = (nx * strafeDir + nz * approach) * d.speed * 0.6f * dt;
        e.move(mx, mz, dt, arena.boxes);
        e.walkPhase += d.speed * dt * 2.5f;

        shotTimer -= dt;
        if (seenTime >= d.reaction && shotTimer <= 0) {
            shot.fired = true;
            float chance = d.accuracy * Math.max(0.35f, 1f - dist / 25f);
            if (!p.grounded) chance *= 0.6f;
            shot.hit = random.nextFloat() < chance;
            shotTimer = 0.45f + random.nextFloat() * 0.5f;
        }
    }

    private void pickPatrolPoint(Enemy e) {
        for (int i = 0; i < 20; i++) {
            int cx = random.nextInt(NavGrid.N), cz = random.nextInt(NavGrid.N);
            if (!grid.isBlocked(cx, cz) && pathTo(e, NavGrid.center(cx), NavGrid.center(cz))) return;
        }
    }

    /** Busca la celda libre más cercana desde la que el jugador no tenga línea de visión. */
    private boolean findCover(Enemy e, Player p) {
        float best = Float.MAX_VALUE;
        for (int cz = 0; cz < NavGrid.N; cz++) {
            for (int cx = 0; cx < NavGrid.N; cx++) {
                if (grid.isBlocked(cx, cz)) continue;
                float x = NavGrid.center(cx), z = NavGrid.center(cz);
                float d = (x - e.x) * (x - e.x) + (z - e.z) * (z - e.z);
                if (d >= best || d > 81f) continue;
                if (arena.lineOfSight(p.x, p.eyeY(), p.z, x, EYE, z)) continue;
                best = d;
                goalX = x;
                goalZ = z;
            }
        }
        return best < Float.MAX_VALUE && pathTo(e, goalX, goalZ);
    }

    private boolean pathTo(Enemy e, float x, float z) {
        pathLen = grid.findPath(e.x, e.z, x, z, path);
        pathPos = 0;
        return pathLen > 0;
    }

    /** @return false cuando ya no queda ruta. */
    private boolean follow(Enemy e, float speed, float dt) {
        float step = speed * dt;
        if (pathPos >= pathLen) { e.move(0, 0, dt, arena.boxes); return false; }
        float tx = NavGrid.center(path[pathPos] % NavGrid.N);
        float tz = NavGrid.center(path[pathPos] / NavGrid.N);
        float dx = tx - e.x, dz = tz - e.z;
        float len = (float) Math.sqrt(dx * dx + dz * dz);
        if (len <= Math.max(step, 0.15f)) { pathPos++; return pathPos < pathLen; }
        e.yaw = (float) Math.atan2(-dx, -dz);
        e.move(dx / len * step, dz / len * step, dt, arena.boxes);
        e.walkPhase += speed * dt * 2.5f;
        return true;
    }
}
