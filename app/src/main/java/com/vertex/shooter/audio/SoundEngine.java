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
import java.util.Random;
import java.util.concurrent.atomic.AtomicIntegerArray;

/** Convierte los sonidos sintetizados en WAV temporales y los reproduce con SoundPool. */
public final class SoundEngine {
    private final SoundPool pool;
    private final AtomicIntegerArray ids = new AtomicIntegerArray(SoundQueue.COUNT);
    private final Random random = new Random();
    private boolean released;
    private int ambient;

    public SoundEngine(Context context) {
        pool = new SoundPool.Builder()
                .setMaxStreams(16)
                .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build())
                .build();
        // Sintetizar tarda un momento: se hace en segundo plano para no retrasar el arranque.
        File dir = context.getCacheDir();
        new Thread(() -> load(dir), "sonidos").start();
    }

    private void load(File dir) {
        for (int i = 0; i < ids.length(); i++) {
            File file = new File(dir, "snd" + i + ".wav");
            try (OutputStream out = new FileOutputStream(file)) {
                out.write(wav(Synth.make(i)));
            } catch (IOException e) {
                continue; // sin ese sonido, el juego sigue
            }
            synchronized (this) {
                if (released) return;
                ids.set(i, pool.load(file.getPath(), 1));
            }
        }
    }

    /** Cada reproducción cambia un poco de tono para que no suene a disco rayado. */
    public void play(int id, float volume, float pan) {
        int sound = ids.get(id);
        if (sound == 0) return;
        float vary = id == SoundQueue.STEP ? 0.14f : id <= SoundQueue.SHOT_FAR || id == SoundQueue.SHOT_WINGS
                || id == SoundQueue.EXPLOSION || id == SoundQueue.BOLT_HIT || id == SoundQueue.HURT
                || id == SoundQueue.WHIZ ? 0.06f : 0f;
        float rate = 1f + (random.nextFloat() * 2 - 1) * vary;
        int priority = id == SoundQueue.STEP ? 0 : 1;
        pool.play(sound, volume * Math.min(1f, 1f - pan), volume * Math.min(1f, 1f + pan), priority, 0, rate);
    }

    /** Ambiente de fondo, solo mientras se juega. */
    public void ambient(boolean on) {
        if (on && ambient == 0) {
            int sound = ids.get(SoundQueue.AMBIENT);
            if (sound != 0) ambient = pool.play(sound, 0.3f, 0.3f, 10, -1, 1f);
        } else if (!on && ambient != 0) {
            pool.stop(ambient);
            ambient = 0;
        }
    }

    public void pause() { pool.autoPause(); }

    public void resume() { pool.autoResume(); }

    public synchronized void release() {
        released = true;
        pool.release();
    }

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
