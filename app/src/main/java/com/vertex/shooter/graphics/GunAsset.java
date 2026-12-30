package com.vertex.shooter.graphics;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Carga el modelo del arma especial (assets/wings.bin): posición, normal y color por vértice. */
public final class GunAsset {
    private GunAsset() {}

    public static Mesh load(InputStream stream) throws IOException {
        DataInputStream in = new DataInputStream(stream);
        byte[] header = new byte[8];
        in.readFully(header);
        ByteBuffer h = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN);
        if (h.getInt() != 0x4E554757) throw new IOException("modelo desconocido"); // "WGUN"
        int count = h.getInt();
        if (count <= 0 || count > 300000) throw new IOException("modelo dañado");
        byte[] body = new byte[count * 12];
        in.readFully(body);
        ByteBuffer b = ByteBuffer.wrap(body).order(ByteOrder.LITTLE_ENDIAN);
        Mesh m = new Mesh();
        m.texture(Textures.FLAT, 1);
        for (int i = 0; i < count; i++) {
            float x = b.getShort() * 0.25f / 32767, y = b.getShort() * 0.25f / 32767, z = b.getShort() * 0.25f / 32767;
            float nx = b.get() / 127f, ny = b.get() / 127f, nz = b.get() / 127f;
            int r = b.get() & 255, g = b.get() & 255, bl = b.get() & 255;
            // El tubo de energía y el indicador brillan.
            boolean energy = bl > 180 && g > 170 && r < 160;
            boolean gauge = (g > 150 && r < 100) || (r > 220 && g > 190 && bl < 90);
            m.color(r / 255f, g / 255f, bl / 255f).emissive(energy ? 0.75f : gauge ? 0.5f : 0f);
            m.vertex(x, y, z, nx, ny, nz, x * 6, y * 6);
        }
        return m;
    }
}
