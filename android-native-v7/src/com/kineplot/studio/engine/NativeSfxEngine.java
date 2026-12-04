package com.kineplot.studio.engine;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * 100% Native 44.1kHz Procedural Documentary SFX Synthesizer (v7.2.0).
 * Full parity with web app SFX soundboard: slam, whoosh, stamp, type, riser, glitch, pop, ping, scribble
 * plus configurable Master SFX Volume (0..1f).
 */
public class NativeSfxEngine {
    public static final int SAMPLE_RATE = 44100;
    private boolean enabled = true;
    private float masterVolume = 0.85f;
    private final Map<String, short[]> bank = new HashMap<>();

    public NativeSfxEngine() {
        bank.put("pop", synthPaperPop());
        bank.put("slam", synthStampSlam());
        bank.put("stamp", synthStampSlam());
        bank.put("whoosh", synthWhoosh());
        bank.put("ping", synthRadarPing());
        bank.put("scribble", synthMarkerScribble());
        bank.put("type", synthTypewriter());
        bank.put("riser", synthRiser());
        bank.put("glitch", synthGlitch());
    }

    public void setEnabled(boolean e) { this.enabled = e; }
    public boolean isEnabled() { return enabled; }
    public void setVolume(float v) { this.masterVolume = Math.max(0f, Math.min(1f, v)); }
    public float getVolume() { return masterVolume; }

    public short[] getBuffer(String name) { return bank.get(name); }

    public void playAsync(String name) {
        if (!enabled || masterVolume <= 0.01f) return;
        short[] pcm = bank.get(name);
        if (pcm == null || pcm.length == 0) return;
        final float vol = masterVolume;
        new Thread(() -> {
            AudioTrack track = null;
            try {
                int byteLen = pcm.length * 2;
                track = new AudioTrack.Builder()
                        .setAudioAttributes(new AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                .build())
                        .setAudioFormat(new AudioFormat.Builder()
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setSampleRate(SAMPLE_RATE)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                .build())
                        .setBufferSizeInBytes(Math.max(byteLen, 4096))
                        .setTransferMode(AudioTrack.MODE_STATIC)
                        .build();
                track.setVolume(vol);
                track.write(pcm, 0, pcm.length);
                track.play();
                Thread.sleep((long) ((pcm.length * 1000L) / SAMPLE_RATE) + 40L);
            } catch (Exception ignored) {
            } finally {
                if (track != null) {
                    try { track.stop(); } catch (Exception ignored) {}
                    try { track.release(); } catch (Exception ignored) {}
                }
            }
        }, "KP-SFX-" + name).start();
    }

    public static short[] synthPaperPop() {
        int n = (int) (SAMPLE_RATE * 0.14f);
        short[] out = new short[n];
        Random rng = new Random(101);
        for (int i = 0; i < n; i++) {
            float t = i / (float) SAMPLE_RATE;
            float env = (float) Math.exp(-t * 28f);
            float thump = (float) Math.sin(2 * Math.PI * (190f - t * 600f) * t);
            float rustle = (rng.nextFloat() * 2f - 1f) * 0.32f * (float) Math.exp(-t * 42f);
            out[i] = clamp16((thump * 0.65f + rustle) * env * 0.62f);
        }
        return out;
    }

    public static short[] synthStampSlam() {
        int n = (int) (SAMPLE_RATE * 0.24f);
        short[] out = new short[n];
        Random rng = new Random(202);
        for (int i = 0; i < n; i++) {
            float t = i / (float) SAMPLE_RATE;
            float env = (float) Math.exp(-t * 16f);
            float sub = (float) Math.sin(2 * Math.PI * (95f - Math.min(55f, t * 240f)) * t);
            float snap = (rng.nextFloat() * 2f - 1f) * (float) Math.exp(-t * 65f) * 0.5f;
            out[i] = clamp16((sub * 0.85f + snap) * env * 0.82f);
        }
        return out;
    }

    public static short[] synthWhoosh() {
        int n = (int) (SAMPLE_RATE * 0.34f);
        short[] out = new short[n];
        Random rng = new Random(303);
        float lp = 0f;
        for (int i = 0; i < n; i++) {
            float u = i / (float) n;
            float env = (float) Math.sin(Math.PI * u);
            float white = rng.nextFloat() * 2f - 1f;
            float alpha = 0.04f + 0.14f * env;
            lp = lp + alpha * (white - lp);
            out[i] = clamp16(lp * env * 0.58f);
        }
        return out;
    }

    public static short[] synthRadarPing() {
        int n = (int) (SAMPLE_RATE * 0.36f);
        short[] out = new short[n];
        for (int i = 0; i < n; i++) {
            float t = i / (float) SAMPLE_RATE;
            float env = (float) Math.exp(-t * 8.5f);
            float tone = (float) Math.sin(2 * Math.PI * 1320f * t) * 0.7f
                    + (float) Math.sin(2 * Math.PI * 2640f * t) * 0.2f;
            out[i] = clamp16(tone * env * 0.42f);
        }
        return out;
    }

    public static short[] synthMarkerScribble() {
        int n = (int) (SAMPLE_RATE * 0.28f);
        short[] out = new short[n];
        Random rng = new Random(404);
        float prev = 0f;
        for (int i = 0; i < n; i++) {
            float u = i / (float) n;
            float env = (float) Math.sin(Math.PI * u);
            float n0 = rng.nextFloat() * 2f - 1f;
            float hp = n0 - prev;
            prev = n0;
            out[i] = clamp16(hp * env * 0.24f);
        }
        return out;
    }

    public static short[] synthTypewriter() {
        int n = (int) (SAMPLE_RATE * 0.08f);
        short[] out = new short[n];
        Random rng = new Random(505);
        for (int i = 0; i < n; i++) {
            float t = i / (float) SAMPLE_RATE;
            float env = (float) Math.exp(-t * 75f);
            float clack = (float) Math.sin(2 * Math.PI * 1950f * t) * 0.45f + (rng.nextFloat() * 2f - 1f) * 0.55f;
            out[i] = clamp16(clack * env * 0.65f);
        }
        return out;
    }

    public static short[] synthRiser() {
        int n = (int) (SAMPLE_RATE * 0.75f);
        short[] out = new short[n];
        Random rng = new Random(606);
        float phase = 0f, lp = 0f;
        for (int i = 0; i < n; i++) {
            float u = i / (float) n;
            float freq = 110f + u * u * 780f;
            phase += (float) (2.0 * Math.PI * freq / SAMPLE_RATE);
            float noise = rng.nextFloat() * 2f - 1f;
            lp += (0.02f + u * 0.2f) * (noise - lp);
            float env = (float) Math.pow(u, 1.4f) * (u > 0.94f ? (1f - u) / 0.06f : 1f);
            out[i] = clamp16(((float) Math.sin(phase) * 0.45f + lp * 0.55f) * env * 0.68f);
        }
        return out;
    }

    public static short[] synthGlitch() {
        int n = (int) (SAMPLE_RATE * 0.18f);
        short[] out = new short[n];
        Random rng = new Random(707);
        for (int i = 0; i < n; i++) {
            float u = i / (float) n;
            int chunk = (int) (u * 14f);
            float freq = 260f + ((chunk * 317) % 1400);
            float sq = Math.sin(2 * Math.PI * freq * (i / (float) SAMPLE_RATE)) >= 0 ? 0.5f : -0.5f;
            float gate = (chunk % 3 == 1) ? 0.15f : 1f;
            float env = (1f - u * 0.6f) * gate;
            out[i] = clamp16((sq * 0.65f + (rng.nextFloat() * 2f - 1f) * 0.35f) * env * 0.52f);
        }
        return out;
    }

    private static short clamp16(float v) {
        int s = Math.round(v * 32767f);
        if (s > 32767) return 32767;
        if (s < -32768) return -32768;
        return (short) s;
    }
}
