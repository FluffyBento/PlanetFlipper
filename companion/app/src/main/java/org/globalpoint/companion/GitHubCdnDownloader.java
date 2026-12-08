package org.globalpoint.companion;

import android.content.Context;
import android.os.StatFs;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.SequenceInputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Downloads the original CN 1.4.54 World Flipper game assets (~10.1 GB) directly from GitHub
 * (dennis96292/.cdn release cdn-1.4.54), verifies each part's SHA-256, and stream-extracts
 * the split tar archive into files/data/.cdn/cn/ with resume support.
 */
final class GitHubCdnDownloader {
    private static final String MANIFEST_URL =
            "https://github.com/dennis96292/.cdn/releases/download/cdn-1.4.54/cdn-manifest.json";

    private GitHubCdnDownloader() { }

    static final class Part {
        final String name;
        final long size;
        final String sha256;

        Part(String name, long size, String sha256) {
            this.name = name;
            this.size = size;
            this.sha256 = sha256.toLowerCase(Locale.US);
        }
    }

    static String downloadAndExtractCnCdn(Context c, DataTransfer.Progress progress) throws Exception {
        File data = ServerFiles.dataDir(c);
        File cdnDir = new File(data, ".cdn");
        File partsDir = new File(data, ".cdn_parts");
        cdnDir.mkdirs();
        partsDir.mkdirs();

        progress.update(Tr.t("Fetching GitHub CDN manifest..."), 0, -1);
        JSONObject manifest = new JSONObject(fetchText(MANIFEST_URL));
        String urlBase = manifest.getString("urlBase");
        if (!urlBase.endsWith("/")) urlBase += "/";
        long totalSize = manifest.optLong("totalSize", 0L);

        JSONArray arr = manifest.getJSONArray("parts");
        List<Part> parts = new ArrayList<>();
        long computedTotal = 0;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject obj = arr.getJSONObject(i);
            Part p = new Part(obj.getString("name"), obj.getLong("size"), obj.getString("sha256"));
            parts.add(p);
            computedTotal += p.size;
        }
        if (totalSize <= 0) totalSize = computedTotal;

        // Need enough space for the compressed parts + extracted output (~21 GB peak, or warn if < 12 GB)
        StatFs stat = new StatFs(data.getAbsolutePath());
        long freeBytes = stat.getAvailableBytes();
        if (freeBytes < totalSize + (2L << 30)) {
            throw new IOException(String.format(
                    Locale.US,
                    "Not enough free storage: %.1f GB available, at least %.1f GB recommended.",
                    freeBytes / 1073741824.0,
                    (totalSize + (2L << 30)) / 1073741824.0
            ));
        }

        // 1. Download & SHA-256 verify all parts (resuming/skipping completed parts)
        long overallDone = 0;
        for (int i = 0; i < parts.size(); i++) {
            Part p = parts.get(i);
            File partFile = new File(partsDir, p.name);
            if (partFile.exists() && partFile.length() == p.size) {
                progress.update(String.format(Locale.US, "Verifying existing %s (%d/%d)...", p.name, i + 1, parts.size()), overallDone, totalSize);
                if (p.sha256.equals(sha256File(partFile))) {
                    overallDone += p.size;
                    progress.update(String.format(Locale.US, "Verified %s (%d/%d)", p.name, i + 1, parts.size()), overallDone, totalSize);
                    continue;
                }
                partFile.delete();
            }

            File tmpFile = new File(partsDir, p.name + ".tmp");
            long existingTmp = tmpFile.exists() ? tmpFile.length() : 0L;
            if (existingTmp > p.size) {
                tmpFile.delete();
                existingTmp = 0L;
            }

            String url = urlBase + p.name;
            String label = String.format(Locale.US, "Downloading %s (%d/%d)...", p.name, i + 1, parts.size());
            downloadWithResume(url, tmpFile, existingTmp, p.size, overallDone, totalSize, label, progress);

            progress.update(String.format(Locale.US, "Checking SHA-256 for %s...", p.name), overallDone + p.size, totalSize);
            String actualHash = sha256File(tmpFile);
            if (!p.sha256.equals(actualHash)) {
                tmpFile.delete();
                throw new IOException("SHA-256 mismatch on " + p.name + " (expected " + p.sha256 + ", got " + actualHash + ")");
            }
            if (!tmpFile.renameTo(partFile)) {
                throw new IOException("Failed to finalize " + p.name);
            }
            overallDone += p.size;
        }

        // 2. Stream-extract the concatenated tar archive into files/data/.cdn/
        progress.update("Extracting original game assets into .cdn/cn/...", 0, totalSize);
        List<InputStream> streams = new ArrayList<>(parts.size());
        int extractedFiles = 0;
        try {
            for (Part p : parts) {
                streams.add(new BufferedInputStream(new FileInputStream(new File(partsDir, p.name)), 1 << 20));
            }
            try (CountingInputStream cin = new CountingInputStream(new SequenceInputStream(Collections.enumeration(streams)))) {
                extractedFiles = extractTar(cin, cdnDir, totalSize, progress);
            }
        } finally {
            for (InputStream s : streams) {
                try { s.close(); } catch (IOException ignored) { }
            }
        }

        // 3. Remove downloaded tar parts to reclaim ~10.1 GB
        progress.update("Cleaning up temporary tar parts...", totalSize, totalSize);
        for (Part p : parts) {
            new File(partsDir, p.name).delete();
        }
        partsDir.delete();

        return String.format(
                Locale.US,
                "GitHub CDN ready! Extracted %,d original game asset files into .cdn/cn/. Start the server on the main screen.",
                extractedFiles
        );
    }

    private static HttpURLConnection openFollowingRedirects(String urlStr, long rangeStart) throws IOException {
        String current = urlStr;
        for (int hop = 0; hop < 8; hop++) {
            HttpURLConnection conn = (HttpURLConnection) new URL(current).openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(20000);
            conn.setReadTimeout(45000);
            conn.setRequestProperty("User-Agent", "StarPoint-Companion/1.0");
            if (rangeStart > 0) {
                conn.setRequestProperty("Range", "bytes=" + rangeStart + "-");
            }
            int code = conn.getResponseCode();
            if (code == HttpURLConnection.HTTP_MOVED_PERM
                    || code == HttpURLConnection.HTTP_MOVED_TEMP
                    || code == HttpURLConnection.HTTP_SEE_OTHER
                    || code == 307 || code == 308) {
                String loc = conn.getHeaderField("Location");
                conn.disconnect();
                if (loc == null) throw new IOException("Redirect without Location from " + current);
                current = new URL(new URL(current), loc).toString();
                continue;
            }
            return conn;
        }
        throw new IOException("Too many redirects for " + urlStr);
    }

    private static String fetchText(String urlStr) throws IOException {
        HttpURLConnection conn = openFollowingRedirects(urlStr, 0);
        try {
            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) throw new IOException("HTTP " + code + " fetching " + urlStr);
            try (InputStream in = conn.getInputStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                byte[] buf = new byte[16384];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                return out.toString("UTF-8");
            }
        } finally {
            conn.disconnect();
        }
    }

    private static void downloadWithResume(
            String urlStr,
            File tmpFile,
            long existingOffset,
            long expectedSize,
            long baseDone,
            long totalSize,
            String label,
            DataTransfer.Progress progress
    ) throws IOException {
        HttpURLConnection conn = openFollowingRedirects(urlStr, existingOffset);
        try {
            int code = conn.getResponseCode();
            boolean append = (code == HttpURLConnection.HTTP_PARTIAL && existingOffset > 0);
            if (!append && code != HttpURLConnection.HTTP_OK) {
                throw new IOException("HTTP " + code + " downloading " + tmpFile.getName());
            }
            long written = append ? existingOffset : 0L;
            byte[] buf = new byte[256 * 1024];
            long lastUi = 0L;
            try (InputStream in = new BufferedInputStream(conn.getInputStream(), 256 * 1024);
                 FileOutputStream fos = new FileOutputStream(tmpFile, append)) {
                int n;
                while ((n = in.read(buf)) > 0) {
                    fos.write(buf, 0, n);
                    written += n;
                    long now = System.currentTimeMillis();
                    if (now - lastUi > 300) {
                        progress.update(label, baseDone + written, totalSize);
                        lastUi = now;
                    }
                }
            }
            if (expectedSize > 0 && written != expectedSize) {
                throw new IOException("Incomplete download for " + tmpFile.getName() + ": " + written + " / " + expectedSize);
            }
        } finally {
            conn.disconnect();
        }
    }

    private static String sha256File(File f) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        byte[] buf = new byte[512 * 1024];
        try (InputStream in = new FileInputStream(f)) {
            int n;
            while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
        }
        StringBuilder sb = new StringBuilder();
        for (byte b : md.digest()) sb.append(String.format(Locale.US, "%02x", b));
        return sb.toString();
    }

    private static int extractTar(CountingInputStream in, File targetDir, long totalTarBytes, DataTransfer.Progress progress) throws IOException {
        byte[] header = new byte[512];
        byte[] buf = new byte[256 * 1024];
        String rootCanonical = targetDir.getCanonicalPath() + File.separator;
        String paxPath = null;
        String gnuLongName = null;
        int fileCount = 0;
        long lastUi = 0L;

        while (true) {
            if (!readFullyOrEof(in, header)) break;
            if (isZeroBlock(header)) break;

            String name = readString(header, 0, 100);
            String prefix = readString(header, 345, 155);
            if (!prefix.isEmpty()) name = prefix + "/" + name;

            long size = parseOctal(header, 124, 12);
            byte type = header[156];

            if (type == 'L') {
                byte[] nameBytes = readExact(in, (int) size);
                skipPadding(in, size);
                gnuLongName = new String(nameBytes, StandardCharsets.UTF_8).replace("\0", "");
                continue;
            }
            if (type == 'x' || type == 'g') {
                byte[] paxBytes = readExact(in, (int) size);
                skipPadding(in, size);
                String parsed = parsePaxPath(paxBytes);
                if (type == 'x' && parsed != null) paxPath = parsed;
                continue;
            }

            if (paxPath != null) {
                name = paxPath;
                paxPath = null;
            } else if (gnuLongName != null) {
                name = gnuLongName;
                gnuLongName = null;
            }

            name = name.replace('\\', '/');
            while (name.startsWith("./")) name = name.substring(2);
            while (name.startsWith("/")) name = name.substring(1);

            if (type == '5' || name.endsWith("/")) {
                if (!name.isEmpty()) {
                    File dir = new File(targetDir, name);
                    if (dir.getCanonicalPath().startsWith(rootCanonical)) dir.mkdirs();
                }
                skipFully(in, size);
                skipPadding(in, size);
                continue;
            }

            if (type != 0 && type != '0') {
                skipFully(in, size);
                skipPadding(in, size);
                continue;
            }

            File outFile = new File(targetDir, name);
            if (!outFile.getCanonicalPath().startsWith(rootCanonical)) {
                throw new IOException("Blocked unsafe tar entry: " + name);
            }

            if (outFile.exists() && outFile.length() == size) {
                skipFully(in, size);
                skipPadding(in, size);
                fileCount++;
            } else {
                outFile.getParentFile().mkdirs();
                File part = new File(outFile.getPath() + ".part");
                long rem = size;
                try (FileOutputStream fos = new FileOutputStream(part)) {
                    while (rem > 0) {
                        int toRead = (int) Math.min(buf.length, rem);
                        int n = in.read(buf, 0, toRead);
                        if (n <= 0) throw new EOFException("Unexpected EOF inside tar entry " + name);
                        fos.write(buf, 0, n);
                        rem -= n;
                    }
                }
                skipPadding(in, size);
                if (outFile.exists()) outFile.delete();
                if (!part.renameTo(outFile)) throw new IOException("Cannot write " + name);
                fileCount++;
            }

            long now = System.currentTimeMillis();
            if (now - lastUi > 350) {
                progress.update(String.format(Locale.US, "Extracting game assets (%,d files)...", fileCount), in.bytesRead, totalTarBytes);
                lastUi = now;
            }
        }
        return fileCount;
    }

    private static boolean readFullyOrEof(InputStream in, byte[] buf) throws IOException {
        int off = 0;
        while (off < buf.length) {
            int n = in.read(buf, off, buf.length - off);
            if (n < 0) {
                if (off == 0) return false;
                throw new EOFException("Truncated tar header");
            }
            off += n;
        }
        return true;
    }

    private static byte[] readExact(InputStream in, int len) throws IOException {
        byte[] b = new byte[len];
        int off = 0;
        while (off < len) {
            int n = in.read(b, off, len - off);
            if (n <= 0) throw new EOFException("Truncated tar extended record");
            off += n;
        }
        return b;
    }

    private static void skipFully(InputStream in, long n) throws IOException {
        byte[] trash = new byte[8192];
        long rem = n;
        while (rem > 0) {
            int r = in.read(trash, 0, (int) Math.min(trash.length, rem));
            if (r <= 0) throw new EOFException("Unexpected EOF skipping tar payload");
            rem -= r;
        }
    }

    private static void skipPadding(InputStream in, long size) throws IOException {
        long mod = size % 512L;
        if (mod != 0) skipFully(in, 512L - mod);
    }

    private static boolean isZeroBlock(byte[] b) {
        for (byte x : b) if (x != 0) return false;
        return true;
    }

    private static String readString(byte[] b, int off, int len) {
        int end = off;
        int limit = off + len;
        while (end < limit && b[end] != 0) end++;
        return new String(b, off, end - off, StandardCharsets.UTF_8);
    }

    private static long parseOctal(byte[] b, int off, int len) {
        long val = 0;
        int end = off + len;
        int i = off;
        while (i < end && (b[i] == 0 || b[i] == ' ')) i++;
        while (i < end && b[i] >= '0' && b[i] <= '7') {
            val = (val << 3) | (b[i] - '0');
            i++;
        }
        return val;
    }

    private static String parsePaxPath(byte[] pax) {
        String text = new String(pax, StandardCharsets.UTF_8);
        for (String line : text.split("\n")) {
            int sp = line.indexOf(' ');
            if (sp > 0) {
                String kv = line.substring(sp + 1);
                if (kv.startsWith("path=")) return kv.substring(5);
            }
        }
        return null;
    }

    private static final class CountingInputStream extends InputStream {
        private final InputStream delegate;
        long bytesRead = 0;

        CountingInputStream(InputStream delegate) {
            this.delegate = delegate;
        }

        @Override
        public int read() throws IOException {
            int v = delegate.read();
            if (v >= 0) bytesRead++;
            return v;
        }

        @Override
        public int read(byte[] b, int off, int len) throws IOException {
            int n = delegate.read(b, off, len);
            if (n > 0) bytesRead += n;
            return n;
        }

        @Override
        public void close() throws IOException {
            delegate.close();
        }
    }
}
