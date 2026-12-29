package com.vertex.shooter.engine;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import com.vertex.shooter.systems.Game;
import com.vertex.shooter.ui.HudView;

/** Punto de entrada. La orientación horizontal se fija en el manifiesto. */
public final class GameActivity extends Activity {
    private GameSurface surface;
    private HudView hud;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        Game game = new Game(System.nanoTime());
        surface = new GameSurface(this, game);
        hud = new HudView(this, game, surface);
        surface.attach(hud);
        FrameLayout root = new FrameLayout(this);
        root.addView(surface);
        root.addView(hud);
        setContentView(root);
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
    protected void onPause() {
        hud.releaseTouches();
        surface.pauseGame();
        surface.onPause();
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        surface.onResume();
        surface.resumeClock();
    }
}
