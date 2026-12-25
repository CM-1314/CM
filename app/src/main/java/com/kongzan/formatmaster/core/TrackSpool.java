package com.kongzan.formatmaster.core;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;

/** 把编码后的轨道片段先落到临时文件，再按时间戳合并 —— 长音频也不吃内存。 */
final class TrackSpool {

    private final File file;
    private RandomAccessFile raf;
    private long[] pts = new long[512];
    private int[] sizes = new int[512];
    private int[] flags = new int[512];
    private long[] offsets = new long[512];
    private int count = 0;
    private long cursor = 0;

    TrackSpool(File file) throws IOException {
        this.file = file;
        raf = new RandomAccessFile(file, "rw");
        raf.setLength(0);
    }

    void add(long presentationTimeUs, byte[] data, int offset, int size) throws IOException {
        add(presentationTimeUs, data, offset, size, 0);
    }

    void add(long presentationTimeUs, byte[] data, int offset, int size, int sampleFlags) throws IOException {
        if (size <= 0) return;
        if (count == pts.length) {
            int n = count * 2;
            long[] p = new long[n]; int[] s = new int[n]; long[] o = new long[n]; int[] f = new int[n];
            System.arraycopy(pts, 0, p, 0, count);
            System.arraycopy(sizes, 0, s, 0, count);
            System.arraycopy(offsets, 0, o, 0, count);
            System.arraycopy(flags, 0, f, 0, count);
            pts = p; sizes = s; offsets = o; flags = f;
        }
        offsets[count] = cursor;
        pts[count] = presentationTimeUs;
        sizes[count] = size;
        flags[count] = sampleFlags;
        count++;
        raf.seek(cursor);
        raf.write(data, offset, size);
        cursor += size;
    }

    int count() { return count; }
    long pts(int i) { return pts[i]; }
    int size(int i) { return sizes[i]; }
    long offset(int i) { return offsets[i]; }
    int flags(int i) { return flags[i]; }

    int read(int i, byte[] buf) throws IOException {
        raf.seek(offsets[i]);
        int size = sizes[i];
        if (buf.length < size) {
            buf = new byte[size];
        }
        raf.readFully(buf, 0, size);
        return size;
    }

    void close() {
        if (raf != null) {
            try { raf.close(); } catch (Exception ignored) { }
            raf = null;
        }
        //noinspection ResultOfMethodCallIgnored
        file.delete();
    }
}
