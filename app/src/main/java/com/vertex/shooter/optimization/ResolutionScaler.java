package com.vertex.shooter.optimization;

/**
 * Baja un poco la resolución cuando el teléfono no llega a los FPS pedidos y la recupera cuando
 * va sobrado. Cambia despacio y, si al subir vuelve a ahogarse, no lo reintenta.
 */
public final class ResolutionScaler {
    public static final float MIN = 0.7f, STEP = 0.1f;
    /** Cada cuánto se decide, en milisegundos. */
    private static final float WINDOW = 2000f;

    private float factor = 1f, ceiling = 1f, time;
    private int frames, calm;
    private boolean raised;

    public float factor() { return factor; }

    public void reset() {
        factor = ceiling = 1f;
        time = 0;
        frames = calm = 0;
        raised = false;
    }

    /**
     * @param intervalMs tiempo real del último fotograma
     * @param budgetMs   lo que debería durar para cumplir el límite de FPS
     */
    public void frame(float intervalMs, float budgetMs) {
        if (intervalMs > 250f) return; // una pausa o una carga no cuentan
        time += intervalMs;
        frames++;
        if (time < WINDOW) return;
        float average = time / frames;
        time = 0;
        frames = 0;
        if (average > budgetMs * 1.25f) {
            calm = 0;
            if (raised) ceiling = Math.max(MIN, factor - STEP);
            raised = false;
            factor = Math.max(MIN, factor - STEP);
        } else if (average < budgetMs * 1.08f) {
            raised = false;
            if (++calm >= 6 && factor < ceiling - 0.001f) {
                factor = Math.min(ceiling, factor + STEP);
                raised = true;
                calm = 0;
            }
        } else calm = 0;
    }
}
