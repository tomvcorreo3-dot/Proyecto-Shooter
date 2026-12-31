package com.vertex.shooter.systems;

public enum GameMode {
    TEAM("Duelo por equipos", 30),
    ZONES("Capturar zonas", 150),
    /** Todos contra todos. Va al final para no mover los guardados. */
    SOLO("Solo contra todos", 15);

    public final String label;
    public final int scoreLimit;

    GameMode(String label, int limit) {
        this.label = label;
        this.scoreLimit = limit;
    }
}
