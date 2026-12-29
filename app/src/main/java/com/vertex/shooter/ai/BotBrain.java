package com.vertex.shooter.ai;

import com.vertex.shooter.combat.Soldier;
import com.vertex.shooter.levels.Arena;
import com.vertex.shooter.systems.Difficulty;
import java.util.Random;

/** Conducta de un bot: avanza hacia su objetivo, ataca lo que ve y se cubre si va herido. */
public final class BotBrain {
    public enum State { ADVANCE, ATTACK, COVER }

    /** Acciones decididas en el último {@link #update}. */
    public static final class Action {
        public boolean shot, hit, grenade;
        public Soldier target;
    }

    private static final float VIEW = 30f, ATTACK_RANGE = 22f;

    private final Arena arena;
    private final NavGrid grid;
    private final Random random;
    public final Soldier self;
    private final int[] path = new int[NavGrid.N * NavGrid.N];
    private int pathLen, pathPos;

    public State state = State.ADVANCE;
    private Soldier target;
    private float seenTime, memory, lastX, lastZ, repath, shotTimer, strafe, coverTimer,
            coverCooldown, grenadeCooldown;
    private float strafeDir = 1, goalX, goalZ;
    private boolean hasGoal;
    private int lastHealth;

    public BotBrain(Soldier self, Arena arena, NavGrid grid, Random random) {
        this.self = self;
        this.arena = arena;
        this.grid = grid;
        this.random = random;
    }

    public void reset() {
        state = State.ADVANCE;
        target = null;
        pathLen = pathPos = 0;
        seenTime = memory = repath = strafe = coverTimer = coverCooldown = 0;
        shotTimer = 0.5f;
        grenadeCooldown = 8 + random.nextFloat() * 10;
        hasGoal = false;
        lastHealth = self.health;
    }

    /** Le dicen dónde está quien le ha disparado. */
    public void alert(float x, float z) {
        lastX = x;
        lastZ = z;
        memory = 4f;
        repath = 0;
    }

    public void setGoal(float x, float z) {
        goalX = x;
        goalZ = z;
        hasGoal = true;
        repath = 0;
    }

    public boolean needsGoal() {
        float dx = goalX - self.x, dz = goalZ - self.z;
        return !hasGoal || dx * dx + dz * dz < 2.5f;
    }

    public void update(Soldier[] all, Difficulty d, float dt, Action out) {
        out.shot = out.hit = out.grenade = false;
        out.target = null;
        if (!self.alive()) return;

        Soldier seen = look(all);
        boolean hurt = self.health < lastHealth;
        lastHealth = self.health;
        coverCooldown -= dt;
        grenadeCooldown -= dt;
        repath -= dt;
        memory -= dt;

        if (seen != null) {
            seenTime = seen == target ? seenTime + dt : dt;
            target = seen;
            lastX = seen.x;
            lastZ = seen.z;
            memory = 4f;
        } else seenTime = 0;

        if (hurt && coverCooldown <= 0 && self.health < self.maxHealth / 2 && target != null
                && findCover(target)) {
            state = State.COVER;
            coverTimer = 2f;
            coverCooldown = 6f;
        }

        if (state == State.COVER) {
            if (!follow(d.speed * 1.15f, dt)) {
                coverTimer -= dt;
                if (coverTimer <= 0) { state = State.ADVANCE; repath = 0; }
            }
            return;
        }

        if (seen != null) {
            float dx = seen.x - self.x, dz = seen.z - self.z;
            float dist = (float) Math.sqrt(dx * dx + dz * dz);
            if (dist < ATTACK_RANGE) {
                state = State.ATTACK;
                attack(seen, d, dist, dx, dz, dt, out);
                return;
            }
        }

        if (state == State.ATTACK) { state = State.ADVANCE; repath = 0; }
        // Perdió de vista a su objetivo cercano: a veces lanza una granada.
        if (memory > 0 && memory < 3f && grenadeCooldown <= 0 && target != null && target.alive()) {
            float dx = lastX - self.x, dz = lastZ - self.z, d2 = dx * dx + dz * dz;
            if (d2 > 49 && d2 < 196) {
                out.grenade = true;
                self.yaw = (float) Math.atan2(-dx, -dz);
                grenadeCooldown = 18 + random.nextFloat() * 10;
            }
        }
        if (repath <= 0) {
            boolean ok = memory > 0 && pathTo(lastX, lastZ);
            if (!ok && hasGoal && !pathTo(goalX, goalZ)) hasGoal = false;
            repath = 0.8f + random.nextFloat() * 0.4f;
        }
        if (!follow(d.speed, dt)) { memory = 0; hasGoal = false; }
    }

    private Soldier look(Soldier[] all) {
        Soldier best = null;
        float bestScore = VIEW * VIEW;
        for (Soldier s : all) {
            if (s.team == self.team || !s.alive() || s.protection > 0) continue;
            float dx = s.x - self.x, dz = s.z - self.z, d2 = dx * dx + dz * dz;
            float score = s == target ? d2 * 0.6f : d2; // no cambia de objetivo por poco
            if (score >= bestScore) continue;
            // Sin estar alerta solo ve lo que tiene delante.
            if (s != target && memory <= 0 && d2 > 25f) {
                float facing = (float) ((-Math.sin(self.yaw) * dx - Math.cos(self.yaw) * dz) / Math.sqrt(d2));
                if (facing < 0.1f) continue;
            }
            if (!arena.lineOfSight(self.x, self.eyeY(), self.z, s.x, s.eyeY(), s.z)) continue;
            best = s;
            bestScore = score;
        }
        return best;
    }

    private void attack(Soldier t, Difficulty d, float dist, float dx, float dz, float dt, Action out) {
        self.yaw = (float) Math.atan2(-dx, -dz);
        strafe -= dt;
        if (strafe <= 0) {
            strafeDir = random.nextBoolean() ? 1 : -1;
            strafe = 0.6f + random.nextFloat();
        }
        float nx = dx / Math.max(dist, 0.01f), nz = dz / Math.max(dist, 0.01f);
        float approach = dist > 12f ? 0.6f : dist < 5f ? -0.7f : 0f;
        float mx = (-nz * strafeDir + nx * approach) * d.speed * 0.55f * dt;
        float mz = (nx * strafeDir + nz * approach) * d.speed * 0.55f * dt;
        self.move(mx, mz, dt, arena.boxes);
        self.walkPhase += d.speed * dt * 2.2f;

        shotTimer -= dt;
        if (seenTime >= d.reaction && shotTimer <= 0) {
            out.shot = true;
            out.target = t;
            float chance = d.accuracy * Math.max(0.3f, 1f - dist / 30f);
            if (!t.grounded) chance *= 0.7f;
            if (t.height < Soldier.STAND) chance *= 0.8f;
            out.hit = random.nextFloat() < chance;
            shotTimer = 0.3f + random.nextFloat() * 0.4f;
        }
    }

    /** Busca la celda libre más cercana que quede oculta para la amenaza. */
    private boolean findCover(Soldier threat) {
        float best = Float.MAX_VALUE, bx = 0, bz = 0;
        int sx = NavGrid.cellOf(self.x), sz = NavGrid.cellOf(self.z);
        for (int cz = Math.max(0, sz - 7); cz < Math.min(NavGrid.N, sz + 8); cz++) {
            for (int cx = Math.max(0, sx - 7); cx < Math.min(NavGrid.N, sx + 8); cx++) {
                if (grid.isBlocked(cx, cz)) continue;
                float x = NavGrid.center(cx), z = NavGrid.center(cz);
                float d = (x - self.x) * (x - self.x) + (z - self.z) * (z - self.z);
                if (d >= best) continue;
                if (arena.lineOfSight(threat.x, threat.eyeY(), threat.z, x, 1.5f, z)) continue;
                best = d;
                bx = x;
                bz = z;
            }
        }
        return best < Float.MAX_VALUE && pathTo(bx, bz);
    }

    private boolean pathTo(float x, float z) {
        pathLen = grid.findPath(self.x, self.z, x, z, path);
        pathPos = 0;
        return pathLen > 0;
    }

    /** @return false cuando ya no queda ruta. */
    private boolean follow(float speed, float dt) {
        float step = speed * dt;
        if (pathPos >= pathLen) { self.move(0, 0, dt, arena.boxes); return false; }
        float tx = NavGrid.center(path[pathPos] % NavGrid.N);
        float tz = NavGrid.center(path[pathPos] / NavGrid.N);
        float dx = tx - self.x, dz = tz - self.z;
        float len = (float) Math.sqrt(dx * dx + dz * dz);
        if (len <= Math.max(step, 0.15f)) { pathPos++; return pathPos < pathLen; }
        self.yaw = (float) Math.atan2(-dx, -dz);
        self.move(dx / len * step, dz / len * step, dt, arena.boxes);
        self.walkPhase += speed * dt * 2.5f;
        return true;
    }
}
