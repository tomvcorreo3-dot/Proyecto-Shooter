package com.vertex.shooter.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Build;
import android.view.DisplayCutout;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import com.vertex.shooter.controls.HudLayout;
import com.vertex.shooter.controls.TouchController;
import com.vertex.shooter.core.GameState;
import com.vertex.shooter.engine.GameSurface;
import com.vertex.shooter.optimization.PerfMonitor;
import com.vertex.shooter.systems.Game;
import com.vertex.shooter.systems.Menu;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Vista sobre la superficie 3D: recibe los toques y dibuja con Canvas lo que pide HudRenderer. */
public final class HudView extends View implements Painter {
    private final HudState s = new HudState();
    /** La instantánea que se está dibujando (solo la usa el hilo de interfaz). */
    private final HudState shown = new HudState();
    private final Game game;
    private final GameSurface surface;
    private final HudLayout layout = new HudLayout();
    private final TouchController touch;
    private final HudRenderer renderer;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final Typeface font = Typeface.create("sans-serif-condensed", Typeface.BOLD);
    private final float[] rect = new float[4];
    private Canvas canvas;
    private final float[] monitorValues = new float[9];
    private float leftInset, topInset, rightInset, bottomInset;
    private float fps, avg, frameMs, cpu, gpu = -1;
    private int renderW, renderH, objects, calls;
    /** Un botón de menú solo responde si el dedo bajó estando ya en el menú. */
    private boolean menuPress;
    /** Falso hasta que el 3D está listo: mientras, se muestra la pantalla de carga. */
    private boolean ready;
    private final long opened = System.currentTimeMillis();

    public HudView(Context context, Game game, GameSurface surface) {
        super(context);
        this.game = game;
        this.surface = surface;
        this.touch = new TouchController(layout, game.input);
        this.renderer = new HudRenderer(layout, touch, game.arena);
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
            ready = true;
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
        excludeGestures();
    }

    /** Que el gesto de "atrás" no salte al usar el joystick o el disparo junto al borde. */
    private void excludeGestures() {
        if (Build.VERSION.SDK_INT < 29 || layout.width <= 0) return;
        List<Rect> rects = new ArrayList<>();
        for (HudLayout.Circle c : new HudLayout.Circle[]{layout.stick, layout.jump}) {
            rects.add(new Rect(c.x < layout.width / 2 ? 0 : (int) (c.x - c.r), (int) (c.y - c.r),
                    c.x < layout.width / 2 ? (int) (c.x + c.r) : getWidth(), (int) (c.y + c.r)));
        }
        setSystemGestureExclusionRects(rects);
    }

    @Override
    @SuppressWarnings("deprecation")
    public WindowInsets onApplyWindowInsets(WindowInsets insets) {
        // Pantalla completa: las barras van ocultas y no hay que reservarles sitio; solo la muesca.
        leftInset = topInset = rightInset = bottomInset = 0;
        if (Build.VERSION.SDK_INT >= 28) {
            DisplayCutout cutout = insets.getDisplayCutout();
            if (cutout != null) {
                leftInset = cutout.getSafeInsetLeft();
                rightInset = cutout.getSafeInsetRight();
                topInset = cutout.getSafeInsetTop();
                bottomInset = cutout.getSafeInsetBottom();
            }
        }
        if (getWidth() > 0) {
            layout.resize(getWidth(), getHeight(), leftInset, topInset, rightInset, bottomInset);
            excludeGestures();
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
            if (!ready) return true;
            state = s.state;
            touch.uavVisible = s.uavReady;
            touch.strikeVisible = s.strikeReady;
        }

        if (state != GameState.PLAYING) {
            if (action == MotionEvent.ACTION_DOWN) {
                menuPress = true;
                renderer.pressed = buttonAt(e.getX(), e.getY());
                invalidate();
            }
            if (action == MotionEvent.ACTION_UP && menuPress) menuTap(e.getX(), e.getY());
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                menuPress = false;
                renderer.pressed = -1;
                invalidate();
            }
            return true;
        }
        menuPress = false;
        switch (action) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN:
                // Cada movimiento llega en cuanto ocurre, sin esperar al siguiente refresco.
                if (action == MotionEvent.ACTION_DOWN) requestUnbufferedDispatch(e);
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

    private int buttonAt(float x, float y) {
        int count;
        float drop;
        synchronized (s) {
            count = s.buttons;
            drop = HudRenderer.buttonDrop(s.page, s.board);
        }
        for (int i = 0; i < count; i++) {
            layout.menuButton(i, drop, rect);
            if (x >= rect[0] && x <= rect[2] && y >= rect[1] && y <= rect[3]) return i;
        }
        return -1;
    }

    private void menuTap(float x, float y) {
        int chosen = buttonAt(x, y);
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
    protected void onDraw(Canvas target) {
        canvas = target;
        float[] stats = monitorValues;
        boolean loading;
        synchronized (s) {
            loading = !ready;
            shown.set(s);
            stats[0] = fps; stats[1] = avg; stats[2] = frameMs; stats[3] = cpu; stats[4] = gpu;
            stats[5] = renderW; stats[6] = renderH; stats[7] = objects; stats[8] = calls;
        }
        if (loading) {
            drawLoading();
            return;
        }
        // Se dibuja fuera del candado para no frenar al hilo que renderiza el 3D.
        renderer.draw(this, shown);
        if (shown.state == GameState.PLAYING && shown.monitor) drawMonitor(stats);
    }

    private void drawLoading() {
        float u = layout.unit, cx = getWidth() / 2f, cy = getHeight() / 2f;
        long elapsed = System.currentTimeMillis() - opened;
        rect(0, 0, getWidth(), getHeight(), 0xFF0B101C);
        text("VÉRTICE", cx, cy - u * 4, u * 13, CENTER, 0xFFFFFFFF);
        polygon(0xFFFFB83D, cx - u * 22, cy, cx + u * 24, cy, cx + u * 22, cy + u, cx - u * 24, cy + u);
        for (int i = 0; i < 3; i++) {
            boolean on = elapsed / 220 % 3 == i;
            circle(cx + (i - 1) * u * 6, cy + u * 14, u * (on ? 1.6f : 1f), on ? 0xFFFFB83D : 0xFF6C7890);
        }
        text("Preparando el campo de batalla", cx, cy + u * 24, u * 3.4f, CENTER, 0xFFC3CCDA);
        postInvalidateDelayed(110);
    }

    private void drawMonitor(float[] v) {
        float u = layout.unit, x = layout.left + u * 40, y = layout.top + u * 30, step = u * 3.3f;
        String[] lines = {
                String.format(Locale.ROOT, "FPS %.0f  media %.0f", v[0], v[1]),
                String.format(Locale.ROOT, "Fotograma %.1f ms · CPU %.1f ms", v[2], v[3]),
                v[4] < 0 ? "GPU: no disponible" : String.format(Locale.ROOT, "GPU %.1f ms", v[4]),
                "Render " + (int) v[5] + "x" + (int) v[6] + " · instancias " + (int) v[7]
                        + " · draws " + (int) v[8],
        };
        for (int i = 0; i < lines.length; i++) text(lines[i], x, y + step * i, u * 2.6f, LEFT, 0xFFB6FF9C);
    }

    @Override
    public void rect(float left, float top, float right, float bottom, int color) {
        paint.setColor(color);
        canvas.drawRect(left, top, right, bottom, paint);
    }

    @Override
    public void gradient(float left, float top, float right, float bottom, int topColor, int bottomColor) {
        paint.setColor(0xFF000000);
        paint.setShader(new LinearGradient(0, top, 0, bottom, topColor, bottomColor, Shader.TileMode.CLAMP));
        canvas.drawRect(left, top, right, bottom, paint);
        paint.setShader(null);
    }

    @Override
    public void polygon(int color, float... xy) {
        path.reset();
        path.setFillType(Path.FillType.WINDING);
        path.moveTo(xy[0], xy[1]);
        for (int i = 2; i + 1 < xy.length; i += 2) path.lineTo(xy[i], xy[i + 1]);
        path.close();
        paint.setColor(color);
        canvas.drawPath(path, paint);
    }

    @Override
    public void circle(float x, float y, float radius, int color) {
        paint.setColor(color);
        canvas.drawCircle(x, y, radius, paint);
    }

    @Override
    public void ring(float x, float y, float radius, float width, int color) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(width);
        paint.setColor(color);
        canvas.drawCircle(x, y, radius, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    @Override
    public void line(float x0, float y0, float x1, float y1, float width, int color) {
        paint.setStrokeWidth(width);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setColor(color);
        canvas.drawLine(x0, y0, x1, y1, paint);
    }

    @Override
    public void text(String value, float x, float y, float size, int align, int color) {
        paint.setTypeface(font);
        paint.setTextSize(size);
        paint.setTextAlign(align == LEFT ? Paint.Align.LEFT : align == CENTER ? Paint.Align.CENTER : Paint.Align.RIGHT);
        paint.setColor(color);
        // Sobre paneles claros (texto oscuro) no hace falta sombra.
        if ((color & 0x00FFFFFF) > 0x404040) paint.setShadowLayer(size * 0.14f, 0, size * 0.06f, 0xC0000000);
        canvas.drawText(value, x, y, paint);
        paint.clearShadowLayer();
    }

    @Override
    public void scope(float x, float y, float radius, float width, float height, int color) {
        path.reset();
        path.setFillType(Path.FillType.EVEN_ODD);
        path.addRect(0, 0, width, height, Path.Direction.CW);
        path.addCircle(x, y, radius, Path.Direction.CW);
        paint.setColor(color);
        canvas.drawPath(path, paint);
    }
}
