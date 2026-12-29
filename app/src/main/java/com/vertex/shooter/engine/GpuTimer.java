package com.vertex.shooter.engine;

import android.opengl.GLES30;

/** Tiempo de GPU real mediante GL_EXT_disjoint_timer_query, si el dispositivo lo ofrece. */
final class GpuTimer {
    private static final int TIME_ELAPSED = 0x88BF, GPU_DISJOINT = 0x8FBB;

    private final int[] queries = new int[4];
    private final boolean[] pending = new boolean[4];
    private final int[] value = new int[1];
    private boolean supported, running;
    private int index;

    /** Milisegundos de la última consulta completada, o -1. */
    float lastMs = -1;

    void create() {
        String ext = GLES30.glGetString(GLES30.GL_EXTENSIONS);
        supported = ext != null && ext.contains("GL_EXT_disjoint_timer_query");
        lastMs = -1;
        running = false;
        for (int i = 0; i < pending.length; i++) pending[i] = false;
        if (supported) GLES30.glGenQueries(queries.length, queries, 0);
    }

    void begin() {
        if (!supported) return;
        if (pending[index]) {
            GLES30.glGetQueryObjectuiv(queries[index], GLES30.GL_QUERY_RESULT_AVAILABLE, value, 0);
            if (value[0] == 0) return; // aún en vuelo: este fotograma no se mide
            GLES30.glGetQueryObjectuiv(queries[index], GLES30.GL_QUERY_RESULT, value, 0);
            int ns = value[0];
            GLES30.glGetIntegerv(GPU_DISJOINT, value, 0);
            if (value[0] == 0) lastMs = (ns & 0xffffffffL) / 1_000_000f;
            pending[index] = false;
        }
        GLES30.glBeginQuery(TIME_ELAPSED, queries[index]);
        running = true;
    }

    void end() {
        if (!running) return;
        GLES30.glEndQuery(TIME_ELAPSED);
        pending[index] = true;
        running = false;
        index = (index + 1) % queries.length;
    }
}
