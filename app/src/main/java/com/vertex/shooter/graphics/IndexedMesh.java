package com.vertex.shooter.graphics;

/**
 * Malla lista para la GPU: los vértices repetidos se guardan una vez (la GPU reutiliza lo que ya
 * calculó) y los triángulos se agrupan en trozos con su esfera envolvente para no dibujar los que
 * quedan fuera de la cámara. No usa OpenGL.
 */
public final class IndexedMesh {
    public final float[] vertices;
    public final int vertexCount;
    public final int[] indices;
    /** Primer índice y cantidad de cada trozo. */
    public final int[] chunkStart, chunkCount;
    /** x, y, z y radio de cada trozo. */
    public final float[] bounds;

    private static final int S = Mesh.STRIDE, GRID = 64;

    private IndexedMesh(float[] vertices, int vertexCount, int[] indices, int[] start, int[] count, float[] bounds) {
        this.vertices = vertices;
        this.vertexCount = vertexCount;
        this.indices = indices;
        this.chunkStart = start;
        this.chunkCount = count;
        this.bounds = bounds;
    }

    /** @param cell lado de cada trozo en el plano XZ, o 0 para dejar la malla entera. */
    public static IndexedMesh of(Mesh mesh, float cell) {
        int triangles = mesh.vertices / 3;
        float[] data = mesh.data;

        // A qué trozo pertenece cada triángulo (según su centro).
        int[] key = new int[triangles];
        int[] perKey = new int[cell > 0 ? GRID * GRID : 1];
        if (cell > 0) {
            for (int t = 0; t < triangles; t++) {
                int a = t * 3 * S;
                float x = (data[a] + data[a + S] + data[a + 2 * S]) / 3;
                float z = (data[a + 2] + data[a + S + 2] + data[a + 2 * S + 2]) / 3;
                int cx = Math.max(0, Math.min(GRID - 1, (int) Math.floor(x / cell) + GRID / 2));
                int cz = Math.max(0, Math.min(GRID - 1, (int) Math.floor(z / cell) + GRID / 2));
                key[t] = cz * GRID + cx;
            }
        }
        for (int t = 0; t < triangles; t++) perKey[key[t]]++;
        int chunks = 0;
        for (int n : perKey) if (n > 0) chunks++;
        int[] start = new int[chunks], count = new int[chunks], next = new int[perKey.length];
        int chunk = 0, offset = 0;
        for (int k = 0; k < perKey.length; k++) {
            if (perKey[k] == 0) continue;
            start[chunk] = offset * 3;
            count[chunk++] = perKey[k] * 3;
            next[k] = offset;
            offset += perKey[k];
        }
        int[] order = new int[triangles];
        for (int t = 0; t < triangles; t++) order[next[key[t]]++] = t;

        // Vértices únicos con una tabla de dispersión.
        int capacity = 16;
        while (capacity < mesh.vertices * 2) capacity *= 2;
        int[] table = new int[capacity]; // índice único + 1
        float[] unique = new float[mesh.vertices * S];
        int[] indices = new int[triangles * 3];
        int used = 0, out = 0;
        for (int t : order) {
            for (int corner = 0; corner < 3; corner++) {
                int from = (t * 3 + corner) * S;
                int hash = 0;
                for (int i = 0; i < S; i++) hash = hash * 31 + Float.floatToIntBits(data[from + i]);
                int slot = (hash ^ (hash >>> 16)) & (capacity - 1);
                while (true) {
                    int found = table[slot] - 1;
                    if (found < 0) {
                        System.arraycopy(data, from, unique, used * S, S);
                        table[slot] = used + 1;
                        indices[out++] = used++;
                        break;
                    }
                    if (same(unique, found * S, data, from)) {
                        indices[out++] = found;
                        break;
                    }
                    slot = (slot + 1) & (capacity - 1);
                }
            }
        }

        float[] bounds = new float[chunks * 4];
        for (int c = 0; c < chunks; c++) {
            float x0 = Float.MAX_VALUE, y0 = x0, z0 = x0, x1 = -x0, y1 = -x0, z1 = -x0;
            for (int i = start[c]; i < start[c] + count[c]; i++) {
                int v = indices[i] * S;
                x0 = Math.min(x0, unique[v]); x1 = Math.max(x1, unique[v]);
                y0 = Math.min(y0, unique[v + 1]); y1 = Math.max(y1, unique[v + 1]);
                z0 = Math.min(z0, unique[v + 2]); z1 = Math.max(z1, unique[v + 2]);
            }
            float dx = (x1 - x0) / 2, dy = (y1 - y0) / 2, dz = (z1 - z0) / 2;
            bounds[c * 4] = x0 + dx;
            bounds[c * 4 + 1] = y0 + dy;
            bounds[c * 4 + 2] = z0 + dz;
            bounds[c * 4 + 3] = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        }
        return new IndexedMesh(java.util.Arrays.copyOf(unique, used * S), used, indices, start, count, bounds);
    }

    private static boolean same(float[] a, int i, float[] b, int j) {
        for (int k = 0; k < S; k++) {
            if (Float.floatToIntBits(a[i + k]) != Float.floatToIntBits(b[j + k])) return false;
        }
        return true;
    }
}
