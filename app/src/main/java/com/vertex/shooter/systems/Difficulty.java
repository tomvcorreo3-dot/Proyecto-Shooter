package com.vertex.shooter.systems;

public enum Difficulty {
    //      nombre     vida  daño  precisión  reacción(s) velocidad
    EASY("Fácil",      100,    6,   0.30f,     0.90f,      2.2f),
    NORMAL("Normal",   160,    9,   0.48f,     0.55f,      3.0f),
    HARD("Difícil",    240,   13,   0.65f,     0.30f,      3.7f);

    public final String label;
    public final int enemyHealth, enemyDamage;
    public final float accuracy, reaction, speed;

    Difficulty(String label, int health, int damage, float accuracy, float reaction, float speed) {
        this.label = label;
        this.enemyHealth = health;
        this.enemyDamage = damage;
        this.accuracy = accuracy;
        this.reaction = reaction;
        this.speed = speed;
    }
}
