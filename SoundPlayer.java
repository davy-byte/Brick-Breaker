import javax.sound.sampled.*;

/**
 * Synthesizes and plays short PCM sound effects on daemon threads.
 * No external audio files required.
 */
public class SoundPlayer {

    private static final float SAMPLE_RATE = 44100f;

    /** Soft pluck — ball hitting a wall, paddle, or brick face. */
    public static void playBounce() {
        playAsync(() -> buildBounce());
    }

    /** Retro blip down — brick destroyed. */
    public static void playBreak() {
        playAsync(() -> buildBreak());
    }

    /** Explosive boom — bomb power-up detonated. */
    public static void playExplosion() {
        playAsync(() -> buildExplosion());
    }

    // ------------------------------------------------------------------
    // Sound builders
    // ------------------------------------------------------------------

    private static byte[] buildBounce() {
        // Soft pluck — pitch drops from 520 to 260 Hz, quiet and brief
        double durationSec = 0.09;
        double volume = 0.11;
        int samples = (int) (SAMPLE_RATE * durationSec);
        byte[] buf = new byte[samples * 2];
        double phase = 0.0;
        for (int i = 0; i < samples; i++) {
            double t = i / (double) samples;
            double freq = 520.0 - (260.0 * t);
            phase += 2.0 * Math.PI * freq / SAMPLE_RATE;
            double envelope = Math.exp(-t * 10.0);
            short val = (short) clamp((int) (Math.sin(phase) * envelope * volume * Short.MAX_VALUE), Short.MIN_VALUE, Short.MAX_VALUE);
            buf[i * 2]     = (byte) (val & 0xFF);
            buf[i * 2 + 1] = (byte) ((val >> 8) & 0xFF);
        }
        return buf;
    }

    private static byte[] buildBreak() {
        // Retro blip sweeping downward (900→60 Hz), square-ish wave
        double durationSec = 0.08;
        double volume = 0.20;
        int samples = (int) (SAMPLE_RATE * durationSec);
        byte[] buf = new byte[samples * 2];
        double phase = 0.0;
        for (int i = 0; i < samples; i++) {
            double t = i / (double) samples;
            double freq = 900.0 - (840.0 * t);
            phase += 2.0 * Math.PI * freq / SAMPLE_RATE;
            double envelope = 1.0 - t;
            double s = Math.signum(Math.sin(phase)) * 0.7 + Math.sin(phase) * 0.3;
            short val = (short) clamp((int) (s * envelope * volume * Short.MAX_VALUE), Short.MIN_VALUE, Short.MAX_VALUE);
            buf[i * 2]     = (byte) (val & 0xFF);
            buf[i * 2 + 1] = (byte) ((val >> 8) & 0xFF);
        }
        return buf;
    }

    private static byte[] buildExplosion() {
        // Low sub thump + dense noise burst + crackle tail
        double durationSec = 0.30;
        double volume = 0.55;
        int samples = (int) (SAMPLE_RATE * durationSec);
        byte[] buf = new byte[samples * 2];
        long seed = 88317L;
        double subPhase = 0.0;
        for (int i = 0; i < samples; i++) {
            double t = i / (double) samples;
            // Sub thump: 80->20 Hz sine, hard punch at front
            double subFreq = 80.0 - 60.0 * t;
            subPhase += 2.0 * Math.PI * subFreq / SAMPLE_RATE;
            double subEnv = Math.exp(-t * 7.0);
            double sub = Math.sin(subPhase) * subEnv * 0.55;
            // Dense noise body
            seed = seed * 1664525L + 1013904223L;
            double noise = ((seed & 0x7FFFFFFF) / (double) 0x7FFFFFFF) * 2.0 - 1.0;
            double noiseEnv = Math.exp(-t * 4.5);
            double noiseBody = noise * noiseEnv * 0.50;
            // High crackle overlay (sparse spikes)
            seed = seed * 22695477L + 1;
            double crackle = 0.0;
            if ((seed & 0xFF) < 18) {
                crackle = ((seed & 0x7FFFFFFF) / (double) 0x7FFFFFFF) * 2.0 - 1.0;
                crackle *= Math.exp(-t * 9.0) * 0.35;
            }
            double s = (sub + noiseBody + crackle) * volume;
            short val = (short) clamp((int) (s * Short.MAX_VALUE), Short.MIN_VALUE, Short.MAX_VALUE);
            buf[i * 2]     = (byte) (val & 0xFF);
            buf[i * 2 + 1] = (byte) ((val >> 8) & 0xFF);
        }
        return buf;
    }

    private interface PcmBuilder {
        byte[] build();
    }

    private static void playAsync(PcmBuilder builder) {
        Thread thread = new Thread(() -> {
            try {
                byte[] pcm = builder.build();
                AudioFormat fmt = new AudioFormat(SAMPLE_RATE, 16, 1, true, false);
                DataLine.Info info = new DataLine.Info(SourceDataLine.class, fmt);
                try (SourceDataLine line = (SourceDataLine) AudioSystem.getLine(info)) {
                    line.open(fmt, 4096);
                    line.start();
                    line.write(pcm, 0, pcm.length);
                    line.drain();
                }
            } catch (LineUnavailableException | IllegalArgumentException ignored) { }
        });
        thread.setDaemon(true);
        thread.start();
    }

    private static int clamp(int val, int min, int max) {
        return Math.max(min, Math.min(max, val));
    }
}
