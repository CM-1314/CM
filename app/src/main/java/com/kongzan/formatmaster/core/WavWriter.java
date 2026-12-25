package com.kongzan.formatmaster.core;

import java.io.File;
import java.io.RandomAccessFile;

/** 直接写 16bit PCM 的 WAV，头部最后回填。 */
public final class WavWriter implements PcmDecoder.Sink {

    private final File file;
    private RandomAccessFile raf;
    private int channels = 2;
    private int sampleRate = 44100;
    private long dataBytes = 0L;
    private static final int HEADER_SIZE = 44;

    public WavWriter(File file) {
        this.file = file;
    }

    @Override
    public void start(int sampleRate, int channels) throws Exception {
        this.sampleRate = sampleRate;
        this.channels = channels;
        this.dataBytes = 0L;
        raf = new RandomAccessFile(file, "rw");
        raf.setLength(0);
        raf.write(new byte[HEADER_SIZE]);
    }

    @Override
    public void onPcm(short[] samples, int frames) throws Exception {
        byte[] bytes = new byte[samples.length * 2];
        int j = 0;
        for (int i = 0; i < samples.length; i++) {
            short s = samples[i];
            bytes[j++] = (byte) (s & 0xFF);
            bytes[j++] = (byte) ((s >> 8) & 0xFF);
        }
        raf.write(bytes);
        dataBytes += bytes.length;
    }

    @Override
    public void finish() throws Exception {
        long total = HEADER_SIZE + dataBytes;
        if (total > 0xFFFFFFFFL) {
            total = 0xFFFFFFFFL;
        }
        raf.seek(0);
        raf.write("RIFF".getBytes("US-ASCII"));
        writeInt((int) (Math.min(total, 0xFFFFFFFFL) - 8));
        raf.write("WAVE".getBytes("US-ASCII"));
        raf.write("fmt ".getBytes("US-ASCII"));
        writeInt(16);
        writeShort(1);
        writeShort(channels);
        writeInt(sampleRate);
        writeInt(sampleRate * channels * 2);
        writeShort(channels * 2);
        writeShort(16);
        raf.write("data".getBytes("US-ASCII"));
        writeInt((int) Math.min(dataBytes, 0xFFFFFFFFL));
        raf.seek(HEADER_SIZE + Math.min(dataBytes, 0xFFFFFFFFL));
        raf.close();
        raf = null;
    }

    private void writeInt(int v) throws Exception {
        raf.write(v & 0xFF);
        raf.write((v >> 8) & 0xFF);
        raf.write((v >> 16) & 0xFF);
        raf.write((v >> 24) & 0xFF);
    }

    private void writeShort(int v) throws Exception {
        raf.write(v & 0xFF);
        raf.write((v >> 8) & 0xFF);
    }
}
