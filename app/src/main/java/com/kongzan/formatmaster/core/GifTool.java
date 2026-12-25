package com.kongzan.formatmaster.core;

import android.content.Context;
import android.graphics.Bitmap;
import android.media.MediaMetadataRetriever;
import android.net.Uri;

import java.io.File;
import java.io.FileOutputStream;

/** 视频 → GIF 动图：MediaMetadataRetriever 抽帧 + 纯 Java GIF 编码。 */
public final class GifTool {

    private static final int FPS = 10;

    private GifTool() { }

    public static final class Out {
        public File file;
        public int frames;
        public int width;
        public int height;
        public int clippedMs;
        public boolean clipped;
    }

    public static Out run(Context ctx, Uri uri, String baseName, int maxSeconds, int maxWidth,
                          Progress cb) throws Exception {
        MediaMetadataRetriever mmr = new MediaMetadataRetriever();
        Bitmap first = null;
        FileOutputStream fos = null;
        try {
            mmr.setDataSource(ctx, uri);
            String d = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
            long durMs;
            try { durMs = Long.parseLong(d); } catch (Exception e) { durMs = 0; }
            if (durMs <= 0) durMs = maxSeconds * 1000L;
            long clipMs = Math.min(durMs, maxSeconds * 1000L);
            int frameCount = (int) Math.max(1, clipMs / (1000 / FPS));
            if (frameCount > maxSeconds * FPS) frameCount = maxSeconds * FPS;

            if (cb != null) cb.onProgress(0.02f, "正在读取首帧");
            first = mmr.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
            if (first == null) throw new Exception("这个视频抽不出画面");
            int fw = first.getWidth(), fh = first.getHeight();
            if (fw <= 0 || fh <= 0) throw new Exception("视频画面尺寸异常");
            float scale = Math.min(1f, maxWidth / (float) Math.max(fw, fh));
            fw = Math.max(2, Math.round(fw * scale));
            fh = Math.max(2, Math.round(fh * scale));
            if (first.getWidth() != fw || first.getHeight() != fh) {
                Bitmap s = Bitmap.createScaledBitmap(first, fw, fh, true);
                if (s != first) { first.recycle(); first = s; }
            }
            // GIF 单帧像素数保护
            if ((long) fw * fh > 700000L) throw new Exception("画面太大，GIF 处理不了");

            File outFile = FileGateway.output(ctx, baseName + ".gif");
            fos = new FileOutputStream(outFile);
            GifEncoder enc = new GifEncoder(fos, fw, fh, FPS);
            int[] px = new int[fw * fh];
            for (int i = 0; i < frameCount; i++) {
                Bitmap frame;
                if (i == 0) {
                    frame = first;
                } else {
                    long tMs = i * (1000L / FPS);
                    frame = mmr.getFrameAtTime(tMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST);
                    if (frame == null) continue;
                    if (frame.getWidth() != fw || frame.getHeight() != fh) {
                        Bitmap s = Bitmap.createScaledBitmap(frame, fw, fh, true);
                        if (s != frame) { frame.recycle(); frame = s; }
                    }
                }
                frame.getPixels(px, 0, fw, 0, 0, fw, fh);
                enc.addFrame(px);
                if (frame != first) frame.recycle();
                if (cb != null) {
                    cb.onProgress(0.04f + 0.88f * (i + 1) / frameCount,
                            "正在合成第 " + (i + 1) + " / " + frameCount + " 帧");
                }
            }
            enc.finish();
            fos.flush();
            try { fos.close(); } catch (Exception ignored) { }
            fos = null;
            if (cb != null) cb.onProgress(1f, "完成");
            Out out = new Out();
            out.file = outFile;
            out.frames = enc.frameCount();
            out.width = fw;
            out.height = fh;
            out.clippedMs = (int) clipMs;
            out.clipped = durMs > clipMs;
            return out;
        } catch (OutOfMemoryError e) {
            throw new Exception("内存不够，GIF 太大了，换个更短的片段试试");
        } finally {
            if (first != null && !first.isRecycled()) first.recycle();
            if (fos != null) { try { fos.close(); } catch (Exception ignored) { } }
            try { mmr.release(); } catch (Exception ignored) { }
        }
    }
}
