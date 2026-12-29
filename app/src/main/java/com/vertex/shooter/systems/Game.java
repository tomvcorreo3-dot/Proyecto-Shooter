package com.vertex.shooter.systems;

import com.vertex.shooter.ai.EnemyBrain;
import com.vertex.shooter.core.GameConfig;
import com.vertex.shooter.core.GameState;
import com.vertex.shooter.core.InputState;
import com.vertex.shooter.enemies.Enemy;
import com.vertex.shooter.levels.Arena;
import com.vertex.shooter.player.Player;
import com.vertex.shooter.weapons.Arsenal;
import com.vertex.shooter.weapons.Weapon;
import java.util.Random;

/** Coordina una partida. No depende de Android, así que se puede probar en un PC. */
public final class Game {
    public final GameConfig config = new GameConfig();
    public final InputState input = new InputState();
    public final Arena arena = new Arena();
    public final Player player = new Player();
    public final Enemy enemy = new Enemy();
    public final Arsenal arsenal = new Arsenal();
    public final Particles particles = new Particles();
    public final EnemyBrain brain;

    public GameState state = GameState.MENU;
    public int score, shotsFired, shotsHit;
    public float muzzleFlash, hitMarker, hurtFlash, recoil, time;
    public boolean aiming;

    private final InputState.Frame frame = new InputState.Frame();
    private final EnemyBrain.Shot enemyShot = new EnemyBrain.Shot();
    private final Random random;

    public Game(long seed) {
        random = new Random(seed);
        brain = new EnemyBrain(arena, random);
        restart();
        state = GameState.MENU;
    }

    public void restart() {
        player.reset(arena.playerX, arena.playerZ);
        enemy.reset(arena.enemyX, arena.enemyZ, config.difficulty.enemyHealth);
        brain.reset(enemy);
        arsenal.reset();
        particles.clear();
        input.reset();
        score = shotsFired = shotsHit = 0;
        muzzleFlash = hitMarker = hurtFlash = recoil = time = 0;
        aiming = false;
        state = GameState.PLAYING;
    }

    public void update(float dt) {
        input.drainInto(frame);
        if (state != GameState.PLAYING && state != GameState.WON) return;
        dt = Math.min(dt, 0.05f); // tras un tirón, no teletransportar

        muzzleFlash = Math.max(0, muzzleFlash - dt);
        hitMarker = Math.max(0, hitMarker - dt);
        hurtFlash = Math.max(0, hurtFlash - dt);
        recoil = Math.max(0, recoil - dt * 6);
        enemy.hitFlash = Math.max(0, enemy.hitFlash - dt);
        particles.update(dt);
        if (state == GameState.WON) { enemy.deathTime += dt; return; }

        time += dt;
        aiming = frame.aim;
        player.update(frame, dt, config.sensitivity, arena);
        if (frame.swap) arsenal.swap();
        if (frame.reload) arsenal.current().startReload();
        if (arsenal.update(dt, frame.fire)) shoot();

        brain.update(enemy, player, config.difficulty, dt, enemyShot);
        if (enemyShot.fired) {
            float tx = player.x, ty = player.y + 1.2f, tz = player.z;
            if (!enemyShot.hit) { // el fallo pasa visiblemente a un lado
                tx += random.nextBoolean() ? 0.9f : -0.9f;
                ty += 0.4f;
            }
            particles.tracer(enemy.x, enemy.y + 1.3f, enemy.z, tx, ty, tz, 1f, 0.3f, 0.2f);
            if (enemyShot.hit) {
                player.damage(config.difficulty.enemyDamage);
                hurtFlash = 0.35f;
                if (player.health == 0) state = GameState.LOST;
            }
        }
    }

    private void shoot() {
        Weapon w = arsenal.current();
        shotsFired++;
        muzzleFlash = 0.05f;
        recoil = 1f;
        float spread = w.spread * (aiming ? 0.3f : 1f);
        float yaw = player.yaw + (random.nextFloat() - 0.5f) * spread * 2;
        float pitch = player.pitch + (random.nextFloat() - 0.5f) * spread * 2;
        float cp = (float) Math.cos(pitch);
        float dx = (float) -Math.sin(yaw) * cp;
        float dy = (float) Math.sin(pitch);
        float dz = (float) -Math.cos(yaw) * cp;
        float ox = player.x, oy = player.eyeY(), oz = player.z;

        float wall = arena.raycast(ox, oy, oz, dx, dy, dz, 60f);
        float body = enemy.rayHit(ox, oy, oz, dx, dy, dz);
        boolean hit = body >= 0 && body < wall;
        float dist = hit ? body : wall;
        float hx = ox + dx * dist, hy = oy + dy * dist, hz = oz + dz * dist;

        // La trazadora nace algo por delante y por debajo del ojo, cerca del cañón.
        particles.tracer(ox + dx * 0.8f, oy + dy * 0.8f - 0.15f, oz + dz * 0.8f,
                hx, hy, hz, 1f, 0.85f, 0.4f);
        int amount = config.quality.particlesPerImpact;
        if (!hit) {
            if (dist < 60f) particles.burst(hx, hy, hz, amount, 0.8f, 0.75f, 0.6f);
            return;
        }
        boolean head = enemy.isHead(hy);
        enemy.damage(head ? w.damage * 2 : w.damage);
        particles.burst(hx, hy, hz, amount, 0.9f, 0.15f, 0.1f);
        shotsHit++;
        hitMarker = 0.15f;
        score += head ? 20 : 10;
        if (!enemy.alive()) {
            score += 500 + player.health * 5;
            particles.burst(enemy.x, enemy.y + 1f, enemy.z, amount * 4, 1f, 0.5f, 0.1f);
            state = GameState.WON;
        }
    }
}
