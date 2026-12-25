package com.kongzan.formatmaster.core;

import java.io.IOException;
import java.io.OutputStream;

/**
 * 极简 GIF89a 动图编码器（纯 Java）。
 * 6×6×6 网页安全色板（216 色）+ LZW，循环播放；每帧铺满整幅。
 */
public final class GifEncoder {

    private final OutputStream out;
    private final int width;
    private final int height;
    private final int delayCs;
    private final Bits bits;
    private int frames;
    private boolean finished;

    public GifEncoder(OutputStream out, int width, int height, int fps) throws IOException {
        if (width <= 0 || height <= 0 || width > 4096 || height > 4096) {
            throw new IllegalArgumentException("尺寸不合法");
        }
        this.out = out;
        this.width = width;
        this.height = height;
        this.delayCs = Math.max(2, Math.round(100f / Math.max(1, fps)));
        this.bits = new Bits(out);

        writeAscii("GIF89a");
        writeShort(width);
        writeShort(height);
        out.write(0xF7);  // 全局色表 256 色，8 位色深
        out.write(0);     // 背景索引
        out.write(0);     // 像素宽高比

        // 色表：216 网页色 + 40 级灰阶
        for (int r = 0; r < 6; r++) {
            for (int g = 0; g < 6; g++) {
                for (int b = 0; b < 6; b++) {
                    out.write(r * 51);
                    out.write(g * 51);
                    out.write(b * 51);
                }
            }
        }
        for (int i = 0; i < 40; i++) {
            int v = (int) Math.round(i * 255f / 39f);
            out.write(v);
            out.write(v);
            out.write(v);
        }

        // NETSCAPE2.0 无限循环
        out.write(0x21);
        out.write(0xFF);
        out.write(0x0B);
        writeAscii("NETSCAPE2.0");
        out.write(0x03);
        out.write(0x01);
        writeShort(0);  // 0 = 永远循环
        out.write(0x00);
    }

    private void writeAscii(String s) throws IOException {
        for (int i = 0; i < s.length(); i++) out.write(s.charAt(i));
    }

    private void writeShort(int v) throws IOException {
        out.write(v & 0xFF);
        out.write((v >> 8) & 0xFF);
    }

    public int frameCount() {
        return frames;
    }

    /** 添加一帧；pixels 为 ARGB_8888 的像素数组，长度必须等于 width*height。 */
    public void addFrame(int[] pixels) throws IOException {
        if (finished) throw new IOException("编码器已关闭");
        if (pixels == null || pixels.length < width * height) throw new IOException("帧数据不足");

        // 图形控制扩展：处置方式 1（保留），延时，无透明色
        out.write(0x21);
        out.write(0xF9);
        out.write(0x04);
        out.write(0x04);
        writeShort(delayCs);
        out.write(0x00);
        out.write(0x00);

        // 图像描述符
        out.write(0x2C);
        writeShort(0);
        writeShort(0);
        writeShort(width);
        writeShort(height);
        out.write(0x00);

        byte[] idx = new byte[width * height];
        for (int i = 0, n = width * height; i < n; i++) {
            int c = pixels[i];
            int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, b = c & 0xFF;
            int rq = (r * 5 + 127) / 255;
            int gq = (g * 5 + 127) / 255;
            int bq = (b * 5 + 127) / 255;
            idx[i] = (byte) (rq * 36 + gq * 6 + bq);
        }
        out.write(8);  // LZW 最小码长
        lzw(idx);
        out.write(0);
        frames++;
    }

    private void lzw(byte[] idx) throws IOException {
        bits.reset();
        final int clear = 256, eoi = 257;
        int[] keys = new int[8192];
        short[] vals = new short[8192];
        int codeSize = 9;
        int next = 258;
        bits.write(clear, codeSize);
        int prefix = idx[0] & 0xFF;
        for (int i = 1; i < idx.length; i++) {
            int c = idx[i] & 0xFF;
            int key = ((prefix << 8) | c) + 1;
            int slot = ((prefix * 37) ^ c) & 8191;
            int found = -1;
            while (keys[slot] != 0) {
                if (keys[slot] == key) { found = vals[slot] & 0xFFFF; break; }
                slot = (slot + 1) & 8191;
            }
            if (found >= 0) {
                prefix = found;
            } else {
                bits.write(prefix, codeSize);
                if (next < 4096) {
                    keys[slot] = key;
                    vals[slot] = (short) next;
                    next++;
                    // GIF 解码器的字典比编码器慢一拍，因此等 next 超过 2^codeSize 再升位宽
                    if (next > (1 << codeSize) && codeSize < 12) codeSize++;
                } else {
                    bits.write(clear, codeSize);
                    keys = new int[8192];
                    next = 258;
                    codeSize = 9;
                }
                prefix = c;
            }
        }
        bits.write(prefix, codeSize);
        bits.write(eoi, codeSize);
        bits.finish();
    }

    public void finish() throws IOException {
        if (finished) return;
        finished = true;
        out.write(0x3B);
        out.flush();
    }

    /** LSB 优先的位打包，按 255 字节分块写出。 */
    private static final class Bits {
        private final OutputStream out;
        private final byte[] block = new byte[255];
        private int blockLen;
        private int cur;
        private int curBits;

        Bits(OutputStream out) { this.out = out; }

        void reset() {
            blockLen = 0;
            cur = 0;
            curBits = 0;
        }

        void write(int value, int n) throws IOException {
            cur |= (value << curBits);
            curBits += n;
            while (curBits >= 8) {
                emit((byte) (cur & 0xFF));
                cur >>>= 8;
                curBits -= 8;
            }
        }

        private void emit(byte b) throws IOException {
            block[blockLen++] = b;
            if (blockLen == 255) flushBlock();
        }

        void finish() throws IOException {
            if (curBits > 0) {
                emit((byte) (cur & 0xFF));
                cur = 0;
                curBits = 0;
            }
            flushBlock();
        }

        private void flushBlock() throws IOException {
            if (blockLen > 0) {
                out.write(blockLen);
                out.write(block, 0, blockLen);
                blockLen = 0;
            }
        }
    }
}
