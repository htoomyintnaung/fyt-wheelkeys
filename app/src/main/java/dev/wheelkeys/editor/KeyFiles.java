package dev.wheelkeys.editor;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Arrays;

public final class KeyFiles {
    private KeyFiles() {}
    public static byte[] read(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[4096]; int n;
        while ((n = in.read(buf)) != -1) {
            if (out.size() + n > 131072) throw new IOException("File is too large.");
            out.write(buf, 0, n);
        }
        return out.toByteArray();
    }
    public static byte[] read(File f) throws IOException {
        try (InputStream in = new FileInputStream(f)) { return read(in); }
    }
    public static String text(byte[] b) { return new String(b, StandardCharsets.UTF_8); }
    public static File backupFile(File f) { return new File(f.getParentFile(), f.getName() + ".bak"); }
    public static void save(File target, byte[] expected, String text) throws IOException {
        KeyConfig.parse(text);
        byte[] actual = target.exists() ? read(target) : null;
        if (!Arrays.equals(expected, actual)) throw new IOException("The live file changed since it was loaded. Export your draft, then reload the live file before saving.");
        File dir = target.getParentFile();
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("Cannot create " + dir);
        if (actual != null) atomicWrite(backupFile(target), actual);
        atomicWrite(target, text.getBytes(StandardCharsets.UTF_8));
    }
    static void atomicWrite(File target, byte[] data) throws IOException {
        File temp = File.createTempFile(".wheelkeys-", ".tmp", target.getParentFile());
        try {
            try (FileOutputStream out = new FileOutputStream(temp)) { out.write(data); out.getFD().sync(); }
            try { Files.move(temp.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
            catch (AtomicMoveNotSupportedException e) { Files.move(temp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING); }
        } finally { if (temp.exists()) temp.delete(); }
    }
}
