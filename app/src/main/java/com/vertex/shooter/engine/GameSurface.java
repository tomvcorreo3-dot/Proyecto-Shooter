package com.vertex.shooter.engine;

import android.content.Context;
import android.content.SharedPreferences;
import android.opengl.GLSurfaceView;
import android.os.SystemClock;
import com.vertex.shooter.audio.SoundEngine;
import com.vertex.shooter.core.GameState;
import com.vertex.shooter.graphics.Mesh;
import com.vertex.shooter.graphics.SceneRenderer;
import com.vertex.shooter.optimization.PerfMonitor;
import com.vertex.shooter.systems.Game;
import com.vertex.shooter.ui.HudView;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/** Bucle principal en el hilo de OpenGL: actualizar, dibujar, medir y limitar FPS. */
public final class GameSurface extends GLSurfaceView implements GLSurfaceView.Renderer {
    private final Game game;
    private final SceneRenderer scene;
    private final PerfMonitor perf = new PerfMonitor();
    private final GpuTimer gpu = new GpuTimer();
    private HudView hud;

    private int renderW, renderH;
    private long lastFrame, lastHud;
    private final SoundEngine audio;
    private final SharedPreferences prefs;
    private volatile float appliedScale = 1f;

    public GameSurface(Context context, Game game, SoundEngine audio, SharedPreferences prefs, Mesh wings) {
        super(context);
        this.game = game;
        this.audio = audio;
        this.prefs = prefs;
        this.scene = new SceneRenderer(wings);
        setEGLContextClientVersion(3);
        setEGLConfigChooser(new SmoothConfig());
        setPreserveEGLContextOnPause(true);
        setRenderer(this);
    }

    public void attach(HudView hud) { this.hud = hud; }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        super.onSizeChanged(w, h, oldW, oldH);
        // Al ocultarse las barras cambia el tamaño: la resolución reducida se recalcula.
        appliedScale = -1;
    }

    @Override
    public void onSurfaceCreated(GL10 unused, EGLConfig config) {
        scene.create(game);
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
        flush();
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
        hud.publish(game, perf, renderW, renderH, scene.visibleObjects, scene.drawCalls);
    }

    /** Reproduce los sonidos pendientes y guarda el progreso si cambió. */
    private void flush() {
        if (game.config.sound) {
            for (int i = 0; i < game.sounds.size; i++) audio.play(game.sounds.ids[i], game.sounds.volumes[i]);
        }
        game.sounds.clear();
        if (game.profileDirty) {
            game.profileDirty = false;
            prefs.edit().putString("profile", game.profile.encode(game.config)).apply();
        }
    }

    public void pauseGame() {
        queueEvent(() -> {
            game.pause();
            publishNow();
        });
    }

    public void back() {
        queueEvent(() -> {
            game.back();
            publishNow();
        });
    }

    public void publishNow() {
        flush();
        lastHud = 0;
        publish();
    }

    public void resumeClock() {
        queueEvent(() -> lastFrame = 0);
    }
}
