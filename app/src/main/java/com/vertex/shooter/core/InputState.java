package com.vertex.shooter.core;

/** Puente entre el hilo táctil y el hilo del juego. Todos los accesos están sincronizados. */
public final class InputState {
    private float moveX, moveY, lookX, lookY;
    private boolean fire, aim, jump, crouch, reload, swap, grenade, uav, strike;

    public synchronized void setMove(float x, float y) { moveX = x; moveY = y; }
    public synchronized void addLook(float dx, float dy) { lookX += dx; lookY += dy; }
    public synchronized void setFire(boolean down) { fire = down; }
    public synchronized void toggleAim() { aim = !aim; }
    public synchronized void clearAim() { aim = false; }
    public synchronized void pressJump() { jump = true; }
    public synchronized void pressCrouch() { crouch = true; }
    public synchronized void pressReload() { reload = true; }
    public synchronized void pressSwap() { swap = true; }
    public synchronized void pressGrenade() { grenade = true; }
    public synchronized void pressUav() { uav = true; }
    public synchronized void pressStrike() { strike = true; }

    public synchronized void reset() {
        moveX = moveY = lookX = lookY = 0f;
        fire = aim = jump = crouch = reload = swap = grenade = uav = strike = false;
    }

    /** Copia el estado en {@code out} y consume las pulsaciones y el arrastre de cámara. */
    public synchronized void drainInto(Frame out) {
        out.moveX = moveX; out.moveY = moveY; out.lookX = lookX; out.lookY = lookY;
        out.fire = fire; out.aim = aim; out.jump = jump; out.crouch = crouch;
        out.reload = reload; out.swap = swap; out.grenade = grenade; out.uav = uav; out.strike = strike;
        lookX = lookY = 0f;
        jump = crouch = reload = swap = grenade = uav = strike = false;
    }

    /** Entrada de un fotograma; se reutiliza para no asignar memoria. */
    public static final class Frame {
        public float moveX, moveY, lookX, lookY;
        public boolean fire, aim, jump, crouch, reload, swap, grenade, uav, strike;
    }
}
