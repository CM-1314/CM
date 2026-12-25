package com.kongzan.formatmaster.core;

import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.Charset;

/** 读 ustar / GNU tar 流，支持长文件名与 pax 头。 */
final class TarReader {

    private static final Charset UTF8 = Charset.forName("UTF-8");
    private final InputStream in;
    private final byte[] header = new byte[512];

    interface Visitor {
        void entry(String name, boolean dir, long size, InputStream data) throws Exception;
    }

    TarReader(InputStream in) {
        this.in = in;
    }

    void walk(Visitor visitor) throws Exception {
        String pendingName = null;
        while (true) {
            if (!readBlock()) return;
            if (isZero(header)) return;
            String name = readString(header, 0, 100);
            String prefix = readString(header, 345, 155);
            if (prefix.length() > 0) name = prefix + "/" + name;
            char type = (char) (header[156] & 0xFF);
            long size = readOctal(header, 124, 12);

            if (type == 'L') {
                byte[] data = readData(size);
                pendingName = new String(data, UTF8).replace("\0", "");
                continue;
            }
            if (type == 'x' || type == 'g') {
                byte[] data = readData(size);
                String pax = new String(data, UTF8);
                String path = paxPath(pax);
                if (path != null) pendingName = path;
                continue;
            }
            if (type == 'K') {
                readData(size);
                continue;
            }
            if (pendingName != null) {
                name = pendingName;
                pendingName = null;
            }
            boolean dir = type == '5' || name.endsWith("/");
            if (dir) {
                visitor.entry(name.endsWith("/") ? name.substring(0, name.length() - 1) : name, true, 0, null);
                skipData(size);
                continue;
            }
            if (size > 0) {
                Bounded data = new Bounded(in, size);
                visitor.entry(name, false, size, data);
                data.drain();
                skipPadding(size);
            } else {
                visitor.entry(name, false, 0, null);
            }
        }
    }

    private String paxPath(String pax) {
        for (String line : pax.split("\n")) {
            int space = line.indexOf(' ');
            if (space <= 0) continue;
            String body = line.substring(space + 1);
            if (body.startsWith("path=")) return body.substring(5);
        }
        return null;
    }

    private boolean readBlock() throws IOException {
        int read = 0;
        while (read < 512) {
            int n = in.read(header, read, 512 - read);
            if (n < 0) {
                if (read == 0) return false;
                throw new EOFException("tar 头不完整");
            }
            read += n;
        }
        return true;
    }

    private static boolean isZero(byte[] block) {
        for (byte b : block) if (b != 0) return false;
        return true;
    }

    private byte[] readData(long size) throws IOException {
        byte[] data = new byte[(int) Math.min(size, 1 << 20)];
        int read = 0;
        while (read < data.length) {
            int n = in.read(data, read, data.length - read);
            if (n < 0) break;
            read += n;
        }
        skipPadding(size);
        return data;
    }

    private void skipData(long size) throws IOException {
        long remaining = size;
        byte[] tmp = new byte[8192];
        while (remaining > 0) {
            int n = in.read(tmp, 0, (int) Math.min(tmp.length, remaining));
            if (n < 0) break;
            remaining -= n;
        }
        skipPadding(size);
    }

    private void skipPadding(long size) throws IOException {
        long rem = size % 512;
        if (rem == 0) return;
        long skip = 512 - rem;
        long left = skip;
        byte[] tmp = new byte[(int) Math.min(512, skip)];
        while (left > 0) {
            int n = in.read(tmp, 0, (int) Math.min(tmp.length, left));
            if (n < 0) break;
            left -= n;
        }
    }

    private static String readString(byte[] b, int offset, int length) {
        int end = offset;
        int max = offset + length;
        while (end < max && b[end] != 0) end++;
        return new String(b, offset, end - offset, UTF8).trim();
    }

    private static long readOctal(byte[] b, int offset, int length) {
        int start = offset;
        int end = offset + length;
        while (start < end && (b[start] == ' ' || b[start] == 0)) start++;
        long value = 0;
        boolean any = false;
        for (int i = start; i < end; i++) {
            int c = b[i] & 0xFF;
            if (c == 0 || c == ' ') break;
            if (c < '0' || c > '7') continue;
            value = value * 8 + (c - '0');
            any = true;
        }
        return any ? value : 0;
    }

    private static final class Bounded extends InputStream {
        private final InputStream in;
        private long remaining;

        Bounded(InputStream in, long limit) {
            this.in = in;
            this.remaining = limit;
        }

        @Override
        public int read() throws IOException {
            if (remaining <= 0) return -1;
            int b = in.read();
            if (b >= 0) remaining--;
            return b;
        }

        @Override
        public int read(byte[] b, int off, int len) throws IOException {
            if (remaining <= 0) return -1;
            int n = in.read(b, off, (int) Math.min(len, remaining));
            if (n > 0) remaining -= n;
            return n;
        }

        void drain() throws IOException {
            byte[] tmp = new byte[8192];
            while (remaining > 0) {
                int n = in.read(tmp, 0, (int) Math.min(tmp.length, remaining));
                if (n < 0) break;
                remaining -= n;
            }
        }
    }
}
