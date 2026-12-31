package com.vertex.shooter.controls;

/** Posición de los controles calculada a partir del tamaño real de la pantalla (horizontal). */
public final class HudLayout {
    public static final class Circle {
        public float x, y, r;
        void set(float x, float y, float r) { this.x = x; this.y = y; this.r = r; }
        public boolean contains(float px, float py) {
            float dx = px - x, dy = py - y;
            return dx * dx + dy * dy <= r * r;
        }
    }

    public float width, height, unit, left, top, right, bottom;
    public final Circle stick = new Circle(), fire = new Circle(), fireLeft = new Circle(),
            aim = new Circle(), jump = new Circle(), crouch = new Circle(), reload = new Circle(),
            swap = new Circle(), grenade = new Circle(), uav = new Circle(), strike = new Circle(),
            pause = new Circle();

    /** Los márgenes son zonas reservadas por el sistema (muesca, gestos). */
    public void resize(float w, float h, float leftInset, float topInset,
                       float rightInset, float bottomInset) {
        width = w;
        height = h;
        left = leftInset;
        top = topInset;
        right = w - rightInset;
        bottom = h - bottomInset;
        unit = Math.min(w / 178f, h / 100f);
        float u = unit;
        stick.set(left + 26 * u, bottom - 26 * u, 17 * u);
        fireLeft.set(left + 12 * u, bottom - 54 * u, 8 * u);
        fire.set(right - 28 * u, bottom - 30 * u, 12 * u);
        aim.set(right - 11 * u, bottom - 47 * u, 8 * u);
        jump.set(right - 9 * u, bottom - 20 * u, 8 * u);
        crouch.set(right - 27 * u, bottom - 10 * u, 7 * u);
        reload.set(right - 49 * u, bottom - 13 * u, 7 * u);
        grenade.set(right - 52 * u, bottom - 32 * u, 7 * u);
        swap.set(right - 31 * u, bottom - 53 * u, 7 * u);
        uav.set(right - 10 * u, bottom - 64 * u, 6.5f * u);
        strike.set(right - 25 * u, bottom - 68 * u, 6.5f * u);
        pause.set(right - 9 * u, top + 9 * u, 6 * u);
    }

    /**
     * Botón de menú en dos columnas; escribe izquierda, arriba, derecha y abajo en {@code out}.
     * {@code drop} los baja (en unidades) para dejar sitio a la vista del arma o a la tabla final.
     */
    public void menuButton(int index, float drop, float[] out) {
        float u = unit;
        out[0] = width / 2 + (index % 2 == 0 ? -77 * u : 2 * u);
        out[1] = height * 0.34f + (index / 2) * 15 * u + drop * u;
        out[2] = out[0] + 75 * u;
        out[3] = out[1] + 12.5f * u;
    }
}
