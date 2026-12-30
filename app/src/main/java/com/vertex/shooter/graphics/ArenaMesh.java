package com.vertex.shooter.graphics;

import static com.vertex.shooter.graphics.Textures.*;

import com.vertex.shooter.levels.Arena;
import com.vertex.shooter.physics.Box;
import java.util.Random;

/** Escenario estático: suelo, cada caja de colisión con su diseño y el paisaje exterior. */
public final class ArenaMesh {
    private ArenaMesh() {}

    public static Mesh build(Arena arena) {
        Mesh m = new Mesh();
        ground(m);
        int n = 0;
        for (Box b : arena.boxes) {
            float sx = b.maxX - b.minX, sy = b.maxY - b.minY, sz = b.maxZ - b.minZ;
            float cx = b.minX + sx / 2, cz = b.minZ + sz / 2;
            switch (b.kind) {
                case Box.BOUNDARY: boundary(m, cx, cz, sx, sy, sz); break;
                case Box.BRICK: brick(m, cx, cz, sx, sy, sz); break;
                case Box.PILLAR: pillar(m, cx, cz, sx, sy, sz); break;
                case Box.SANDBAGS: sandbags(m, cx, cz, sx, sy, sz); break;
                case Box.CRATE: crate(m, cx, cz, sx, sy, sz, n++); break;
                case Box.CONTAINER: container(m, cx, cz, sx, sy, sz, cx < 0); break;
                default: barrel(m, cx, cz, sx / 2, sy, cx * cz > 0);
            }
        }
        outside(m);
        return m;
    }

    private static void flat(Mesh m, float x0, float z0, float x1, float z1, float y) {
        m.poly(new float[][]{{x0, y, z0}, {x1, y, z0}, {x1, y, z1}, {x0, y, z1}},
                (x0 + x1) / 2, y - 1, (z0 + z1) / 2);
    }

    private static void ground(Mesh m) {
        m.texture(GROUND, 0.25f).color(0.80f, 0.77f, 0.70f);
        flat(m, -21, -21, 21, 21, 0);
        m.texture(ASPHALT, 0.2f).color(0.85f, 0.80f, 0.70f);
        flat(m, -90, -90, 90, -21, -0.02f);
        flat(m, -90, 21, 90, 90, -0.02f);
        flat(m, -90, -21, -21, 21, -0.02f);
        flat(m, 21, -21, 90, 21, -0.02f);
        // Calle central y marcas pintadas
        m.texture(ASPHALT, 0.5f).color(0.72f, 0.72f, 0.74f);
        flat(m, -20, -2.6f, 20, 2.6f, 0.004f);
        m.texture(FLAT, 1).color(0.90f, 0.75f, 0.18f);
        for (float x = -19; x < 19; x += 2.4f) flat(m, x, -0.08f, x + 1.3f, 0.08f, 0.008f);
        m.color(0.85f, 0.85f, 0.82f);
        flat(m, -20, -2.75f, 20, -2.6f, 0.008f);
        flat(m, -20, 2.6f, 20, 2.75f, 0.008f);
        for (int s = -1; s <= 1; s += 2) {
            m.color(s > 0 ? 0x2F74D0 : 0xC23A32);
            flat(m, -8, s * 15.2f - 0.12f, 8, s * 15.2f + 0.12f, 0.008f);
            for (int i = -1; i <= 1; i += 2) flat(m, i * 8 - 0.12f, Math.min(s * 15.2f, s * 19.8f), i * 8 + 0.12f,
                    Math.max(s * 15.2f, s * 19.8f), 0.008f);
        }
    }

    private static void boundary(Mesh m, float cx, float cz, float sx, float sy, float sz) {
        boolean alongX = sx > sz;
        m.texture(CONCRETE, 0.4f).color(0.74f, 0.71f, 0.66f).box(cx, sy / 2, cz, sx, sy, sz);
        m.color(0.55f, 0.53f, 0.50f).chamfer(cx, sy + 0.1f, cz, sx + 0.2f, 0.2f, sz + 0.2f, 0.05f);
        float inner = alongX ? (cz > 0 ? cz - sz / 2 : cz + sz / 2) : (cx > 0 ? cx - sx / 2 : cx + sx / 2);
        float dir = alongX ? (cz > 0 ? -1 : 1) : (cx > 0 ? -1 : 1);
        float length = alongX ? sx - 2 : sz;
        float face = inner + dir * 0.06f;
        // Zócalo de franjas y contrafuertes
        m.texture(HAZARD, 1.2f).color(1, 1, 1);
        if (alongX) m.box(cx, 0.18f, face, length, 0.36f, 0.12f);
        else m.box(face, 0.18f, cz, 0.12f, 0.36f, length);
        for (float o = -length / 2 + 2.5f; o < length / 2; o += 5f) {
            m.texture(CONCRETE, 0.6f).color(0.60f, 0.58f, 0.54f);
            if (alongX) m.chamfer(cx + o, sy / 2, inner + dir * 0.14f, 0.5f, sy, 0.28f, 0.06f);
            else m.chamfer(inner + dir * 0.14f, sy / 2, cz + o, 0.28f, sy, 0.5f, 0.06f);
            // Poste de la alambrada
            m.texture(METAL, 2).color(0.30f, 0.31f, 0.33f);
            if (alongX) m.box(cx + o, sy + 0.55f, cz, 0.08f, 0.7f, 0.08f);
            else m.box(cx, sy + 0.55f, cz + o, 0.08f, 0.7f, 0.08f);
        }
        m.texture(METAL, 2).color(0.45f, 0.46f, 0.48f);
        for (float y = sy + 0.45f; y < sy + 0.9f; y += 0.2f) {
            if (alongX) m.box(cx, y, cz, length, 0.025f, 0.025f);
            else m.box(cx, y, cz, 0.025f, 0.025f, length);
        }
        if (!alongX) return;
        // Estandartes de cada equipo en las bases
        for (int i = -1; i <= 1; i++) {
            m.texture(CAMO, 0.8f).color(cz > 0 ? 0x2F74D0 : 0xC23A32);
            m.box(i * 9f, 2.55f, inner + dir * 0.05f, 2.2f, 1.7f, 0.05f);
            m.texture(FLAT, 1).color(0.95f, 0.95f, 0.92f);
            m.push().translate(i * 9f, 2.6f, inner + dir * 0.09f).rotate(0, 0, 45)
                    .box(0, 0, 0, 0.55f, 0.55f, 0.02f).pop();
            m.texture(METAL, 2).color(0.25f, 0.25f, 0.27f)
                    .cylinder(i * 9f, 3.45f, inner + dir * 0.1f, 0.05f, 2.5f, 0, 8);
        }
    }

    private static void brick(Mesh m, float cx, float cz, float sx, float sy, float sz) {
        m.texture(BRICK, 0.8f).color(0.95f, 0.90f, 0.86f).box(cx, (sy - 0.18f) / 2, cz, sx - 0.06f, sy - 0.18f, sz - 0.06f);
        m.texture(CONCRETE, 1).color(0.72f, 0.69f, 0.64f).chamfer(cx, sy - 0.09f, cz, sx, 0.18f, sz, 0.04f);
        m.color(0.55f, 0.52f, 0.48f).chamfer(cx, 0.12f, cz, sx, 0.24f, sz, 0.04f);
    }

    private static void pillar(Mesh m, float cx, float cz, float sx, float sy, float sz) {
        m.texture(CONCRETE, 0.7f).color(0.78f, 0.76f, 0.72f)
                .chamfer(cx, sy / 2, cz, sx - 0.12f, sy - 0.1f, sz - 0.12f, 0.12f);
        m.color(0.52f, 0.50f, 0.47f).chamfer(cx, 0.2f, cz, sx, 0.4f, sz, 0.06f);
        m.chamfer(cx, sy - 0.14f, cz, sx, 0.28f, sz, 0.06f);
        m.texture(HAZARD, 1.5f).color(1, 1, 1).box(cx, 1.15f, cz, sx - 0.08f, 0.3f, sz - 0.08f);
        m.texture(FLAT, 1).color(1f, 0.86f, 0.55f).emissive(1);
        for (int i = -1; i <= 1; i += 2) {
            m.box(cx, sy - 0.45f, cz + i * (sz / 2 - 0.05f), 0.35f, 0.14f, 0.04f);
        }
        m.emissive(0);
    }

    private static void sandbags(Mesh m, float cx, float cz, float sx, float sy, float sz) {
        int rows = Math.round(sy / 0.25f);
        float bh = sy / rows, bw = 0.75f;
        Random random = new Random((long) (cz * 31));
        for (int row = 0; row < rows; row++) {
            float x = cx - sx / 2;
            float first = row % 2 == 0 ? bw : bw / 2;
            while (x < cx + sx / 2 - 0.01f) {
                float w = Math.min(first, cx + sx / 2 - x);
                first = bw;
                float k = 0.80f + random.nextFloat() * 0.16f;
                float depth = (sz - 0.12f) * (0.92f + random.nextFloat() * 0.12f);
                m.texture(SANDBAG, 2).color(0.74f * k, 0.73f * k, 0.62f * k)
                        .sphere(x + w / 2, row * bh + bh / 2, cz, w * 0.56f, bh * 0.66f, depth / 2, 6, 10);
                x += w;
            }
        }
    }

    private static void crate(Mesh m, float cx, float cz, float sx, float sy, float sz, int n) {
        // Una textura completa por cara: se construye en coordenadas unitarias.
        float tone = n % 3 == 0 ? 0.86f : 1f;
        if (n % 4 == 3) m.color(0.55f, 0.66f, 0.42f);
        else m.color(tone, tone, tone);
        m.texture(CRATE, 1);
        float hx = sx / 2, hy = sy / 2, hz = sz / 2, y = sy / 2;
        float[][][] faces = {
                {{-hx, hy, hz}, {hx, hy, hz}, {hx, -hy, hz}, {-hx, -hy, hz}},
                {{hx, hy, -hz}, {-hx, hy, -hz}, {-hx, -hy, -hz}, {hx, -hy, -hz}},
                {{hx, hy, hz}, {hx, hy, -hz}, {hx, -hy, -hz}, {hx, -hy, hz}},
                {{-hx, hy, -hz}, {-hx, hy, hz}, {-hx, -hy, hz}, {-hx, -hy, -hz}},
                {{-hx, hy, -hz}, {hx, hy, -hz}, {hx, hy, hz}, {-hx, hy, hz}}};
        float[][] normals = {{0, 0, 1}, {0, 0, -1}, {1, 0, 0}, {-1, 0, 0}, {0, 1, 0}};
        float[][] uv = {{0, 0}, {1, 0}, {1, 1}, {0, 1}};
        int[] order = {0, 3, 2, 0, 2, 1};
        for (int f = 0; f < faces.length; f++) {
            for (int k : order) {
                float[] p = faces[f][k];
                m.vertex(cx + p[0], y + p[1], cz + p[2], normals[f][0], normals[f][1], normals[f][2],
                        uv[k][0], uv[k][1]);
            }
        }
    }

    private static void container(Mesh m, float cx, float cz, float sx, float sy, float sz, boolean blue) {
        int main = blue ? 0x2E6E8E : 0xB8542E;
        m.texture(CONTAINER, 0.7f).color(main).box(cx, sy / 2, cz, sx - 0.1f, sy - 0.12f, sz - 0.1f);
        m.texture(METAL, 1.5f).color(blue ? 0x1E4A62 : 0x7E3820);
        for (int i = -1; i <= 1; i += 2) {
            for (int j = -1; j <= 1; j += 2) {
                m.box(cx + i * (sx / 2 - 0.07f), sy / 2, cz + j * (sz / 2 - 0.07f), 0.14f, sy, 0.14f);
            }
            float y = i < 0 ? 0.08f : sy - 0.08f;
            m.box(cx, y, cz + i * 0, sx, 0.16f, sz);
        }
        // Puertas con barras en un extremo
        m.color(0.55f, 0.57f, 0.60f);
        for (float o = -0.3f; o <= 0.3f; o += 0.2f) m.cylinder(cx + o, sy / 2, cz + sz / 2 - 0.02f, 0.022f, sy - 0.3f, 1, 6);
    }

    private static void barrel(Mesh m, float cx, float cz, float radius, float height, boolean red) {
        m.texture(METAL, 1.5f).color(red ? 0xB0322A : 0x3F6B3A).cylinder(cx, height / 2, cz, radius * 0.92f, height, 1, 16);
        m.color(0.22f, 0.22f, 0.24f);
        for (float y : new float[]{0.04f, height * 0.36f, height * 0.68f, height - 0.04f}) {
            m.cylinder(cx, y, cz, radius * 0.97f, 0.06f, 1, 16);
        }
        m.cylinder(cx + 0.14f, height + 0.015f, cz, 0.07f, 0.03f, 1, 8);
    }

    /** Edificios, árboles y torres más allá del muro: solo decoración. */
    private static void outside(Mesh m) {
        Random random = new Random(42);
        int[] tones = {0xB9A58C, 0x8F9BA8, 0xA8786A, 0xC8BFA8, 0x76857A};
        for (int i = 0; i < 28; i++) {
            double ang = i * Math.PI * 2 / 28 + random.nextFloat() * 0.12;
            float dist = 34 + random.nextFloat() * 14;
            float x = (float) Math.cos(ang) * dist, z = (float) Math.sin(ang) * dist;
            float w = 5 + random.nextFloat() * 4, h = 6 + random.nextFloat() * 11;
            m.texture(WINDOWS, 0.22f).color(tones[random.nextInt(tones.length)]).box(x, h / 2, z, w, h, w * 0.8f);
            m.texture(CONCRETE, 0.5f).color(0.45f, 0.43f, 0.42f).chamfer(x, h + 0.2f, z, w + 0.4f, 0.4f, w * 0.8f + 0.4f, 0.1f);
            if (random.nextBoolean()) m.box(x + w * 0.2f, h + 0.8f, z, 1.2f, 0.9f, 1.2f);
        }
        for (int i = 0; i < 40; i++) {
            double ang = random.nextFloat() * Math.PI * 2;
            float dist = 26 + random.nextFloat() * 5;
            float x = (float) Math.cos(ang) * dist, z = (float) Math.sin(ang) * dist;
            float h = 3.6f + random.nextFloat() * 2.5f;
            m.texture(WOOD, 1).color(0.6f, 0.5f, 0.4f).cylinder(x, h * 0.3f, z, 0.22f, h * 0.6f, 1, 7);
            float k = 0.8f + random.nextFloat() * 0.3f;
            m.texture(CAMO, 0.5f).color(0.30f * k, 0.52f * k, 0.22f * k);
            m.sphere(x, h, z, 1.5f, 1.4f, 1.5f, 5, 8).sphere(x + 0.7f, h - 0.5f, z + 0.4f, 1.0f, 0.9f, 1.0f, 4, 7);
        }
        // Torres de vigilancia en las esquinas
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                float x = sx * 23f, z = sz * 23f;
                m.texture(WOOD, 0.8f).color(0.72f, 0.56f, 0.38f);
                for (int a = -1; a <= 1; a += 2) {
                    for (int b = -1; b <= 1; b += 2) m.box(x + a * 1.1f, 2.7f, z + b * 1.1f, 0.22f, 5.4f, 0.22f);
                }
                m.box(x, 5.4f, z, 2.9f, 0.2f, 2.9f);
                for (int a = -1; a <= 1; a += 2) {
                    m.box(x + a * 1.35f, 6.0f, z, 0.1f, 0.5f, 2.8f);
                    m.box(x, 6.0f, z + a * 1.35f, 2.8f, 0.5f, 0.1f);
                    for (int b = -1; b <= 1; b += 2) m.box(x + a * 1.2f, 6.6f, z + b * 1.2f, 0.12f, 1.6f, 0.12f);
                }
                m.texture(CONTAINER, 0.8f).color(sz > 0 ? 0x2F74D0 : 0xC23A32).tube(x, 7.8f, z, 2.3f, 0.1f, 0.9f, 1, 4);
            }
        }
    }
}
