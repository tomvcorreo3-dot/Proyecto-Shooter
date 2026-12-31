package com.vertex.shooter.engine;

import android.content.Context;
import android.content.SharedPreferences;
import android.opengl.GLSurfaceView;
import android.os.Build;
import android.os.SystemClock;
import android.view.Surface;
import com.vertex.shooter.audio.SoundEngine;
import com.vertex.shooter.core.GameState;
import com.vertex.shooter.graphics.Mesh;
import com.vertex.shooter.graphics.SceneRenderer;
import com.vertex.shooter.optimization.PerfMonitor;
import com.vertex.shooter.optimization.QualityProfile;
import com.vertex.shooter.optimization.ResolutionScaler;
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
    private final ResolutionScaler scaler = new ResolutionScaler();
    private QualityProfile scaledFor;
    private int frameRate = -1;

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
        frameRate = -1;
    }

    @Override
    public void onSurfaceChanged(GL10 unused, int width, int height) {
        renderW = width;
        renderH = height;
        frameRate = -1;
        scene.resize(width, height);
    }

    @Override
    public void onDrawFrame(GL10 unused) {
        limitFps();
        long now = System.nanoTime();
        float interval = lastFrame == 0 ? 16.7f : (now - lastFrame) / 1_000_000f;
        lastFrame = now;

        applyFrameRate();
        adapt(interval);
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

    /** En pantallas de 90 o 120 Hz, pide el ritmo del límite de FPS para que no vaya a tirones. */
    private void applyFrameRate() {
        if (Build.VERSION.SDK_INT < 30 || game.config.fpsCap == frameRate) return;
        frameRate = game.config.fpsCap;
        Surface target = getHolder().getSurface();
        if (!target.isValid()) return;
        try {
            target.setFrameRate(frameRate, Surface.FRAME_RATE_COMPATIBILITY_DEFAULT);
        } catch (IllegalStateException | IllegalArgumentException ignored) {
            // Es solo una preferencia: sin ella se sigue igual.
        }
    }

    private void adapt(float interval) {
        if (game.config.quality != scaledFor) {
            scaledFor = game.config.quality;
            scaler.reset();
        }
        if (game.state != GameState.PLAYING) return;
        int cap = game.config.fpsCap;
        scaler.frame(interval, cap <= 0 ? 16.7f : 1000f / cap);
    }

    private void applyRenderScale() {
        float scale = game.config.quality.renderScale * scaler.factor();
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
            for (int i = 0; i < game.sounds.size; i++) {
                audio.play(game.sounds.ids[i], game.sounds.volumes[i], game.sounds.pans[i]);
            }
        }
        audio.ambient(game.config.sound && game.state == GameState.PLAYING);
        game.sounds.clear();
        if (game.profileDirty) {
            game.profileDirty = false;
            prefs.edit().putString("profile", game.profile.encode(game.config)).apply();
        }
    }

    public void pauseGame() {
        queueEvent(() -> {
            game.pause();
            game.profileDirty = true; // por si Android cierra la aplicación en segundo plano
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
