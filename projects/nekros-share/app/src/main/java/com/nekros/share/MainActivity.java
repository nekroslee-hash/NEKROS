package com.nekros.share;

import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.net.Uri;
import android.database.Cursor;
import android.provider.OpenableColumns;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.graphics.Color;
import java.io.*;
import java.net.*;
import java.util.Enumeration;
import java.util.concurrent.atomic.AtomicBoolean;

public class MainActivity extends Activity {
    private static final int PICK_FILE = 41;
    private static final int PORT = 8765;
    private Uri selectedUri;
    private String selectedName = "No file selected";
    private TextView status;
    private LocalServer server;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(24, 32, 24, 24);
        layout.setBackgroundColor(Color.rgb(12, 12, 16));

        TextView title = new TextView(this);
        title.setText("NEKROS SHARE");
        title.setTextColor(Color.rgb(255, 45, 65));
        title.setTextSize(28);
        layout.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("PHONE  →  KINDLE FIRE");
        subtitle.setTextColor(Color.WHITE);
        subtitle.setTextSize(15);
        layout.addView(subtitle);

        Button choose = new Button(this);
        choose.setText("انتخاب فایل");
        layout.addView(choose);
        choose.setOnClickListener(v -> chooseFile());

        Button start = new Button(this);
        start.setText("شروع اشتراک‌گذاری");
        layout.addView(start);
        start.setOnClickListener(v -> startServer());

        Button stop = new Button(this);
        stop.setText("توقف اشتراک‌گذاری");
        layout.addView(stop);
        stop.setOnClickListener(v -> stopServer());

        status = new TextView(this);
        status.setTextColor(Color.WHITE);
        status.setTextSize(16);
        status.setPadding(0, 24, 0, 0);
        status.setText("ابتدا یک فایل انتخاب کنید.");
        layout.addView(status);
        setContentView(layout);
    }

    private void chooseFile() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        startActivityForResult(intent, PICK_FILE);
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == PICK_FILE && resultCode == RESULT_OK && data != null) {
            selectedUri = data.getData();
            if (selectedUri != null) {
                try {
                    getContentResolver().takePersistableUriPermission(
                        selectedUri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                } catch (Exception ignored) {}
                selectedName = queryName(selectedUri);
                status.setText("فایل انتخاب شد: " + selectedName);
            }
        }
    }

    private String queryName(Uri uri) {
        Cursor cursor = null;
        try {
            cursor = getContentResolver().query(uri, null, null, null, null);
            if (cursor != null && cursor.moveToFirst()) {
                int index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (index >= 0) return cursor.getString(index);
            }
        } catch (Exception ignored) {
        } finally {
            if (cursor != null) cursor.close();
        }
        return "download";
    }

    private void startServer() {
        if (selectedUri == null) {
            status.setText("اول یک فایل انتخاب کنید.");
            return;
        }
        if (server != null) {
            status.setText("سرور از قبل فعال است.");
            return;
        }
        try {
            server = new LocalServer();
            server.start();
            String ip = findLocalIp();
            status.setText("سرور فعال است.\nKindle را به هات‌اسپات وصل کنید و این نشانی را باز کنید:\nhttp://" + ip + ":" + PORT);
        } catch (Exception e) {
            server = null;
            status.setText("خطا در شروع سرور: " + e.getMessage());
        }
    }

    private String findLocalIp() {
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces.hasMoreElements()) {
                NetworkInterface network = interfaces.nextElement();
                Enumeration<InetAddress> addresses = network.getInetAddresses();
                while (addresses.hasMoreElements()) {
                    InetAddress address = addresses.nextElement();
                    if (!address.isLoopbackAddress() && address instanceof Inet4Address) {
                        String ip = address.getHostAddress();
                        if (ip.startsWith("192.168.") || ip.startsWith("10.") || ip.startsWith("172.")) return ip;
                    }
                }
            }
        } catch (Exception ignored) {}
        return "آدرس IP پیدا نشد";
    }

    private void stopServer() {
        if (server != null) server.stopServer();
        server = null;
        if (status != null) status.setText("اشتراک‌گذاری متوقف شد.");
    }

    @Override protected void onDestroy() {
        stopServer();
        super.onDestroy();
    }

    private class LocalServer extends Thread {
        private final AtomicBoolean running = new AtomicBoolean(true);
        private ServerSocket socket;

        @Override public void run() {
            try {
                socket = new ServerSocket(PORT, 8, InetAddress.getByName("0.0.0.0"));
                while (running.get()) {
                    final Socket client = socket.accept();
                    new Thread(() -> handle(client)).start();
                }
            } catch (Exception ignored) {
            } finally {
                closeSocket();
            }
        }

        private void handle(Socket client) {
            try {
                client.setSoTimeout(15000);
                BufferedReader reader = new BufferedReader(new InputStreamReader(client.getInputStream(), "UTF-8"));
                String request = reader.readLine();
                if (request == null) return;
                String line;
                while ((line = reader.readLine()) != null && line.length() > 0) {}
                OutputStream output = new BufferedOutputStream(client.getOutputStream());

                if (request.startsWith("GET /download ")) {
                    sendFile(output);
                } else if (request.startsWith("GET / ")) {
                    byte[] page = ("<!doctype html><html><head><meta charset=\"utf-8\"><title>NEKROS SHARE</title></head>" +
                        "<body style=\"font-family:Arial;background:#111;color:#fff;text-align:center;padding:24px\">" +
                        "<h2 style=\"color:#ff2d41\">NEKROS SHARE</h2><p>فایل آماده دریافت است:</p><p>" +
                        escapeHtml(selectedName) +
                        "</p><p><a style=\"display:inline-block;background:#e22;color:white;padding:14px 22px;text-decoration:none\" href=\"/download\">دانلود فایل</a></p></body></html>").getBytes("UTF-8");
                    output.write(("HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: " +
                        page.length + "\r\nConnection: close\r\n\r\n").getBytes("UTF-8"));
                    output.write(page);
                } else {
                    byte[] message = "Not found".getBytes("UTF-8");
                    output.write(("HTTP/1.1 404 Not Found\r\nContent-Length: " + message.length +
                        "\r\nConnection: close\r\n\r\n").getBytes("UTF-8"));
                    output.write(message);
                }
                output.flush();
            } catch (Exception ignored) {
            } finally {
                try { client.close(); } catch (Exception ignored) {}
            }
        }

        private void sendFile(OutputStream output) throws Exception {
            String mime = getContentResolver().getType(selectedUri);
            if (mime == null) mime = "application/octet-stream";
            output.write(("HTTP/1.1 200 OK\r\nContent-Type: " + mime +
                "\r\nContent-Disposition: attachment; filename=\"" + safeHeaderName(selectedName) +
                "\"\r\nConnection: close\r\n\r\n").getBytes("UTF-8"));
            InputStream input = getContentResolver().openInputStream(selectedUri);
            if (input == null) throw new IOException("Cannot open selected file");
            byte[] buffer = new byte[8192];
            int count;
            try {
                while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            } finally {
                input.close();
            }
        }

        void stopServer() {
            running.set(false);
            closeSocket();
        }

        private void closeSocket() {
            try { if (socket != null) socket.close(); } catch (Exception ignored) {}
        }
    }

    private String escapeHtml(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private String safeHeaderName(String value) {
        return value.replace("\"", "_").replace("\r", "_").replace("\n", "_");
    }
}
