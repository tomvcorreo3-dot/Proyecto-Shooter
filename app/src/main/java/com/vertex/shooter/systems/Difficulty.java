package com.vertex.shooter.systems;

public enum Difficulty {
    //      nombre     daño  precisión  reacción(s) velocidad
    EASY("Fácil",        7,   0.28f,     0.90f,      2.8f),
    NORMAL("Normal",    11,   0.45f,     0.55f,      3.5f),
    HARD("Difícil",     15,   0.62f,     0.30f,      4.2f);

    public final String label;
    public final int damage;
    public final float accuracy, reaction, speed;

    Difficulty(String label, int damage, float accuracy, float reaction, float speed) {
        this.label = label;
        this.damage = damage;
        this.accuracy = accuracy;
        this.reaction = reaction;
        this.speed = speed;
    }
}
