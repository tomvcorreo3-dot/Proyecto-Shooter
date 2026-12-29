package com.vertex.shooter.player;

import com.vertex.shooter.combat.Soldier;
import com.vertex.shooter.core.InputState;
import com.vertex.shooter.levels.Arena;
import com.vertex.shooter.physics.Box;

/** Jugador en primera persona. yaw = 0 mira hacia -Z. */
public final class Player extends Soldier {
    public static final float SLIDE_TIME = 0.7f;
    private static final float SPEED = 4.5f, SPRINT = 6.8f, AIM_SPEED = 2.4f, CROUCH_SPEED = 2.2f,
            JUMP = 6.3f, MAX_PITCH = 1.45f;
    /** Radianes por cada alto de pantalla arrastrado, con sensibilidad 1. */
    private static final float LOOK = 3.2f;

    public float pitch, slide, stride;
    public boolean crouching, sprinting;
    private float slideX, slideZ;

    public Player() { super(ALLY, "Tú"); }

    @Override
    public void spawn(float px, float pz, float facing, int hp) {
        super.spawn(px, pz, facing, hp);
        pitch = slide = stride = 0;
        crouching = sprinting = false;
    }

    public void update(InputState.Frame in, float dt, float lookScale, float speedScale, Arena arena) {
        yaw -= in.lookX * LOOK * lookScale;
        pitch -= in.lookY * LOOK * lookScale;
        pitch = Math.max(-MAX_PITCH, Math.min(MAX_PITCH, pitch));

        float sin = (float) Math.sin(yaw), cos = (float) Math.cos(yaw);
        float side = in.moveX, fwd = -in.moveY; // en pantalla, arriba es Y negativa

        if (in.crouch) {
            if (sprinting && grounded) { // deslizarse
                slide = SLIDE_TIME;
                slideX = -sin;
                slideZ = -cos;
                crouching = true;
            } else if (crouching) {
                if (canStand(arena)) { crouching = false; slide = 0; }
            } else crouching = true;
        }
        if (in.jump) {
            if (crouching) {
                if (canStand(arena)) { crouching = false; slide = 0; }
            } else if (grounded) vy = JUMP;
        }
        height = crouching ? CROUCH : STAND;
        sprinting = fwd > 0.9f && !crouching && !in.aim && !in.fire;

        float dx, dz;
        if (slide > 0) {
            slide -= dt;
            float speed = 4f + 7f * Math.max(0, slide) / SLIDE_TIME;
            dx = slideX * speed * dt;
            dz = slideZ * speed * dt;
        } else {
            float speed = (crouching ? CROUCH_SPEED : in.aim ? AIM_SPEED : sprinting ? SPRINT : SPEED)
                    * speedScale;
            dx = (side * cos - fwd * sin) * speed * dt;
            dz = (-side * sin - fwd * cos) * speed * dt;
        }
        float ox = x, oz = z;
        move(dx, dz, dt, arena.boxes);
        if (grounded && slide <= 0 && !crouching) stride += (float) Math.hypot(x - ox, z - oz);
    }

    private boolean canStand(Arena arena) {
        float old = height;
        height = STAND;
        boolean free = true;
        for (Box b : arena.boxes) free &= !overlaps(b);
        height = old;
        return free;
    }
}
