package com.vertex.shooter.graphics;

import android.opengl.GLES30;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

/** Acumula instancias de cubo y las envía en una sola llamada de dibujo. */
final class CubeBatch {
    private static final int FLOATS = 12, CAPACITY = 512;

    private final float[] data = new float[FLOATS * CAPACITY];
    private final FloatBuffer buffer = direct(FLOATS * CAPACITY);
    private int count, vao, instanceVbo, program;
    int uViewProj, uEye, uFlashPos, uFlash, uFog, uSpecular;
    int drawCalls, instances;

    /** Se llama cada vez que Android crea un contexto OpenGL nuevo. */
    void create() {
        program = link(Shaders.VERTEX, Shaders.FRAGMENT);
        uViewProj = GLES30.glGetUniformLocation(program, "uViewProj");
        uEye = GLES30.glGetUniformLocation(program, "uEye");
        uFlashPos = GLES30.glGetUniformLocation(program, "uFlashPos");
        uFlash = GLES30.glGetUniformLocation(program, "uFlash");
        uFog = GLES30.glGetUniformLocation(program, "uFog");
        uSpecular = GLES30.glGetUniformLocation(program, "uSpecular");

        int[] ids = new int[2];
        GLES30.glGenVertexArrays(1, ids, 0);
        vao = ids[0];
        GLES30.glBindVertexArray(vao);
        GLES30.glGenBuffers(2, ids, 0);

        FloatBuffer cube = direct(36 * 6);
        cube.put(cubeVertices()).position(0);
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, ids[0]);
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, 36 * 6 * 4, cube, GLES30.GL_STATIC_DRAW);
        attribute(0, 3, 24, 0, 0);
        attribute(1, 3, 24, 12, 0);

        instanceVbo = ids[1];
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, instanceVbo);
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, FLOATS * CAPACITY * 4, null, GLES30.GL_STREAM_DRAW);
        int stride = FLOATS * 4;
        attribute(2, 3, stride, 0, 1);
        attribute(3, 3, stride, 12, 1);
        attribute(4, 2, stride, 24, 1);
        attribute(5, 4, stride, 32, 1);
        GLES30.glBindVertexArray(0);
    }

    private static void attribute(int index, int size, int stride, int offset, int divisor) {
        GLES30.glEnableVertexAttribArray(index);
        GLES30.glVertexAttribPointer(index, size, GLES30.GL_FLOAT, false, stride, offset);
        GLES30.glVertexAttribDivisor(index, divisor);
    }

    void use() { GLES30.glUseProgram(program); }

    void resetStats() { drawCalls = 0; instances = 0; }

    void add(float x, float y, float z, float sx, float sy, float sz,
             float yaw, float pitch, float r, float g, float b, float emissive) {
        if (count == CAPACITY) flush();
        int i = count * FLOATS;
        data[i] = x; data[i + 1] = y; data[i + 2] = z;
        data[i + 3] = sx; data[i + 4] = sy; data[i + 5] = sz;
        data[i + 6] = yaw; data[i + 7] = pitch;
        data[i + 8] = r; data[i + 9] = g; data[i + 10] = b; data[i + 11] = emissive;
        count++;
    }

    void flush() {
        if (count == 0) return;
        buffer.position(0);
        buffer.put(data, 0, count * FLOATS).position(0);
        GLES30.glBindVertexArray(vao);
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, instanceVbo);
        GLES30.glBufferSubData(GLES30.GL_ARRAY_BUFFER, 0, count * FLOATS * 4, buffer);
        GLES30.glDrawArraysInstanced(GLES30.GL_TRIANGLES, 0, 36, count);
        GLES30.glBindVertexArray(0);
        drawCalls++;
        instances += count;
        count = 0;
    }

    private static FloatBuffer direct(int floats) {
        return ByteBuffer.allocateDirect(floats * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
    }

    /** 36 vértices (posición + normal) de un cubo de lado 1, caras en sentido antihorario. */
    private static float[] cubeVertices() {
        float[] out = new float[36 * 6];
        int[][] corners = {{-1, -1}, {1, -1}, {1, 1}, {-1, -1}, {1, 1}, {-1, 1}};
        int k = 0;
        for (int axis = 0; axis < 3; axis++) {
            for (int sign = -1; sign <= 1; sign += 2) {
                int u = (axis + 1) % 3, v = (axis + 2) % 3;
                for (int[] c : corners) {
                    float[] p = new float[3];
                    p[axis] = 0.5f * sign;
                    p[u] = 0.5f * c[0] * sign;
                    p[v] = 0.5f * c[1];
                    out[k++] = p[0]; out[k++] = p[1]; out[k++] = p[2];
                    out[k++] = axis == 0 ? sign : 0;
                    out[k++] = axis == 1 ? sign : 0;
                    out[k++] = axis == 2 ? sign : 0;
                }
            }
        }
        return out;
    }

    private static int link(String vs, String fs) {
        int program = GLES30.glCreateProgram();
        GLES30.glAttachShader(program, compile(GLES30.GL_VERTEX_SHADER, vs));
        GLES30.glAttachShader(program, compile(GLES30.GL_FRAGMENT_SHADER, fs));
        GLES30.glLinkProgram(program);
        int[] ok = new int[1];
        GLES30.glGetProgramiv(program, GLES30.GL_LINK_STATUS, ok, 0);
        if (ok[0] == 0) throw new IllegalStateException("Enlace: " + GLES30.glGetProgramInfoLog(program));
        return program;
    }

    private static int compile(int type, String source) {
        int shader = GLES30.glCreateShader(type);
        GLES30.glShaderSource(shader, source);
        GLES30.glCompileShader(shader);
        int[] ok = new int[1];
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, ok, 0);
        if (ok[0] == 0) throw new IllegalStateException("Shader: " + GLES30.glGetShaderInfoLog(shader));
        return shader;
    }
}
