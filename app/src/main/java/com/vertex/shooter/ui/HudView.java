package com.vertex.shooter.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Build;
import android.view.DisplayCutout;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import com.vertex.shooter.controls.HudLayout;
import com.vertex.shooter.controls.TouchController;
import com.vertex.shooter.core.GameConfig;
import com.vertex.shooter.core.GameState;
import com.vertex.shooter.engine.GameSurface;
import com.vertex.shooter.optimization.PerfMonitor;
import com.vertex.shooter.optimization.QualityProfile;
import com.vertex.shooter.systems.Difficulty;
import com.vertex.shooter.systems.Game;
import java.util.Locale;

/** HUD, controles y menús dibujados con Canvas sobre la superficie 3D. */
public final class HudView extends View {
    /** Copia del estado escrita por el hilo GL y leída por el hilo de interfaz. */
    private static final class Snapshot {
        GameState state = GameState.MENU;
        int health, ammo, reserve, enemyHealth, enemyMax, score, shots, hits, objects, calls, w, h;
        String weapon = "", quality = "", difficulty = "";
        float hitMarker, hurt, sensitivity = 1, time, fps, avg, frame, cpu, gpu = -1, javaMb, nativeMb;
        int fpsCap = 60;
        boolean aiming, reloading, monitor = true;
    }

    private final Snapshot s = new Snapshot();
    private final Game game;
    private final GameSurface surface;
    private final HudLayout layout = new HudLayout();
    private final TouchController touch;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float leftInset, topInset, rightInset, bottomInset;
    private final float[] rect = new float[4];
    /** Un botón de menú solo responde si el dedo bajó estando ya en el menú. */
    private boolean menuPress;

    private static final int ROWS = 6;
    private final String[] labels = new String[ROWS];

    public HudView(Context context, Game game, GameSurface surface) {
        super(context);
        this.game = game;
        this.surface = surface;
        this.touch = new TouchController(layout, game.input);
    }

    /** Llamado desde el hilo GL. */
    public void publish(Game g, PerfMonitor p, int w, int h, int objects, int calls,
                        float javaMb, float nativeMb) {
        synchronized (s) {
            s.state = g.state;
            s.health = g.player.health;
            s.weapon = g.arsenal.current().name;
            s.ammo = g.arsenal.current().ammo;
            s.reserve = g.arsenal.current().reserve;
            s.reloading = g.arsenal.current().isReloading();
            s.enemyHealth = g.enemy.health;
            s.enemyMax = g.enemy.maxHealth;
            s.score = g.score;
            s.shots = g.shotsFired;
            s.hits = g.shotsHit;
            s.time = g.time;
            s.aiming = g.aiming;
            s.hitMarker = g.hitMarker;
            s.hurt = g.hurtFlash;
            s.quality = g.config.quality.label;
            s.difficulty = g.config.difficulty.label;
            s.sensitivity = g.config.sensitivity;
            s.fpsCap = g.config.fpsCap;
            s.monitor = g.config.showMonitor;
            s.fps = p.fps;
            s.avg = p.avgFps;
            s.frame = p.frameMs;
            s.cpu = p.cpuMs;
            s.gpu = p.gpuMs;
            s.w = w;
            s.h = h;
            s.objects = objects;
            s.calls = calls;
            s.javaMb = javaMb;
            s.nativeMb = nativeMb;
        }
        postInvalidate();
    }

    public void releaseTouches() { touch.releaseAll(); }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        layout.resize(w, h, leftInset, topInset, rightInset, bottomInset);
    }

    @Override
    @SuppressWarnings("deprecation")
    public WindowInsets onApplyWindowInsets(WindowInsets insets) {
        leftInset = insets.getSystemWindowInsetLeft();
        topInset = insets.getSystemWindowInsetTop();
        rightInset = insets.getSystemWindowInsetRight();
        bottomInset = insets.getSystemWindowInsetBottom();
        // En horizontal la muesca queda a un lado.
        if (Build.VERSION.SDK_INT >= 28) {
            DisplayCutout cutout = insets.getDisplayCutout();
            if (cutout != null) {
                leftInset = Math.max(leftInset, cutout.getSafeInsetLeft());
                rightInset = Math.max(rightInset, cutout.getSafeInsetRight());
            }
        }
        if (getWidth() > 0) {
            layout.resize(getWidth(), getHeight(), leftInset, topInset, rightInset, bottomInset);
            invalidate();
        }
        return insets;
    }

    // ---------------------------------------------------------------- Entrada

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        int index = e.getActionIndex();
        GameState state;
        synchronized (s) { state = s.state; }

        if (state != GameState.PLAYING) {
            if (action == MotionEvent.ACTION_DOWN) menuPress = true;
            if (action == MotionEvent.ACTION_UP && menuPress) menuTap(state, e.getX(), e.getY());
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) menuPress = false;
            return true;
        }
        menuPress = false;
        switch (action) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN:
                if (touch.down(e.getPointerId(index), e.getX(index), e.getY(index))) {
                    touch.releaseAll();
                    surface.pauseGame();
                }
                break;
            case MotionEvent.ACTION_MOVE:
                for (int i = 0; i < e.getPointerCount(); i++) {
                    touch.move(e.getPointerId(i), e.getX(i), e.getY(i));
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP:
                touch.up(e.getPointerId(index));
                break;
            case MotionEvent.ACTION_CANCEL:
                touch.releaseAll();
                break;
            default:
                break;
        }
        invalidate();
        return true;
    }

    private void menuTap(GameState state, float x, float y) {
        int row = -1;
        for (int i = 0; i < ROWS; i++) {
            layout.menuButton(i, rect);
            if (x >= rect[0] && x <= rect[2] && y >= rect[1] && y <= rect[3]) row = i;
        }
        if (row < 0) return;
        final int chosen = row;
        touch.releaseAll();
        // Los cambios se aplican en el hilo del juego.
        surface.queueEvent(() -> {
            apply(state, chosen);
            surface.publishNow();
        });
    }

    private void apply(GameState state, int row) {
        GameConfig c = game.config;
        if (state == GameState.WON || state == GameState.LOST) {
            if (row == 0) game.restart();
            else if (row == 1) game.state = GameState.MENU;
            return;
        }
        switch (row) {
            case 0:
                if (state == GameState.PAUSED) {
                    game.input.reset();
                    game.state = GameState.PLAYING;
                } else game.restart();
                break;
            case 1:
                if (state == GameState.PAUSED) game.state = GameState.MENU;
                else c.difficulty = Difficulty.values()[(c.difficulty.ordinal() + 1) % Difficulty.values().length];
                break;
            case 2:
                c.quality = QualityProfile.values()[(c.quality.ordinal() + 1) % QualityProfile.values().length];
                break;
            case 3:
                c.sensitivity = c.sensitivity >= 2f ? 0.5f : c.sensitivity + 0.25f;
                break;
            case 4:
                c.fpsCap = c.fpsCap == 30 ? 60 : c.fpsCap == 60 ? 0 : 30;
                break;
            case 5:
                c.showMonitor = !c.showMonitor;
                break;
            default:
                break;
        }
    }

    // ---------------------------------------------------------------- Dibujo

    @Override
    protected void onDraw(Canvas canvas) {
        synchronized (s) {
            if (s.state == GameState.PLAYING || s.state == GameState.PAUSED) drawHud(canvas);
            if (s.state != GameState.PLAYING) drawMenu(canvas);
            if (s.monitor && s.state == GameState.PLAYING) drawMonitor(canvas);
        }
    }

    private void drawHud(Canvas c) {
        float u = layout.unit, cx = layout.width / 2, cy = layout.height / 2;
        if (s.hurt > 0) c.drawColor(((int) (s.hurt * 300) << 24) | 0xC01818);

        // Mira
        paint.setColor(s.hitMarker > 0 ? 0xFFFF4040 : 0xE6FFFFFF);
        paint.setStrokeWidth(u * 0.5f);
        float gap = u * (s.aiming ? 0.6f : 1.8f), len = u * 2.2f;
        c.drawLine(cx - gap - len, cy, cx - gap, cy, paint);
        c.drawLine(cx + gap, cy, cx + gap + len, cy, paint);
        c.drawLine(cx, cy - gap - len, cx, cy - gap, paint);
        c.drawLine(cx, cy + gap, cx, cy + gap + len, paint);

        // Salud del jugador, enemigo y puntos
        float top = layout.top + u * 4, side = layout.left + u * 4;
        bar(c, side, top, u * 36, s.health / 100f, 0xFF35D07F);
        text(c, "SALUD " + s.health, side, top + u * 9, u * 4, Paint.Align.LEFT, 0xFFFFFFFF);
        bar(c, cx - u * 20, top, u * 40, s.enemyMax > 0 ? s.enemyHealth / (float) s.enemyMax : 0, 0xFFFF4D4D);
        text(c, "ENEMIGO", cx, top + u * 8, u * 3.4f, Paint.Align.CENTER, 0xFFFFB0B0);
        text(c, "PUNTOS " + s.score, layout.right - u * 19, top + u * 6.5f, u * 4, Paint.Align.RIGHT, 0xFFFFFFFF);
        button(c, layout.pause, "II", false);

        // Munición
        String ammo = s.reloading ? "RECARGANDO…" : s.ammo + " / " + s.reserve;
        text(c, s.weapon, cx, layout.height - u * 13, u * 4, Paint.Align.CENTER, 0xFFB8C4D8);
        text(c, ammo, cx, layout.height - u * 5, u * 6, Paint.Align.CENTER, 0xFFFFFFFF);

        // Joystick
        paint.setColor(0x33FFFFFF);
        c.drawCircle(layout.stick.x, layout.stick.y, layout.stick.r, paint);
        paint.setColor(0x99FFFFFF);
        c.drawCircle(layout.stick.x + touch.knobX * layout.stick.r,
                layout.stick.y + touch.knobY * layout.stick.r, layout.stick.r * 0.42f, paint);

        button(c, layout.fire, "FUEGO", false);
        button(c, layout.aim, "MIRA", s.aiming);
        button(c, layout.jump, "SALTO", false);
        button(c, layout.reload, "RECARGA", false);
        button(c, layout.swap, "ARMA", false);
    }

    private void drawMenu(Canvas c) {
        float u = layout.unit, cx = layout.width / 2;
        c.drawColor(0xC00A0F1A);
        String title = "VÉRTICE", sub = "Demo · un enemigo";
        if (s.state == GameState.PAUSED) { title = "PAUSA"; sub = "Puntos " + s.score; }
        if (s.state == GameState.WON || s.state == GameState.LOST) {
            title = s.state == GameState.WON ? "VICTORIA" : "DERROTA";
            int accuracy = s.shots > 0 ? 100 * s.hits / s.shots : 0;
            sub = String.format(Locale.ROOT, "Puntos %d · Precisión %d%% · %.0f s", s.score, accuracy, s.time);
        }
        text(c, title, cx, layout.height * 0.20f, u * 11, Paint.Align.CENTER, 0xFF5CE1FF);
        text(c, sub, cx, layout.height * 0.29f, u * 4.2f, Paint.Align.CENTER, 0xFFB8C4D8);

        for (int i = 0; i < ROWS; i++) labels[i] = null;
        if (s.state == GameState.WON || s.state == GameState.LOST) {
            labels[0] = "Jugar de nuevo";
            labels[1] = "Menú principal";
        } else {
            labels[0] = s.state == GameState.PAUSED ? "Continuar" : "JUGAR";
            labels[1] = s.state == GameState.PAUSED ? "Menú principal" : "Dificultad: " + s.difficulty;
            labels[2] = "Gráficos: " + s.quality;
            labels[3] = String.format(Locale.ROOT, "Sensibilidad: %.2f", s.sensitivity);
            labels[4] = "Límite FPS: " + (s.fpsCap == 0 ? "pantalla" : String.valueOf(s.fpsCap));
            labels[5] = "Monitor: " + (s.monitor ? "visible" : "oculto");
        }
        for (int i = 0; i < ROWS; i++) {
            if (labels[i] == null) continue;
            layout.menuButton(i, rect);
            float y = rect[1];
            paint.setColor(i == 0 ? 0xFF1E88E5 : 0xFF202B40);
            c.drawRoundRect(rect[0], y, rect[2], rect[3], u * 3, u * 3, paint);
            text(c, labels[i], (rect[0] + rect[2]) / 2, y + u * 8.3f, u * 5, Paint.Align.CENTER, 0xFFFFFFFF);
        }
    }

    private void drawMonitor(Canvas c) {
        float u = layout.unit, x = layout.left + u * 3, y = layout.top + u * 30, step = u * 3.3f;
        paint.setColor(0x90000000);
        c.drawRect(x - u, y - step, x + u * 36, y + step * 6.4f, paint);
        line(c, String.format(Locale.ROOT, "FPS %.0f  media %.0f", s.fps, s.avg), x, y);
        line(c, String.format(Locale.ROOT, "Fotograma %.1f ms", s.frame), x, y + step);
        line(c, String.format(Locale.ROOT, "CPU (hilo GL) %.1f ms", s.cpu), x, y + step * 2);
        line(c, s.gpu < 0 ? "GPU: no disponible" : String.format(Locale.ROOT, "GPU %.1f ms", s.gpu), x, y + step * 3);
        line(c, String.format(Locale.ROOT, "Heap Java %.1f / nativo %.1f MB", s.javaMb, s.nativeMb), x, y + step * 4);
        line(c, "Render " + s.w + "x" + s.h, x, y + step * 5);
        line(c, "Cajas dibujadas " + s.objects + " · draw calls " + s.calls, x, y + step * 6);
    }

    private void line(Canvas c, String value, float x, float y) {
        text(c, value, x, y, layout.unit * 2.6f, Paint.Align.LEFT, 0xFFB6FF9C);
    }

    private void bar(Canvas c, float x, float y, float w, float ratio, int color) {
        float h = layout.unit * 3;
        paint.setColor(0x80000000);
        c.drawRect(x, y, x + w, y + h, paint);
        paint.setColor(color);
        c.drawRect(x, y, x + w * Math.max(0, Math.min(1, ratio)), y + h, paint);
    }

    private void button(Canvas c, HudLayout.Circle b, String label, boolean active) {
        paint.setColor(active ? 0xAA1E88E5 : 0x55202B40);
        c.drawCircle(b.x, b.y, b.r, paint);
        text(c, label, b.x, b.y + layout.unit, layout.unit * 2.8f, Paint.Align.CENTER, 0xFFFFFFFF);
    }

    private void text(Canvas c, String value, float x, float y, float size, Paint.Align align, int color) {
        paint.setTextSize(size);
        paint.setTextAlign(align);
        paint.setColor(color);
        c.drawText(value, x, y, paint);
    }
}
