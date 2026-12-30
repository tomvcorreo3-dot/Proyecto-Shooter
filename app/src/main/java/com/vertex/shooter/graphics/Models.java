package com.vertex.shooter.graphics;

import static com.vertex.shooter.graphics.Textures.*;

import com.vertex.shooter.weapons.WeaponType;

/** Modelos móviles. Los personajes miran hacia -Z y cada pieza tiene el origen en su articulación. */
public final class Models {
    private static final int SKIN = 0xD9A57C, BOOT = 0x2A241F, VEST = 0x3B4233, GLOVE = 0x26282B,
            STEEL = 0x2B2E33, DARK = 0x17181B, POLY = 0x3A3D42, TAN = 0xA8895E;

    private Models() {}

    private static Mesh cloth(Mesh m) { return m.texture(CAMO, 2.2f).color(1, 1, 1).tint(1); }

    private static Mesh gear(Mesh m, int color) { return m.texture(SANDBAG, 3).color(color).tint(0); }

    private static Mesh plain(Mesh m, int color) { return m.texture(FLAT, 1).color(color).tint(0); }

    private static Mesh metal(Mesh m, int color) { return m.texture(METAL, 4).color(color).tint(0); }

    public static Mesh cube() { return plain(new Mesh(), 0xFFFFFF).tint(1).box(0, 0, 0, 1, 1, 1); }

    public static Mesh sphere() { return plain(new Mesh(), 0xFFFFFF).tint(1).sphere(0, 0, 0, 0.5f, 0.5f, 0.5f, 6, 10); }

    /** Disco plano para sombras de contacto. */
    public static Mesh disc() {
        Mesh m = plain(new Mesh(), 0xFFFFFF).tint(1);
        float[][] p = new float[16][];
        for (int i = 0; i < 16; i++) {
            double a = i * Math.PI / 8;
            p[i] = new float[]{(float) Math.cos(a) * 0.5f, 0, (float) Math.sin(a) * 0.5f};
        }
        m.poly(p, 0, -1, 0);
        return m;
    }

    /** Destello del cañón: estrella de tres láminas. */
    public static Mesh flash() {
        Mesh m = plain(new Mesh(), 0xFFFFFF).tint(1);
        for (int i = 0; i < 3; i++) {
            float length = i == 0 ? 1f : 0.7f;
            m.push().rotate(0, 0, i * 60).tube(length / 4, 0, 0, 0.07f, 0f, length / 2, 0, 4)
                    .tube(-length / 4, 0, 0, 0f, 0.07f, length / 2, 0, 4).pop();
        }
        m.sphere(0, 0, -0.1f, 0.16f, 0.16f, 0.34f, 5, 8);
        return m;
    }

    public static Mesh head() {
        Mesh m = new Mesh();
        plain(m, SKIN).cylinder(0, 0.02f, 0, 0.065f, 0.1f, 1, 8).chamfer(0, 0.17f, 0, 0.23f, 0.24f, 0.24f, 0.07f);
        plain(m, DARK).box(-0.05f, 0.18f, -0.122f, 0.04f, 0.022f, 0.008f).box(0.05f, 0.18f, -0.122f, 0.04f, 0.022f, 0.008f);
        gear(m, 0x50483A).chamfer(0, 0.1f, -0.085f, 0.2f, 0.09f, 0.1f, 0.03f); // braga
        cloth(m).sphere(0, 0.245f, 0.008f, 0.155f, 0.115f, 0.165f, 6, 12).cylinder(0, 0.232f, 0.008f, 0.168f, 0.035f, 1, 12);
        plain(m, 0x35D0FF).emissive(0.35f).chamfer(0, 0.262f, -0.152f, 0.17f, 0.05f, 0.025f, 0.012f).emissive(0);
        metal(m, DARK).box(-0.145f, 0.15f, 0.01f, 0.04f, 0.1f, 0.08f).box(0.145f, 0.15f, 0.01f, 0.04f, 0.1f, 0.08f);
        return m;
    }

    public static Mesh torso() {
        Mesh m = new Mesh();
        cloth(m).chamfer(0, 0.33f, 0, 0.46f, 0.56f, 0.26f, 0.08f);
        gear(m, VEST).chamfer(0, 0.34f, -0.02f, 0.40f, 0.40f, 0.30f, 0.05f);
        for (int i = -1; i <= 1; i++) gear(m, 0x2F352A).chamfer(i * 0.12f, 0.24f, -0.19f, 0.1f, 0.14f, 0.06f, 0.015f);
        gear(m, 0x4A5140).chamfer(0, 0.34f, 0.2f, 0.34f, 0.40f, 0.16f, 0.05f); // mochila
        gear(m, 0x6A6048).cylinder(0, 0.58f, 0.21f, 0.07f, 0.34f, 0, 8);
        cloth(m).emissive(0.25f).box(-0.11f, 0.47f, -0.175f, 0.12f, 0.06f, 0.012f).emissive(0); // parche del equipo
        gear(m, DARK).chamfer(0, 0.06f, 0, 0.44f, 0.10f, 0.28f, 0.02f); // cinturón
        metal(m, 0x8A8F96).box(0, 0.06f, -0.145f, 0.08f, 0.06f, 0.015f);
        return m;
    }

    public static Mesh hips() {
        Mesh m = new Mesh();
        cloth(m).chamfer(0, -0.04f, 0, 0.38f, 0.18f, 0.24f, 0.05f);
        gear(m, VEST).chamfer(0.21f, -0.08f, 0, 0.07f, 0.18f, 0.14f, 0.02f);
        return m;
    }

    public static Mesh thigh() {
        Mesh m = new Mesh();
        cloth(m).tube(0, -0.22f, 0, 0.082f, 0.105f, 0.44f, 1, 9);
        gear(m, 0x2F352A).chamfer(0, -0.42f, -0.075f, 0.13f, 0.13f, 0.07f, 0.03f); // rodillera
        return m;
    }

    public static Mesh shin() {
        Mesh m = new Mesh();
        cloth(m).tube(0, -0.17f, 0, 0.068f, 0.084f, 0.34f, 1, 9);
        plain(m, BOOT).cylinder(0, -0.36f, 0, 0.082f, 0.12f, 1, 9).chamfer(0, -0.42f, -0.045f, 0.15f, 0.1f, 0.27f, 0.04f);
        plain(m, DARK).box(0, -0.465f, -0.045f, 0.16f, 0.025f, 0.28f);
        return m;
    }

    public static Mesh upperArm() {
        Mesh m = new Mesh();
        cloth(m).sphere(0, 0, 0, 0.095f, 0.095f, 0.095f, 5, 8).tube(0, -0.14f, 0, 0.058f, 0.075f, 0.28f, 1, 8);
        return m;
    }

    public static Mesh forearm() {
        Mesh m = new Mesh();
        cloth(m).tube(0, -0.11f, 0, 0.048f, 0.062f, 0.22f, 1, 8);
        plain(m, GLOVE).chamfer(0, -0.27f, 0, 0.09f, 0.11f, 0.1f, 0.03f);
        return m;
    }

    /** Brazo en primera persona: la mano está en el origen y la manga baja hacia atrás. */
    public static Mesh viewArm() {
        Mesh m = new Mesh();
        plain(m, GLOVE).chamfer(0, 0, 0, 0.07f, 0.075f, 0.09f, 0.025f).chamfer(0.028f, 0.028f, -0.035f, 0.03f, 0.03f, 0.08f, 0.012f);
        plain(m, SKIN).cylinder(0, -0.005f, 0.065f, 0.033f, 0.06f, 2, 10);
        cloth(m).tube(0, -0.01f, 0.27f, 0.042f, 0.062f, 0.36f, 2, 10);
        return m;
    }

    public static Mesh magazine() {
        Mesh m = new Mesh();
        metal(m, POLY).chamfer(0, -0.07f, 0, 0.034f, 0.14f, 0.06f, 0.008f);
        return m;
    }

    public static Mesh grenade() {
        Mesh m = new Mesh();
        metal(m, 0x4C5E36).sphere(0, 0, 0, 0.1f, 0.12f, 0.1f, 6, 10);
        metal(m, DARK).cylinder(0, 0.13f, 0, 0.035f, 0.05f, 1, 8).box(0.04f, 0.12f, 0, 0.09f, 0.02f, 0.025f);
        plain(m, 0xFF5030).emissive(1).cylinder(0, 0, 0, 0.104f, 0.018f, 1, 12).emissive(0);
        return m;
    }

    public static Mesh bomb() {
        Mesh m = new Mesh();
        metal(m, 0x596068).cylinder(0, 0, 0, 0.16f, 0.6f, 1, 10).tube(0, -0.42f, 0, 0.02f, 0.16f, 0.24f, 1, 10);
        plain(m, 0xE8B020).cylinder(0, -0.15f, 0, 0.165f, 0.07f, 1, 10);
        metal(m, DARK).box(0, 0.38f, 0, 0.42f, 0.2f, 0.03f).box(0, 0.38f, 0, 0.03f, 0.2f, 0.42f);
        return m;
    }

    /** Armas con el origen en la empuñadura y el cañón hacia -Z. El cargador va aparte. */
    public static Mesh weapon(WeaponType type) {
        Mesh m = new Mesh();
        switch (type) {
            case RIFLE:
                metal(m, STEEL).chamfer(0, 0.045f, -0.06f, 0.052f, 0.085f, 0.30f, 0.012f);
                metal(m, TAN).chamfer(0, 0.04f, -0.29f, 0.056f, 0.066f, 0.18f, 0.016f); // guardamanos
                for (int i = 0; i < 4; i++) metal(m, DARK).box(0, 0.04f, -0.23f - i * 0.04f, 0.06f, 0.03f, 0.014f);
                metal(m, DARK).cylinder(0, 0.05f, -0.45f, 0.013f, 0.16f, 2, 8).cylinder(0, 0.05f, -0.54f, 0.022f, 0.05f, 2, 8);
                metal(m, DARK).box(0, 0.094f, -0.08f, 0.03f, 0.014f, 0.30f);
                grip(m, TAN);
                metal(m, TAN).chamfer(0, 0.022f, 0.16f, 0.048f, 0.095f, 0.14f, 0.018f); // culata
                plain(m, DARK).box(0, 0.02f, 0.238f, 0.052f, 0.11f, 0.02f);
                sight(m, -0.06f, 0.1f);
                break;
            case SMG:
                metal(m, STEEL).chamfer(0, 0.045f, -0.05f, 0.056f, 0.09f, 0.24f, 0.02f);
                metal(m, DARK).cylinder(0, 0.05f, -0.24f, 0.028f, 0.14f, 2, 10).cylinder(0, 0.05f, -0.33f, 0.014f, 0.05f, 2, 8);
                metal(m, 0x6E7681).box(0, 0.096f, -0.06f, 0.026f, 0.012f, 0.22f).box(0, 0.05f, -0.24f, 0.062f, 0.008f, 0.1f);
                grip(m, POLY);
                metal(m, DARK).box(0.02f, 0.06f, 0.14f, 0.008f, 0.014f, 0.15f).box(-0.02f, 0.06f, 0.14f, 0.008f, 0.014f, 0.15f)
                        .box(0, 0.04f, 0.215f, 0.052f, 0.09f, 0.016f);
                sight(m, -0.05f, 0.102f);
                break;
            case SHOTGUN:
                metal(m, STEEL).chamfer(0, 0.04f, -0.02f, 0.06f, 0.085f, 0.2f, 0.018f);
                metal(m, DARK).cylinder(0, 0.062f, -0.32f, 0.022f, 0.44f, 2, 10).cylinder(0, 0.022f, -0.28f, 0.019f, 0.36f, 2, 10);
                m.texture(WOOD, 6).color(1, 1, 1).chamfer(0, 0.022f, -0.28f, 0.066f, 0.052f, 0.16f, 0.022f);
                m.chamfer(0, 0.005f, 0.17f, 0.05f, 0.1f, 0.19f, 0.022f);
                m.push().translate(0, -0.055f, 0.03f).rotate(-20, 0, 0).chamfer(0, 0, 0, 0.038f, 0.11f, 0.05f, 0.014f).pop();
                metal(m, 0xC9A24B).box(0, 0.09f, -0.53f, 0.008f, 0.012f, 0.008f);
                break;
            case SNIPER:
                metal(m, 0x4B5540).chamfer(0, 0.035f, -0.04f, 0.056f, 0.085f, 0.34f, 0.016f);
                metal(m, DARK).cylinder(0, 0.048f, -0.42f, 0.014f, 0.42f, 2, 8).chamfer(0, 0.048f, -0.65f, 0.045f, 0.032f, 0.06f, 0.008f);
                metal(m, DARK).cylinder(0, 0.135f, -0.06f, 0.028f, 0.24f, 2, 12).cylinder(0, 0.135f, -0.2f, 0.042f, 0.07f, 2, 12)
                        .cylinder(0, 0.135f, 0.07f, 0.036f, 0.05f, 2, 12).box(0, 0.09f, -0.12f, 0.02f, 0.04f, 0.025f)
                        .box(0, 0.09f, 0, 0.02f, 0.04f, 0.025f);
                plain(m, 0x58C8FF).emissive(0.6f).cylinder(0, 0.135f, -0.237f, 0.033f, 0.004f, 2, 12).emissive(0);
                grip(m, 0x4B5540);
                metal(m, 0x4B5540).chamfer(0, 0.012f, 0.19f, 0.05f, 0.11f, 0.17f, 0.022f);
                metal(m, STEEL).cylinder(0.05f, 0.05f, 0.04f, 0.009f, 0.06f, 0, 6).sphere(0.085f, 0.05f, 0.04f, 0.017f, 0.017f, 0.017f, 4, 8);
                break;
            default: // pistola
                metal(m, STEEL).chamfer(0, 0.052f, -0.045f, 0.036f, 0.05f, 0.2f, 0.01f);
                metal(m, DARK).chamfer(0, 0.018f, -0.035f, 0.032f, 0.028f, 0.16f, 0.006f);
                metal(m, DARK).cylinder(0, 0.052f, -0.152f, 0.011f, 0.02f, 2, 8);
                for (int i = 0; i < 4; i++) metal(m, DARK).box(0, 0.056f, 0.015f + i * 0.011f, 0.04f, 0.036f, 0.004f);
                grip(m, TAN);
                plain(m, 0x50FF90).emissive(1).box(0, 0.083f, -0.13f, 0.007f, 0.01f, 0.007f)
                        .box(-0.01f, 0.083f, 0.045f, 0.006f, 0.01f, 0.006f).box(0.01f, 0.083f, 0.045f, 0.006f, 0.01f, 0.006f)
                        .emissive(0);
        }
        return m;
    }

    private static void grip(Mesh m, int color) {
        metal(m, color).push().translate(0, -0.05f, 0.025f).rotate(-16, 0, 0)
                .chamfer(0, 0, 0, 0.034f, 0.11f, 0.05f, 0.012f).pop();
        metal(m, DARK).box(0, -0.018f, -0.035f, 0.012f, 0.006f, 0.07f).box(0, 0.0f, -0.07f, 0.012f, 0.04f, 0.008f)
                .box(0, -0.002f, -0.022f, 0.006f, 0.03f, 0.008f);
    }

    /** Mira de punto: aro abierto con un punto luminoso centrado en (0, y+0.028). */
    private static void sight(Mesh m, float z, float y) {
        metal(m, DARK).box(0, y + 0.004f, z, 0.04f, 0.01f, 0.06f).box(-0.022f, y + 0.03f, z, 0.007f, 0.05f, 0.012f)
                .box(0.022f, y + 0.03f, z, 0.007f, 0.05f, 0.012f).box(0, y + 0.057f, z, 0.051f, 0.007f, 0.012f);
        plain(m, 0xFF3030).emissive(1).box(0, y + 0.03f, z, 0.005f, 0.005f, 0.002f).emissive(0);
    }
}
