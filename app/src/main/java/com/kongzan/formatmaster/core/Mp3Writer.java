package com.kongzan.formatmaster.core;

import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.util.HashMap;

import de.sciss.jump3r.lowlevel.LameEncoder;
import javax.sound.sampled.AudioFormat;

/** 用 jump3r（LAME 的纯 Java 移植）把 PCM 编成 MP3。 */
public final class Mp3Writer implements PcmDecoder.Sink {

    private final File file;
    private final int kbps;
    private LameEncoder encoder;
    private FileOutputStream fos;
    private byte[] mp3Buf;

    public Mp3Writer(File file, int kbps) {
        this.file = file;
        this.kbps = kbps;
    }

    @Override
    public void start(int sampleRate, int channels) throws Exception {
        AudioFormat pcm = new AudioFormat(AudioFormat.Encoding.PCM_SIGNED,
                sampleRate, 16, channels, channels * 2, sampleRate, false, new HashMap<String, Object>());
        int mode = channels <= 1 ? LameEncoder.CHANNEL_MODE_MONO : LameEncoder.CHANNEL_MODE_STEREO;
        encoder = new LameEncoder(pcm, kbps, mode, LameEncoder.QUALITY_HIGH, false);
        mp3Buf = new byte[Math.max(7200, encoder.getMP3BufferSize())];
        fos = new FileOutputStream(file);
        fos.write(new byte[0]);
    }

    @Override
    public void onPcm(short[] samples, int frames) throws Exception {
        byte[] pcm = new byte[samples.length * 2];
        int j = 0;
        for (int i = 0; i < samples.length; i++) {
            short s = samples[i];
            pcm[j++] = (byte) (s & 0xFF);
            pcm[j++] = (byte) ((s >> 8) & 0xFF);
        }
        int written = encoder.encodeBuffer(pcm, 0, pcm.length, mp3Buf);
        if (written > 0) {
            fos.write(mp3Buf, 0, written);
        }
    }

    @Override
    public void finish() throws Exception {
        if (encoder != null) {
            int n = encoder.encodeFinish(mp3Buf);
            if (n > 0) fos.write(mp3Buf, 0, n);
        }
        if (fos != null) {
            fos.flush();
            fos.close();
            fos = null;
        }
        if (encoder != null) {
            encoder.close();
            encoder = null;
        }
    }
}
