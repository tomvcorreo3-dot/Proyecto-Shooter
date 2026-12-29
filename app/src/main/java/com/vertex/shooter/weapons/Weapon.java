package com.vertex.shooter.weapons;

/** Arma de impacto instantáneo (hitscan) con cargador y reserva. */
public final class Weapon {
    public final String name;
    public final int magSize, damage, reserveStart;
    public final float interval, reloadTime, spread;
    public final boolean automatic;

    public int ammo, reserve;
    private float cooldown, reloading;

    public Weapon(String name, int magSize, int reserve, int damage, float interval,
                  float reloadTime, float spread, boolean automatic) {
        this.name = name;
        this.magSize = magSize;
        this.reserveStart = reserve;
        this.damage = damage;
        this.interval = interval;
        this.reloadTime = reloadTime;
        this.spread = spread;
        this.automatic = automatic;
        reset();
    }

    public void reset() { ammo = magSize; reserve = reserveStart; cooldown = reloading = 0; }

    public void update(float dt) {
        cooldown = Math.max(0, cooldown - dt);
        if (reloading > 0) {
            reloading -= dt;
            if (reloading <= 0) {
                int n = Math.min(magSize - ammo, reserve);
                ammo += n;
                reserve -= n;
                reloading = 0;
            }
        }
    }

    /** @return true si salió un disparo en esta llamada. */
    public boolean tryFire() {
        if (cooldown > 0 || reloading > 0) return false;
        if (ammo == 0) { startReload(); return false; }
        ammo--;
        cooldown = interval;
        return true;
    }

    public void startReload() {
        if (reloading <= 0 && ammo < magSize && reserve > 0) reloading = reloadTime;
    }

    public void cancelReload() { reloading = 0; }

    public boolean isReloading() { return reloading > 0; }
}
