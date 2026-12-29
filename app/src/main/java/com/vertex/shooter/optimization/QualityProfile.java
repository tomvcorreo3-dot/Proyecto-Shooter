package com.vertex.shooter.optimization;

public enum QualityProfile {
    //   nombre              escala render, partículas, niebla, especular, sombras simples
    LOW("Bajo",                   0.55f,          3,      false,   false,     false),
    BALANCED("Equilibrado",       0.75f,          6,      true,    true,      true),
    HIGH("Alto",                  1.00f,         12,      true,    true,      true);

    public final String label;
    public final float renderScale;
    public final int particlesPerImpact;
    public final boolean fog, specular, blobShadows;

    QualityProfile(String label, float scale, int particles, boolean fog, boolean specular, boolean shadows) {
        this.label = label;
        this.renderScale = scale;
        this.particlesPerImpact = particles;
        this.fog = fog;
        this.specular = specular;
        this.blobShadows = shadows;
    }
}
