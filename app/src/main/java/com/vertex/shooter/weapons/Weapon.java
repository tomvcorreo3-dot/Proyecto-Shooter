package com.vertex.shooter.weapons;

/** Arma de impacto instantáneo (hitscan) con cargador y reserva. */
public final class Weapon {
    public final WeaponType type;
    private final float reloadTime;

    public int ammo, reserve;
    private float cooldown, reloading;

    public Weapon(WeaponType type, float reloadScale) {
        this.type = type;
        this.reloadTime = type.reloadTime * reloadScale;
        reset();
    }

    public void reset() { ammo = type.magSize; reserve = type.reserve; cooldown = reloading = 0; }

    public void update(float dt) {
        cooldown = Math.max(0, cooldown - dt);
        if (reloading > 0) {
            reloading -= dt;
            if (reloading <= 0) {
                int n = Math.min(type.magSize - ammo, reserve);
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
        cooldown = type.interval;
        return true;
    }

    public void startReload() {
        if (reloading <= 0 && ammo < type.magSize && reserve > 0) reloading = reloadTime;
    }

    public void cancelReload() { reloading = 0; }

    /** Avance de la recarga de 0 a 1, o 0 si no está recargando. */
    public float reloadProgress() { return reloading > 0 ? 1f - reloading / reloadTime : 0f; }

    public boolean isReloading() { return reloading > 0; }
}
