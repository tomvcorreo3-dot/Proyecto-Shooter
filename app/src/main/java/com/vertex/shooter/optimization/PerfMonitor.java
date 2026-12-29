package com.vertex.shooter.optimization;

/** Estadísticas medidas. Los valores no disponibles se marcan con -1, nunca se estiman. */
public final class PerfMonitor {
    private final float[] window = new float[120];
    private int count, next;
    private float sum, accum;
    private int accumFrames;

    public float fps, avgFps, frameMs, cpuMs, gpuMs = -1;

    /**
     * @param intervalMs tiempo real entre fotogramas
     * @param cpuWorkMs  tiempo de CPU del hilo de render en lógica y envío de comandos
     */
    public void frame(float intervalMs, float cpuWorkMs) {
        frameMs = intervalMs;
        cpuMs = cpuWorkMs;
        if (count == window.length) sum -= window[next]; else count++;
        window[next] = intervalMs;
        sum += intervalMs;
        next = (next + 1) % window.length;
        avgFps = sum > 0 ? 1000f * count / sum : 0;

        accum += intervalMs;
        accumFrames++;
        if (accum >= 500f) { // "actual" = media del último medio segundo
            fps = 1000f * accumFrames / accum;
            accum = 0;
            accumFrames = 0;
        }
    }
}
