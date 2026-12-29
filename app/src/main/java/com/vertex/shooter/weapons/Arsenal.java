package com.vertex.shooter.weapons;

/** Armas del jugador y cambio entre ellas. */
public final class Arsenal {
    private final Weapon[] weapons = {
            new Weapon("Fusil", 30, 120, 14, 0.11f, 1.8f, 0.025f, true),
            new Weapon("Pistola", 12, 60, 28, 0.28f, 1.1f, 0.010f, false),
    };
    private int index;
    private boolean triggerHeld;

    public Weapon current() { return weapons[index]; }
    public int index() { return index; }

    public void reset() {
        for (Weapon w : weapons) w.reset();
        index = 0;
        triggerHeld = false;
    }

    public void swap() {
        current().cancelReload();
        index = (index + 1) % weapons.length;
    }

    /** @return true si el arma actual disparó. Las semiautomáticas exigen soltar el botón. */
    public boolean update(float dt, boolean fire) {
        for (Weapon w : weapons) w.update(dt);
        boolean shot = false;
        if (fire && (current().automatic || !triggerHeld)) shot = current().tryFire();
        triggerHeld = fire;
        return shot;
    }
}
