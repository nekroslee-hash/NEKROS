package com.nekros.privateapp;

import android.os.Handler;
import android.os.Looper;
import java.io.*;
import java.net.*;
import java.util.concurrent.*;

public class LanTransport {
    public interface Listener extends TransferProtocol.Listener {}
    private static final int PORT = 47821;
    private final ExecutorService pool = Executors.newCachedThreadPool();
    private final Handler main = new Handler(Looper.getMainLooper());
    private volatile boolean running = false;
    private ServerSocket server;
    private final Listener listener;
    private final File receiveDir;
    public LanTransport(File receiveDir, Listener listener) { this.receiveDir = receiveDir; this.listener = listener; }

    public synchronized void start() {
        if (running) return;
        running = true;
        pool.execute(() -> {
            try {
                server = new ServerSocket();
                server.setReuseAddress(true);
                server.bind(new InetSocketAddress(PORT));
                while (running) {
                    Socket socket = server.accept();
                    socket.setSoTimeout(120000);
                    pool.execute(() -> {
                        try (Socket s = socket) { TransferProtocol.receive(s.getInputStream(), receiveDir, new TransferProtocol.Listener(){ public void onMessage(String p,String b){main.post(()->listener.onMessage(p,b));} public void onFile(String p,File f){main.post(()->listener.onFile(p,f));} public void onState(String state){main.post(()->listener.onState(state));} }); }
                        catch (Exception e) { main.post(() -> listener.onState("خطا در دریافت Wi‑Fi")); }
                    });
                }
            } catch (Exception e) {
                if (running) main.post(() -> listener.onState("سرور Wi‑Fi راه‌اندازی نشد؛ پورت 47821 را بررسی کن"));
            }
        });
        main.post(() -> listener.onState("دریافت Wi‑Fi فعال است • درگاه 47821"));
    }

    public void sendMessage(String host, String peer, String body) {
        pool.execute(() -> {
            try (Socket socket = new Socket()) {
                socket.connect(new InetSocketAddress(host, PORT), 8000);
                socket.setSoTimeout(120000);
                TransferProtocol.sendMessage(socket.getOutputStream(), peer, body);
                main.post(() -> listener.onState("پیام از طریق Wi‑Fi ارسال شد"));
            } catch (Exception e) { main.post(() -> listener.onState("ارسال Wi‑Fi ناموفق؛ IP و اتصال هر دو گوشی را بررسی کن")); }
        });
    }

    public void sendFile(String host, String peer, File file, String name) {
        pool.execute(() -> {
            try (Socket socket = new Socket()) {
                socket.connect(new InetSocketAddress(host, PORT), 8000);
                socket.setSoTimeout(120000);
                TransferProtocol.sendFile(socket.getOutputStream(), peer, file, name);
                main.post(() -> listener.onState("فایل از طریق Wi‑Fi ارسال شد"));
            } catch (Exception e) { main.post(() -> listener.onState("ارسال فایل Wi‑Fi ناموفق بود")); }
        });
    }

    public synchronized void stop() {
        running = false;
        try { if (server != null) server.close(); } catch (Exception ignored) {}
        pool.shutdownNow();
    }
}
