package com.vertex.shooter.systems;

import com.vertex.shooter.ai.BotBrain;
import com.vertex.shooter.ai.NavGrid;
import com.vertex.shooter.combat.Soldier;
import com.vertex.shooter.core.GameConfig;
import com.vertex.shooter.core.GameState;
import com.vertex.shooter.core.InputState;
import com.vertex.shooter.core.Profile;
import com.vertex.shooter.core.SoundQueue;
import com.vertex.shooter.levels.Arena;
import com.vertex.shooter.player.Player;
import com.vertex.shooter.weapons.Arsenal;
import com.vertex.shooter.weapons.Bolt;
import com.vertex.shooter.weapons.Grenade;
import com.vertex.shooter.weapons.Perk;
import com.vertex.shooter.weapons.ReloadCues;
import com.vertex.shooter.weapons.Weapon;
import com.vertex.shooter.weapons.WeaponType;
import java.util.Random;

/** Coordina una partida de 8 combatientes, por equipos o todos contra todos. No depende de Android, así que se puede probar en un PC. */
public final class Game {
    public static final float MATCH_TIME = 300f, RESPAWN = 3f;
    public static final int UAV_STREAK = 3, STRIKE_STREAK = 5, FEED = 3;

    /** Bombardeo pendiente de caer. */
    public static final class Strike {
        public boolean active;
        public float x, z, timer;
    }

    public final GameConfig config = new GameConfig();
    public final Profile profile = new Profile();
    public final InputState input = new InputState();
    public final SoundQueue sounds = new SoundQueue();
    public final Arena arena = new Arena();
    public final NavGrid grid = new NavGrid(arena, 0.45f);
    public final Player player = new Player();
    public final Soldier[] soldiers = new Soldier[8];
    public final BotBrain[] brains = new BotBrain[7];
    public final Arsenal arsenal = new Arsenal();
    public final Particles particles = new Particles();
    public final Grenade[] grenades = new Grenade[8];
    public final Strike[] strikes = new Strike[8];
    public final Zone[] zones = new Zone[3];
    public final Bolt[] bolts = new Bolt[12];
    public final Decals decals = new Decals();
    /** Últimos golpes recibidos, para señalar en pantalla de dónde venían. */
    public final float[] hurtX = new float[4], hurtZ = new float[4], hurtTime = new float[4];
    /** Luz de la última explosión, aviso de baja, avión de apoyo y final de partida. */
    public final float[] blast = new float[3];
    public float blastTime, killTime, jetTime, jetZ, endTime, landKick, kickSide, ghostHealth;
    public String killName = "";
    public boolean killHead;
    /** Quién te eliminó y en quién se fija la cámara al terminar. */
    public Soldier killer, focus;
    /** Valores solo para animar la vista. */
    public float clock, swapTime, adsBlend, swayX, swayY;
    public final Menu menu = new Menu();

    public GameState state = GameState.MENU;
    public GameMode mode = GameMode.TEAM;
    public final float[] teamScore = new float[2];
    public float timeLeft, muzzleFlash, hitMarker, hurtFlash, recoil, uavTime, bannerTime, shake;
    public int streak, grenadeCount, matchXp, winner, shotsFired, shotsHit;
    public boolean aiming, uavReady, strikeReady, profileDirty;
    public String banner = "";
    public final String[] feed = new String[FEED];
    public final int[] feedTeam = new int[FEED];
    public final float[] feedTime = new float[FEED];

    private final InputState.Frame frame = new InputState.Frame();
    private final BotBrain.Action action = new BotBrain.Action();
    private final Random random;
    private float speedScale = 1f;
    private int boltSerial, hurtSlot, cue;
    private float heartbeat, confettiTime, emptyWait;
    private Weapon cueWeapon;
    private final float[] normal = new float[3];

    public Game(long seed) {
        random = new Random(seed);
        soldiers[0] = player;
        String[] names = {"Rayo", "Nube", "Lince", "Cobra", "Halcón", "Puma", "Víbora"};
        for (int i = 1; i < 8; i++) {
            soldiers[i] = new Soldier(i < 4 ? Soldier.ALLY : Soldier.ENEMY, names[i - 1]);
            brains[i - 1] = new BotBrain(soldiers[i], arena, grid, random);
        }
        for (int i = 0; i < grenades.length; i++) grenades[i] = new Grenade();
        for (int i = 0; i < strikes.length; i++) strikes[i] = new Strike();
        for (int i = 0; i < bolts.length; i++) bolts[i] = new Bolt();
        for (int i = 0; i < zones.length; i++) zones[i] = new Zone(arena.zones[i][0], arena.zones[i][1]);
        restart();
        state = GameState.MENU;
    }

    public void restart() {
        mode = config.mode;
        int level = profile.level();
        if (config.primary.unlockLevel > level) config.primary = WeaponType.RIFLE;
        if (config.perk.unlockLevel > level) config.perk = Perk.NONE;
        arsenal.equip(config.primary, config.perk == Perk.HANDS ? 0.65f : 1f);
        speedScale = config.perk == Perk.LIGHT ? 1.15f : 1f;

        for (int i = 0; i < soldiers.length; i++) {
            Soldier s = soldiers[i];
            s.health = 0;
            s.kills = s.deaths = 0;
            // En solitario cada uno va por su cuenta y todos los bots se ven como enemigos.
            s.team = mode == GameMode.SOLO ? (s == player ? Soldier.ALLY : Soldier.ENEMY) : s.homeTeam;
            s.side = mode == GameMode.SOLO ? i : s.team;
        }
        for (Soldier s : soldiers) respawn(s);
        for (BotBrain b : brains) b.reset();
        for (Grenade g : grenades) g.active = false;
        for (Strike s : strikes) s.active = false;
        for (Zone z : zones) z.reset();
        for (Bolt b : bolts) b.active = false;
        swapTime = adsBlend = swayX = swayY = 0;
        decals.clear();
        for (int i = 0; i < hurtTime.length; i++) hurtTime[i] = 0;
        blastTime = killTime = jetTime = endTime = landKick = kickSide = 0;
        heartbeat = confettiTime = emptyWait = 0;
        killer = focus = null;
        cueWeapon = null;
        ghostHealth = player.health;
        for (int i = 0; i < FEED; i++) { feed[i] = null; feedTime[i] = 0; }
        particles.clear();
        input.reset();
        sounds.clear();
        teamScore[0] = teamScore[1] = 0;
        timeLeft = MATCH_TIME;
        muzzleFlash = hitMarker = hurtFlash = recoil = uavTime = bannerTime = shake = 0;
        streak = matchXp = shotsFired = shotsHit = 0;
        winner = -1;
        aiming = uavReady = strikeReady = false;
        state = GameState.PLAYING;
    }

    private void respawn(Soldier s) {
        boolean solo = mode == GameMode.SOLO;
        float home = solo || s.team == Soldier.ALLY ? 1 : -1;
        float bestX = 0, bestZ = 17 * home, bestScore = -1;
        // En solitario sirven las apariciones de los dos lados del mapa.
        for (float side = home; side >= (solo ? -1 : home); side -= 2) {
            for (float[] p : arena.spawns) {
                float near = 2000;
                for (Soldier o : soldiers) {
                    if (!o.alive() || o == s) continue;
                    float dx = o.x - p[0], dz = o.z - p[1] * side, d = dx * dx + dz * dz;
                    if (o.side == s.side) d *= 40; // un aliado encima molesta mucho menos
                    near = Math.min(near, d);
                }
                float score = near * (0.7f + random.nextFloat() * 0.3f);
                if (score > bestScore) { bestScore = score; bestX = p[0]; bestZ = p[1] * side; }
            }
        }
        int hp = 100 + (s == player && config.perk == Perk.ARMOR ? 30 : 0);
        float facing = solo ? (float) Math.atan2(bestX, bestZ) // mirando al centro
                : s.team == Soldier.ALLY ? 0 : (float) Math.PI;
        s.spawn(bestX, bestZ, facing, hp);
        if (s == player) {
            grenadeCount = 2;
            arsenal.refill();
            swapTime = 0;
            killer = null;
            landKick = 0;
            ghostHealth = s.health;
            for (int i = 0; i < hurtTime.length; i++) hurtTime[i] = 0;
            input.clearAim();
        }
    }

    /** Puesto del jugador en solitario (1 = va ganando). */
    public int rank() {
        int rank = 1;
        for (Soldier s : soldiers) if (s != player && s.kills > player.kills) rank++;
        return rank;
    }

    /** El rival con más bajas. */
    public Soldier leader() {
        Soldier best = soldiers[1];
        for (Soldier s : soldiers) if (s != player && s.kills > best.kills) best = s;
        return best;
    }

    public void update(float dt) {
        input.drainInto(frame);
        clock += Math.min(dt, 0.05f);
        if (state != GameState.PLAYING && state != GameState.ENDED) return;
        dt = Math.min(dt, 0.05f); // tras un tirón, no teletransportar

        muzzleFlash = Math.max(0, muzzleFlash - dt);
        hitMarker = Math.max(0, hitMarker - dt);
        hurtFlash = Math.max(0, hurtFlash - dt);
        recoil = Math.max(0, recoil - dt * 6);
        shake = Math.max(0, shake - dt * 2);
        bannerTime = Math.max(0, bannerTime - dt);
        for (int i = 0; i < FEED; i++) feedTime[i] = Math.max(0, feedTime[i] - dt);
        particles.update(dt);
        decals.update(dt);
        blastTime = Math.max(0, blastTime - dt);
        killTime = Math.max(0, killTime - dt);
        jetTime = Math.max(0, jetTime - dt);
        emptyWait = Math.max(0, emptyWait - dt);
        landKick = Math.max(0, landKick - dt * 4);
        for (int i = 0; i < hurtTime.length; i++) hurtTime[i] = Math.max(0, hurtTime[i] - dt);
        for (Soldier s : soldiers) {
            s.hitFlash = Math.max(0, s.hitFlash - dt);
            s.kick = Math.max(0, s.kick - dt * 8);
            s.flinch = Math.max(0, s.flinch - dt * 4);
            s.throwing = Math.max(0, s.throwing - dt);
            s.age += dt;
            if (!s.alive()) s.deathTime += dt;
        }
        if (state == GameState.ENDED) {
            celebrate(dt);
            return;
        }

        timeLeft -= dt;
        uavTime = Math.max(0, uavTime - dt);
        for (Soldier s : soldiers) updateLife(s, dt);
        if (player.alive()) updatePlayer(dt);
        else aiming = false;
        updateBots(dt);
        separate(dt);
        animate(dt);
        updateBolts(dt);
        for (Grenade g : grenades) {
            if (g.update(dt, arena)) explode(g.x, g.y + 0.3f, g.z, Grenade.RADIUS, 140, g.owner);
        }
        for (Strike s : strikes) {
            if (!s.active) continue;
            s.timer -= dt;
            if (s.timer <= 0) {
                s.active = false;
                explode(s.x, 0.5f, s.z, 5f, 170, player);
            }
        }
        if (mode == GameMode.ZONES) updateZones(dt);
        // La barra de vida perdida baja poco a poco.
        ghostHealth = Math.max(player.health, ghostHealth - dt * 60);
        if (player.alive() && player.health < 35) {
            heartbeat -= dt;
            if (heartbeat <= 0) {
                heartbeat = 0.6f + player.health * 0.012f;
                sounds.push(SoundQueue.HEARTBEAT, 0.9f);
            }
        } else heartbeat = 0;
        if (teamScore[0] >= mode.scoreLimit || teamScore[1] >= mode.scoreLimit || timeLeft <= 0) finish();
    }

    private void animate(float dt) {
        for (Soldier s : soldiers) {
            float vx = (s.x - s.lastX) / Math.max(dt, 1e-4f), vz = (s.z - s.lastZ) / Math.max(dt, 1e-4f);
            float speed = (float) Math.hypot(vx, vz);
            float blend = Math.min(1f, dt * 10);
            s.moving += (Math.min(1f, speed / 3f) - s.moving) * blend;
            // Las piernas siguen la dirección real: de lado o hacia atrás no "patinan".
            float sin = (float) Math.sin(s.viewYaw), cos = (float) Math.cos(s.viewYaw);
            float ahead = Math.max(-1f, Math.min(1f, (-vx * sin - vz * cos) / 3f));
            float sideways = Math.max(-1f, Math.min(1f, (vx * cos - vz * sin) / 3f));
            s.moveForward += (ahead - s.moveForward) * blend;
            s.moveSide += (sideways - s.moveSide) * blend;
            s.lastX = s.x;
            s.lastZ = s.z;
            // La vista gira suavemente hacia donde apunta el combatiente.
            float turn = (float) Math.IEEEremainder(s.yaw - s.viewYaw, Math.PI * 2);
            s.viewYaw += turn * Math.min(1f, dt * 16);
        }
        swapTime = Math.max(0, swapTime - dt);
        adsBlend += ((aiming ? 1 : 0) - adsBlend) * Math.min(1f, dt * 14);
        float k = Math.min(1f, dt * 12);
        swayX += (Math.max(-1, Math.min(1, frame.lookX * 12)) - swayX) * k;
        swayY += (Math.max(-1, Math.min(1, frame.lookY * 12)) - swayY) * k;
    }

    private void updateBolts(float dt) {
        for (Bolt b : bolts) {
            if (!b.active) continue;
            b.life -= dt;
            if (b.life <= 0) { b.active = false; continue; }
            float step = Bolt.SPEED * dt;
            float dx = b.vx / Bolt.SPEED, dy = b.vy / Bolt.SPEED, dz = b.vz / Bolt.SPEED;
            float wall = arena.raycast(b.x, b.y, b.z, dx, dy, dz, step);
            float best = wall;
            Soldier victim = null;
            for (Soldier s : soldiers) {
                if (s.side == player.side) continue;
                float d = s.rayHit(b.x, b.y, b.z, dx, dy, dz);
                if (d >= 0 && d < best) { best = d; victim = s; }
            }
            b.x += dx * best;
            b.y += dy * best;
            b.z += dz * best;
            b.travelled += best;
            if (victim != null || wall < step) burstBolt(b, victim);
        }
    }

    private void burstBolt(Bolt b, Soldier direct) {
        b.active = false;
        int amount = config.quality.particlesPerImpact;
        particles.fire(b.x, b.y, b.z, amount * 2, 0.28f, 0.25f, 0.85f, 1f);
        particles.burst(b.x, b.y, b.z, amount * 2, 0.55f, 0.95f, 1f);
        if (direct == null) {
            arena.normalAt(b.x, b.y, b.z, normal);
            decals.add(Decals.PLASMA, b.x, b.y, b.z, normal, 0.7f);
            particles.sparks(b.x, b.y, b.z, normal, amount, 0.4f, 0.95f, 1f);
        }
        particles.ring(b.x, b.y, b.z, Bolt.SPLASH * 0.8f, 0.2f, 0.7f, 0.9f);
        float pd = (float) Math.hypot(b.x - player.x, b.z - player.z);
        sounds.push(SoundQueue.BOLT_HIT, 1f / (1f + pd * 0.06f), pan(b.x, b.z));
        boolean hit = false;
        if (direct != null && direct.protection <= 0) {
            boolean head = direct.isHead(b.y);
            damage(direct, Math.round(WeaponType.WINGS.damage * (head ? 1.5f : 1f)), player, head);
            hit = true;
        }
        for (Soldier s : soldiers) {
            if (s == direct || s.side == player.side || !s.alive() || s.protection > 0) continue;
            float dx = s.x - b.x, dy = s.y + 0.9f - b.y, dz = s.z - b.z;
            float d = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (d >= Bolt.SPLASH) continue;
            // Se comprueba la visión desde un punto algo separado de la pared golpeada.
            float back = 0.1f / Bolt.SPEED;
            if (!arena.lineOfSight(b.x - b.vx * back, b.y - b.vy * back + 0.05f, b.z - b.vz * back,
                    s.x, s.y + s.height * 0.7f, s.z)) continue;
            damage(s, Math.round(55 * (1f - d / Bolt.SPLASH * 0.6f)), player, false);
            hit = true;
        }
        if (hit) shotsHit++;
    }

    private void launchBolt() {
        float cp = (float) Math.cos(player.pitch);
        float fx = (float) -Math.sin(player.yaw) * cp, fy = (float) Math.sin(player.pitch);
        float fz = (float) -Math.cos(player.yaw) * cp;
        float ox = player.x, oy = player.eyeY(), oz = player.z;
        // El proyectil sale del cañón pero converge donde marca la mira.
        float aim = arena.raycast(ox, oy, oz, fx, fy, fz, 60f);
        for (Soldier s : soldiers) {
            if (s.side == player.side) continue;
            float d = s.rayHit(ox, oy, oz, fx, fy, fz);
            if (d >= 0 && d < aim) aim = d;
        }
        float tx = ox + fx * aim, ty = oy + fy * aim, tz = oz + fz * aim;
        float side = aiming ? 0f : 0.18f;
        float sx = ox + fx * 0.5f + (float) Math.cos(player.yaw) * side;
        float sy = oy + fy * 0.5f - 0.12f;
        float sz = oz + fz * 0.5f - (float) Math.sin(player.yaw) * side;
        if (aim < 1.2f || !arena.lineOfSight(ox, oy, oz, sx, sy, sz)) { sx = ox; sy = oy; sz = oz; }
        float dx = tx - sx, dy = ty - sy, dz = tz - sz;
        float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 0.01f) { dx = fx; dy = fy; dz = fz; len = 1; }
        for (Bolt b : bolts) {
            if (b.active) continue;
            b.active = true;
            b.x = sx; b.y = sy; b.z = sz;
            b.vx = dx / len * Bolt.SPEED; b.vy = dy / len * Bolt.SPEED; b.vz = dz / len * Bolt.SPEED;
            b.life = 2f;
            b.sx = sx; b.sy = sy; b.sz = sz;
            b.travelled = 0;
            b.range = aim;
            b.serial = ++boltSerial;
            return;
        }
    }

    private void updateLife(Soldier s, float dt) {
        if (!s.alive()) {
            s.respawnTimer -= dt;
            if (s.respawnTimer <= 0) {
                respawn(s);
                if (s == player) sounds.push(SoundQueue.RESPAWN, 0.7f);
                for (BotBrain b : brains) if (b.self == s) b.reset();
            }
            return;
        }
        s.protection = Math.max(0, s.protection - dt);
        s.reveal = Math.max(0, s.reveal - dt);
        s.sinceHurt += dt;
        // La vida vuelve sola tras unos segundos sin recibir daño.
        if (s.sinceHurt > 4f && s.health < s.maxHealth) {
            s.regen += dt * 30;
            int add = (int) s.regen;
            s.regen -= add;
            s.health = Math.min(s.maxHealth, s.health + add);
        }
    }

    private void updatePlayer(float dt) {
        aiming = frame.aim && player.slide <= 0;
        float look = config.sensitivity;
        if (aiming) look *= arsenal.current().type == WeaponType.SNIPER ? 0.25f : 0.55f;
        float strideBefore = player.stride, slideBefore = player.slide, fall = player.vy;
        boolean wasGrounded = player.grounded;
        player.update(frame, dt, look, speedScale, arena);
        if ((int) (player.stride / 2.1f) != (int) (strideBefore / 2.1f)) {
            sounds.push(SoundQueue.STEP, player.sprinting ? 0.6f : 0.4f);
        }
        if (wasGrounded && !player.grounded && player.vy > 1f) sounds.push(SoundQueue.JUMP, 0.6f);
        if (!wasGrounded && player.grounded && fall < -4f) {
            landKick = Math.min(1f, -fall / 8f);
            sounds.push(SoundQueue.LAND, 0.4f + landKick * 0.5f);
            particles.smoke(player.x, player.y + 0.05f, player.z, 3, 0.18f);
        }
        if (slideBefore <= 0 && player.slide > 0) sounds.push(SoundQueue.SLIDE, 0.8f);
        if (player.slide > 0 && ((int) (player.slide * 14) != (int) (slideBefore * 14))) {
            particles.smoke(player.x, player.y + 0.05f, player.z, 1, 0.16f);
        }

        if (frame.swap) {
            arsenal.swap();
            swapTime = 0.35f;
            sounds.push(SoundQueue.SWAP, 0.7f);
        }
        Weapon w = arsenal.current();
        if (frame.reload) w.startReload();
        boolean assisted = config.autoFire && enemyInSight();
        if (arsenal.update(dt, frame.fire || assisted, assisted)) shoot();
        else if (frame.fire && emptyWait <= 0 && w.ammo == 0 && w.reserve == 0) {
            emptyWait = 0.35f;
            sounds.push(SoundQueue.EMPTY, 0.8f);
        }
        reloadSounds(arsenal.current());

        if (frame.grenade && grenadeCount > 0 && throwGrenade(player, player.yaw, player.pitch, 14f)) {
            grenadeCount--;
            sounds.push(SoundQueue.THROW, 0.8f);
        }
        if (frame.uav && uavReady) {
            uavReady = false;
            uavTime = 25f;
            announce("RADAR ACTIVO");
        }
        if (frame.strike && strikeReady) {
            strikeReady = false;
            callStrike();
        }
    }

    /** Cada pieza de la recarga suena cuando la animación llega a ese punto. */
    private void reloadSounds(Weapon w) {
        if (!w.isReloading()) {
            cueWeapon = null;
            return;
        }
        if (w != cueWeapon) {
            cueWeapon = w;
            cue = 0;
        }
        float[] at = ReloadCues.times(w.type);
        while (cue < at.length && w.reloadProgress() >= at[cue]) {
            sounds.push(ReloadCues.sounds(w.type)[cue], 0.85f);
            cue++;
        }
    }

    /** De qué lado suena algo que está en (x, z), de -1 a 1. */
    private float pan(float x, float z) {
        float dx = x - player.x, dz = z - player.z;
        float d = (float) Math.hypot(dx, dz);
        if (d < 0.5f) return 0;
        return (float) (dx * Math.cos(player.yaw) - dz * Math.sin(player.yaw)) / d * 0.8f;
    }

    private boolean enemyInSight() {
        float cp = (float) Math.cos(player.pitch);
        float dx = (float) -Math.sin(player.yaw) * cp, dy = (float) Math.sin(player.pitch);
        float dz = (float) -Math.cos(player.yaw) * cp;
        float ox = player.x, oy = player.eyeY(), oz = player.z;
        WeaponType type = arsenal.current().type;
        float range = type == WeaponType.SHOTGUN ? 14f : 60f;
        float wall = arena.raycast(ox, oy, oz, dx, dy, dz, range);
        for (Soldier s : soldiers) {
            if (s.side == player.side || s.protection > 0) continue;
            float d = s.rayHit(ox, oy, oz, dx, dy, dz);
            if (d >= 0 && d < wall) return true;
        }
        return false;
    }

    private void shoot() {
        WeaponType type = arsenal.current().type;
        shotsFired++;
        muzzleFlash = 0.05f;
        recoil = 1f;
        kickSide = random.nextFloat() * 2 - 1;
        player.reveal = 1.5f;
        player.protection = 0;
        sounds.push(type.sound, 0.8f);
        if (type == WeaponType.WINGS) {
            launchBolt();
            return;
        }

        float spread = type.spread;
        if (aiming) spread *= type == WeaponType.SNIPER ? 0.02f : type == WeaponType.SHOTGUN ? 0.65f : 0.3f;
        if (player.crouching) spread *= 0.7f;
        if (!player.grounded) spread *= 1.8f;

        float ox = player.x, oy = player.eyeY(), oz = player.z;
        boolean anyHit = false;
        for (int pellet = 0; pellet < type.pellets; pellet++) {
            float yaw = player.yaw + (random.nextFloat() - 0.5f) * spread * 2;
            float pitch = player.pitch + (random.nextFloat() - 0.5f) * spread * 2;
            float cp = (float) Math.cos(pitch);
            float dx = (float) -Math.sin(yaw) * cp;
            float dy = (float) Math.sin(pitch);
            float dz = (float) -Math.cos(yaw) * cp;

            float best = arena.raycast(ox, oy, oz, dx, dy, dz, 70f);
            Soldier victim = null;
            for (Soldier s : soldiers) {
                if (s.side == player.side) continue;
                float d = s.rayHit(ox, oy, oz, dx, dy, dz);
                if (d >= 0 && d < best) { best = d; victim = s; }
            }
            float hx = ox + dx * best, hy = oy + dy * best, hz = oz + dz * best;
            // El origen exacto (la boca del arma) lo pone la vista.
            particles.shot(ox, oy - 0.15f, oz, hx, hy, hz, 1f, 0.85f, 0.4f, true);
            int amount = Math.max(2, config.quality.particlesPerImpact / (type.pellets > 1 ? 3 : 1));
            if (victim == null) {
                if (best < 70f) {
                    arena.normalAt(hx, hy, hz, normal);
                    decals.add(Decals.HOLE, hx, hy, hz, normal, type == WeaponType.SNIPER ? 0.2f : 0.11f);
                    particles.sparks(hx, hy, hz, normal, amount / 2 + 1, 1f, 0.75f, 0.3f);
                    particles.burst(hx, hy, hz, amount / 2, 0.8f, 0.75f, 0.6f);
                    particles.smoke(hx + normal[0] * 0.08f, hy + normal[1] * 0.08f, hz + normal[2] * 0.08f, 1, 0.09f);
                }
                continue;
            }
            boolean head = victim.isHead(hy);
            float damage = type.damage * (head ? 1.75f : 1f);
            if (type == WeaponType.SHOTGUN) damage *= Math.max(0.2f, Math.min(1f, 1f - (best - 6f) / 14f));
            particles.burst(hx, hy, hz, amount, 0.9f, 0.15f, 0.1f);
            anyHit = true;
            damage(victim, Math.round(damage), player, head);
        }
        if (anyHit) shotsHit++;
    }

    private boolean throwGrenade(Soldier from, float yaw, float pitch, float speed) {
        for (Grenade g : grenades) {
            if (g.active) continue;
            float cp = (float) Math.cos(pitch);
            g.launch(from, (float) -Math.sin(yaw) * cp, (float) Math.sin(pitch),
                    (float) -Math.cos(yaw) * cp, speed);
            return true;
        }
        return false;
    }

    private void callStrike() {
        announce("ATAQUE AÉREO EN CAMINO");
        jetTime = 2.6f;
        jetZ = player.z * 0.3f - 4f;
        sounds.push(SoundQueue.JET, 1f);
        int n = 0;
        for (Soldier s : soldiers) {
            if (s.side == player.side || !s.alive()) continue;
            addStrike(n++, s.x, s.z);
        }
        while (n < 5) addStrike(n++, random.nextFloat() * 24 - 12, -random.nextFloat() * 16);
    }

    private void addStrike(int i, float x, float z) {
        if (i >= strikes.length) return;
        strikes[i].active = true;
        strikes[i].x = x;
        strikes[i].z = z;
        strikes[i].timer = 1.2f + i * 0.2f;
    }

    private void explode(float x, float y, float z, float radius, int power, Soldier owner) {
        int amount = config.quality.particlesPerImpact;
        particles.fire(x, y, z, amount * 3, 0.7f, 1f, 0.55f, 0.12f);
        particles.smoke(x, y + 0.3f, z, amount + 4, 0.55f);
        particles.burst(x, y, z, amount * 4, 0.35f, 0.3f, 0.25f);
        particles.ring(x, 0.08f, z, radius * 0.75f, 1f, 0.6f, 0.2f);
        if (y < 1.5f) {
            normal[0] = 0; normal[1] = 1; normal[2] = 0;
            decals.add(Decals.SCORCH, x, 0.01f, z, normal, radius * 0.55f);
        }
        blast[0] = x; blast[1] = y + 0.4f; blast[2] = z;
        blastTime = 0.35f;
        float pd = (float) Math.hypot(x - player.x, z - player.z);
        sounds.push(SoundQueue.EXPLOSION, 1f / (1f + pd * 0.05f), pan(x, z));
        shake = Math.max(shake, Math.max(0, 1f - pd / 14f));
        for (Soldier s : soldiers) {
            // Sin fuego amigo, pero la propia granada sí hiere.
            if (!s.alive() || (s.side == owner.side && s != owner)) continue;
            float dx = s.x - x, dy = s.y + 0.9f - y, dz = s.z - z;
            float d = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (d >= radius || !arena.lineOfSight(x, y, z, s.x, s.y + s.height * 0.7f, s.z)) continue;
            damage(s, Math.round(power * (1f - d / radius * 0.7f)), owner, false);
            push(s, x, z);
            if (s == player) noteHurt(x, z);
        }
    }

    /** Aplica daño y, si mata, reparte puntos, rachas y experiencia. */
    public void damage(Soldier victim, int amount, Soldier attacker, boolean head) {
        if (!victim.alive() || victim.protection > 0) return;
        victim.health = Math.max(0, victim.health - amount);
        victim.hitFlash = 0.12f;
        victim.sinceHurt = 0;
        victim.flinch = 1f;
        push(victim, attacker.x, attacker.z);
        if (victim == player) {
            hurtFlash = 0.35f;
            if (attacker != player) noteHurt(attacker.x, attacker.z);
            sounds.push(SoundQueue.HURT, 0.6f);
        } else {
            for (BotBrain b : brains) if (b.self == victim) b.alert(attacker.x, attacker.z);
        }
        if (attacker == player && victim != player) {
            hitMarker = 0.15f;
            sounds.push(SoundQueue.HIT, 0.7f);
        }
        if (victim.alive()) return;

        victim.deaths++;
        victim.deathTime = 0;
        victim.respawnTimer = RESPAWN;
        particles.burst(victim.x, victim.y + 1f, victim.z, config.quality.particlesPerImpact * 2,
                0.9f, 0.3f, 0.1f);
        pushFeed(attacker.name + (head ? "  ◎▸  " : "  ▸  ") + victim.name, attacker.team);
        if (victim == player) {
            streak = 0;
            killer = attacker == player ? null : attacker;
            input.clearAim();
        }
        if (attacker == victim) return;
        attacker.kills++;
        if (mode == GameMode.TEAM) teamScore[attacker.team]++;
        else if (mode == GameMode.SOLO) { // marcador: tú contra el mejor rival
            teamScore[0] = player.kills;
            teamScore[1] = leader().kills;
        }
        if (attacker != player) return;

        streak++;
        profile.kills++;
        matchXp += head ? 150 : 100;
        killTime = 1.8f;
        killName = victim.name;
        killHead = head;
        sounds.push(SoundQueue.KILL, 0.8f);
        if (head) sounds.push(SoundQueue.HEADSHOT, 0.8f);
        if (head) announce("TIRO A LA CABEZA");
        if (streak == UAV_STREAK) { uavReady = true; announce("RACHA 3: RADAR LISTO"); sounds.push(SoundQueue.STREAK, 1f); }
        if (streak == STRIKE_STREAK) { strikeReady = true; announce("RACHA 5: ATAQUE AÉREO LISTO"); sounds.push(SoundQueue.STREAK, 1f); }
    }

    private void updateBots(float dt) {
        Difficulty enemySkill = config.difficulty;
        for (int i = 0; i < brains.length; i++) {
            BotBrain brain = brains[i];
            Soldier bot = brain.self;
            if (!bot.alive()) continue;
            if (brain.needsGoal()) chooseGoal(brain, i);
            Difficulty skill = bot.team == Soldier.ENEMY ? enemySkill : Difficulty.NORMAL;
            float stepBefore = bot.walkPhase;
            brain.update(soldiers, skill, dt, action);
            aimAt(bot, action.target, dt);
            if ((int) (bot.walkPhase / Math.PI) != (int) (stepBefore / Math.PI) && bot.moving > 0.3f) {
                float near = (float) Math.hypot(bot.x - player.x, bot.z - player.z);
                if (near < 13f) sounds.push(SoundQueue.STEP, 0.35f * (1f - near / 13f), pan(bot.x, bot.z));
            }
            if (action.grenade && throwGrenade(bot, bot.yaw, 0.15f, 10f)) bot.throwing = 0.5f;
            if (!action.shot) continue;
            Soldier t = action.target;
            bot.reveal = 1.5f;
            bot.protection = 0;
            bot.kick = 1f;
            float pd = (float) Math.hypot(bot.x - player.x, bot.z - player.z);
            sounds.push(SoundQueue.SHOT_FAR, 0.9f / (1f + pd * 0.12f), pan(bot.x, bot.z));
            if (t == player && !action.hit) sounds.push(SoundQueue.WHIZ, 0.7f, pan(bot.x, bot.z));
            float tx = t.x, ty = t.y + t.height * 0.65f, tz = t.z;
            if (!action.hit) { // el fallo pasa visiblemente a un lado
                tx += random.nextBoolean() ? 0.9f : -0.9f;
                ty += 0.4f;
            }
            // La bala sale de la boca de su fusil.
            bot.viewYaw = bot.yaw;
            float sin = (float) Math.sin(bot.yaw), cos = (float) Math.cos(bot.yaw);
            boolean enemy = bot.team == Soldier.ENEMY;
            particles.shot(bot.x + 0.12f * cos - 0.9f * sin, bot.y + 1.26f, bot.z - 0.12f * sin - 0.9f * cos,
                    tx, ty, tz, enemy ? 1f : 0.7f, enemy ? 0.3f : 0.8f, enemy ? 0.2f : 1f, false);
            if (action.hit) damage(t, skill.damage, bot, false);
        }
    }

    /** El bot sube o baja el fusil según la altura de a quién dispara. */
    private void aimAt(Soldier bot, Soldier target, float dt) {
        if (target != null) {
            float d = (float) Math.hypot(target.x - bot.x, target.z - bot.z);
            float pitch = (float) Math.atan2(target.y + target.height * 0.65f - bot.y - 1.26f, Math.max(0.5f, d));
            bot.aimPitch += (pitch - bot.aimPitch) * Math.min(1f, dt * 30);
        } else if (bot.kick <= 0 && bot.sinceHurt > 1f) bot.aimPitch -= bot.aimPitch * Math.min(1f, dt * 1.5f);
    }

    /** Apunta hacia dónde empuja un golpe que viene de (x, z): decide hacia qué lado cae. */
    private static void push(Soldier s, float x, float z) {
        float dx = s.x - x, dz = s.z - z, d = (float) Math.hypot(dx, dz);
        if (d < 0.01f) return;
        s.hitX = dx / d;
        s.hitZ = dz / d;
    }

    private void noteHurt(float x, float z) {
        hurtX[hurtSlot] = x;
        hurtZ[hurtSlot] = z;
        hurtTime[hurtSlot] = 1.4f;
        hurtSlot = (hurtSlot + 1) % hurtTime.length;
    }

    /** Tras el final: el tiempo sigue para las animaciones y caen papelillos si ganaste. */
    private void celebrate(float dt) {
        endTime += dt;
        for (Soldier s : soldiers) {
            s.moving *= Math.max(0, 1 - dt * 8);
            s.moveForward *= Math.max(0, 1 - dt * 8);
            s.moveSide *= Math.max(0, 1 - dt * 8);
        }
        confettiTime -= dt;
        if (winner == Soldier.ALLY && endTime < 4f && confettiTime <= 0 && focus != null) {
            confettiTime = 0.12f;
            particles.confetti(focus.x, 3.4f, focus.z, config.quality.particlesPerImpact);
        }
    }

    private void chooseGoal(BotBrain brain, int index) {
        Soldier bot = brain.self;
        float cx = 0, cz = 0, spread = 2.5f;
        if (mode == GameMode.ZONES) {
            Zone pick = null;
            float best = Float.MAX_VALUE;
            // Si está en una zona que aún no es suya, se queda a terminar la captura.
            for (Zone z : zones) if (z.owner != bot.team && z.contains(bot)) pick = z;
            if (pick != null) best = -1;
            for (Zone z : zones) {
                if (z.owner == bot.team) continue;
                float d = (float) Math.hypot(z.x - bot.x, z.z - bot.z) + random.nextFloat() * 18;
                if (d < best) { best = d; pick = z; }
            }
            if (pick == null) pick = zones[random.nextInt(zones.length)];
            cx = pick.x;
            cz = pick.z;
        } else {
            // Cazar: ir hacia la zona donde anda algún rival.
            Soldier rival = null;
            for (int tries = 0; tries < 10 && rival == null; tries++) {
                Soldier s = soldiers[random.nextInt(soldiers.length)];
                if (s.side != bot.side && s.alive()) rival = s;
            }
            if (rival != null) { cx = rival.x; cz = rival.z; spread = 6f; }
            else spread = 14f;
        }
        for (int tries = 0; tries < 20; tries++) {
            float x = cx + (random.nextFloat() * 2 - 1) * spread;
            float z = cz + (random.nextFloat() * 2 - 1) * spread;
            x = Math.max(-19f, Math.min(19f, x));
            z = Math.max(-19f, Math.min(19f, z));
            if (grid.isFree(x, z)) { brain.setGoal(x, z); return; }
        }
    }

    /** Evita que dos combatientes queden encimados. */
    private void separate(float dt) {
        for (int i = 1; i < soldiers.length; i++) {
            Soldier a = soldiers[i];
            if (!a.alive()) continue;
            for (int j = 0; j < i; j++) {
                Soldier b = soldiers[j];
                if (!b.alive()) continue;
                float dx = a.x - b.x, dz = a.z - b.z, d2 = dx * dx + dz * dz;
                if (d2 >= 0.49f) continue;
                float d = (float) Math.sqrt(d2) + 0.001f;
                a.move(dx / d * dt * 1.5f, dz / d * dt * 1.5f, 0, arena.boxes);
            }
        }
    }

    private void updateZones(float dt) {
        for (int i = 0; i < zones.length; i++) {
            Zone z = zones[i];
            int allies = 0, enemies = 0;
            for (Soldier s : soldiers) {
                if (!z.contains(s)) continue;
                if (s.team == Soldier.ALLY) allies++;
                else enemies++;
            }
            if (z.update(allies, enemies, dt)) {
                String name = String.valueOf((char) ('A' + i));
                announce((z.owner == Soldier.ALLY ? "Zona " + name + " capturada" : "Perdimos la zona " + name));
                sounds.push(SoundQueue.CAPTURE, 0.7f);
                if (z.owner == Soldier.ALLY && z.contains(player)) matchXp += 150;
            }
            if (z.owner >= 0) teamScore[z.owner] += dt * 0.55f;
        }
    }

    private void announce(String text) {
        banner = text;
        bannerTime = 2.2f;
    }

    private void pushFeed(String text, int team) {
        for (int i = FEED - 1; i > 0; i--) {
            feed[i] = feed[i - 1];
            feedTeam[i] = feedTeam[i - 1];
            feedTime[i] = feedTime[i - 1];
        }
        feed[0] = text;
        feedTeam[0] = team;
        feedTime[0] = 5f;
    }

    private void finish() {
        state = GameState.ENDED;
        menu.open(Menu.Page.MAIN);
        for (Bolt b : bolts) b.active = false; // nada se queda congelado en el aire
        for (Grenade g : grenades) g.active = false;
        for (Strike s : strikes) s.active = false;
        int a = (int) teamScore[0], e = (int) teamScore[1];
        winner = a > e ? Soldier.ALLY : e > a ? Soldier.ENEMY : -1;
        endTime = 0;
        focus = star();
        sounds.push(winner == Soldier.ALLY ? SoundQueue.VICTORY : SoundQueue.DEFEAT, 0.9f);
        matchXp += winner == Soldier.ALLY ? 500 : 150;
        profile.xp += matchXp;
        profile.matches++;
        if (winner == Soldier.ALLY) profile.wins++;
        profileDirty = true;
    }

    public boolean onWinningSide(Soldier s) {
        if (mode == GameMode.SOLO) return winner == Soldier.ALLY ? s == player : s != player;
        return s.team == winner;
    }

    /** El protagonista del final: el mejor combatiente en pie del bando ganador. */
    private Soldier star() {
        Soldier best = null;
        for (Soldier s : soldiers) {
            if (!s.alive()) continue;
            if ((winner < 0 || onWinningSide(s)) && (best == null || s.kills > best.kills)) best = s;
        }
        return best != null ? best : player;
    }

    public void pause() {
        if (state != GameState.PLAYING) return;
        state = GameState.PAUSED;
        menu.open(Menu.Page.MAIN);
    }

    public void resume() {
        input.reset();
        state = GameState.PLAYING;
    }

    /** Botón "atrás" del teléfono. */
    public void back() {
        if (state == GameState.PLAYING) pause();
        else if (menu.page != Menu.Page.MAIN) menu.open(Menu.Page.MAIN);
        else if (state == GameState.PAUSED) resume();
        else state = GameState.MENU;
    }
}
