package com.vertex.shooter.combat;

import com.vertex.shooter.physics.Body;
import com.vertex.shooter.physics.Box;

/** Combatiente: el jugador y los bots comparten vida, equipo y zonas de impacto. */
public class Soldier extends Body {
    public static final float STAND = 1.75f, CROUCH = 1.15f;
    public static final int ALLY = 0, ENEMY = 1;

    /** Color y bando para la vista y el HUD: aliado o enemigo del jugador. */
    public int team;
    /** Quién puede herir a quién: solo se atacan los que tienen {@code side} distinto. */
    public int side;
    /** Equipo en los modos por equipos. */
    public final int homeTeam;
    public final String name;
    /** Orientación suavizada con la que se dibuja. */
    public float viewYaw;
    public float yaw, walkPhase, hitFlash, deathTime, respawnTimer, protection, sinceHurt, reveal, regen;
    public int health = 100, maxHealth = 100, kills, deaths;
    /** Para animar: posición anterior y cuánto se está moviendo (0 a 1). */
    public float lastX, lastZ, moving;
    /** Avance y desplazamiento lateral respecto a donde mira, de -1 a 1. */
    public float moveForward, moveSide;
    /** Inclinación al apuntar, retroceso, sacudida al recibir, lanzamiento y tiempo desde que apareció. */
    public float aimPitch, kick, flinch, throwing, age = 10;
    /** Dirección (en el mundo) en la que empujó el último impacto. */
    public float hitX, hitZ;

    public Soldier(int team, String name) {
        super(0.35f, STAND);
        this.team = this.side = this.homeTeam = team;
        this.name = name;
    }

    public void spawn(float px, float pz, float facing, int hp) {
        x = px; y = 0; z = pz; vy = 0;
        lastX = px; lastZ = pz; moving = 0;
        height = STAND;
        yaw = viewYaw = facing;
        walkPhase = hitFlash = deathTime = respawnTimer = reveal = regen = 0;
        sinceHurt = 10;
        moveForward = moveSide = aimPitch = kick = flinch = throwing = age = hitX = hitZ = 0;
        protection = 1.5f;
        health = maxHealth = hp;
    }

    public boolean alive() { return health > 0; }

    public float eyeY() { return y + height - 0.15f; }

    /** Distancia del impacto del rayo, o -1. */
    public float rayHit(float ox, float oy, float oz, float dx, float dy, float dz) {
        if (!alive()) return -1;
        return Box.ray(ox, oy, oz, dx, dy, dz,
                x - radius, y, z - radius, x + radius, y + height, z + radius);
    }

    /** Los 30 cm superiores son la cabeza. */
    public boolean isHead(float hitY) { return hitY > y + height - 0.3f; }
}
