package com.vertex.shooter.graphics;

/** Matrices 4x4 por columnas (como OpenGL), sin depender de Android. */
public final class Mat4 {
    public final float[] m = new float[16];

    public Mat4() { identity(); }

    public Mat4 identity() {
        for (int i = 0; i < 16; i++) m[i] = (i % 5 == 0) ? 1 : 0;
        return this;
    }

    public Mat4 set(Mat4 o) {
        System.arraycopy(o.m, 0, m, 0, 16);
        return this;
    }

    public Mat4 translate(float x, float y, float z) {
        for (int r = 0; r < 4; r++) m[12 + r] += m[r] * x + m[4 + r] * y + m[8 + r] * z;
        return this;
    }

    public Mat4 scale(float x, float y, float z) {
        for (int r = 0; r < 4; r++) { m[r] *= x; m[4 + r] *= y; m[8 + r] *= z; }
        return this;
    }

    /** Ángulos en radianes. */
    public Mat4 rotateX(float a) { return mix(4, 8, a); }
    public Mat4 rotateY(float a) { return mix(8, 0, a); }
    public Mat4 rotateZ(float a) { return mix(0, 4, a); }

    private Mat4 mix(int c1, int c2, float a) {
        float c = (float) Math.cos(a), s = (float) Math.sin(a);
        for (int r = 0; r < 4; r++) {
            float u = m[c1 + r], v = m[c2 + r];
            m[c1 + r] = u * c + v * s;
            m[c2 + r] = v * c - u * s;
        }
        return this;
    }

    public Mat4 perspective(float fovyDegrees, float aspect, float near, float far) {
        float f = (float) (1 / Math.tan(Math.toRadians(fovyDegrees) / 2));
        for (int i = 0; i < 16; i++) m[i] = 0;
        m[0] = f / aspect;
        m[5] = f;
        m[10] = (far + near) / (near - far);
        m[11] = -1;
        m[14] = 2 * far * near / (near - far);
        return this;
    }

    public Mat4 ortho(float half, float near, float far) {
        identity();
        m[0] = m[5] = 1 / half;
        m[10] = -2 / (far - near);
        m[14] = -(far + near) / (far - near);
        return this;
    }

    /** this = a * b */
    public Mat4 mul(Mat4 a, Mat4 b) {
        for (int c = 0; c < 4; c++) {
            for (int r = 0; r < 4; r++) {
                m[c * 4 + r] = a.m[r] * b.m[c * 4] + a.m[4 + r] * b.m[c * 4 + 1]
                        + a.m[8 + r] * b.m[c * 4 + 2] + a.m[12 + r] * b.m[c * 4 + 3];
            }
        }
        return this;
    }

    /** Vista desde un punto hacia otro, con Y como vertical. */
    public Mat4 lookAt(float ex, float ey, float ez, float tx, float ty, float tz) {
        float dx = tx - ex, dy = ty - ey, dz = tz - ez;
        float yaw = (float) Math.atan2(-dx, -dz);
        float pitch = (float) Math.atan2(dy, Math.sqrt(dx * dx + dz * dz));
        return identity().rotateX(-pitch).rotateY(-yaw).translate(-ex, -ey, -ez);
    }
}
