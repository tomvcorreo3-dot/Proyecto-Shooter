package com.vertex.shooter.engine;

import android.content.Context;
import android.opengl.GLSurfaceView;
import android.os.Debug;
import android.os.SystemClock;
import com.vertex.shooter.core.GameState;
import com.vertex.shooter.graphics.SceneRenderer;
import com.vertex.shooter.optimization.PerfMonitor;
import com.vertex.shooter.systems.Game;
import com.vertex.shooter.ui.HudView;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/** Bucle principal en el hilo de OpenGL: actualizar, dibujar, medir y limitar FPS. */
public final class GameSurface extends GLSurfaceView implements GLSurfaceView.Renderer {
    private final Game game;
    private final SceneRenderer scene = new SceneRenderer();
    private final PerfMonitor perf = new PerfMonitor();
    private final GpuTimer gpu = new GpuTimer();
    private HudView hud;

    private int renderW, renderH;
    private long lastFrame, lastHud, lastMemory;
    private float javaMb, nativeMb;
    private float appliedScale = 1f;

    public GameSurface(Context context, Game game) {
        super(context);
        this.game = game;
        setEGLContextClientVersion(3);
        setPreserveEGLContextOnPause(true);
        setRenderer(this);
    }

    public void attach(HudView hud) { this.hud = hud; }

    @Override
    public void onSurfaceCreated(GL10 unused, EGLConfig config) {
        scene.create();
        gpu.create();
        lastFrame = 0;
    }

    @Override
    public void onSurfaceChanged(GL10 unused, int width, int height) {
        renderW = width;
        renderH = height;
        scene.resize(width, height);
    }

    @Override
    public void onDrawFrame(GL10 unused) {
        limitFps();
        long now = System.nanoTime();
        float interval = lastFrame == 0 ? 16.7f : (now - lastFrame) / 1_000_000f;
        lastFrame = now;

        applyRenderScale();
        game.update(interval / 1000f);
        gpu.begin();
        scene.draw(game);
        gpu.end();
        perf.gpuMs = gpu.lastMs;
        perf.frame(interval, (System.nanoTime() - now) / 1_000_000f);
        publish();
    }

    private void limitFps() {
        int cap = game.state == GameState.PLAYING ? game.config.fpsCap : 30;
        if (cap <= 0 || lastFrame == 0) return;
        long remaining = 1_000_000_000L / cap - (System.nanoTime() - lastFrame);
        // Margen de 1 ms para no perder el siguiente vsync.
        if (remaining > 1_000_000L) SystemClock.sleep((remaining - 1_000_000L) / 1_000_000L);
    }

    private void applyRenderScale() {
        float scale = game.config.quality.renderScale;
        if (scale == appliedScale) return;
        appliedScale = scale;
        post(() -> {
            if (scale >= 1f) getHolder().setSizeFromLayout();
            else getHolder().setFixedSize(Math.round(getWidth() * scale), Math.round(getHeight() * scale));
        });
    }

    /** Envía al HUD una copia del estado a ~30 Hz. */
    private void publish() {
        if (hud == null) return;
        long ms = SystemClock.uptimeMillis();
        if (ms - lastHud < 33) return;
        lastHud = ms;
        if (ms - lastMemory > 1000) {
            lastMemory = ms;
            Runtime rt = Runtime.getRuntime();
            javaMb = (rt.totalMemory() - rt.freeMemory()) / 1048576f;
            nativeMb = Debug.getNativeHeapAllocatedSize() / 1048576f;
        }
        hud.publish(game, perf, renderW, renderH, scene.visibleObjects, scene.drawCalls, javaMb, nativeMb);
    }

    public void pauseGame() {
        queueEvent(() -> {
            if (game.state == GameState.PLAYING) game.state = GameState.PAUSED;
            publishNow();
        });
    }

    public void publishNow() {
        lastHud = 0;
        publish();
    }

    public void resumeClock() {
        queueEvent(() -> lastFrame = 0);
    }
}
