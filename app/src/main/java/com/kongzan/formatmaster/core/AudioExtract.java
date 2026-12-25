package com.kongzan.formatmaster.core;

import android.content.Context;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMuxer;
import android.net.Uri;

import java.io.File;
import java.nio.ByteBuffer;

/** 视频 / 音频 → 音频文件。支持 MP3 / M4A / WAV。 */
public final class AudioExtract {

    private AudioExtract() { }

    public static File run(Context ctx, Uri src, File out, String target, int kbps,
                           Progress cb) throws Exception {
        String t = target == null ? "MP3" : target.toUpperCase();
        if ("M4A".equals(t) && isAacAudio(ctx, src)) {
            // 源本来就是 AAC，直接搬家，快而且无损
            passthrough(ctx, src, out, kbps, cb);
            return out;
        }
        PcmDecoder.Sink sink;
        if ("WAV".equals(t)) {
            sink = new WavWriter(out);
        } else if ("MP3".equals(t)) {
            if (cb != null) cb.onProgress(0.01f, "准备 MP3 编码器");
            sink = new Mp3Writer(out, kbps);
        } else {
            sink = new AacWriter(out, kbps);
        }
        PcmDecoder.decode(ctx, src, sink, cb, "正在解码音轨");
        if (cb != null) cb.onProgress(1f, "完成");
        return out;
    }

    private static boolean isAacAudio(Context ctx, Uri uri) {
        MediaExtractor ex = new MediaExtractor();
        try {
            ex.setDataSource(ctx, uri, null);
            for (int i = 0; i < ex.getTrackCount(); i++) {
                MediaFormat f = ex.getTrackFormat(i);
                String mime = f.getString(MediaFormat.KEY_MIME);
                if (mime != null && mime.startsWith("audio/")) {
                    return MediaFormat.MIMETYPE_AUDIO_AAC.equals(mime);
                }
            }
        } catch (Exception ignored) {
        } finally {
            try { ex.release(); } catch (Exception ignored) { }
        }
        return false;
    }

    /** 不重新编码，直接把 AAC 音轨搬进 m4a。 */
    private static void passthrough(Context ctx, Uri src, File out, int kbps, Progress cb) throws Exception {
        MediaExtractor ex = new MediaExtractor();
        MediaMuxer muxer = null;
        try {
            ex.setDataSource(ctx, src, null);
            int track = -1;
            MediaFormat fmt = null;
            for (int i = 0; i < ex.getTrackCount(); i++) {
                MediaFormat f = ex.getTrackFormat(i);
                String mime = f.getString(MediaFormat.KEY_MIME);
                if (mime != null && mime.startsWith("audio/")) {
                    track = i;
                    fmt = f;
                    break;
                }
            }
            if (track < 0 || fmt == null) throw new Exception("这个文件里没有可用的音轨");
            ex.selectTrack(track);
            long duration = fmt.containsKey(MediaFormat.KEY_DURATION)
                    ? fmt.getLong(MediaFormat.KEY_DURATION) : 0L;

            muxer = new MediaMuxer(out.getAbsolutePath(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
            int outTrack = muxer.addTrack(fmt);
            muxer.start();

            int maxSize = fmt.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)
                    ? fmt.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE) : 256 * 1024;
            if (maxSize <= 0) maxSize = 256 * 1024;
            ByteBuffer buf = ByteBuffer.allocate(maxSize);
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();

            while (true) {
                buf.clear();
                int size = ex.readSampleData(buf, 0);
                if (size < 0) break;
                info.offset = 0;
                info.size = size;
                info.presentationTimeUs = ex.getSampleTime();
                info.flags = ex.getSampleFlags();
                muxer.writeSampleData(outTrack, buf, info);
                if (cb != null && duration > 0) {
                    cb.onProgress(Math.min(0.99f, info.presentationTimeUs / (float) duration), "正在提取音轨");
                }
                ex.advance();
            }
            muxer.stop();
            muxer.release();
            muxer = null;
            if (cb != null) cb.onProgress(1f, "完成");
        } finally {
            try { ex.release(); } catch (Exception ignored) { }
            if (muxer != null) {
                try { muxer.stop(); } catch (Exception ignored) { }
                try { muxer.release(); } catch (Exception ignored) { }
            }
        }
    }
}
