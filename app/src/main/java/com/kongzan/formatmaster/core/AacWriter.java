package com.kongzan.formatmaster.core;

import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaFormat;
import android.media.MediaMuxer;

import java.io.File;
import java.nio.ByteBuffer;

/** 解码后的 PCM 重新编码为 AAC，封装进 .m4a。 */
public final class AacWriter implements PcmDecoder.Sink {

    private final File file;
    private final int kbps;
    private MediaCodec encoder;
    private MediaMuxer muxer;
    private int trackIndex = -1;
    private boolean muxStarted = false;
    private int sampleRate = 44100;
    private int channels = 2;
    private long framesFed = 0L;
    private final MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();

    public AacWriter(File file, int kbps) {
        this.file = file;
        this.kbps = kbps;
    }

    @Override
    public void start(int sampleRate, int channels) throws Exception {
        this.sampleRate = sampleRate;
        this.channels = channels;
        MediaFormat fmt = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sampleRate, channels);
        fmt.setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC);
        fmt.setInteger(MediaFormat.KEY_BIT_RATE, kbps * 1000);
        fmt.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384);
        encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC);
        encoder.configure(fmt, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
        encoder.start();
        muxer = new MediaMuxer(file.getAbsolutePath(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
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
        feed(pcm, 0, pcm.length);
        drain(false);
    }

    private void feed(byte[] data, int offset, int length) {
        int off = offset;
        int remaining = length;
        while (remaining > 0) {
            int inIndex = encoder.dequeueInputBuffer(10000);
            if (inIndex < 0) {
                drain(false);
                continue;
            }
            ByteBuffer buf = encoder.getInputBuffer(inIndex);
            if (buf == null) break;
            buf.clear();
            int n = Math.min(buf.capacity(), remaining);
            buf.put(data, off, n);
            long pts = (long) (framesFed * 1000000L / sampleRate);
            encoder.queueInputBuffer(inIndex, 0, n, pts, 0);
            framesFed += n / (2L * channels);
            off += n;
            remaining -= n;
        }
    }

    private void drain(boolean endOfStream) {
        while (true) {
            int outIndex = encoder.dequeueOutputBuffer(info, endOfStream ? 20000 : 0);
            if (outIndex == MediaCodec.INFO_TRY_AGAIN_LATER) {
                if (!endOfStream) return;
                try { Thread.sleep(5); } catch (InterruptedException ignored) { }
                continue;
            }
            if (outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                if (trackIndex < 0) {
                    trackIndex = muxer.addTrack(encoder.getOutputFormat());
                    muxer.start();
                    muxStarted = true;
                }
                continue;
            }
            if (outIndex < 0) continue;

            ByteBuffer out = encoder.getOutputBuffer(outIndex);
            if ((info.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                info.size = 0;
            }
            if (info.size > 0 && out != null && muxStarted) {
                out.position(info.offset);
                out.limit(info.offset + info.size);
                muxer.writeSampleData(trackIndex, out, info);
            }
            boolean eos = (info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0;
            encoder.releaseOutputBuffer(outIndex, false);
            if (eos) return;
        }
    }

    @Override
    public void finish() throws Exception {
        if (encoder != null) {
            int inIndex = encoder.dequeueInputBuffer(50000);
            if (inIndex >= 0) {
                encoder.queueInputBuffer(inIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
            }
            drain(true);
            try { encoder.stop(); } catch (Exception ignored) { }
            encoder.release();
            encoder = null;
        }
        if (muxer != null) {
            if (muxStarted) {
                try { muxer.stop(); } catch (Exception ignored) { }
            }
            muxer.release();
            muxer = null;
        }
    }
}
