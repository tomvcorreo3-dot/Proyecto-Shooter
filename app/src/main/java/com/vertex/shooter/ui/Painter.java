package com.vertex.shooter.ui;

/** Operaciones de dibujo 2D que usa el HUD. Colores en formato ARGB. */
public interface Painter {
    int LEFT = 0, CENTER = 1, RIGHT = 2;

    void rect(float left, float top, float right, float bottom, int color);
    /** Degradado vertical. */
    void gradient(float left, float top, float right, float bottom, int topColor, int bottomColor);
    /** Polígono relleno; {@code xy} alterna x e y. */
    void polygon(int color, float... xy);
    void circle(float x, float y, float radius, int color);
    void ring(float x, float y, float radius, float width, int color);
    void line(float x0, float y0, float x1, float y1, float width, int color);
    void text(String value, float x, float y, float size, int align, int color);
    /** Cubre todo menos un círculo central (mira telescópica). */
    void scope(float x, float y, float radius, float width, float height, int color);
}
