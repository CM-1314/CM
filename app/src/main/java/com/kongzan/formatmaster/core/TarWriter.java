package com.kongzan.formatmaster.core;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.Charset;

/** 最小但符合规范的 ustar 写出器，长文件名用 GNU longname 扩展。 */
final class TarWriter {

    private static final Charset UTF8 = Charset.forName("UTF-8");
    private static final byte[] ZERO_BLOCK = new byte[512];
    private final OutputStream out;
    private final byte[] buffer = new byte[32 * 1024];

    TarWriter(OutputStream out) {
        this.out = out;
    }

    void putDir(String name) throws IOException {
        String n = name.endsWith("/") ? name : name + "/";
        writeHeader(n, '5', 0);
    }

    void putFile(String name, long size, InputStream data) throws IOException {
        if (size <= 0) {
            writeHeader(name, '0', 0);
            return;
        }
        byte[] nameBytes = name.getBytes(UTF8);
        if (nameBytes.length > 100) {
            byte[] longName = new byte[nameBytes.length + 1];
            System.arraycopy(nameBytes, 0, longName, 0, nameBytes.length);
            writeHeader("././@LongLink", 'L', longName.length);
            out.write(longName);
            pad(longName.length);
        }
        writeHeader(name, '0', size);
        long remaining = size;
        while (remaining > 0) {
            int n = data.read(buffer, 0, (int) Math.min(buffer.length, remaining));
            if (n <= 0) break;
            out.write(buffer, 0, n);
            remaining -= n;
        }
        pad(size);
    }

    private void pad(long size) throws IOException {
        long rem = size % 512;
        if (rem != 0) out.write(ZERO_BLOCK, 0, (int) (512 - rem));
    }

    private void writeHeader(String name, char typeflag, long size) throws IOException {
        byte[] header = new byte[512];
        byte[] nameBytes = name.getBytes(UTF8);
        int len = Math.min(nameBytes.length, 100);
        System.arraycopy(nameBytes, 0, header, 0, len);
        putOctal(header, 100, 8, 0644);
        putOctal(header, 108, 8, 0);
        putOctal(header, 116, 8, 0);
        putOctal(header, 124, 12, size);
        putOctal(header, 136, 12, System.currentTimeMillis() / 1000L);
        header[156] = (byte) typeflag;
        byte[] magic = "ustar".getBytes(UTF8);
        System.arraycopy(magic, 0, header, 257, 5);
        header[262] = 0;
        header[263] = '0';
        header[264] = '0';
        byte[] uname = "user".getBytes(UTF8);
        System.arraycopy(uname, 0, header, 265, uname.length);
        byte[] gname = "user".getBytes(UTF8);
        System.arraycopy(gname, 0, header, 297, gname.length);
        putOctal(header, 329, 8, 0);
        putOctal(header, 337, 8, 0);
        for (int i = 148; i < 156; i++) header[i] = ' ';
        long sum = 0;
        for (byte b : header) sum += (b & 0xFF);
        String chk = String.format("%06o", sum & 0x3FFFFF);
        byte[] chkBytes = chk.getBytes(UTF8);
        System.arraycopy(chkBytes, 0, header, 148, Math.min(6, chkBytes.length));
        header[154] = 0;
        header[155] = ' ';
        out.write(header);
    }

    private static void putOctal(byte[] header, int offset, int length, long value) {
        String s = String.format("%0" + (length - 1) + "o", Math.max(0, value));
        byte[] b = s.getBytes(UTF8);
        int copy = Math.min(b.length, length - 1);
        System.arraycopy(b, b.length - copy, header, offset + (length - 1 - copy), copy);
        header[offset + length - 1] = 0;
    }

    void close() throws IOException {
        out.write(ZERO_BLOCK);
        out.write(ZERO_BLOCK);
        out.flush();
    }
}
