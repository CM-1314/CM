package com.kongzan.formatmaster.core;

import android.content.Context;
import android.net.Uri;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/** 压缩包互转：zip / tar / tar.gz / gz，另外支持解压。 */
public final class ArchiveTool {

    public static final String ZIP = "ZIP";
    public static final String TAR = "TAR";
    public static final String TARGZ = "TAR.GZ";

    private ArchiveTool() { }

    public static String kindOf(String fileName) {
        String n = fileName == null ? "" : fileName.toLowerCase(Locale.ROOT);
        if (n.endsWith(".tar.gz") || n.endsWith(".tgz")) return "targz";
        if (n.endsWith(".tar")) return "tar";
        if (n.endsWith(".zip")) return "zip";
        if (n.endsWith(".gz")) return "gz";
        return "unknown";
    }

    /** 转成另一种压缩格式。 */
    public static void convert(Context ctx, Uri src, String srcName, File dst, String target,
                               Progress cb) throws Exception {
        String kind = kindOf(srcName);
        if ("unknown".equals(kind)) throw new IOException("认不出这个压缩包格式，目前支持 zip / tar / tar.gz / gz");
        File tmpDir = new File(ctx.getCacheDir(), "arc_" + System.nanoTime());
        if (!tmpDir.mkdirs()) throw new IOException("无法创建临时目录");
        OutputStream raw = new BufferedOutputStream(new FileOutputStream(dst), 64 * 1024);
        Sink sink = null;
        try {
            if (TAR.equals(target)) {
                sink = new TarSink(raw, false);
            } else if (TARGZ.equals(target)) {
                sink = new TarSink(raw, true);
            } else {
                sink = new ZipSink(raw);
            }
            visit(ctx, src, srcName, kind, tmpDir, sink, cb);
            sink.close();
            sink = null;
        } finally {
            if (sink != null) { try { sink.close(); } catch (Exception ignored) { } }
            try { raw.close(); } catch (Exception ignored) { }
            deleteTree(tmpDir);
        }
    }

    /** 解压到目录，返回文件个数。 */
    public static int extract(Context ctx, Uri src, String srcName, File dir, Progress cb) throws Exception {
        String kind = kindOf(srcName);
        if ("unknown".equals(kind)) throw new IOException("认不出这个压缩包格式，目前支持 zip / tar / tar.gz / gz");
        File tmpDir = new File(ctx.getCacheDir(), "arc_" + System.nanoTime());
        if (!tmpDir.mkdirs()) throw new IOException("无法创建临时目录");
        final int[] count = new int[1];
        try {
            visit(ctx, src, srcName, kind, tmpDir, new Sink() {
                @Override
                public void dir(String name) throws IOException {
                    File d = safeChild(dir, name);
                    if (d != null && !d.exists()) {
                        //noinspection ResultOfMethodCallIgnored
                        d.mkdirs();
                    }
                }

                @Override
                public void file(String name, File tmp) throws IOException {
                    File out = safeChild(dir, name);
                    if (out == null) return;
                    File parent = out.getParentFile();
                    if (parent != null && !parent.exists()) {
                        //noinspection ResultOfMethodCallIgnored
                        parent.mkdirs();
                    }
                    copyFile(tmp, out);
                    count[0]++;
                }

                @Override
                public void close() { }
            }, cb);
        } finally {
            deleteTree(tmpDir);
        }
        return count[0];
    }

    // ---------------------------------------------------------------- 读取

    private static void visit(Context ctx, Uri src, String srcName, String kind, File tmpDir,
                              Sink sink, Progress cb) throws Exception {
        InputStream stream = new BufferedInputStream(ctx.getContentResolver().openInputStream(src), 64 * 1024);
        final Counting counter = new Counting(stream);
        long total = FileGateway.size(ctx, src);
        if (total > 0 && cb != null) cb.onProgress(0f, "正在读取压缩包");
        try {
            if ("zip".equals(kind)) {
                readZip(counter, tmpDir, sink, total, cb);
            } else if ("tar".equals(kind)) {
                readTar(counter, tmpDir, sink, total, cb, counter);
            } else if ("targz".equals(kind)) {
                readTar(new GZIPInputStream(counter, 64 * 1024), tmpDir, sink, total, cb, counter);
            } else {
                // 单个 gz，解出来就是一个文件
                GZIPInputStream gz = new GZIPInputStream(counter, 64 * 1024);
                String name = stripSuffix(srcName, ".gz");
                if (name.length() == 0) name = "解压文件";
                File tmp = new File(tmpDir, "gz_" + System.nanoTime());
                copyWithProgress(gz, tmp, total, counter, cb);
                sink.file(name, tmp);
                //noinspection ResultOfMethodCallIgnored
                tmp.delete();
                if (cb != null) cb.onProgress(1f, "完成");
            }
        } finally {
            try { stream.close(); } catch (Exception ignored) { }
        }
    }

    private static void readZip(Counting in, File tmpDir, Sink sink, long total, Progress cb) throws Exception {
        ZipInputStream zis = new ZipInputStream(new BufferedInputStream(in, 64 * 1024));
        ZipEntry entry;
        while ((entry = zis.getNextEntry()) != null) {
            String name = normalize(entry.getName());
            if (name.length() == 0) continue;
            if (entry.isDirectory()) {
                sink.dir(name);
            } else {
                File tmp = new File(tmpDir, "e_" + System.nanoTime());
                try {
                    copy(zis, tmp);
                    sink.file(name, tmp);
                } finally {
                    //noinspection ResultOfMethodCallIgnored
                    tmp.delete();
                }
            }
            if (cb != null && total > 0) {
                cb.onProgress(Math.min(0.85f, in.count / (float) total), "正在读取压缩包");
            }
            zis.closeEntry();
        }
        if (cb != null) cb.onProgress(0.9f, "正在写入新压缩包");
    }

    private static void readTar(InputStream in, File tmpDir, final Sink sink, final long total,
                                 final Progress cb, final Counting progressSource) throws Exception {
        BufferedInputStream bin = new BufferedInputStream(in, 64 * 1024);
        new TarReader(bin).walk(new TarReader.Visitor() {
            @Override
            public void entry(String name, boolean dir, long size, InputStream data) throws Exception {
                String clean = normalize(name);
                if (clean.length() == 0) return;
                if (dir) {
                    sink.dir(clean);
                    return;
                }
                File tmp = new File(tmpDir, "e_" + System.nanoTime());
                try {
                    if (data != null) {
                        copy(data, tmp);
                    } else {
                        //noinspection ResultOfMethodCallIgnored
                        tmp.createNewFile();
                    }
                    sink.file(clean, tmp);
                } finally {
                    //noinspection ResultOfMethodCallIgnored
                    tmp.delete();
                }
                if (cb != null) {
                    float p = total > 0 && progressSource != null
                            ? Math.min(0.85f, progressSource.count / (float) total)
                            : 0.4f;
                    cb.onProgress(p, "正在读取条目 " + clean);
                }
            }
        });
        if (cb != null) cb.onProgress(0.9f, "正在写入新压缩包");
    }

    // ---------------------------------------------------------------- 写出

    private interface Sink {
        void dir(String name) throws IOException;

        void file(String name, File tmp) throws IOException;

        void close() throws IOException;
    }

    private static final class ZipSink implements Sink {
        private final ZipOutputStream zos;
        private final Set<String> dirs = new HashSet<>();

        ZipSink(OutputStream os) {
            zos = new ZipOutputStream(os);
            zos.setLevel(6);
        }

        @Override
        public void dir(String name) throws IOException {
            if (dirs.add(name)) {
                zos.putNextEntry(new ZipEntry(name + "/"));
                zos.closeEntry();
            }
        }

        private void ensureParents(String name) throws IOException {
            int idx = name.lastIndexOf('/');
            if (idx > 0) dir(name.substring(0, idx));
        }

        @Override
        public void file(String name, File tmp) throws IOException {
            ensureParents(name);
            zos.putNextEntry(new ZipEntry(name));
            FileInputStream fis = new FileInputStream(tmp);
            try {
                byte[] buf = new byte[64 * 1024];
                int n;
                while ((n = fis.read(buf)) > 0) zos.write(buf, 0, n);
            } finally {
                try { fis.close(); } catch (Exception ignored) { }
            }
            zos.closeEntry();
        }

        @Override
        public void close() throws IOException {
            zos.finish();
            zos.flush();
            zos.close();
        }
    }

    private static final class TarSink implements Sink {
        private final OutputStream raw;
        private final TarWriter writer;
        private final Set<String> dirs = new HashSet<>();

        TarSink(OutputStream raw, boolean gzip) throws IOException {
            this.raw = raw;
            writer = new TarWriter(gzip ? new GZIPOutputStream(raw, 64 * 1024) : raw);
        }

        @Override
        public void dir(String name) throws IOException {
            if (dirs.add(name)) writer.putDir(name);
        }

        private void ensureParents(String name) throws IOException {
            int idx = name.lastIndexOf('/');
            if (idx > 0) dir(name.substring(0, idx));
        }

        @Override
        public void file(String name, File tmp) throws IOException {
            ensureParents(name);
            FileInputStream fis = new FileInputStream(tmp);
            try {
                writer.putFile(name, tmp.length(), fis);
            } finally {
                try { fis.close(); } catch (Exception ignored) { }
            }
        }

        @Override
        public void close() throws IOException {
            writer.close();
            raw.close();
        }
    }

    // ---------------------------------------------------------------- 工具

    private static final class Counting extends FilterInputStream {
        long count = 0L;

        Counting(InputStream in) { super(in); }

        @Override
        public int read() throws IOException {
            int b = super.read();
            if (b >= 0) count++;
            return b;
        }

        @Override
        public int read(byte[] b, int off, int len) throws IOException {
            int n = super.read(b, off, len);
            if (n > 0) count += n;
            return n;
        }
    }

    private static void copyFile(File from, File to) throws IOException {
        FileInputStream fis = new FileInputStream(from);
        FileOutputStream fos = new FileOutputStream(to);
        try {
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = fis.read(buf)) > 0) fos.write(buf, 0, n);
            fos.flush();
        } finally {
            try { fis.close(); } catch (Exception ignored) { }
            try { fos.close(); } catch (Exception ignored) { }
        }
    }

    private static void copyWithProgress(InputStream in, File out, long total, Counting counter,
                                         Progress cb) throws IOException {
        FileOutputStream fos = new FileOutputStream(out);
        try {
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) {
                fos.write(buf, 0, n);
                if (cb != null && total > 0) {
                    cb.onProgress(Math.min(0.85f, counter.count / (float) total), "正在解压");
                }
            }
            fos.flush();
        } finally {
            try { fos.close(); } catch (Exception ignored) { }
        }
    }

    private static void copy(InputStream in, File out) throws IOException {
        FileOutputStream fos = new FileOutputStream(out);
        try {
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) fos.write(buf, 0, n);
            fos.flush();
        } finally {
            try { fos.close(); } catch (Exception ignored) { }
        }
    }

    private static String normalize(String name) {
        String n = name.replace('\\', '/');
        while (n.startsWith("./")) n = n.substring(2);
        while (n.startsWith("/")) n = n.substring(1);
        if (n.contains("../")) return "";
        if (n.equals("..")) return "";
        return n;
    }

    private static File safeChild(File dir, String name) {
        String n = normalize(name);
        if (n.length() == 0) return null;
        File f = new File(dir, n);
        try {
            String base = dir.getCanonicalPath();
            String path = f.getCanonicalPath();
            if (path.equals(base) || path.startsWith(base + File.separator)) return f;
        } catch (IOException ignored) { }
        return null;
    }

    private static String stripSuffix(String name, String suffix) {
        if (name != null && name.toLowerCase(Locale.ROOT).endsWith(suffix)) {
            return name.substring(0, name.length() - suffix.length());
        }
        return name == null ? "" : name;
    }

    private static void deleteTree(File dir) {
        if (dir == null) return;
        File[] files = dir.listFiles();
        if (files != null) for (File f : files) deleteTree(f);
        //noinspection ResultOfMethodCallIgnored
        dir.delete();
    }
}
