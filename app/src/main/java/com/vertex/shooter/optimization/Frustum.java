package com.vertex.shooter.optimization;

/** Seis planos extraídos de la matriz proyección*vista (orden por columnas, como OpenGL). */
public final class Frustum {
    private final float[] planes = new float[24];

    public void set(float[] m) {
        for (int i = 0; i < 6; i++) {
            int row = i / 2;
            float sign = (i % 2 == 0) ? 1 : -1;
            float a = m[3] + sign * m[row];
            float b = m[7] + sign * m[4 + row];
            float c = m[11] + sign * m[8 + row];
            float d = m[15] + sign * m[12 + row];
            float len = (float) Math.sqrt(a * a + b * b + c * c);
            planes[i * 4] = a / len;
            planes[i * 4 + 1] = b / len;
            planes[i * 4 + 2] = c / len;
            planes[i * 4 + 3] = d / len;
        }
    }

    public boolean sphereVisible(float x, float y, float z, float radius) {
        for (int i = 0; i < 24; i += 4) {
            if (planes[i] * x + planes[i + 1] * y + planes[i + 2] * z + planes[i + 3] < -radius) return false;
        }
        return true;
    }
}
