package com.vertex.shooter.audio;

import com.vertex.shooter.core.SoundQueue;
import java.util.Random;

/** Todos los sonidos se generan por código: ruido filtrado y tonos con caída exponencial. */
public final class Synth {
    public static final int RATE = 22050;

    private Synth() {}

    public static short[] make(int id) {
        switch (id) {
            //                         duración caída  filtro  tono(Hz) barrido mezclaTono volumen
            case SoundQueue.SHOT_AR:      return tone(id, 0.16f, 28, 0.45f,  140, -60,  0.35f, 0.75f);
            case SoundQueue.SHOT_SMG:     return tone(id, 0.11f, 38, 0.65f,  200, -90,  0.30f, 0.65f);
            case SoundQueue.SHOT_SHOTGUN: return tone(id, 0.35f, 13, 0.25f,   80, -40,  0.40f, 0.95f);
            case SoundQueue.SHOT_SNIPER:  return tone(id, 0.55f,  8, 0.35f,  110, -70,  0.35f, 0.95f);
            case SoundQueue.SHOT_PISTOL:  return tone(id, 0.13f, 34, 0.55f,  260, -160, 0.35f, 0.70f);
            case SoundQueue.SHOT_FAR:     return tone(id, 0.20f, 22, 0.12f,   90, -30,  0.30f, 0.80f);
            case SoundQueue.RELOAD:       return clicks(new float[]{0f, 0.18f, 0.34f}, 0.42f);
            case SoundQueue.STEP:         return tone(id, 0.07f, 55, 0.10f,   70, 0,    0.30f, 0.60f);
            case SoundQueue.HIT:          return tone(id, 0.05f, 60, 0.90f, 1500, 0,    0.80f, 0.45f);
            case SoundQueue.KILL:         return tone(id, 0.22f, 12, 0.50f,  660, 1800, 1.00f, 0.50f);
            case SoundQueue.EXPLOSION:    return tone(id, 0.90f,  5, 0.08f,   55, -25,  0.35f, 1.00f);
            case SoundQueue.HURT:         return tone(id, 0.18f, 18, 0.20f,  180, -300, 0.70f, 0.60f);
            case SoundQueue.CAPTURE:      return tone(id, 0.35f,  7, 0.50f,  440, 900,  1.00f, 0.40f);
            default:                      return tone(id, 0.50f,  5, 0.50f,  520, 1100, 1.00f, 0.45f);
        }
    }

    private static short[] tone(int seed, float seconds, float decay, float cutoff,
                                float hz, float sweep, float mix, float volume) {
        Random random = new Random(seed * 31L + 5);
        short[] out = new short[(int) (seconds * RATE)];
        float low = 0;
        double phase = 0;
        for (int i = 0; i < out.length; i++) {
            float t = i / (float) RATE;
            low += cutoff * (random.nextFloat() * 2 - 1 - low);
            phase += 2 * Math.PI * Math.max(20, hz + sweep * t) / RATE;
            float fade = Math.min(1f, (out.length - i) / (RATE * 0.01f));
            float v = (low * (1 - mix) * 1.6f + (float) Math.sin(phase) * mix)
                    * (float) Math.exp(-decay * t) * fade * volume;
            out[i] = (short) (Math.max(-1f, Math.min(1f, v)) * 32000);
        }
        return out;
    }

    private static short[] clicks(float[] starts, float seconds) {
        Random random = new Random(11);
        short[] out = new short[(int) (seconds * RATE)];
        for (float start : starts) {
            for (int i = (int) (start * RATE), k = 0; i < out.length && k < RATE / 25; i++, k++) {
                float v = (random.nextFloat() * 2 - 1) * (float) Math.exp(-k / (RATE * 0.006f));
                out[i] = (short) (v * 16000);
            }
        }
        return out;
    }
}
