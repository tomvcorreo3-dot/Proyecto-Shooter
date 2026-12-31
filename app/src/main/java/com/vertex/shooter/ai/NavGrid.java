package com.vertex.shooter.ai;

import com.vertex.shooter.levels.Arena;
import com.vertex.shooter.physics.Box;
import java.util.Arrays;

/** Rejilla de navegación de 1 m con A* sobre un montículo binario. */
public final class NavGrid {
    public static final int N = (int) (Arena.HALF * 2);

    private final boolean[] blocked = new boolean[N * N];
    private final float[] cost = new float[N * N];
    private final int[] parent = new int[N * N];
    private final boolean[] closed = new boolean[N * N];
    private final int[] heap = new int[N * N * 8];
    private final float[] keys = new float[N * N * 8];
    private int size;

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

    public boolean isFree(float x, float z) { return !isBlocked(cellOf(x), cellOf(z)); }

    /** La celda pedida o, si está pegada a una pared, la libre más cercana (o -1). */
    private int nearestFree(int cx, int cz) {
        if (!blocked[cz * N + cx]) return cz * N + cx;
        int best = -1, bestD = Integer.MAX_VALUE;
        for (int dz = -2; dz <= 2; dz++) {
            for (int dx = -2; dx <= 2; dx++) {
                int x = cx + dx, z = cz + dz, d = dx * dx + dz * dz;
                if (x < 0 || z < 0 || x >= N || z >= N || blocked[z * N + x] || d >= bestD) continue;
                best = z * N + x;
                bestD = d;
            }
        }
        return best;
    }

    /**
     * Calcula la ruta y escribe las celdas en {@code out} (de origen a destino, sin el origen).
     * @return número de celdas, o 0 si no hay ruta.
     */
    public int findPath(float fx, float fz, float tx, float tz, int[] out) {
        int start = cellOf(fz) * N + cellOf(fx);
        int goal = nearestFree(cellOf(tx), cellOf(tz));
        if (goal < 0 || start == goal) return 0;

        Arrays.fill(closed, false);
        Arrays.fill(cost, Float.MAX_VALUE);
        cost[start] = 0;
        parent[start] = -1;
        size = 0;
        push(start, heuristic(start, goal));

        boolean found = false;
        while (size > 0) {
            int cur = pop();
            if (closed[cur]) continue;
            if (cur == goal) { found = true; break; }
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
                    if (g < cost[n]) {
                        cost[n] = g;
                        parent[n] = cur;
                        push(n, g + heuristic(n, goal));
                    }
                }
            }
        }
        if (!found) return 0;

        int len = 0;
        for (int c = goal; c != start; c = parent[c]) len++;
        if (len > out.length) return 0;
        int i = len - 1;
        for (int c = goal; c != start; c = parent[c]) out[i--] = c;
        return len;
    }

    private void push(int node, float key) {
        int i = size++;
        while (i > 0) {
            int up = (i - 1) / 2;
            if (keys[up] <= key) break;
            heap[i] = heap[up];
            keys[i] = keys[up];
            i = up;
        }
        heap[i] = node;
        keys[i] = key;
    }

    private int pop() {
        int result = heap[0], node = heap[--size];
        float key = keys[size];
        int i = 0;
        while (i * 2 + 1 < size) {
            int c = i * 2 + 1;
            if (c + 1 < size && keys[c + 1] < keys[c]) c++;
            if (keys[c] >= key) break;
            heap[i] = heap[c];
            keys[i] = keys[c];
            i = c;
        }
        heap[i] = node;
        keys[i] = key;
        return result;
    }

    private static float heuristic(int a, int b) {
        float dx = a % N - b % N, dz = a / N - b / N;
        return (float) Math.sqrt(dx * dx + dz * dz);
    }
}
