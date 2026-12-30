package com.vertex.shooter.audio;

import com.vertex.shooter.core.SoundQueue;
import java.util.Random;

/** Todos los sonidos se generan por código sumando capas de ruido filtrado y tonos. */
public final class Synth {
    public static final int RATE = 22050;

    private Synth() {}

    public static short[] make(int id) {
        Mix m;
        switch (id) {
            case SoundQueue.SHOT_AR:
                m = new Mix(0.45f).noise(0, 0.05f, 60, 0.9f, 0.8f).noise(0, 0.22f, 20, 0.25f, 0.9f)
                        .tone(0, 0.14f, 150, 55, 24, 0.7f).echo(0.09f, 0.25f);
                break;
            case SoundQueue.SHOT_SMG:
                m = new Mix(0.3f).noise(0, 0.04f, 70, 0.95f, 0.75f).noise(0, 0.14f, 30, 0.4f, 0.7f)
                        .tone(0, 0.09f, 220, 90, 34, 0.5f).echo(0.07f, 0.2f);
                break;
            case SoundQueue.SHOT_SHOTGUN:
                m = new Mix(1.0f).noise(0, 0.08f, 35, 0.8f, 1f).noise(0, 0.5f, 9, 0.14f, 1f)
                        .tone(0, 0.3f, 100, 35, 12, 0.8f).echo(0.13f, 0.3f)
                        .click(0.55f, 0.6f).click(0.72f, 0.7f); // corredera
                break;
            case SoundQueue.SHOT_SNIPER:
                m = new Mix(1.3f).noise(0, 0.07f, 40, 1f, 1f).noise(0, 0.7f, 6, 0.2f, 0.9f)
                        .tone(0, 0.45f, 130, 30, 9, 0.8f).echo(0.17f, 0.45f).click(0.75f, 0.5f).click(0.95f, 0.6f);
                break;
            case SoundQueue.SHOT_PISTOL:
                m = new Mix(0.35f).noise(0, 0.04f, 70, 0.85f, 0.7f).noise(0, 0.18f, 26, 0.3f, 0.6f)
                        .tone(0, 0.1f, 300, 100, 30, 0.55f).echo(0.08f, 0.2f);
                break;
            case SoundQueue.SHOT_FAR:
                m = new Mix(0.5f).noise(0, 0.3f, 16, 0.10f, 1f).tone(0, 0.2f, 90, 45, 18, 0.5f).echo(0.14f, 0.4f);
                break;
            case SoundQueue.SHOT_WINGS: // zumbido de plasma que cae de agudo a grave
                m = new Mix(0.55f).warble(0, 0.32f, 1500, 180, 38, 0.45f, 8, 0.6f)
                        .tone(0, 0.3f, 760, 90, 9, 0.35f).tone(0, 0.12f, 2600, 900, 25, 0.2f)
                        .noise(0, 0.06f, 50, 0.9f, 0.3f).echo(0.075f, 0.35f);
                break;
            case SoundQueue.RELOAD:
                m = new Mix(0.6f).click(0.02f, 0.6f).noise(0.08f, 0.1f, 30, 0.3f, 0.3f)
                        .click(0.30f, 0.8f).click(0.46f, 0.55f).click(0.50f, 0.7f);
                break;
            case SoundQueue.RELOAD_WINGS: // sale la celda, entra y se recarga de energía
                m = new Mix(2.3f).click(0.05f, 0.7f).warble(0.1f, 0.35f, 500, 120, 20, 0.3f, 3, 0.4f)
                        .click(0.95f, 0.9f).click(1.02f, 0.5f)
                        .warble(1.15f, 1.0f, 120, 1400, 24, 0.35f, 0.5f, 0.32f).tone(2.1f, 0.18f, 1760, 1760, 14, 0.35f);
                break;
            case SoundQueue.BOLT_HIT:
                m = new Mix(0.7f).warble(0, 0.4f, 900, 60, 55, 0.6f, 6, 0.6f).noise(0, 0.3f, 12, 0.2f, 0.8f)
                        .tone(0, 0.35f, 180, 40, 10, 0.6f).echo(0.11f, 0.35f);
                break;
            case SoundQueue.STEP:
                m = new Mix(0.1f).noise(0, 0.08f, 55, 0.09f, 1f).noise(0, 0.02f, 150, 0.5f, 0.15f);
                break;
            case SoundQueue.HIT:
                m = new Mix(0.07f).tone(0, 0.05f, 1700, 1500, 60, 0.45f).click(0, 0.25f);
                break;
            case SoundQueue.KILL:
                m = new Mix(0.3f).tone(0, 0.1f, 880, 880, 18, 0.4f).tone(0.08f, 0.2f, 1320, 1320, 12, 0.45f);
                break;
            case SoundQueue.EXPLOSION:
                m = new Mix(1.6f).noise(0, 0.12f, 20, 0.7f, 1f).noise(0, 1.3f, 3.2f, 0.06f, 1f)
                        .tone(0, 0.8f, 70, 28, 4.5f, 0.9f).echo(0.19f, 0.4f);
                break;
            case SoundQueue.HURT:
                m = new Mix(0.25f).tone(0, 0.2f, 190, 90, 14, 0.6f).noise(0, 0.1f, 30, 0.15f, 0.6f);
                break;
            case SoundQueue.CAPTURE:
                m = new Mix(0.6f).tone(0, 0.2f, 523, 523, 7, 0.35f).tone(0.12f, 0.25f, 659, 659, 7, 0.35f)
                        .tone(0.24f, 0.36f, 784, 784, 6, 0.4f);
                break;
            case SoundQueue.SWAP:
                m = new Mix(0.3f).noise(0, 0.15f, 18, 0.2f, 0.35f).click(0.14f, 0.55f).click(0.21f, 0.4f);
                break;
            default: // racha
                m = new Mix(0.8f).tone(0, 0.2f, 440, 440, 6, 0.3f).tone(0.13f, 0.2f, 660, 660, 6, 0.3f)
                        .tone(0.26f, 0.5f, 880, 880, 4, 0.4f).echo(0.12f, 0.3f);
        }
        return m.render();
    }

    /** Mezclador mínimo en coma flotante. */
    private static final class Mix {
        private final float[] data;
        private final Random random = new Random(21);

        Mix(float seconds) { data = new float[(int) (seconds * RATE)]; }

        private float fade(int k, int length) { return Math.min(1f, Math.min(k / 20f, (length - k) / (RATE * 0.01f))); }

        Mix noise(float start, float seconds, float decay, float cutoff, float volume) {
            int n = (int) (seconds * RATE), o = (int) (start * RATE);
            float low = 0;
            for (int k = 0; k < n && o + k < data.length; k++) {
                low += cutoff * (random.nextFloat() * 2 - 1 - low);
                data[o + k] += low * (float) Math.exp(-decay * k / RATE) * fade(k, n) * volume
                        * (cutoff < 0.3f ? 2f : 1f);
            }
            return this;
        }

        Mix tone(float start, float seconds, float from, float to, float decay, float volume) {
            return warble(start, seconds, from, to, 0, 0, decay, volume);
        }

        /** Tono con barrido y vibrato (frecuencia {@code rate}, profundidad relativa). */
        Mix warble(float start, float seconds, float from, float to, float rate, float depth,
                   float decay, float volume) {
            int n = (int) (seconds * RATE), o = (int) (start * RATE);
            double phase = 0;
            for (int k = 0; k < n && o + k < data.length; k++) {
                float t = k / (float) RATE;
                double f = from * Math.pow(to / (double) from, k / (double) n)
                        * (1 + depth * Math.sin(2 * Math.PI * rate * t));
                phase += 2 * Math.PI * f / RATE;
                data[o + k] += (float) (Math.sin(phase) + 0.25 * Math.sin(phase * 2.01))
                        * (float) Math.exp(-decay * t) * fade(k, n) * volume;
            }
            return this;
        }

        Mix click(float start, float volume) {
            return noise(start, 0.035f, 170, 0.75f, volume * 1.4f).tone(start, 0.025f, 1900, 900, 130, volume * 0.35f);
        }

        Mix echo(float delay, float gain) {
            int d = (int) (delay * RATE);
            for (int i = d; i < data.length; i++) data[i] += data[i - d] * gain;
            return this;
        }

        short[] render() {
            short[] out = new short[data.length];
            for (int i = 0; i < out.length; i++) {
                float v = data[i];
                v = v / (1 + Math.abs(v) * 0.35f); // limitador suave
                float tail = Math.min(1f, (out.length - i) / (RATE * 0.02f));
                out[i] = (short) (Math.max(-1f, Math.min(1f, v)) * 31000 * tail);
            }
            return out;
        }
    }
}
