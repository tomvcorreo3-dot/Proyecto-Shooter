package com.vertex.shooter.core;

import com.vertex.shooter.optimization.QualityProfile;
import com.vertex.shooter.systems.Difficulty;

/** Ajustes elegidos en el menú. Solo se modifica desde el hilo del juego. */
public final class GameConfig {
    public QualityProfile quality = QualityProfile.BALANCED;
    public Difficulty difficulty = Difficulty.NORMAL;
    /** Multiplicador de la cámara. */
    public float sensitivity = 1.0f;
    /** 30, 60 o 0 (sin límite: refresco de la pantalla). */
    public int fpsCap = 60;
    public boolean showMonitor = true;
}
