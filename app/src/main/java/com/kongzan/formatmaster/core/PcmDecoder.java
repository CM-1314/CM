package com.kongzan.formatmaster.core;

import android.content.Context;
import android.media.AudioFormat;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.net.Uri;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * 把任意媒体文件的音轨解码成 16bit PCM，边解边交给 Sink。
 */
public final class PcmDecoder {

    public static final class Info {
        public int sampleRate = 44100;
        public int channels = 2;
        public long durationUs = 0L;
        public long totalFrames = 0L;
        public String mime = "";
    }

    public interface Sink {
        void start(int sampleRate, int channels) throws Exception;

        void onPcm(short[] samples, int frames) throws Exception;

        void finish() throws Exception;
    }

    public static Info decode(Context ctx, Uri uri, Sink sink, Progress cb, String label) throws Exception {
        Info info = new Info();
        MediaExtractor extractor = new MediaExtractor();
        MediaCodec decoder = null;
        try {
            extractor.setDataSource(ctx, uri, null);
            int track = -1;
            MediaFormat fmt = null;
            for (int i = 0; i < extractor.getTrackCount(); i++) {
                MediaFormat f = extractor.getTrackFormat(i);
                String mime = f.getString(MediaFormat.KEY_MIME);
                if (mime != null && mime.startsWith("audio/")) {
                    track = i;
                    fmt = f;
                    break;
                }
            }
            if (track < 0 || fmt == null) {
                throw new IOException("这个文件里没有可用的音轨");
            }
            extractor.selectTrack(track);
            info.mime = fmt.getString(MediaFormat.KEY_MIME);
            if (fmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                info.sampleRate = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE);
            }
            if (fmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                info.channels = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
            }
            if (fmt.containsKey(MediaFormat.KEY_DURATION)) {
                info.durationUs = fmt.getLong(MediaFormat.KEY_DURATION);
            }
            final int declaredChannels = info.channels;

            decoder = MediaCodec.createDecoderByType(info.mime);
            decoder.configure(fmt, null, null, 0);
            decoder.start();

            MediaCodec.BufferInfo bufferInfo = new MediaCodec.BufferInfo();
            boolean inputDone = false;
            boolean outputDone = false;
            boolean sinkStarted = false;
            long frames = 0L;
            long lastPts = 0L;
            while (!outputDone) {
                if (!inputDone) {
                    int inIndex = decoder.dequeueInputBuffer(10000);
                    if (inIndex >= 0) {
                        ByteBuffer inBuf = decoder.getInputBuffer(inIndex);
                        if (inBuf == null) {
                            inputDone = true;
                        } else {
                            inBuf.clear();
                            int size = extractor.readSampleData(inBuf, 0);
                            if (size < 0) {
                                decoder.queueInputBuffer(inIndex, 0, 0, 0,
                                        MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                                inputDone = true;
                            } else {
                                long pts = extractor.getSampleTime();
                                decoder.queueInputBuffer(inIndex, 0, size, pts < 0 ? 0 : pts, 0);
                                extractor.advance();
                            }
                        }
                    }
                }

                int outIndex = decoder.dequeueOutputBuffer(bufferInfo, 10000);
                if (outIndex >= 0) {
                    MediaFormat outFmt = decoder.getOutputFormat(outIndex);
                    int ch = outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)
                            ? outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT) : declaredChannels;
                    int sr = outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)
                            ? outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE) : info.sampleRate;
                    if (ch <= 0) ch = 2;
                    if (!sinkStarted) {
                        info.channels = ch;
                        info.sampleRate = sr;
                        sink.start(sr, ch);
                        sinkStarted = true;
                    }
                    if (bufferInfo.size > 0) {
                        ByteBuffer outBuf = decoder.getOutputBuffer(outIndex);
                        if (outBuf != null) {
                            outBuf.position(bufferInfo.offset);
                            outBuf.limit(bufferInfo.offset + bufferInfo.size);
                            short[] samples = toShorts(outBuf, outFmt);
                            int framesInChunk = samples.length / ch;
                            if (framesInChunk > 0) {
                                sink.onPcm(samples, framesInChunk);
                                frames += framesInChunk;
                            }
                        }
                    }
                    lastPts = bufferInfo.presentationTimeUs;
                    decoder.releaseOutputBuffer(outIndex, false);
                    if ((bufferInfo.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        outputDone = true;
                    }
                    if (cb != null) {
                        float p = info.durationUs > 0
                                ? Math.min(1f, lastPts / (float) info.durationUs) : 0f;
                        cb.onProgress(p, label);
                    }
                } else if (outIndex == MediaCodec.INFO_TRY_AGAIN_LATER) {
                    if (inputDone) {
                        // 等最后一个包出来，别死循环
                        try { Thread.sleep(2); } catch (InterruptedException ignored) { }
                    }
                }
            }
            info.totalFrames = frames;
            if (sinkStarted) {
                sink.finish();
            }
            return info;
        } finally {
            if (decoder != null) {
                try { decoder.stop(); } catch (Exception ignored) { }
                try { decoder.release(); } catch (Exception ignored) { }
            }
            try { extractor.release(); } catch (Exception ignored) { }
        }
    }

    private static short[] toShorts(ByteBuffer buf, MediaFormat fmt) {
        int encoding = AudioFormat.ENCODING_PCM_16BIT;
        if (fmt != null && fmt.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
            try { encoding = fmt.getInteger(MediaFormat.KEY_PCM_ENCODING); } catch (Exception ignored) { }
        }
        int n = buf.remaining();
        if (encoding == AudioFormat.ENCODING_PCM_FLOAT) {
            int floats = n / 4;
            short[] out = new short[floats];
            ByteBuffer dup = buf.duplicate().order(ByteOrder.nativeOrder());
            for (int i = 0; i < floats; i++) {
                float f = dup.getFloat();
                if (f > 1f) f = 1f;
                if (f < -1f) f = -1f;
                out[i] = (short) Math.round(f * 32767f);
            }
            return out;
        }
        int count = n / 2;
        short[] out = new short[count];
        ByteBuffer dup = buf.duplicate().order(ByteOrder.nativeOrder());
        dup.asShortBuffer().get(out, 0, count);
        return out;
    }
}
