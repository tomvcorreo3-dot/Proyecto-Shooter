package com.vertex.shooter.audio;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.SoundPool;
import com.vertex.shooter.core.SoundQueue;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Convierte los sonidos sintetizados en WAV temporales y los reproduce con SoundPool. */
public final class SoundEngine {
    private final SoundPool pool;
    private final int[] ids = new int[SoundQueue.COUNT];

    public SoundEngine(Context context) {
        pool = new SoundPool.Builder()
                .setMaxStreams(12)
                .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build())
                .build();
        for (int i = 0; i < ids.length; i++) {
            File file = new File(context.getCacheDir(), "snd" + i + ".wav");
            try (OutputStream out = new FileOutputStream(file)) {
                out.write(wav(Synth.make(i)));
            } catch (IOException e) {
                continue; // sin ese sonido, el juego sigue
            }
            ids[i] = pool.load(file.getPath(), 1);
        }
    }

    public void play(int id, float volume) {
        if (ids[id] != 0) pool.play(ids[id], volume, volume, 1, 0, 1f);
    }

    public void pause() { pool.autoPause(); }

    public void resume() { pool.autoResume(); }

    public void release() { pool.release(); }

    private static byte[] wav(short[] pcm) {
        ByteBuffer b = ByteBuffer.allocate(44 + pcm.length * 2).order(ByteOrder.LITTLE_ENDIAN);
        b.put("RIFF".getBytes()).putInt(36 + pcm.length * 2).put("WAVEfmt ".getBytes());
        b.putInt(16).putShort((short) 1).putShort((short) 1);
        b.putInt(Synth.RATE).putInt(Synth.RATE * 2).putShort((short) 2).putShort((short) 16);
        b.put("data".getBytes()).putInt(pcm.length * 2);
        for (short s : pcm) b.putShort(s);
        return b.array();
    }
}
