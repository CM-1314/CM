package javax.sound.sampled;

import java.util.Collections;
import java.util.Map;

/**
 * Android 上没有 javax.sound.sampled，jump3r 的 LameEncoder 只用到构造器与几个取值方法，
 * 这里做一个等价替身（常量见 {@link AudioSystem#NOT_SPECIFIED}），保证 MP3 编码在手机上跑得起来。
 */
public class AudioFormat {

    public static class Encoding {
        public static final Encoding PCM_SIGNED = new Encoding("PCM_SIGNED");
        public static final Encoding PCM_UNSIGNED = new Encoding("PCM_UNSIGNED");
        public static final Encoding PCM_FLOAT = new Encoding("PCM_FLOAT");

        private final String name;

        public Encoding(String name) {
            this.name = name;
        }

        @Override
        public final String toString() {
            return name;
        }

        @Override
        public final boolean equals(Object o) {
            return o instanceof Encoding && ((Encoding) o).name.equalsIgnoreCase(name);
        }

        @Override
        public final int hashCode() {
            return name.hashCode();
        }
    }

    private final Encoding encoding;
    private final float sampleRate;
    private final int sampleSizeInBits;
    private final int channels;
    private final int frameSize;
    private final float frameRate;
    private final boolean bigEndian;
    private final Map<String, Object> properties;

    public AudioFormat(Encoding encoding, float sampleRate, int sampleSizeInBits, int channels,
                       int frameSize, float frameRate, boolean bigEndian,
                       Map<String, Object> properties) {
        this.encoding = encoding;
        this.sampleRate = sampleRate;
        this.sampleSizeInBits = sampleSizeInBits;
        this.channels = channels;
        this.frameSize = frameSize;
        this.frameRate = frameRate;
        this.bigEndian = bigEndian;
        this.properties = properties == null ? Collections.<String, Object>emptyMap() : properties;
    }

    public AudioFormat(Encoding encoding, float sampleRate, int sampleSizeInBits, int channels,
                       int frameSize, float frameRate, boolean bigEndian) {
        this(encoding, sampleRate, sampleSizeInBits, channels, frameSize, frameRate, bigEndian, null);
    }

    public AudioFormat(float sampleRate, int sampleSizeInBits, int channels, boolean signed,
                       boolean bigEndian) {
        this(signed ? Encoding.PCM_SIGNED : Encoding.PCM_UNSIGNED, sampleRate, sampleSizeInBits,
                channels, channels * sampleSizeInBits / 8, sampleRate, bigEndian, null);
    }

    public Encoding getEncoding() { return encoding; }
    public float getSampleRate() { return sampleRate; }
    public int getSampleSizeInBits() { return sampleSizeInBits; }
    public int getChannels() { return channels; }
    public int getFrameSize() { return frameSize; }
    public float getFrameRate() { return frameRate; }
    public boolean isBigEndian() { return bigEndian; }
    public Map<String, Object> properties() { return properties; }

    @Override
    public String toString() {
        return encoding + " " + sampleRate + " Hz, " + sampleSizeInBits + " bit, "
                + channels + " ch, " + (bigEndian ? "big-endian" : "little-endian");
    }
}
