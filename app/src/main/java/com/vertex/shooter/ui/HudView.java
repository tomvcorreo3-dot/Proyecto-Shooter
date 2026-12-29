package com.vertex.shooter.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.Build;
import android.view.DisplayCutout;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import com.vertex.shooter.controls.HudLayout;
import com.vertex.shooter.controls.TouchController;
import com.vertex.shooter.core.GameState;
import com.vertex.shooter.engine.GameSurface;
import com.vertex.shooter.levels.Arena;
import com.vertex.shooter.optimization.PerfMonitor;
import com.vertex.shooter.physics.Box;
import com.vertex.shooter.systems.Game;
import com.vertex.shooter.systems.Menu;
import java.util.Locale;

/** HUD, controles y menús dibujados con Canvas sobre la superficie 3D. */
public final class HudView extends View {
    private static final int ALLY = 0xFF4FA8FF, ENEMY = 0xFFFF5252, NEUTRAL = 0xFFB0B8C4;

    private final HudState s = new HudState();
    private final Game game;
    private final GameSurface surface;
    private final HudLayout layout = new HudLayout();
    private final TouchController touch;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final float[] rect = new float[4];
    private float leftInset, topInset, rightInset, bottomInset;
    private float fps, avg, frameMs, cpu, gpu = -1;
    private int renderW, renderH, objects, calls;
    /** Un botón de menú solo responde si el dedo bajó estando ya en el menú. */
    private boolean menuPress;

    public HudView(Context context, Game game, GameSurface surface) {
        super(context);
        this.game = game;
        this.surface = surface;
        this.touch = new TouchController(layout, game.input);
    }

    /** Llamado desde el hilo GL. */
    public void publish(Game g, PerfMonitor p, int w, int h, int drawn, int drawCalls) {
        synchronized (s) {
            s.copy(g);
            fps = p.fps;
            avg = p.avgFps;
            frameMs = p.frameMs;
            cpu = p.cpuMs;
            gpu = p.gpuMs;
            renderW = w;
            renderH = h;
            objects = drawn;
            calls = drawCalls;
        }
        postInvalidate();
    }

    public void releaseTouches() { touch.releaseAll(); }

    /** @return true si "atrás" debe cerrar la aplicación. */
    public boolean onMainMenu() {
        synchronized (s) { return s.state == GameState.MENU && s.page == Menu.Page.MAIN; }
    }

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
        synchronized (s) {
            state = s.state;
            touch.uavVisible = s.uavReady;
            touch.strikeVisible = s.strikeReady;
        }

        if (state != GameState.PLAYING) {
            if (action == MotionEvent.ACTION_DOWN) menuPress = true;
            if (action == MotionEvent.ACTION_UP && menuPress) menuTap(e.getX(), e.getY());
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

    private void menuTap(float x, float y) {
        int chosen = -1, count;
        synchronized (s) { count = s.buttons; }
        for (int i = 0; i < count; i++) {
            layout.menuButton(i, rect);
            if (x >= rect[0] && x <= rect[2] && y >= rect[1] && y <= rect[3]) chosen = i;
        }
        if (chosen < 0) return;
        final int pick = chosen;
        touch.releaseAll();
        // Los cambios se aplican en el hilo del juego.
        surface.queueEvent(() -> {
            game.menu.select(game, pick);
            surface.publishNow();
        });
    }

    // ---------------------------------------------------------------- Dibujo

    @Override
    protected void onDraw(Canvas canvas) {
        synchronized (s) {
            if (s.state == GameState.PLAYING) {
                drawHud(canvas);
                if (s.monitor) drawMonitor(canvas);
            } else drawMenu(canvas);
        }
    }

    private void drawHud(Canvas c) {
        float u = layout.unit, cx = layout.width / 2, cy = layout.height / 2;
        if (s.scoped) drawScope(c);
        if (s.hurt > 0) c.drawColor(((int) (s.hurt * 300) << 24) | 0xC01818);

        if (!s.dead) drawCrosshair(c, cx, cy);
        drawMinimap(c);
        drawScore(c, cx);

        // Vida, arma y munición
        float low = layout.bottom;
        bar(c, cx - u * 20, low - u * 21, u * 40, u * 2.5f, s.health / (float) s.maxHealth,
                s.health > 35 ? 0xFF35D07F : ENEMY);
        String ammo = s.reloading ? "RECARGANDO…" : s.ammo + " / " + s.reserve;
        text(c, s.weapon + "  ·  Nv " + s.level, cx, low - u * 13, u * 3.6f, Paint.Align.CENTER, 0xFFB8C4D8);
        text(c, ammo, cx, low - u * 4.5f, u * 6, Paint.Align.CENTER, 0xFFFFFFFF);

        for (int i = 0; i < s.feed.length; i++) {
            if (s.feed[i] == null) continue;
            text(c, s.feed[i], layout.right - u * 40, layout.top + u * (18 + i * 4.5f), u * 3.2f,
                    Paint.Align.RIGHT, s.feedTeam[i] == 0 ? ALLY : ENEMY);
        }
        if (!s.banner.isEmpty()) text(c, s.banner, cx, cy - u * 20, u * 5, Paint.Align.CENTER, 0xFFFFE27A);
        if (s.dead) {
            text(c, "HAS CAÍDO", cx, cy - u * 6, u * 8, Paint.Align.CENTER, ENEMY);
            text(c, "Reapareces en " + s.respawn, cx, cy + u * 3, u * 4.5f, Paint.Align.CENTER, 0xFFFFFFFF);
        }

        // Joystick
        paint.setColor(0x44FFFFFF);
        c.drawCircle(layout.stick.x, layout.stick.y, layout.stick.r, paint);
        ring(c, layout.stick, 0x99FFFFFF);
        paint.setColor(0xCCFFFFFF);
        c.drawCircle(layout.stick.x + touch.knobX * layout.stick.r,
                layout.stick.y + touch.knobY * layout.stick.r, layout.stick.r * 0.42f, paint);

        button(c, layout.fire, "FUEGO", false);
        button(c, layout.fireLeft, "FUEGO", false);
        button(c, layout.aim, "MIRA", s.aiming);
        button(c, layout.jump, "SALTO", false);
        button(c, layout.crouch, "AGACHAR", s.crouched);
        button(c, layout.reload, "RECARGA", false);
        button(c, layout.swap, "ARMA", false);
        button(c, layout.grenade, "GRANADA " + s.grenades, false);
        if (s.uavReady) button(c, layout.uav, "RADAR", true);
        if (s.strikeReady) button(c, layout.strike, "AÉREO", true);
        button(c, layout.pause, "II", false);
    }

    private void drawCrosshair(Canvas c, float cx, float cy) {
        float u = layout.unit;
        if (s.scoped) {
            paint.setColor(s.hitMarker > 0 ? ENEMY : 0xFF000000);
            paint.setStrokeWidth(u * 0.3f);
            c.drawLine(cx - u * 44, cy, cx + u * 44, cy, paint);
            c.drawLine(cx, cy - u * 44, cx, cy + u * 44, paint);
            return;
        }
        paint.setColor(s.hitMarker > 0 ? 0xFFFF4040 : 0xE6FFFFFF);
        paint.setStrokeWidth(u * 0.5f);
        float gap = u * (s.aiming ? 0.6f : s.shotgun ? 3.6f : 1.8f), len = u * 2.2f;
        c.drawLine(cx - gap - len, cy, cx - gap, cy, paint);
        c.drawLine(cx + gap, cy, cx + gap + len, cy, paint);
        c.drawLine(cx, cy - gap - len, cx, cy - gap, paint);
        c.drawLine(cx, cy + gap, cx, cy + gap + len, paint);
    }

    /** Negro alrededor de un círculo central. */
    private void drawScope(Canvas c) {
        path.reset();
        path.setFillType(Path.FillType.EVEN_ODD);
        path.addRect(0, 0, layout.width, layout.height, Path.Direction.CW);
        path.addCircle(layout.width / 2, layout.height / 2, layout.unit * 44, Path.Direction.CW);
        paint.setColor(0xF2000000);
        c.drawPath(path, paint);
    }

    private void drawScore(Canvas c, float cx) {
        float u = layout.unit, y = layout.top + u * 3;
        paint.setColor(0x90000000);
        c.drawRect(cx - u * 36, y, cx + u * 36, y + u * 8, paint);
        text(c, String.valueOf(s.allyScore), cx - u * 29, y + u * 6, u * 5.5f, Paint.Align.CENTER, ALLY);
        text(c, String.valueOf(s.enemyScore), cx + u * 29, y + u * 6, u * 5.5f, Paint.Align.CENTER, ENEMY);
        text(c, String.format(Locale.ROOT, "%d:%02d", s.seconds / 60, s.seconds % 60), cx, y + u * 5,
                u * 4.5f, Paint.Align.CENTER, 0xFFFFFFFF);
        text(c, "meta " + s.limit, cx, y + u * 7.6f, u * 2.2f, Paint.Align.CENTER, NEUTRAL);
        bar(c, cx - u * 23, y + u * 3, u * 14, u * 2, s.allyScore / (float) s.limit, ALLY);
        bar(c, cx + u * 9, y + u * 3, u * 14, u * 2, s.enemyScore / (float) s.limit, ENEMY);
        if (!s.zonesMode) return;
        for (int i = 0; i < 3; i++) {
            float x = cx + (i - 1) * u * 10, zy = y + u * 13;
            paint.setColor((teamColor(s.zoneOwner[i]) & 0x00FFFFFF) | 0xCC000000);
            c.drawCircle(x, zy, u * 3.6f, paint);
            bar(c, x - u * 3.6f, zy + u * 4.4f, u * 7.2f, u, Math.abs(s.zoneProgress[i]),
                    s.zoneProgress[i] > 0 ? ALLY : ENEMY);
            text(c, String.valueOf((char) ('A' + i)), x, zy + u * 1.4f, u * 4, Paint.Align.CENTER, 0xFF000000);
        }
    }

    private void drawMinimap(Canvas c) {
        float u = layout.unit, size = u * 30, x = layout.left + u * 3, y = layout.top + u * 3;
        float k = size / (Arena.HALF * 2), cx = x + size / 2, cy = y + size / 2;
        paint.setColor(0xB0101624);
        c.drawRect(x, y, x + size, y + size, paint);
        paint.setColor(0xFF556079);
        for (Box b : game.arena.boxes) {
            if (b.minX < -Arena.HALF || b.maxX > Arena.HALF || b.minZ < -Arena.HALF || b.maxZ > Arena.HALF) continue;
            c.drawRect(cx + b.minX * k, cy + b.minZ * k, cx + b.maxX * k, cy + b.maxZ * k, paint);
        }
        if (s.zonesMode) {
            for (int i = 0; i < 3; i++) {
                float zx = cx + game.arena.zones[i][0] * k, zz = cy + game.arena.zones[i][1] * k;
                text(c, String.valueOf((char) ('A' + i)), zx, zz + u * 1.4f, u * 4, Paint.Align.CENTER,
                        teamColor(s.zoneOwner[i]));
            }
        }
        for (int i = 0; i < s.blips; i++) {
            paint.setColor(s.enemy[i] ? ENEMY : ALLY);
            c.drawCircle(cx + s.bx[i] * k, cy + s.bz[i] * k, u * 0.9f, paint);
        }
        float px = cx + s.px * k, py = cy + s.pz * k;
        paint.setColor(0xFFFFE27A);
        c.drawCircle(px, py, u * 1.1f, paint);
        paint.setStrokeWidth(u * 0.6f);
        c.drawLine(px, py, px - (float) Math.sin(s.yaw) * u * 3, py - (float) Math.cos(s.yaw) * u * 3, paint);
        if (s.uavTime > 0) text(c, "RADAR " + (int) s.uavTime, cx, y + size + u * 3.5f, u * 3,
                Paint.Align.CENTER, 0xFFFFE27A);
    }

    private static int teamColor(int team) { return team == 0 ? ALLY : team == 1 ? ENEMY : NEUTRAL; }

    private void drawMenu(Canvas c) {
        float u = layout.unit, cx = layout.width / 2;
        c.drawColor(0xD00A0F1A);
        text(c, s.title, cx, layout.height * 0.17f, u * 11, Paint.Align.CENTER, 0xFF5CE1FF);
        text(c, s.subtitle, cx, layout.height * 0.25f, u * 4.2f, Paint.Align.CENTER, 0xFFB8C4D8);
        for (int i = 0; i < s.buttons; i++) {
            layout.menuButton(i, rect);
            paint.setColor(i == 0 ? 0xFF1E88E5 : 0xFF202B40);
            c.drawRoundRect(rect[0], rect[1], rect[2], rect[3], u * 3, u * 3, paint);
            text(c, s.labels[i], (rect[0] + rect[2]) / 2, rect[1] + u * 8.3f, u * 4.6f,
                    Paint.Align.CENTER, 0xFFFFFFFF);
        }
        if (s.state == GameState.ENDED || s.state == GameState.MENU) {
            bar(c, cx - u * 40, layout.bottom - u * 5, u * 80, u * 2, s.xpProgress, 0xFFFFC94D);
        }
    }

    private void drawMonitor(Canvas c) {
        float u = layout.unit, x = layout.left + u * 40, y = layout.top + u * 18, step = u * 3.3f;
        String[] lines = {
                String.format(Locale.ROOT, "FPS %.0f  media %.0f", fps, avg),
                String.format(Locale.ROOT, "Fotograma %.1f ms · CPU %.1f ms", frameMs, cpu),
                gpu < 0 ? "GPU: no disponible" : String.format(Locale.ROOT, "GPU %.1f ms", gpu),
                "Render " + renderW + "x" + renderH + " · cajas " + objects + " · draws " + calls,
        };
        for (int i = 0; i < lines.length; i++) {
            text(c, lines[i], x, y + step * i, u * 2.6f, Paint.Align.LEFT, 0xFFB6FF9C);
        }
    }

    private void bar(Canvas c, float x, float y, float w, float h, float ratio, int color) {
        paint.setColor(0x80000000);
        c.drawRect(x, y, x + w, y + h, paint);
        paint.setColor(color);
        c.drawRect(x, y, x + w * Math.max(0, Math.min(1, ratio)), y + h, paint);
    }

    private void ring(Canvas c, HudLayout.Circle b, int color) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(layout.unit * 0.5f);
        paint.setColor(color);
        c.drawCircle(b.x, b.y, b.r, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    /** Relleno claro y borde blanco para que se vean sobre cualquier fondo. */
    private void button(Canvas c, HudLayout.Circle b, String label, boolean active) {
        boolean held = touch.isHeld(b);
        paint.setColor(held ? 0xE64FA8FF : active ? 0xCC1E88E5 : 0x88566380);
        c.drawCircle(b.x, b.y, b.r, paint);
        ring(c, b, 0xE6FFFFFF);
        float size = layout.unit * (label.length() > 7 ? 2.4f : 3f);
        paint.setShadowLayer(layout.unit * 0.6f, 0, 0, 0xFF000000);
        text(c, label, b.x, b.y + layout.unit, size, Paint.Align.CENTER, 0xFFFFFFFF);
        paint.clearShadowLayer();
    }

    private void text(Canvas c, String value, float x, float y, float size, Paint.Align align, int color) {
        paint.setTextSize(size);
        paint.setTextAlign(align);
        paint.setColor(color);
        c.drawText(value, x, y, paint);
    }
}
