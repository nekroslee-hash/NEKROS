package com.nekros.privateapp;

import java.io.*;
import java.util.Locale;

public final class TransferProtocol {
    private static final int MAGIC = 0x4E505231; // NPR1
    private static final int TEXT = 1, FILE = 2;
    private static final long MAX_FILE_BYTES = 512L * 1024L * 1024L;
    public interface Listener {
        void onMessage(String peer, String body);
        void onFile(String peer, File file);
        void onState(String state);
    }
    private TransferProtocol() {}

    public static void sendMessage(OutputStream raw, String peer, String body) throws IOException {
        DataOutputStream out = new DataOutputStream(new BufferedOutputStream(raw));
        out.writeInt(MAGIC); out.writeByte(TEXT); out.writeUTF(clean(peer, 80)); out.writeUTF(body == null ? "" : body); out.flush();
    }

    public static void sendFile(OutputStream raw, String peer, File file, String displayName) throws IOException {
        long length = file.length();
        if (!file.isFile() || length < 0 || length > MAX_FILE_BYTES) throw new IOException("File must be smaller than 512 MB");
        DataOutputStream out = new DataOutputStream(new BufferedOutputStream(raw));
        out.writeInt(MAGIC); out.writeByte(FILE); out.writeUTF(clean(peer, 80));
        out.writeUTF(clean(displayName == null ? file.getName() : displayName, 180));
        out.writeLong(length);
        try (InputStream in = new BufferedInputStream(new FileInputStream(file))) {
            byte[] buffer = new byte[32 * 1024]; int n;
            while ((n = in.read(buffer)) != -1) out.write(buffer, 0, n);
        }
        out.flush();
    }

    public static void receive(InputStream raw, File receiveDir, Listener listener) {
        File received = null;
        try {
            DataInputStream in = new DataInputStream(new BufferedInputStream(raw));
            if (in.readInt() != MAGIC) throw new IOException("Unsupported protocol");
            int type = in.readUnsignedByte();
            String peer = in.readUTF();
            if (type == TEXT) {
                listener.onMessage(peer, in.readUTF());
                return;
            }
            if (type != FILE) throw new IOException("Unknown transfer type");
            String name = safeName(in.readUTF());
            long size = in.readLong();
            if (size < 0 || size > MAX_FILE_BYTES) throw new IOException("File size limit exceeded");
            if (!receiveDir.exists() && !receiveDir.mkdirs()) throw new IOException("Cannot create receive folder");
            String unique = System.currentTimeMillis() + "_" + name;
            received = new File(receiveDir, unique);
            try (OutputStream out = new BufferedOutputStream(new FileOutputStream(received))) {
                byte[] buffer = new byte[32 * 1024]; long remaining = size;
                while (remaining > 0) {
                    int n = in.read(buffer, 0, (int)Math.min(buffer.length, remaining));
                    if (n < 0) throw new EOFException("Incomplete file");
                    out.write(buffer, 0, n); remaining -= n;
                }
            }
            listener.onFile(peer, received);
        } catch (Exception e) {
            if (received != null) received.delete();
            listener.onState("انتقال ناموفق: " + (e.getMessage() == null ? "خطای ارتباط" : e.getMessage()));
        }
    }

    private static String clean(String s, int max) {
        if (s == null) return "NEKROS";
        s = s.replace("\n", " ").replace("\r", " ").trim();
        return s.length() > max ? s.substring(0, max) : s;
    }
    private static String safeName(String s) {
        String n = s == null ? "received_file" : s.replaceAll("[\\\\/:*?\"<>|]", "_").trim();
        if (n.isEmpty() || n.equals(".") || n.equals("..")) n = "received_file";
        return n.length() > 150 ? n.substring(n.length() - 150) : n;
    }
}
