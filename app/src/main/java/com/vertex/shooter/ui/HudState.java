package com.vertex.shooter.ui;

import com.vertex.shooter.combat.Soldier;
import com.vertex.shooter.core.GameState;
import com.vertex.shooter.systems.Game;
import com.vertex.shooter.systems.GameMode;
import com.vertex.shooter.systems.Menu;
import com.vertex.shooter.weapons.Weapon;
import com.vertex.shooter.weapons.WeaponType;

/** Copia del estado escrita por el hilo GL y leída por el hilo de interfaz. */
public final class HudState {
    public GameState state = GameState.MENU;
    public Menu.Page page = Menu.Page.MAIN;
    public String title = "", subtitle = "", weapon = "", banner = "";
    public final String[] labels = new String[Menu.MAX];
    public final String[] feed = new String[Game.FEED];
    public final int[] feedTeam = new int[Game.FEED];
    public int buttons, health, maxHealth = 100, ammo, reserve, grenades, allyScore, enemyScore,
            limit, seconds, respawn, level, blips;
    public float hitMarker, hurt, xpProgress, px, pz, yaw, uavTime, reload;
    /** Barras de la pantalla de equipamiento, de 0 a 1: daño, cadencia, precisión, cargador. */
    public final float[] stats = new float[4];
    public int winner;
    public boolean reloading, aiming, scoped, shotgun, dead, crouched, uavReady, strikeReady,
            zonesMode, monitor;
    public final float[] bx = new float[8], bz = new float[8];
    public final boolean[] enemy = new boolean[8];
    public final int[] zoneOwner = new int[3];
    public final float[] zoneProgress = new float[3];

    public void copy(Game g) {
        state = g.state;
        page = g.menu.page;
        title = g.menu.title(g);
        subtitle = g.menu.subtitle(g);
        buttons = g.menu.labels(g, labels);
        Weapon w = g.arsenal.current();
        weapon = w.type.label;
        ammo = w.ammo;
        reserve = w.reserve;
        reloading = w.isReloading();
        reload = w.reloadProgress();
        WeaponType pick = g.config.primary;
        stats[0] = Math.min(1f, pick.damage * pick.pellets / 130f);
        stats[1] = Math.min(1f, 0.08f / pick.interval);
        stats[2] = Math.max(0.1f, 1f - pick.spread * 12f);
        stats[3] = Math.min(1f, pick.magSize / 36f);
        winner = g.winner;
        health = g.player.health;
        maxHealth = g.player.maxHealth;
        grenades = g.grenadeCount;
        allyScore = (int) g.teamScore[0];
        enemyScore = (int) g.teamScore[1];
        limit = g.mode.scoreLimit;
        seconds = (int) Math.ceil(Math.max(0, g.timeLeft));
        dead = !g.player.alive();
        respawn = (int) Math.ceil(Math.max(0, g.player.respawnTimer));
        level = g.profile.level();
        xpProgress = g.profile.levelProgress();
        hitMarker = g.hitMarker;
        hurt = g.hurtFlash;
        aiming = g.aiming;
        scoped = g.aiming && w.type == WeaponType.SNIPER;
        shotgun = w.type == WeaponType.SHOTGUN;
        crouched = g.player.crouching;
        uavReady = g.uavReady;
        strikeReady = g.strikeReady;
        uavTime = g.uavTime;
        banner = g.bannerTime > 0 ? g.banner : "";
        for (int i = 0; i < Game.FEED; i++) {
            feed[i] = g.feedTime[i] > 0 ? g.feed[i] : null;
            feedTeam[i] = g.feedTeam[i];
        }
        zonesMode = g.mode == GameMode.ZONES;
        for (int i = 0; i < 3; i++) {
            zoneOwner[i] = g.zones[i].owner;
            zoneProgress[i] = g.zones[i].progress;
        }
        px = g.player.x;
        pz = g.player.z;
        yaw = g.player.yaw;
        monitor = g.config.showMonitor;
        blips = 0;
        for (Soldier s : g.soldiers) {
            if (s == g.player || !s.alive()) continue;
            // Un enemigo solo aparece en el minimapa si dispara o con el radar activo.
            if (s.team == Soldier.ENEMY && s.reveal <= 0 && g.uavTime <= 0) continue;
            bx[blips] = s.x;
            bz[blips] = s.z;
            enemy[blips] = s.team == Soldier.ENEMY;
            blips++;
        }
    }
}
