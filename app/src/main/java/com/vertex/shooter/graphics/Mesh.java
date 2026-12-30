package com.vertex.shooter.graphics;

import java.util.Arrays;

/**
 * Geometría construida por código. Vértice: posición, normal, uv, color y
 * (capa de textura, emisión, cuánto le afecta el tinte de la instancia).
 */
public final class Mesh {
    public static final int STRIDE = 14;

    public float[] data = new float[STRIDE * 256];
    public int vertices;

    private final Mat4 transform = new Mat4();
    private final Mat4[] stack = new Mat4[8];
    private int depth;
    private float r = 1, g = 1, b = 1, layer, emissive, tint, uvScale = 1;

    public Mesh color(float cr, float cg, float cb) { r = cr; g = cg; b = cb; return this; }
    public Mesh color(int rgb) {
        return color(((rgb >> 16) & 255) / 255f, ((rgb >> 8) & 255) / 255f, (rgb & 255) / 255f);
    }
    public Mesh texture(int textureLayer, float repeatsPerMeter) {
        layer = textureLayer;
        uvScale = repeatsPerMeter;
        return this;
    }
    public Mesh emissive(float e) { emissive = e; return this; }
    public Mesh tint(float mask) { tint = mask; return this; }

    public Mesh push() {
        if (stack[depth] == null) stack[depth] = new Mat4();
        stack[depth++].set(transform);
        return this;
    }
    public Mesh pop() { transform.set(stack[--depth]); return this; }
    public Mesh translate(float x, float y, float z) { transform.translate(x, y, z); return this; }
    public Mesh rotate(float degX, float degY, float degZ) {
        transform.rotateY((float) Math.toRadians(degY)).rotateX((float) Math.toRadians(degX))
                .rotateZ((float) Math.toRadians(degZ));
        return this;
    }

    /** Vértice en coordenadas locales con su normal y uv. */
    public void vertex(float x, float y, float z, float nx, float ny, float nz, float u, float v) {
        if ((vertices + 1) * STRIDE > data.length) data = Arrays.copyOf(data, data.length * 2);
        float[] m = transform.m;
        int i = vertices++ * STRIDE;
        data[i] = m[0] * x + m[4] * y + m[8] * z + m[12];
        data[i + 1] = m[1] * x + m[5] * y + m[9] * z + m[13];
        data[i + 2] = m[2] * x + m[6] * y + m[10] * z + m[14];
        data[i + 3] = m[0] * nx + m[4] * ny + m[8] * nz;
        data[i + 4] = m[1] * nx + m[5] * ny + m[9] * nz;
        data[i + 5] = m[2] * nx + m[6] * ny + m[10] * nz;
        data[i + 6] = u;
        data[i + 7] = v;
        data[i + 8] = r;
        data[i + 9] = g;
        data[i + 10] = b;
        data[i + 11] = layer;
        data[i + 12] = emissive;
        data[i + 13] = tint;
    }

    /** Polígono convexo plano; se orienta hacia fuera respecto al punto (cx,cy,cz). */
    public void poly(float[][] p, float cx, float cy, float cz) {
        float ux = p[1][0] - p[0][0], uy = p[1][1] - p[0][1], uz = p[1][2] - p[0][2];
        float vx = p[2][0] - p[0][0], vy = p[2][1] - p[0][1], vz = p[2][2] - p[0][2];
        float nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx;
        float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (len < 1e-12f) return;
        nx /= len; ny /= len; nz /= len;
        float mx = 0, my = 0, mz = 0;
        for (float[] q : p) { mx += q[0]; my += q[1]; mz += q[2]; }
        boolean flip = nx * (mx / p.length - cx) + ny * (my / p.length - cy) + nz * (mz / p.length - cz) < 0;
        if (flip) { nx = -nx; ny = -ny; nz = -nz; }
        for (int i = 1; i < p.length - 1; i++) {
            corner(p[0], nx, ny, nz);
            corner(p[flip ? i + 1 : i], nx, ny, nz);
            corner(p[flip ? i : i + 1], nx, ny, nz);
        }
    }

    private void corner(float[] q, float nx, float ny, float nz) {
        float ax = Math.abs(nx), ay = Math.abs(ny), az = Math.abs(nz);
        float u, v;
        if (ay >= ax && ay >= az) { u = q[0]; v = q[2]; }
        else if (ax >= az) { u = q[2]; v = -q[1]; }
        else { u = q[0]; v = -q[1]; }
        vertex(q[0], q[1], q[2], nx, ny, nz, u * uvScale, v * uvScale);
    }

    public Mesh box(float cx, float cy, float cz, float sx, float sy, float sz) {
        return chamfer(cx, cy, cz, sx, sy, sz, 0);
    }

    /** Caja con los bordes biselados (bevel = 0 da una caja normal). */
    public Mesh chamfer(float cx, float cy, float cz, float sx, float sy, float sz, float bevel) {
        float[] c = {cx, cy, cz}, h = {sx / 2, sy / 2, sz / 2};
        float bv = Math.min(bevel, Math.min(h[0], Math.min(h[1], h[2])) * 0.9f);
        for (int a = 0; a < 3; a++) {
            int u = (a + 1) % 3, v = (a + 2) % 3;
            for (int s = -1; s <= 1; s += 2) {
                poly(new float[][]{
                        point(c, h, bv, a, s, u, -1, v, -1), point(c, h, bv, a, s, u, 1, v, -1),
                        point(c, h, bv, a, s, u, 1, v, 1), point(c, h, bv, a, s, u, -1, v, 1)}, cx, cy, cz);
            }
        }
        if (bv <= 0) return this;
        for (int a = 0; a < 3; a++) {
            int u = (a + 1) % 3, v = (a + 2) % 3;
            for (int su = -1; su <= 1; su += 2) {
                for (int sv = -1; sv <= 1; sv += 2) {
                    poly(new float[][]{
                            point(c, h, bv, u, su, v, sv, a, -1), point(c, h, bv, u, su, v, sv, a, 1),
                            point(c, h, bv, v, sv, u, su, a, 1), point(c, h, bv, v, sv, u, su, a, -1)}, cx, cy, cz);
                }
            }
        }
        for (int i = 0; i < 8; i++) {
            int sx1 = (i & 1) == 0 ? -1 : 1, sy1 = (i & 2) == 0 ? -1 : 1, sz1 = (i & 4) == 0 ? -1 : 1;
            poly(new float[][]{
                    point(c, h, bv, 0, sx1, 1, sy1, 2, sz1), point(c, h, bv, 1, sy1, 0, sx1, 2, sz1),
                    point(c, h, bv, 2, sz1, 0, sx1, 1, sy1)}, cx, cy, cz);
        }
        return this;
    }

    /** Punto sobre la cara del eje a; en los otros dos ejes se retrae el bisel. */
    private static float[] point(float[] c, float[] h, float bv, int a, int sa, int u, int su, int v, int sv) {
        float[] p = new float[3];
        p[a] = c[a] + sa * h[a];
        p[u] = c[u] + su * (h[u] - bv);
        p[v] = c[v] + sv * (h[v] - bv);
        return p;
    }

    /** Tronco de cono sobre el eje dado (0=X, 1=Y, 2=Z) con tapas; r0 en el extremo negativo. */
    public Mesh tube(float cx, float cy, float cz, float r0, float r1, float length, int axis, int sides) {
        int u = (axis + 1) % 3, v = (axis + 2) % 3;
        float[] c = {cx, cy, cz};
        float slope = (r0 - r1) / length, norm = (float) Math.sqrt(1 + slope * slope);
        for (int i = 0; i < sides; i++) {
            float[][] p = new float[4][3];
            float[][] n = new float[4][3];
            float[] us = new float[4];
            for (int k = 0; k < 4; k++) {
                int step = (k == 1 || k == 2) ? i + 1 : i;
                boolean top = k >= 2;
                double ang = 2 * Math.PI * step / sides;
                float co = (float) Math.cos(ang), si = (float) Math.sin(ang), rad = top ? r1 : r0;
                p[k][axis] = c[axis] + (top ? length / 2 : -length / 2);
                p[k][u] = c[u] + co * rad;
                p[k][v] = c[v] + si * rad;
                n[k][axis] = slope / norm;
                n[k][u] = co / norm;
                n[k][v] = si / norm;
                us[k] = (float) (ang * Math.max(r0, r1)) * uvScale;
            }
            int[] order = {0, 1, 2, 0, 2, 3};
            for (int k : order) {
                vertex(p[k][0], p[k][1], p[k][2], n[k][0], n[k][1], n[k][2], us[k],
                        (k >= 2 ? -length : 0) * uvScale);
            }
        }
        for (int end = -1; end <= 1; end += 2) {
            float rad = end < 0 ? r0 : r1;
            if (rad <= 0) continue;
            float[][] cap = new float[sides][3];
            for (int i = 0; i < sides; i++) {
                double ang = 2 * Math.PI * i / sides;
                cap[i][axis] = c[axis] + end * length / 2;
                cap[i][u] = c[u] + (float) Math.cos(ang) * rad;
                cap[i][v] = c[v] + (float) Math.sin(ang) * rad;
            }
            poly(cap, cx, cy, cz);
        }
        return this;
    }

    public Mesh cylinder(float cx, float cy, float cz, float radius, float length, int axis, int sides) {
        return tube(cx, cy, cz, radius, radius, length, axis, sides);
    }

    /** Elipsoide con normales suaves. */
    public Mesh sphere(float cx, float cy, float cz, float rx, float ry, float rz, int rings, int sides) {
        for (int j = 0; j < rings; j++) {
            for (int i = 0; i < sides; i++) {
                int[][] quad = {{i, j}, {i + 1, j + 1}, {i + 1, j}, {i, j}, {i, j + 1}, {i + 1, j + 1}};
                for (int[] q : quad) {
                    double lat = Math.PI * q[1] / rings - Math.PI / 2, lon = 2 * Math.PI * q[0] / sides;
                    float x = (float) (Math.cos(lat) * Math.cos(lon)), y = (float) Math.sin(lat);
                    float z = (float) (Math.cos(lat) * Math.sin(lon));
                    float nl = (float) Math.sqrt(x * x / (rx * rx) + y * y / (ry * ry) + z * z / (rz * rz));
                    vertex(cx + x * rx, cy + y * ry, cz + z * rz, x / rx / nl, y / ry / nl, z / rz / nl,
                            (float) (lon * rx) * uvScale, (float) (-lat * ry) * uvScale);
                }
            }
        }
        return this;
    }

    public float[] toArray() { return Arrays.copyOf(data, vertices * STRIDE); }
}
