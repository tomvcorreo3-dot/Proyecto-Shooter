package com.vertex.shooter.weapons;

/** Arma principal y pistola. */
public final class Arsenal {
    private final Weapon[] weapons = new Weapon[2];
    private int index;
    private boolean triggerHeld;

    public Arsenal() { equip(WeaponType.RIFLE, 1f); }

    public void equip(WeaponType primary, float reloadScale) {
        weapons[0] = new Weapon(primary, reloadScale);
        weapons[1] = new Weapon(WeaponType.PISTOL, reloadScale);
        index = 0;
        triggerHeld = false;
    }

    public Weapon current() { return weapons[index]; }

    /** Al reaparecer: cargadores y reserva llenos, con el arma principal en la mano. */
    public void refill() {
        for (Weapon w : weapons) w.reset();
        index = 0;
        triggerHeld = false;
    }

    public void swap() {
        current().cancelReload();
        index = (index + 1) % weapons.length;
    }

    /**
     * Las semiautomáticas exigen soltar el botón, salvo con disparo automático.
     * @return true si el arma actual disparó.
     */
    public boolean update(float dt, boolean fire, boolean assisted) {
        for (Weapon w : weapons) w.update(dt);
        boolean shot = false;
        if (fire && (current().type.automatic || assisted || !triggerHeld)) shot = current().tryFire();
        triggerHeld = fire;
        return shot;
    }
}
