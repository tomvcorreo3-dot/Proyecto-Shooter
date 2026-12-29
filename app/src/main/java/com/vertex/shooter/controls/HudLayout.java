package com.vertex.shooter.controls;

/** Posición de los controles calculada a partir del tamaño real de la pantalla. */
public final class HudLayout {
    public static final class Circle {
        public float x, y, r;
        void set(float x, float y, float r) { this.x = x; this.y = y; this.r = r; }
        public boolean contains(float px, float py) {
            float dx = px - x, dy = py - y;
            return dx * dx + dy * dy <= r * r;
        }
    }

    public float width, height, unit, left, top, right;
    public final Circle stick = new Circle(), fire = new Circle(), aim = new Circle(),
            jump = new Circle(), reload = new Circle(), swap = new Circle(), pause = new Circle();

    /** Los márgenes son zonas reservadas por el sistema (muesca, gestos). Pantalla horizontal. */
    public void resize(float w, float h, float leftInset, float topInset,
                       float rightInset, float bottomInset) {
        width = w;
        height = h;
        left = leftInset;
        top = topInset;
        right = w - rightInset;
        unit = Math.min(w / 178f, h / 100f);
        float u = unit, bottom = h - bottomInset;
        stick.set(left + 26 * u, bottom - 28 * u, 17 * u);
        fire.set(right - 24 * u, bottom - 28 * u, 12 * u);
        aim.set(right - 16 * u, bottom - 53 * u, 8 * u);
        jump.set(right - 45 * u, bottom - 14 * u, 8 * u);
        reload.set(right - 46 * u, bottom - 35 * u, 7 * u);
        swap.set(right - 36 * u, bottom - 55 * u, 7 * u);
        pause.set(right - 9 * u, top + 9 * u, 6 * u);
    }

    /** Botón de menú en dos columnas; escribe izquierda, arriba, derecha y abajo en {@code out}. */
    public void menuButton(int index, float[] out) {
        float u = unit;
        out[0] = width / 2 + (index % 2 == 0 ? -75 * u : 2 * u);
        out[1] = height * 0.36f + (index / 2) * 17 * u;
        out[2] = out[0] + 73 * u;
        out[3] = out[1] + 13 * u;
    }
}
