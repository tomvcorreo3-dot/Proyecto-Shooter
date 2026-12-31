package com.vertex.shooter.controls;

import com.vertex.shooter.core.InputState;

/** Multitáctil: cada dedo mantiene su función hasta que se levanta. */
public final class TouchController {
    private static final int MAX = 10;
    private enum Role { NONE, STICK, LOOK, FIRE }

    private final Role[] roles = new Role[MAX];
    /** Botón que pulsa cada dedo, para iluminarlo. */
    private final HudLayout.Circle[] held = new HudLayout.Circle[MAX];
    private final float[] lastX = new float[MAX], lastY = new float[MAX];
    private final HudLayout layout;
    private final InputState input;

    /** Desplazamiento del joystick en [-1, 1], para dibujarlo. */
    public float knobX, knobY;
    /** El joystick flota: su centro va donde se apoya el dedo. */
    public float stickX, stickY;
    public boolean stickHeld;
    /** Los botones de racha solo responden cuando se ven. */
    public boolean uavVisible, strikeVisible;

    public TouchController(HudLayout layout, InputState input) {
        this.layout = layout;
        this.input = input;
        releaseAll();
    }

    /** @return true si se pulsó el botón de pausa. */
    public boolean down(int id, float x, float y) {
        if (id < 0 || id >= MAX) return false;
        lastX[id] = x;
        lastY[id] = y;
        roles[id] = Role.NONE;
        held[id] = null;
        if (layout.pause.contains(x, y)) return true;
        if (press(id, layout.fire, x, y) || press(id, layout.fireLeft, x, y)) {
            roles[id] = Role.FIRE;
            input.setFire(true);
        }
        else if (press(id, layout.aim, x, y)) input.toggleAim();
        else if (press(id, layout.jump, x, y)) input.pressJump();
        else if (press(id, layout.crouch, x, y)) input.pressCrouch();
        else if (press(id, layout.reload, x, y)) input.pressReload();
        else if (press(id, layout.swap, x, y)) input.pressSwap();
        else if (press(id, layout.grenade, x, y)) input.pressGrenade();
        else if (uavVisible && press(id, layout.uav, x, y)) input.pressUav();
        else if (strikeVisible && press(id, layout.strike, x, y)) input.pressStrike();
        else if (x < layout.width * 0.4f && y > layout.height * 0.35f && !has(Role.STICK)) {
            roles[id] = Role.STICK;
            // Sobre el joystick dibujado funciona como siempre. Fuera de él, el centro va bajo el
            // dedo (sin salirse de la pantalla): así no hay tirón al empezar a andar.
            float r = layout.stick.r;
            boolean onStick = layout.stick.contains(x, y);
            stickX = onStick ? layout.stick.x : Math.max(layout.left + r, x);
            stickY = onStick ? layout.stick.y : Math.min(layout.bottom - r, y);
            stickHeld = true;
            stick(x, y);
        } else roles[id] = Role.LOOK;
        return false;
    }

    public void move(int id, float x, float y) {
        if (id < 0 || id >= MAX) return;
        if (roles[id] == Role.STICK) stick(x, y);
        else if (roles[id] == Role.LOOK || roles[id] == Role.FIRE) {
            // Se puede arrastrar sobre el botón de disparo para apuntar mientras se dispara.
            input.addLook((x - lastX[id]) / layout.height, (y - lastY[id]) / layout.height);
        }
        lastX[id] = x;
        lastY[id] = y;
    }

    public void up(int id) {
        if (id < 0 || id >= MAX) return;
        Role role = roles[id];
        roles[id] = Role.NONE;
        held[id] = null;
        if (role == Role.STICK) { knobX = knobY = 0; stickHeld = false; input.setMove(0, 0); }
        if (role == Role.FIRE && !has(Role.FIRE)) input.setFire(false);
    }

    public boolean isHeld(HudLayout.Circle button) {
        for (HudLayout.Circle c : held) if (c == button) return true;
        return false;
    }

    public void releaseAll() {
        for (int i = 0; i < MAX; i++) { roles[i] = Role.NONE; held[i] = null; }
        knobX = knobY = 0;
        stickHeld = false;
        input.setMove(0, 0);
        input.setFire(false);
    }

    private boolean press(int id, HudLayout.Circle button, float x, float y) {
        if (!button.contains(x, y)) return false;
        held[id] = button;
        return true;
    }

    private boolean has(Role role) {
        for (Role r : roles) if (r == role) return true;
        return false;
    }

    private void stick(float x, float y) {
        float dx = (x - stickX) / layout.stick.r;
        float dy = (y - stickY) / layout.stick.r;
        float len = (float) Math.sqrt(dx * dx + dy * dy);
        if (len > 1) { dx /= len; dy /= len; len = 1; }
        knobX = dx;
        knobY = dy;
        if (len < 0.12f) input.setMove(0, 0); // zona muerta
        else input.setMove(dx, dy);
    }
}
