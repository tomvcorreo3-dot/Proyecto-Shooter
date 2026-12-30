package com.vertex.shooter.engine;

import android.app.Activity;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import java.io.IOException;
import java.io.InputStream;
import com.vertex.shooter.audio.SoundEngine;
import com.vertex.shooter.graphics.GunAsset;
import com.vertex.shooter.graphics.Mesh;
import com.vertex.shooter.systems.Game;
import com.vertex.shooter.ui.HudView;

/** Punto de entrada. La orientación horizontal se fija en el manifiesto. */
public final class GameActivity extends Activity {
    private GameSurface surface;
    private HudView hud;
    private SoundEngine audio;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        SharedPreferences prefs = getSharedPreferences("vertice", MODE_PRIVATE);
        Game game = new Game(System.nanoTime());
        game.profile.decode(prefs.getString("profile", null), game.config);
        audio = new SoundEngine(this);
        surface = new GameSurface(this, game, audio, prefs, loadWings());
        hud = new HudView(this, game, surface);
        surface.attach(hud);
        FrameLayout root = new FrameLayout(this);
        root.addView(surface);
        root.addView(hud);
        setContentView(root);
    }

    private Mesh loadWings() {
        try (InputStream in = getAssets().open("wings.bin")) {
            return GunAsset.load(in);
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo cargar el arma", e);
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (!focused) return;
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (hud.onMainMenu()) super.onBackPressed();
        else {
            hud.releaseTouches();
            surface.back();
        }
    }

    @Override
    protected void onPause() {
        hud.releaseTouches();
        surface.pauseGame();
        surface.onPause();
        audio.pause();
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        surface.onResume();
        surface.resumeClock();
        audio.resume();
    }

    @Override
    protected void onDestroy() {
        audio.release();
        super.onDestroy();
    }
}
