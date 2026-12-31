package com.vertex.shooter.ui;

import static com.vertex.shooter.ui.Painter.CENTER;
import static com.vertex.shooter.ui.Painter.LEFT;
import static com.vertex.shooter.ui.Painter.RIGHT;

import com.vertex.shooter.controls.HudLayout;
import com.vertex.shooter.controls.TouchController;
import com.vertex.shooter.core.GameState;
import com.vertex.shooter.levels.Arena;
import com.vertex.shooter.physics.Box;
import com.vertex.shooter.systems.Menu;
import java.util.Locale;

/** Diseño del HUD y de los menús. */
public final class HudRenderer {
    private static final int ALLY = 0xFF4FB3FF, ENEMY = 0xFFFF5A4D, AMBER = 0xFFFFB83D, WHITE = 0xFFFFFFFF,
            MUTED = 0xFFC3CCDA, PANEL = 0xC0101724, INK = 0xFF141A26;

    private final HudLayout layout;
    private final TouchController touch;
    private final Arena arena;
    private final float[] rect = new float[4];
    private Painter p;
    private float u;
    /** Botón de menú que se está tocando, o -1. */
    public int pressed = -1;
    private int screen = -1;
    private float since;

    public HudRenderer(HudLayout layout, TouchController touch, Arena arena) {
        this.layout = layout;
        this.touch = touch;
        this.arena = arena;
    }

    public void draw(Painter painter, HudState s) {
        p = painter;
        u = layout.unit;
        if (s.state == GameState.PLAYING) hud(s);
        else menu(s);
    }

    /** Cuánto bajan los botones en cada pantalla, en unidades. */
    public static float buttonDrop(Menu.Page page, boolean board) {
        return page == Menu.Page.LOADOUT ? 35 : board ? 46 : 0;
    }

    /** El mismo color con menos opacidad. */
    private static int fade(int color, float k) {
        int a = (int) ((color >>> 24) * Math.max(0, Math.min(1, k)));
        return a << 24 | (color & 0xFFFFFF);
    }

    private static float ease(float t) {
        float k = 1 - Math.max(0, Math.min(1, t));
        return 1 - k * k * k;
    }

    /** Panel con las esquinas recortadas. */
    private void panel(float l, float t, float r, float b, float cut, int color) {
        p.polygon(color, l + cut, t, r, t, r, b - cut, r - cut, b, l, b, l, t + cut);
    }

    // ---------------------------------------------------------------- Partida

    private void hud(HudState s) {
        float cx = layout.width / 2, cy = layout.height / 2;
        if (s.scoped) scope(s, cx, cy);
        if (s.hurt > 0 || (!s.dead && s.health < 35)) {
            int a = (int) (Math.max(s.hurt * 2.2f, s.health < 35 ? 0.45f : 0) * 255);
            vignette(Math.min(200, a) << 24 | 0xC0120C);
        }
        if (!s.dead) {
            damageArcs(s, cx, cy);
            crosshair(s, cx, cy);
            prompts(s, cx, cy);
        }
        minimap(s);
        score(s, cx);
        status(s, cx);

        for (int i = 0; i < s.feed.length; i++) {
            if (s.feed[i] == null) continue;
            float y = layout.top + u * (18 + i * 4.8f), right = layout.right - u * 40;
            panel(right - u * 36, y - u * 3.4f, right + u * 1.5f, y + u * 1.1f, u, 0x90101724);
            p.rect(right + u * 0.7f, y - u * 3.4f, right + u * 1.5f, y + u * 1.1f, s.feedTeam[i] == 0 ? ALLY : ENEMY);
            p.text(s.feed[i], right - u * 0.5f, y, u * 3f, RIGHT, s.feedTeam[i] == 0 ? ALLY : ENEMY);
        }
        if (!s.banner.isEmpty()) {
            // Entra deslizándose y se desvanece al final.
            float in = ease((2.2f - s.bannerTime) / 0.22f), alpha = Math.min(in, s.bannerTime / 0.3f);
            float y = cy - u * 21 - (1 - in) * u * 6, half = u * 34 * (0.6f + 0.4f * in);
            panel(cx - half, y - u * 5, cx + half, y + u * 2.4f, u * 2, fade(PANEL, alpha));
            p.rect(cx - half, y + u * 1.6f, cx + half, y + u * 2.4f, fade(AMBER, alpha));
            p.text(s.banner, cx, y, u * 4f, CENTER, fade(AMBER, alpha));
        }
        if (s.killTime > 0 && !s.dead) killPopup(s, cx, cy);
        if (s.dead) {
            p.rect(0, cy - u * 14, layout.width, cy + u * 8, 0xA0200808);
            p.text("HAS CAÍDO", cx, cy - u * 3, u * 9, CENTER, ENEMY);
            p.text("Reapareces en " + s.respawn, cx, cy + u * 4.5f, u * 4, CENTER, WHITE);
        }
        controls(s);
    }

    /** Cuñas rojas que señalan desde dónde disparan. */
    private void damageArcs(HudState s, float cx, float cy) {
        for (int i = 0; i < s.hurtAlpha.length; i++) {
            if (s.hurtAlpha[i] <= 0) continue;
            float[] xy = new float[14];
            for (int k = 0; k < 7; k++) {
                // Arco exterior de cinco puntos y dos puntos interiores que lo cierran.
                float at = k < 5 ? s.hurtAngle[i] + (k - 2) * 0.17f : s.hurtAngle[i] + (k == 5 ? 0.2f : -0.2f);
                float r = u * (k < 5 ? (k == 2 ? 23f : 21f) : 18f);
                xy[k * 2] = cx + (float) Math.sin(at) * r;
                xy[k * 2 + 1] = cy - (float) Math.cos(at) * r;
            }
            p.polygon(fade(0xD0FF3B2F, s.hurtAlpha[i]), xy);
        }
    }

    private void prompts(HudState s, float cx, float cy) {
        if (s.reloading || s.scoped) return;
        boolean dry = s.ammo == 0 && s.reserve == 0;
        if (!dry && !(s.ammo * 4 <= s.magSize && s.reserve > 0)) return;
        float blink = 0.65f + 0.35f * (float) Math.sin(s.clock * 9);
        p.text(dry ? "SIN MUNICIÓN" : "RECARGA", cx, cy + u * 10, u * 3.4f, CENTER,
                fade(dry || s.ammo == 0 ? ENEMY : AMBER, blink));
    }

    private void killPopup(HudState s, float cx, float cy) {
        float age = 1.8f - s.killTime, pop = 1 + 0.5f * (1 - ease(age / 0.18f));
        float alpha = Math.min(1f, s.killTime / 0.35f), y = cy + u * 17;
        int color = s.killHead ? AMBER : WHITE;
        float k = u * 2.2f * pop, x = cx, iy = y - u * 6.6f;
        p.polygon(fade(ENEMY, alpha), x, iy - k, x + k, iy, x, iy + k, x - k, iy);
        p.polygon(fade(WHITE, alpha), x, iy - k * 0.45f, x + k * 0.45f, iy, x, iy + k * 0.45f, x - k * 0.45f, iy);
        p.text("ELIMINASTE A " + s.killName.toUpperCase(Locale.ROOT), cx, y, u * 3.6f * pop, CENTER, fade(color, alpha));
        p.text(s.killHead ? "+150  TIRO A LA CABEZA" : "+100", cx, y + u * 4.6f, u * 3f, CENTER, fade(AMBER, alpha));
    }

    private void vignette(int color) {
        float w = layout.width, h = layout.height, e = u * 22;
        p.gradient(0, 0, w, e, color, color & 0x00FFFFFF);
        p.gradient(0, h - e, w, h, color & 0x00FFFFFF, color);
        p.rect(0, 0, u * 3, h, color);
        p.rect(w - u * 3, 0, w, h, color);
    }

    private void scope(HudState s, float cx, float cy) {
        float r = u * 44;
        p.scope(cx, cy, r, layout.width, layout.height, 0xF5020306);
        p.ring(cx, cy, r, u * 1.6f, 0xFF101216);
        int c = s.hitMarker > 0 ? ENEMY : 0xFF05070A;
        p.line(cx - r, cy, cx - u * 3, cy, u * 0.6f, c);
        p.line(cx + u * 3, cy, cx + r, cy, u * 0.6f, c);
        p.line(cx, cy + u * 3, cx, cy + r, u * 0.6f, c);
        p.line(cx, cy - r, cx, cy - u * 3, u * 0.25f, c);
        for (int i = 1; i <= 4; i++) p.line(cx - u, cy + i * u * 6, cx + u, cy + i * u * 6, u * 0.3f, c);
        p.circle(cx, cy, u * 0.45f, 0xFFFF3030);
    }

    private void crosshair(HudState s, float cx, float cy) {
        if (!s.scoped) {
            float gap = u * (s.aiming ? 0.9f : s.shotgun ? 3.6f : 1.8f), len = u * (s.aiming ? 1.2f : 2.2f);
            for (int i = 0; i < 4; i++) {
                float dx = i == 0 ? -1 : i == 1 ? 1 : 0, dy = i == 2 ? -1 : i == 3 ? 1 : 0;
                p.line(cx + dx * gap, cy + dy * gap, cx + dx * (gap + len), cy + dy * (gap + len), u * 0.8f, 0x80000000);
                p.line(cx + dx * gap, cy + dy * gap, cx + dx * (gap + len), cy + dy * (gap + len), u * 0.4f, WHITE);
            }
            p.circle(cx, cy, u * 0.3f, WHITE);
        }
        boolean kill = s.killTime > 1.45f;
        if (s.hitMarker > 0 || kill) {
            // La marca se abre con el golpe; más grande y ámbar si fue una baja.
            float open = kill ? 1.9f + (1.8f - s.killTime) * 2f : 1.6f + (0.15f - s.hitMarker) * 4f;
            float len = kill ? 2.8f : 2f;
            for (int i = -1; i <= 1; i += 2) {
                for (int j = -1; j <= 1; j += 2) {
                    p.line(cx + i * u * open, cy + j * u * open, cx + i * u * (open + len), cy + j * u * (open + len),
                            u * (kill ? 1f : 0.7f), kill ? AMBER : ENEMY);
                }
            }
        }
    }

    private void score(HudState s, float cx) {
        float y = layout.top + u * 2.5f;
        p.polygon(PANEL, cx - u * 38, y, cx + u * 38, y, cx + u * 33, y + u * 9, cx - u * 33, y + u * 9);
        p.polygon(0xE01B6FC0, cx - u * 36, y, cx - u * 22, y, cx - u * 24, y + u * 9, cx - u * 32, y + u * 9);
        p.polygon(0xE0B8352B, cx + u * 22, y, cx + u * 36, y, cx + u * 32, y + u * 9, cx + u * 24, y + u * 9);
        p.text(String.valueOf(s.allyScore), cx - u * 28.5f, y + u * 6.6f, u * 5.5f, CENTER, WHITE);
        p.text(String.valueOf(s.enemyScore), cx + u * 28.5f, y + u * 6.6f, u * 5.5f, CENTER, WHITE);
        p.text(String.format(Locale.ROOT, "%d:%02d", s.seconds / 60, s.seconds % 60), cx, y + u * 5.4f,
                u * 4.8f, CENTER, WHITE);
        p.text("META " + s.limit, cx, y + u * 8.2f, u * 2f, CENTER, AMBER);
        float a = Math.min(1f, s.allyScore / (float) s.limit), e = Math.min(1f, s.enemyScore / (float) s.limit);
        p.rect(cx - u * 21, y + u * 3, cx - u * 8, y + u * 4.6f, 0x60FFFFFF);
        p.rect(cx - u * 8 - u * 13 * a, y + u * 3, cx - u * 8, y + u * 4.6f, ALLY);
        p.rect(cx + u * 8, y + u * 3, cx + u * 21, y + u * 4.6f, 0x60FFFFFF);
        p.rect(cx + u * 8, y + u * 3, cx + u * 8 + u * 13 * e, y + u * 4.6f, ENEMY);
        if (s.soloMode) {
            p.text("TÚ", cx - u * 28.5f, y + u * 12.5f, u * 2.8f, CENTER, ALLY);
            p.text(s.leader.toUpperCase(Locale.ROOT), cx + u * 28.5f, y + u * 12.5f, u * 2.8f, CENTER, ENEMY);
            p.text("PUESTO " + s.rank + " DE " + s.fighters, cx, y + u * 12.8f, u * 3.2f, CENTER,
                    s.rank == 1 ? AMBER : WHITE);
        }
        if (!s.zonesMode) return;
        for (int i = 0; i < 3; i++) {
            float x = cx + (i - 1) * u * 11, zy = y + u * 14.5f;
            int color = team(s.zoneOwner[i]);
            p.polygon((color & 0xFFFFFF) | 0xE6000000, x, zy - u * 4.2f, x + u * 4.2f, zy, x, zy + u * 4.2f, x - u * 4.2f, zy);
            p.text(String.valueOf((char) ('A' + i)), x, zy + u * 1.4f, u * 3.8f, CENTER, WHITE);
            float k = Math.abs(s.zoneProgress[i]);
            p.rect(x - u * 3.6f, zy + u * 4.8f, x + u * 3.6f, zy + u * 5.8f, 0x80000000);
            p.rect(x - u * 3.6f, zy + u * 4.8f, x - u * 3.6f + u * 7.2f * k, zy + u * 5.8f,
                    s.zoneProgress[i] > 0 ? ALLY : ENEMY);
        }
    }

    private static int team(int t) { return t == 0 ? ALLY : t == 1 ? ENEMY : 0xFF8A93A3; }

    /** Vida, arma y munición en la parte baja. */
    private void status(HudState s, float cx) {
        float low = layout.bottom;
        panel(cx - u * 24, low - u * 19, cx + u * 24, low - u * 1.5f, u * 3, PANEL);
        // Vida en diez segmentos
        float ratio = s.health / (float) s.maxHealth;
        int color = ratio > 0.55f ? 0xFF4FE08A : ratio > 0.3f ? AMBER : ENEMY;
        float x = cx - u * 18, y = low - u * 23;
        float ghost = s.ghost / s.maxHealth;
        for (int i = 0; i < 10; i++) {
            float l = x + i * u * 3.9f;
            // En blanco, lo que se acaba de perder.
            p.polygon(i < Math.ceil(ratio * 10) ? color : i < Math.ceil(ghost * 10) ? 0xD0FFFFFF : 0x66000000, l + u, y, l + u * 4.3f, y, l + u * 3.3f, y + u * 2.6f, l, y + u * 2.6f);
        }
        p.rect(cx - u * 23.5f, y + u * 0.85f, cx - u * 19.5f, y + u * 1.75f, color);
        p.rect(cx - u * 21.95f, y - u * 0.7f, cx - u * 21.05f, y + u * 3.3f, color);

        p.text(s.weapon.toUpperCase(Locale.ROOT), cx, low - u * 14, u * 3f, CENTER, AMBER);
        p.text(String.valueOf(s.ammo), cx + u * 2, low - u * 4.5f, u * 9, RIGHT, s.ammo == 0 ? ENEMY : WHITE);
        p.text("/ " + s.reserve, cx + u * 4.5f, low - u * 4.5f, u * 4.2f, LEFT, MUTED);
        p.text("Nv " + s.level, cx - u * 21, low - u * 4.5f, u * 2.8f, LEFT, MUTED);
        if (s.reloading) {
            p.rect(cx - u * 20, low - u * 2.8f, cx + u * 20, low - u * 1.9f, 0x80000000);
            p.rect(cx - u * 20, low - u * 2.8f, cx - u * 20 + u * 40 * s.reload, low - u * 1.9f, AMBER);
        }
    }

    private void minimap(HudState s) {
        float size = u * 30, x = layout.left + u * 3, y = layout.top + u * 3;
        float k = size / (Arena.HALF * 2), cx = x + size / 2, cy = y + size / 2;
        panel(x - u, y - u, x + size + u, y + size + u, u * 3, PANEL);
        for (Box b : arena.boxes) {
            if (b.kind == Box.BOUNDARY) continue;
            p.rect(cx + b.minX * k, cy + b.minZ * k, cx + b.maxX * k, cy + b.maxZ * k, 0xFF6C7890);
        }
        if (s.zonesMode) {
            for (int i = 0; i < 3; i++) {
                float zx = cx + arena.zones[i][0] * k, zz = cy + arena.zones[i][1] * k;
                p.circle(zx, zz, u * 2.2f, (team(s.zoneOwner[i]) & 0xFFFFFF) | 0x99000000);
                p.text(String.valueOf((char) ('A' + i)), zx, zz + u, u * 2.8f, CENTER, WHITE);
            }
        }
        for (int i = 0; i < s.blips; i++) {
            p.circle(cx + s.bx[i] * k, cy + s.bz[i] * k, u * 0.9f, s.enemy[i] ? ENEMY : ALLY);
        }
        // Flecha del jugador
        float px = cx + s.px * k, py = cy + s.pz * k;
        float fx = (float) -Math.sin(s.yaw), fy = (float) -Math.cos(s.yaw);
        p.polygon(AMBER, px + fx * u * 2.4f, py + fy * u * 2.4f, px - fx * u * 1.2f - fy * u * 1.4f,
                py - fy * u * 1.2f + fx * u * 1.4f, px - fx * u * 1.2f + fy * u * 1.4f, py - fy * u * 1.2f - fx * u * 1.4f);
        if (s.uavTime > 0) p.text("RADAR " + (int) s.uavTime + " s", cx, y + size + u * 4.5f, u * 3, CENTER, AMBER);
    }

    // ---------------------------------------------------------------- Controles

    private void controls(HudState s) {
        HudLayout.Circle base = layout.stick;
        float sx = touch.stickHeld ? touch.stickX : base.x, sy = touch.stickHeld ? touch.stickY : base.y;
        p.circle(sx, sy, base.r, 0x44101724);
        p.ring(sx, sy, base.r, u * 0.6f, touch.stickHeld ? 0xE0FFFFFF : 0x90FFFFFF);
        for (int i = 0; i < 4; i++) {
            float dx = i == 0 ? -1 : i == 1 ? 1 : 0, dy = i == 2 ? -1 : i == 3 ? 1 : 0;
            float tx = sx + dx * base.r * 0.8f, ty = sy + dy * base.r * 0.8f, k = u * 1.6f;
            p.polygon(0x90FFFFFF, tx + dx * k, ty + dy * k, tx + dy * k, ty + dx * k, tx - dy * k, ty - dx * k);
        }
        float kx = sx + touch.knobX * base.r, ky = sy + touch.knobY * base.r;
        p.circle(kx, ky, base.r * 0.42f, 0xC0E8EDF5);
        p.circle(kx, ky, base.r * 0.24f, 0xF0AAB4C4);

        fireIcon(button(layout.fire, false, AMBER));
        fireIcon(button(layout.fireLeft, false, AMBER));
        aimIcon(button(layout.aim, s.aiming, WHITE));
        chevrons(button(layout.jump, false, WHITE), -1);
        chevrons(button(layout.crouch, s.crouched, WHITE), 1);
        reloadIcon(button(layout.reload, s.reloading, WHITE));
        swapIcon(button(layout.swap, false, WHITE));
        HudLayout.Circle g = button(layout.grenade, false, WHITE);
        grenadeIcon(g);
        p.circle(g.x + g.r * 0.7f, g.y - g.r * 0.7f, u * 2.4f, s.grenades > 0 ? AMBER : 0xFF606878);
        p.text(String.valueOf(s.grenades), g.x + g.r * 0.7f, g.y - g.r * 0.7f + u, u * 3, CENTER, INK);
        if (s.uavReady) radarIcon(button(layout.uav, true, AMBER));
        if (s.strikeReady) jetIcon(button(layout.strike, true, AMBER));
        HudLayout.Circle pause = button(layout.pause, false, WHITE);
        p.rect(pause.x - u * 2, pause.y - u * 2.4f, pause.x - u * 0.7f, pause.y + u * 2.4f, WHITE);
        p.rect(pause.x + u * 0.7f, pause.y - u * 2.4f, pause.x + u * 2, pause.y + u * 2.4f, WHITE);
    }

    private HudLayout.Circle button(HudLayout.Circle b, boolean active, int accent) {
        boolean held = touch.isHeld(b);
        p.circle(b.x, b.y, held ? b.r * 1.07f : b.r, held ? 0xE6FFB83D : active ? 0xC0906018 : 0x58101724);
        p.ring(b.x, b.y, b.r - u * 0.4f, u * 0.7f, (accent & 0xFFFFFF) | 0xF0000000);
        p.ring(b.x, b.y, b.r + u * 0.3f, u * 0.4f, 0x80000000);
        return b;
    }

    private void fireIcon(HudLayout.Circle b) {
        float x = b.x, y = b.y, k = b.r / (12f * u); // proporcional al botón
        for (int i = -1; i <= 1; i++) {
            float bx = x + i * u * 3.6f * k, lift = i == 0 ? -u * 1.2f * k : 0;
            p.polygon(WHITE, bx, y - u * 5.5f * k + lift, bx + u * 1.3f * k, y - u * 2.6f * k + lift,
                    bx + u * 1.3f * k, y + u * 3.4f * k + lift, bx - u * 1.3f * k, y + u * 3.4f * k + lift,
                    bx - u * 1.3f * k, y - u * 2.6f * k + lift);
            p.rect(bx - u * 1.5f * k, y + u * 4.1f * k + lift, bx + u * 1.5f * k, y + u * 5.2f * k + lift, AMBER);
        }
    }

    private void aimIcon(HudLayout.Circle b) {
        float x = b.x, y = b.y, r = b.r * 0.45f;
        p.ring(x, y, r, u * 0.6f, WHITE);
        for (int i = 0; i < 4; i++) {
            float dx = i == 0 ? -1 : i == 1 ? 1 : 0, dy = i == 2 ? -1 : i == 3 ? 1 : 0;
            p.line(x + dx * r * 0.55f, y + dy * r * 0.55f, x + dx * r * 1.5f, y + dy * r * 1.5f, u * 0.6f, WHITE);
        }
        p.circle(x, y, u * 0.6f, ENEMY);
    }

    private void chevrons(HudLayout.Circle b, int dir) {
        float x = b.x, k = b.r * 0.42f;
        for (int i = 0; i < 2; i++) {
            float y = b.y + (i - 0.5f) * b.r * 0.45f - dir * k * 0.25f;
            p.line(x - k, y, x, y + dir * k * 0.55f, u, WHITE);
            p.line(x, y + dir * k * 0.55f, x + k, y, u, WHITE);
        }
    }

    private void reloadIcon(HudLayout.Circle b) {
        float x = b.x, y = b.y, r = b.r * 0.48f;
        for (int i = 0; i < 16; i++) {
            double a0 = -0.3 + i * 0.3, a1 = a0 + 0.32;
            p.line(x + (float) Math.cos(a0) * r, y + (float) Math.sin(a0) * r,
                    x + (float) Math.cos(a1) * r, y + (float) Math.sin(a1) * r, u * 0.8f, WHITE);
        }
        float ax = x + (float) Math.cos(-0.3) * r, ay = y + (float) Math.sin(-0.3) * r;
        p.polygon(WHITE, ax - u * 1.7f, ay - u * 0.2f, ax + u * 1.5f, ay - u * 0.6f, ax + u * 0.2f, ay + u * 2f);
    }

    private void swapIcon(HudLayout.Circle b) {
        float x = b.x, y = b.y, w = b.r * 0.5f;
        for (int d = -1; d <= 1; d += 2) {
            float ly = y + d * b.r * 0.22f;
            p.line(x - w, ly, x + w, ly, u * 0.8f, WHITE);
            float tip = x - d * w;
            p.polygon(WHITE, tip - d * u * 1.6f, ly, tip + d * u * 0.6f, ly - u * 1.5f, tip + d * u * 0.6f, ly + u * 1.5f);
        }
    }

    private void grenadeIcon(HudLayout.Circle b) {
        float x = b.x, y = b.y + u * 0.8f, r = b.r * 0.34f;
        p.circle(x, y, r, WHITE);
        p.rect(x - r * 0.45f, y - r - u * 1.4f, x + r * 0.45f, y - r + u * 0.4f, WHITE);
        p.line(x + r * 0.3f, y - r - u, x + r * 1.1f, y - r * 0.2f, u * 0.6f, WHITE);
        p.line(x - r, y, x + r, y, u * 0.4f, INK);
    }

    private void radarIcon(HudLayout.Circle b) {
        p.ring(b.x, b.y, b.r * 0.62f, u * 0.4f, WHITE);
        p.ring(b.x, b.y, b.r * 0.32f, u * 0.4f, WHITE);
        p.line(b.x, b.y, b.x + b.r * 0.45f, b.y - b.r * 0.45f, u * 0.6f, AMBER);
        p.circle(b.x - b.r * 0.2f, b.y + b.r * 0.35f, u * 0.6f, ENEMY);
    }

    private void jetIcon(HudLayout.Circle b) {
        float x = b.x, y = b.y, k = b.r * 0.1f;
        p.polygon(WHITE, x, y - 6.5f * k, x + 1.2f * k, y - 2 * k, x + 6 * k, y + 2 * k, x + 6 * k, y + 3 * k,
                x + 1.2f * k, y + 1.5f * k, x + k, y + 4 * k, x + 2.8f * k, y + 6 * k, x - 2.8f * k, y + 6 * k,
                x - k, y + 4 * k, x - 1.2f * k, y + 1.5f * k, x - 6 * k, y + 3 * k, x - 6 * k, y + 2 * k,
                x - 1.2f * k, y - 2 * k);
    }

    // ---------------------------------------------------------------- Menús

    private void menu(HudState s) {
        float w = layout.width, h = layout.height, cx = w / 2;
        boolean loadout = s.page == Menu.Page.LOADOUT;
        int now = s.state.ordinal() * 8 + s.page.ordinal();
        if (now != screen) {
            // La primera pantalla aparece sin animación; al cambiar, los elementos entran.
            since = screen < 0 ? s.clock - 1 : s.clock;
            screen = now;
            pressed = -1;
        }
        float age = s.clock - since;
        if (s.board) {
            p.gradient(0, 0, w, h * 0.45f, 0xE0070B14, 0x40070B14);
            p.gradient(0, h * 0.45f, w, h, 0x40070B14, 0xD8070B14);
        } else if (s.state == GameState.MENU && s.page == Menu.Page.MAIN) {
            p.gradient(0, 0, w, h * 0.42f, 0xD8070B14, 0x10070B14);
            p.gradient(0, h * 0.42f, w, h, 0x10070B14, 0xE6070B14);
        } else p.rect(0, 0, w, h, fade(loadout ? 0x70070B14 : 0xC8070B14, 0.4f + age * 3));

        int titleColor = s.state == GameState.ENDED && s.page == Menu.Page.MAIN
                ? (s.winner == 0 ? AMBER : s.winner == 1 ? ENEMY : WHITE) : WHITE;
        float titleSize = s.title.length() > 10 ? u * 9 : u * 13;
        float in = ease(age / 0.3f);
        // El título del final cae desde grande hasta su tamaño.
        if (s.board) titleSize *= 1 + 0.9f * (1 - in);
        p.text(s.title, cx, h * 0.18f - (1 - in) * u * 5, titleSize, CENTER, fade(titleColor, age * 6));
        float half = u * 23 * in;
        p.polygon(AMBER, cx - half + u, h * 0.205f, cx + half + u, h * 0.205f, cx + half - u, h * 0.215f,
                cx - half - u, h * 0.215f);
        p.text(s.subtitle, cx, h * 0.275f, u * 3.8f, CENTER, fade(MUTED, age * 4));

        if (loadout) statBars(s);
        if (s.board) scoreboard(s, age);
        float drop = buttonDrop(s.page, s.board);
        for (int i = 0; i < s.buttons; i++) {
            layout.menuButton(i, drop, rect);
            float show = ease((age - i * 0.035f) / 0.25f), slide = (1 - show) * u * 9;
            float l = rect[0], t = rect[1] + slide, r = rect[2], b = rect[3] + slide;
            boolean main = i == 0, down = i == pressed;
            if (down) { l += u * 0.7f; r -= u * 0.7f; t += u * 0.5f; b -= u * 0.5f; }
            int back = down ? 0xF2FFD27A : main ? 0xF2FFB83D : 0xE0141C2C;
            panel(l, t, r, b, u * 3.5f, fade(back, show));
            p.rect(l, t + u * 3.5f, l + u * 1.4f, b, fade(main ? WHITE : AMBER, show));
            p.text(s.labels[i], (l + r) / 2, (t + b) / 2 + u * 1.65f, u * (main ? 5f : 4.2f), CENTER,
                    fade(main || down ? INK : WHITE, show));
        }
        if (s.state != GameState.PAUSED && !loadout && !s.board && s.page == Menu.Page.MAIN) {
            float y = layout.bottom - u * 6;
            panel(cx - u * 50, y - u * 2.5f, cx + u * 50, y + u * 4, u * 2, PANEL);
            p.text("NV " + s.level, cx - u * 47, y + u * 2, u * 3.4f, LEFT, AMBER);
            p.rect(cx - u * 36, y, cx + u * 46, y + u * 1.6f, 0x50FFFFFF);
            p.rect(cx - u * 36, y, cx - u * 36 + u * 82 * s.xpProgress * ease(age / 0.8f), y + u * 1.6f, AMBER);
        }
    }

    /** Tabla final a la izquierda; a la derecha queda la celebración. */
    private void scoreboard(HudState s, float age) {
        float left = Math.max(layout.left + u * 4, layout.width / 2 - u * 78), right = left + u * 70;
        float top = layout.height * 0.305f, row = u * 4.7f;
        panel(left, top, right, top + row * 9 + u, u * 3, PANEL);
        p.text("COMBATIENTE", left + u * 4, top + u * 3.4f, u * 2.6f, LEFT, MUTED);
        p.text("BAJAS", right - u * 20, top + u * 3.4f, u * 2.6f, CENTER, MUTED);
        p.text("MUERTES", right - u * 7, top + u * 3.4f, u * 2.6f, CENTER, MUTED);
        for (int i = 0; i < s.boardName.length; i++) {
            float show = ease((age - 0.15f - i * 0.05f) / 0.25f);
            if (show <= 0 || s.boardName[i] == null) continue;
            float y = top + row * (i + 1), x = left - (1 - show) * u * 6;
            if (i == s.boardSelf) p.rect(left + u, y + u * 0.3f, right - u, y + row, fade(0x70FFB83D, show));
            int color = s.boardTeam[i] == 0 ? ALLY : ENEMY;
            p.rect(x + u * 1.6f, y + u * 1.1f, x + u * 2.6f, y + u * 3.9f, fade(color, show));
            p.text(s.boardName[i], x + u * 4, y + u * 3.8f, u * 3.3f, LEFT, fade(WHITE, show));
            p.text(String.valueOf(s.boardKills[i]), right - u * 20, y + u * 3.8f, u * 3.3f, CENTER, fade(WHITE, show));
            p.text(String.valueOf(s.boardDeaths[i]), right - u * 7, y + u * 3.8f, u * 3.3f, CENTER, fade(MUTED, show));
        }
    }

    private void statBars(HudState s) {
        String[] names = {"DAÑO", "CADENCIA", "PRECISIÓN", "CARGADOR"};
        float x = layout.left + u * 6, y = layout.height * 0.38f;
        panel(x - u * 2, y - u * 6, x + u * 40, y + u * 29, u * 3, PANEL);
        for (int i = 0; i < 4; i++) {
            float ly = y + i * u * 8;
            p.text(names[i], x, ly, u * 3, LEFT, MUTED);
            p.rect(x, ly + u * 1.6f, x + u * 36, ly + u * 3, 0x50FFFFFF);
            p.rect(x, ly + u * 1.6f, x + u * 36 * s.stats[i], ly + u * 3, AMBER);
        }
    }
}
