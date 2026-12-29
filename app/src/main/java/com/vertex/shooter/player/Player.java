package com.vertex.shooter.player;

import com.vertex.shooter.core.InputState;
import com.vertex.shooter.levels.Arena;
import com.vertex.shooter.physics.Body;

/** Jugador en primera persona. yaw = 0 mira hacia -Z. */
public final class Player extends Body {
    public static final float EYE = 1.6f;
    private static final float SPEED = 4.5f, AIM_SPEED = 2.4f, JUMP = 6.3f, MAX_PITCH = 1.45f;
    /** Radianes por cada ancho de pantalla arrastrado, con sensibilidad 1. */
    private static final float LOOK = 3.2f;

    public float yaw, pitch;
    public int health = 100;

    public Player() { super(0.35f, 1.75f); }

    public void reset(float px, float pz) {
        x = px; y = 0; z = pz; vy = 0;
        yaw = 0; pitch = 0; health = 100;
    }

    public void update(InputState.Frame in, float dt, float sensitivity, Arena arena) {
        float look = LOOK * sensitivity * (in.aim ? 0.55f : 1f);
        yaw -= in.lookX * look;
        pitch -= in.lookY * look;
        pitch = Math.max(-MAX_PITCH, Math.min(MAX_PITCH, pitch));

        float speed = in.aim ? AIM_SPEED : SPEED;
        float sin = (float) Math.sin(yaw), cos = (float) Math.cos(yaw);
        float side = in.moveX, fwd = -in.moveY; // en pantalla, arriba es Y negativa
        float dx = (side * cos - fwd * sin) * speed * dt;
        float dz = (-side * sin - fwd * cos) * speed * dt;
        if (in.jump && grounded) vy = JUMP;
        move(dx, dz, dt, arena.boxes);
    }

    public void damage(int amount) { health = Math.max(0, health - amount); }

    public float eyeY() { return y + EYE; }
}
