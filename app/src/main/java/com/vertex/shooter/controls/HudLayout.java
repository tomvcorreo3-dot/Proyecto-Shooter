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

    public float width, height, unit, top;
    public final Circle stick = new Circle(), fire = new Circle(), aim = new Circle(),
            jump = new Circle(), reload = new Circle(), swap = new Circle(), pause = new Circle();

    /** @param topInset y bottomInset: zonas reservadas por el sistema (muesca, gestos). */
    public void resize(float w, float h, float topInset, float bottomInset) {
        width = w;
        height = h;
        top = topInset;
        unit = Math.min(w / 100f, h / 178f);
        float u = unit, bottom = h - bottomInset;
        stick.set(22 * u, bottom - 27 * u, 17 * u);
        fire.set(w - 18 * u, bottom - 30 * u, 12 * u);
        aim.set(w - 14 * u, bottom - 55 * u, 8 * u);
        jump.set(w - 39 * u, bottom - 16 * u, 8 * u);
        reload.set(w - 39 * u, bottom - 37 * u, 7 * u);
        swap.set(w - 33 * u, bottom - 56 * u, 7 * u);
        pause.set(w - 9 * u, topInset + 9 * u, 6 * u);
    }
}
