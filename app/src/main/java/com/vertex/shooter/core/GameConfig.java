package com.vertex.shooter.core;

import com.vertex.shooter.optimization.QualityProfile;
import com.vertex.shooter.systems.Difficulty;
import com.vertex.shooter.systems.GameMode;
import com.vertex.shooter.weapons.Perk;
import com.vertex.shooter.weapons.WeaponType;

/** Ajustes y equipamiento elegidos en el menú. Solo se modifica desde el hilo del juego. */
public final class GameConfig {
    public QualityProfile quality = QualityProfile.BALANCED;
    public Difficulty difficulty = Difficulty.NORMAL;
    public GameMode mode = GameMode.TEAM;
    public WeaponType primary = WeaponType.WINGS;
    public Perk perk = Perk.NONE;
    /** Multiplicador de la cámara. */
    public float sensitivity = 1.0f;
    /** 30, 60 o 0 (sin límite: refresco de la pantalla). */
    public int fpsCap = 60;
    /** Dispara solo cuando la mira está sobre un enemigo. */
    public boolean autoFire = false;
    public boolean sound = true;
    public boolean showMonitor = false;
}
