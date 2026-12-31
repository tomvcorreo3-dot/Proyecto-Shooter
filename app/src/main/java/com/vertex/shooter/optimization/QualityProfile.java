package com.vertex.shooter.optimization;

public enum QualityProfile {
    //   nombre              escala render, partículas, niebla, brillos, sombras, sombras móviles (px)
    LOW("Bajo",                   0.60f,          3,      false,   false,  false,      0),
    BALANCED("Equilibrado",       0.85f,          6,      true,    true,   true,    1024),
    HIGH("Alto",                  1.00f,         10,      true,    true,   true,    1536);

    public final String label;
    public final float renderScale;
    public final int particlesPerImpact;
    public final boolean fog, specular, shadows;
    /** Lado del mapa de sombras de los combatientes, o 0 para no calcularlas. */
    public final int dynamicShadow;

    QualityProfile(String label, float scale, int particles, boolean fog, boolean specular, boolean shadows,
                   int dynamicShadow) {
        this.dynamicShadow = dynamicShadow;
        this.label = label;
        this.renderScale = scale;
        this.particlesPerImpact = particles;
        this.fog = fog;
        this.specular = specular;
        this.shadows = shadows;
    }
}
