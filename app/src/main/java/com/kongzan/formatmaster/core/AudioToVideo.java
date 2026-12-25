package com.kongzan.formatmaster.core;

import android.content.Context;
import android.media.Image;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaFormat;
import android.media.MediaMuxer;
import android.net.Uri;

import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;

/** 音频 + 纯黑画面 → MP4（画面是编码出来的黑帧，不是静态图占位）。 */
public final class AudioToVideo {

    private AudioToVideo() { }

    public static File run(Context ctx, Uri audioUri, File out, int width, int height, int fps,
                           int audioKbps, Progress cb) throws Exception {
        File spoolDir = new File(out.getParentFile(), "spool_" + System.nanoTime());
        if (!spoolDir.mkdirs() && !spoolDir.isDirectory()) {
            throw new IOException("无法创建临时目录");
        }
        TrackSpool audioSpool = null;
        TrackSpool videoSpool = null;
        try {
            audioSpool = new TrackSpool(new File(spoolDir, "audio.bin"));
            videoSpool = new TrackSpool(new File(spoolDir, "video.bin"));

            final TrackSpool aSpool = audioSpool;
            final float[] audioProgress = new float[1];
            AacSpool sink = new AacSpool(aSpool, audioKbps);
            PcmDecoder.Info info = PcmDecoder.decode(ctx, audioUri, sink, new Progress() {
                @Override
                public void onProgress(float fraction, String message) {
                    audioProgress[0] = fraction;
                    if (cb != null) cb.onProgress(fraction * 0.55f, message);
                }
            }, "正在解码音频");
            if (info.totalFrames <= 0) {
                throw new IOException("没有读到有效的音频数据");
            }

            long durationUs = info.totalFrames * 1000000L / Math.max(1, info.sampleRate);
            int frameCount = (int) Math.max(1, Math.round(durationUs / 1000000.0 * fps));
            MediaFormat videoFormat = encodeBlackVideo(videoSpool, width, height, fps, frameCount, cb);
            mux(out, audioSpool, sink.outputFormat, videoSpool, videoFormat, cb);
            if (cb != null) cb.onProgress(1f, "完成");
            return out;
        } finally {
            if (audioSpool != null) audioSpool.close();
            if (videoSpool != null) videoSpool.close();
            deleteTree(spoolDir);
        }
    }

    private static MediaFormat encodeBlackVideo(TrackSpool spool, int width, int height, int fps,
                                                int frameCount, Progress cb) throws Exception {
        MediaFormat fmt = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height);
        fmt.setInteger(MediaFormat.KEY_COLOR_FORMAT,
                MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible);
        fmt.setInteger(MediaFormat.KEY_BIT_RATE, width >= 1080 ? 900000 : 350000);
        fmt.setInteger(MediaFormat.KEY_FRAME_RATE, fps);
        fmt.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2);

        MediaCodec encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC);
        MediaFormat outFormat = null;
        try {
            encoder.configure(fmt, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
            encoder.start();
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            long frameDurUs = 1000000L / Math.max(1, fps);
            byte[] chunk = new byte[1024 * 1024];

            for (int i = 0; i < frameCount; i++) {
                long pts = i * frameDurUs;
                boolean last = (i == frameCount - 1);
                boolean fed = false;
                for (int attempt = 0; attempt < 200 && !fed; attempt++) {
                    int inIndex = encoder.dequeueInputBuffer(10000);
                    if (inIndex < 0) {
                        outFormat = drainVideo(encoder, info, spool, outFormat, chunk);
                        continue;
                    }
                    Image image = encoder.getInputImage(inIndex);
                    if (image == null) {
                        throw new IOException("当前设备不支持 YUV 图像输入，无法生成黑屏画面");
                    }
                    fillBlack(image);
                    ByteBuffer inBuf = encoder.getInputBuffer(inIndex);
                    int size = inBuf != null ? inBuf.capacity() : width * height * 3 / 2;
                    encoder.queueInputBuffer(inIndex, 0, size, pts,
                            last ? MediaCodec.BUFFER_FLAG_END_OF_STREAM : 0);
                    fed = true;
                }
                if (!fed) throw new IOException("视频编码器没有空闲输入缓冲，转换中断");
                outFormat = drainVideo(encoder, info, spool, outFormat, chunk);
                if (cb != null) {
                    float p = 0.55f + 0.35f * (i + 1) / (float) frameCount;
                    cb.onProgress(p, "正在生成黑屏画面");
                }
            }

            int inIndex = encoder.dequeueInputBuffer(20000);
            if (inIndex >= 0) {
                encoder.queueInputBuffer(inIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
            }
            boolean eos = false;
            long guard = System.currentTimeMillis();
            while (!eos && System.currentTimeMillis() - guard < 30000) {
                int outIndex = encoder.dequeueOutputBuffer(info, 20000);
                if (outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    outFormat = encoder.getOutputFormat();
                    continue;
                }
                if (outIndex < 0) continue;
                if (info.size > 0) {
                    ByteBuffer outBuf = encoder.getOutputBuffer(outIndex);
                    if (outBuf != null) {
                        outBuf.position(info.offset);
                        outBuf.limit(info.offset + info.size);
                        byte[] data = new byte[info.size];
                        outBuf.get(data);
                        spool.add(info.presentationTimeUs, data, 0, data.length, info.flags);
                    }
                }
                eos = (info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0;
                encoder.releaseOutputBuffer(outIndex, false);
            }
            if (outFormat == null) throw new IOException("视频编码器没有给出输出格式");
            return outFormat;
        } finally {
            try { encoder.stop(); } catch (Exception ignored) { }
            try { encoder.release(); } catch (Exception ignored) { }
        }
    }

    private static MediaFormat drainVideo(MediaCodec encoder, MediaCodec.BufferInfo info,
                                           TrackSpool spool, MediaFormat outFormat,
                                           byte[] chunk) {
        while (true) {
            int outIndex = encoder.dequeueOutputBuffer(info, 0);
            if (outIndex == MediaCodec.INFO_TRY_AGAIN_LATER) return outFormat;
            if (outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                outFormat = encoder.getOutputFormat();
                continue;
            }
            if (outIndex < 0) return outFormat;
            if (info.size > 0) {
                ByteBuffer outBuf = encoder.getOutputBuffer(outIndex);
                if (outBuf != null) {
                    outBuf.position(info.offset);
                    outBuf.limit(info.offset + info.size);
                    byte[] data = new byte[info.size];
                    outBuf.get(data);
                    try {
                        spool.add(info.presentationTimeUs, data, 0, data.length, info.flags);
                    } catch (IOException ignored) { }
                }
            }
            encoder.releaseOutputBuffer(outIndex, false);
        }
    }

    private static void fillBlack(Image image) {
        Image.Plane[] planes = image.getPlanes();
        int w = image.getWidth();
        int h = image.getHeight();
        for (int p = 0; p < planes.length; p++) {
            ByteBuffer buf = planes[p].getBuffer();
            int rowStride = planes[p].getRowStride();
            int pixelStride = planes[p].getPixelStride();
            int planeW = p == 0 ? w : (w + 1) / 2;
            int planeH = p == 0 ? h : (h + 1) / 2;
            byte value = (byte) (p == 0 ? 16 : 128);
            int need = rowStride * (planeH - 1) + planeW * pixelStride;
            if (buf.capacity() < need) {
                planeH = Math.max(1, (buf.capacity() - planeW * pixelStride) / rowStride + 1);
            }
            for (int y = 0; y < planeH; y++) {
                int base = y * rowStride;
                for (int x = 0; x < planeW; x++) {
                    buf.put(base + x * pixelStride, value);
                }
            }
        }
    }

    private static void mux(File out, TrackSpool audio, MediaFormat audioFormat,
                            TrackSpool video, MediaFormat videoFormat, Progress cb) throws Exception {
        MediaMuxer muxer = new MediaMuxer(out.getAbsolutePath(),
                MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
        try {
            int aTrack = muxer.addTrack(audioFormat);
            int vTrack = muxer.addTrack(videoFormat);
            muxer.start();

            int maxChunk = 1024;
            for (int i = 0; i < audio.count(); i++) maxChunk = Math.max(maxChunk, audio.size(i));
            for (int i = 0; i < video.count(); i++) maxChunk = Math.max(maxChunk, video.size(i));
            byte[] data = new byte[maxChunk];
            ByteBuffer buf = ByteBuffer.allocateDirect(maxChunk);
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();

            int ai = 0;
            int vi = 0;
            int total = audio.count() + video.count();
            int done = 0;
            while (ai < audio.count() || vi < video.count()) {
                boolean takeAudio;
                if (ai >= audio.count()) {
                    takeAudio = false;
                } else if (vi >= video.count()) {
                    takeAudio = true;
                } else {
                    takeAudio = audio.pts(ai) <= video.pts(vi);
                }
                if (takeAudio) {
                    int size = audio.read(ai, data);
                    buf.clear();
                    buf.put(data, 0, size);
                    buf.position(0);
                    buf.limit(size);
                    info.offset = 0;
                    info.size = size;
                    info.presentationTimeUs = audio.pts(ai);
                    info.flags = 0;
                    muxer.writeSampleData(aTrack, buf, info);
                    ai++;
                } else {
                    int size = video.read(vi, data);
                    buf.clear();
                    buf.put(data, 0, size);
                    buf.position(0);
                    buf.limit(size);
                    info.offset = 0;
                    info.size = size;
                    info.presentationTimeUs = video.pts(vi);
                    info.flags = video.flags(vi) & MediaCodec.BUFFER_FLAG_KEY_FRAME;
                    muxer.writeSampleData(vTrack, buf, info);
                    vi++;
                }
                done++;
                if (cb != null && total > 0) {
                    cb.onProgress(0.9f + 0.1f * done / (float) total, "正在封装 MP4");
                }
            }
            muxer.stop();
        } finally {
            try { muxer.release(); } catch (Exception ignored) { }
        }
    }

    private static void deleteTree(File dir) {
        if (dir == null) return;
        File[] files = dir.listFiles();
        if (files != null) {
            for (File f : files) deleteTree(f);
        }
        //noinspection ResultOfMethodCallIgnored
        dir.delete();
    }

    /** PCM → AAC，同时把编码结果塞进 spool。 */
    private static final class AacSpool implements PcmDecoder.Sink {
        private final TrackSpool spool;
        private final int kbps;
        private MediaCodec encoder;
        private MediaFormat outputFormat;
        private int sampleRate = 44100;
        private int channels = 2;
        private long framesFed = 0L;
        private final MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();

        AacSpool(TrackSpool spool, int kbps) {
            this.spool = spool;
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
            int off = 0;
            int remaining = pcm.length;
            while (remaining > 0) {
                int inIndex = encoder.dequeueInputBuffer(10000);
                if (inIndex < 0) {
                    drain(false);
                    continue;
                }
                ByteBuffer inBuf = encoder.getInputBuffer(inIndex);
                if (inBuf == null) break;
                inBuf.clear();
                int n = Math.min(inBuf.capacity(), remaining);
                inBuf.put(pcm, off, n);
                long pts = (long) (framesFed * 1000000L / sampleRate);
                encoder.queueInputBuffer(inIndex, 0, n, pts, 0);
                framesFed += n / (2L * channels);
                off += n;
                remaining -= n;
            }
            drain(false);
        }

        private void drain(boolean endOfStream) throws Exception {
            byte[] data = new byte[64 * 1024];
            while (true) {
                int outIndex = encoder.dequeueOutputBuffer(info, endOfStream ? 20000 : 0);
                if (outIndex == MediaCodec.INFO_TRY_AGAIN_LATER) {
                    if (!endOfStream) return;
                    try { Thread.sleep(5); } catch (InterruptedException ignored) { }
                    continue;
                }
                if (outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    outputFormat = encoder.getOutputFormat();
                    continue;
                }
                if (outIndex < 0) continue;
                ByteBuffer outBuf = encoder.getOutputBuffer(outIndex);
                boolean config = (info.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0;
                if (info.size > 0 && outBuf != null && !config) {
                    outBuf.position(info.offset);
                    outBuf.limit(info.offset + info.size);
                    int size = Math.min(info.size, data.length);
                    outBuf.get(data, 0, size);
                    spool.add(info.presentationTimeUs, data, 0, size);
                }
                boolean eos = (info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0;
                encoder.releaseOutputBuffer(outIndex, false);
                if (eos) return;
            }
        }

        @Override
        public void finish() throws Exception {
            int inIndex = encoder.dequeueInputBuffer(50000);
            if (inIndex >= 0) {
                encoder.queueInputBuffer(inIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
            }
            drain(true);
            if (outputFormat == null) outputFormat = encoder.getOutputFormat();
            try { encoder.stop(); } catch (Exception ignored) { }
            encoder.release();
            encoder = null;
        }
    }
}
