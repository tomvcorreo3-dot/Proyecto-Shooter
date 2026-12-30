package com.vertex.shooter.graphics;

import java.util.Random;

/** Texturas generadas por código, repetibles sin costuras. Formato RGBA por filas. */
public final class Textures {
    public static final int SIZE = 256;
    public static final int FLAT = 0, GROUND = 1, BRICK = 2, CONCRETE = 3, CRATE = 4, CONTAINER = 5,
            SANDBAG = 6, METAL = 7, CAMO = 8, HAZARD = 9, WOOD = 10, ASPHALT = 11, WINDOWS = 12, COUNT = 13;

    private Textures() {}

    public static byte[] make(int layer) {
        byte[] out = new byte[SIZE * SIZE * 4];
        float[] c = new float[3];
        Random random = new Random(layer * 977L + 3);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                pixel(layer, x / (float) SIZE, y / (float) SIZE, random.nextFloat(), c);
                int i = (y * SIZE + x) * 4;
                for (int k = 0; k < 3; k++) out[i + k] = (byte) (Math.max(0, Math.min(1, c[k])) * 255);
                out[i + 3] = (byte) 255;
            }
        }
        return out;
    }

    private static void gray(float[] c, float v) { c[0] = c[1] = c[2] = v; }

    private static void rgb(float[] c, float r, float g, float b, float k) {
        c[0] = r * k; c[1] = g * k; c[2] = b * k;
    }

    private static void pixel(int layer, float u, float v, float grain, float[] c) {
        switch (layer) {
            case GROUND: { // losas de hormigón con juntas, manchas y grietas
                float n = fbm(u, v, 6, 1), crack = Math.abs(fbm(u, v, 5, 9) - 0.5f);
                float seam = edge(u * 2, v * 2, 0.012f);
                float k = 0.72f + 0.34f * n + (grain - 0.5f) * 0.12f;
                if (crack < 0.008f) k *= 0.72f;
                rgb(c, 0.86f, 0.83f, 0.77f, k * (seam > 0 ? 0.62f : 1));
                break;
            }
            case BRICK: {
                float row = (float) Math.floor(v * 8), shift = (row % 2) * 0.5f;
                float bu = u * 4 + shift, col = (float) Math.floor(bu) % 4;
                boolean mortar = frac(bu) < 0.05f || frac(v * 8) < 0.10f;
                float k = 0.8f + 0.3f * fbm(u, v, 16, 2) + (hash((int) col, (int) row, 4) - 0.5f) * 0.3f;
                if (mortar) rgb(c, 0.78f, 0.75f, 0.68f, 0.85f + grain * 0.15f);
                else rgb(c, 0.70f, 0.33f, 0.24f, k + (grain - 0.5f) * 0.18f);
                break;
            }
            case CONCRETE: {
                float k = 0.76f + 0.28f * fbm(u, v, 5, 5) + (grain - 0.5f) * 0.10f;
                float drip = fbm(u * 6 % 1, v * 0.2f, 8, 7);
                k *= 1 - Math.max(0, drip - 0.55f) * 0.5f;
                if (frac(v * 2) < 0.012f || frac(u * 2) < 0.008f) k *= 0.7f;
                float hx = frac(u * 4) - 0.5f, hy = frac(v * 4) - 0.5f;
                if (hx * hx + hy * hy < 0.004f) k *= 0.6f;
                gray(c, k);
                break;
            }
            case CRATE: { // marco, tablas y travesaño diagonal
                float wood = 0.78f + 0.3f * fbm(u * 0.25f % 1, v, 24, 11) + (grain - 0.5f) * 0.12f;
                boolean frame = u < 0.1f || u > 0.9f || v < 0.1f || v > 0.9f;
                boolean diag = !frame && Math.abs(u - v) < 0.07f;
                float k = wood * (frame || diag ? 0.82f : 1f);
                if (!frame && !diag && frac(v * 5) < 0.04f) k *= 0.55f;
                if (Math.abs(u - 0.1f) < 0.008f || Math.abs(u - 0.9f) < 0.008f
                        || Math.abs(v - 0.1f) < 0.008f || Math.abs(v - 0.9f) < 0.008f) k *= 0.55f;
                rgb(c, 0.82f, 0.62f, 0.36f, k);
                float nx = Math.min(Math.abs(u - 0.05f), Math.abs(u - 0.95f));
                float ny = Math.min(Math.abs(v - 0.05f), Math.abs(v - 0.95f));
                if (nx * nx + ny * ny < 0.0004f) gray(c, 0.3f);
                break;
            }
            case CONTAINER: { // chapa acanalada con óxido
                float rib = (float) Math.sin(u * Math.PI * 2 * 8);
                float k = 0.82f + 0.16f * Math.max(-0.6f, Math.min(0.6f, rib * 2)) + (grain - 0.5f) * 0.06f;
                float rust = fbm(u, v, 7, 13);
                if (rust > 0.62f) rgb(c, 0.75f, 0.50f, 0.32f, k * 0.85f);
                else gray(c, k);
                break;
            }
            case SANDBAG: {
                float weave = ((int) (u * 64) + (int) (v * 64)) % 2 == 0 ? 1f : 0.86f;
                rgb(c, 0.86f, 0.77f, 0.56f, weave * (0.75f + 0.35f * fbm(u, v, 8, 17)));
                break;
            }
            case METAL: {
                float k = 0.78f + 0.25f * fbm(u * 0.2f % 1, v, 32, 19) + (grain - 0.5f) * 0.08f;
                if (fbm(u, v, 10, 23) > 0.7f) k *= 1.18f;
                gray(c, k);
                break;
            }
            case CAMO: {
                float a = fbm(u, v, 5, 29), b = fbm(u, v, 7, 31);
                float k = a > 0.56f ? 0.62f : b > 0.58f ? 1.15f : 0.88f;
                gray(c, k + (grain - 0.5f) * 0.1f);
                break;
            }
            case HAZARD: {
                boolean y = frac((u + v) * 4) < 0.5f;
                float k = 0.85f + 0.2f * fbm(u, v, 9, 37);
                if (y) rgb(c, 1f, 0.76f, 0.08f, k);
                else gray(c, 0.14f * k);
                break;
            }
            case WOOD: {
                float ring = frac(fbm(u * 0.2f % 1, v, 8, 41) * 9);
                rgb(c, 0.62f, 0.38f, 0.20f, 0.75f + ring * 0.35f);
                break;
            }
            case ASPHALT:
                rgb(c, 0.42f, 0.42f, 0.43f, 0.75f + 0.3f * fbm(u, v, 12, 43) + (grain - 0.5f) * 0.35f);
                break;
            case WINDOWS: {
                float wu = frac(u * 4), wv = frac(v * 4);
                if (wu > 0.22f && wu < 0.78f && wv > 0.2f && wv < 0.75f) {
                    boolean lit = hash((int) (u * 4), (int) (v * 4), 47) > 0.82f;
                    if (lit) rgb(c, 1f, 0.85f, 0.55f, 1);
                    else rgb(c, 0.30f, 0.40f, 0.52f, 0.8f + wv * 0.5f);
                } else gray(c, 0.80f + 0.2f * fbm(u, v, 8, 49));
                break;
            }
            default:
                gray(c, 0.96f + (grain - 0.5f) * 0.07f);
        }
    }

    /** 1 si el punto cae sobre la junta de una losa. */
    private static float edge(float u, float v, float width) {
        return frac(u) < width || frac(v) < width ? 1 : 0;
    }

    private static float frac(float v) { return v - (float) Math.floor(v); }

    private static float hash(int x, int y, int seed) {
        int h = x * 374761393 + y * 668265263 + seed * 1442695041;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) >>> 8 & 0xFFFF) / 65535f;
    }

    private static float noise(float u, float v, int period, int seed) {
        float x = u * period, y = v * period;
        int ix = (int) Math.floor(x), iy = (int) Math.floor(y);
        float fx = x - ix, fy = y - iy;
        fx = fx * fx * (3 - 2 * fx);
        fy = fy * fy * (3 - 2 * fy);
        int x0 = Math.floorMod(ix, period), x1 = Math.floorMod(ix + 1, period);
        int y0 = Math.floorMod(iy, period), y1 = Math.floorMod(iy + 1, period);
        float a = hash(x0, y0, seed) + (hash(x1, y0, seed) - hash(x0, y0, seed)) * fx;
        float b = hash(x0, y1, seed) + (hash(x1, y1, seed) - hash(x0, y1, seed)) * fx;
        return a + (b - a) * fy;
    }

    private static float fbm(float u, float v, int period, int seed) {
        return noise(u, v, period, seed) * 0.55f + noise(u, v, period * 2, seed + 1) * 0.3f
                + noise(u, v, period * 4, seed + 2) * 0.15f;
    }
}
