package com.vertex.shooter.weapons;

public enum Perk {
    NONE("Ninguna", 1),
    LIGHT("Ligero (+velocidad)", 1),
    ARMOR("Blindaje (+vida)", 3),
    HANDS("Manos rápidas", 5);

    public final String label;
    public final int unlockLevel;

    Perk(String label, int unlock) {
        this.label = label;
        this.unlockLevel = unlock;
    }
}
