package com.vertex.shooter.ai;

import com.vertex.shooter.levels.Arena;
import com.vertex.shooter.physics.Box;
import java.util.Arrays;

/** Rejilla de navegación de 1 m con A*. Los arrays se reservan una sola vez. */
public final class NavGrid {
    public static final int N = (int) (Arena.HALF * 2);

    private final boolean[] blocked = new boolean[N * N];
    private final float[] cost = new float[N * N];
    private final float[] score = new float[N * N];
    private final int[] parent = new int[N * N];
    private final boolean[] open = new boolean[N * N];
    private final boolean[] closed = new boolean[N * N];

    public NavGrid(Arena arena, float radius) {
        for (int cz = 0; cz < N; cz++) {
            for (int cx = 0; cx < N; cx++) {
                float x = center(cx), z = center(cz);
                for (Box b : arena.boxes) {
                    if (x + radius > b.minX && x - radius < b.maxX
                            && z + radius > b.minZ && z - radius < b.maxZ) {
                        blocked[cz * N + cx] = true;
                        break;
                    }
                }
            }
        }
    }

    public static float center(int cell) { return cell - Arena.HALF + 0.5f; }

    public static int cellOf(float v) {
        return Math.max(0, Math.min(N - 1, (int) Math.floor(v + Arena.HALF)));
    }

    public boolean isBlocked(int cx, int cz) { return blocked[cz * N + cx]; }

    /**
     * Calcula la ruta y escribe las celdas en {@code out} (de origen a destino, sin el origen).
     * @return número de celdas, o 0 si no hay ruta.
     */
    public int findPath(float fx, float fz, float tx, float tz, int[] out) {
        int start = cellOf(fz) * N + cellOf(fx);
        int goal = cellOf(tz) * N + cellOf(tx);
        if (blocked[goal] || start == goal) return 0;

        Arrays.fill(open, false);
        Arrays.fill(closed, false);
        cost[start] = 0;
        score[start] = heuristic(start, goal);
        parent[start] = -1;
        open[start] = true;

        while (true) {
            int cur = -1;
            for (int i = 0; i < N * N; i++) {
                if (open[i] && (cur < 0 || score[i] < score[cur])) cur = i;
            }
            if (cur < 0) return 0;
            if (cur == goal) break;
            open[cur] = false;
            closed[cur] = true;

            int x = cur % N, z = cur / N;
            for (int dz = -1; dz <= 1; dz++) {
                for (int dx = -1; dx <= 1; dx++) {
                    int nx = x + dx, nz = z + dz;
                    if ((dx == 0 && dz == 0) || nx < 0 || nz < 0 || nx >= N || nz >= N) continue;
                    int n = nz * N + nx;
                    if (blocked[n] || closed[n]) continue;
                    // No cortar esquinas en diagonal.
                    if (dx != 0 && dz != 0 && (blocked[z * N + nx] || blocked[nz * N + x])) continue;
                    float g = cost[cur] + (dx != 0 && dz != 0 ? 1.4142f : 1f);
                    if (!open[n] || g < cost[n]) {
                        cost[n] = g;
                        score[n] = g + heuristic(n, goal);
                        parent[n] = cur;
                        open[n] = true;
                    }
                }
            }
        }

        int len = 0;
        for (int c = goal; c != start; c = parent[c]) len++;
        if (len > out.length) return 0;
        int i = len - 1;
        for (int c = goal; c != start; c = parent[c]) out[i--] = c;
        return len;
    }

    private static float heuristic(int a, int b) {
        float dx = a % N - b % N, dz = a / N - b / N;
        return (float) Math.sqrt(dx * dx + dz * dz);
    }
}
