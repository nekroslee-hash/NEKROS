package com.nekros.privateapp;

import android.bluetooth.*;
import android.os.Handler;
import android.os.Looper;
import java.io.*;
import java.util.UUID;
import java.util.concurrent.*;

public class BluetoothTransport {
    public interface Listener extends TransferProtocol.Listener {}
    private static final UUID SERVICE = UUID.fromString("8c2f4d20-5f7a-4c2a-9e8b-2d3a6b7c9011");
    private final Listener listener;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService pool = Executors.newCachedThreadPool();
    private final File receiveDir;
    private volatile boolean running = false;
    private BluetoothServerSocket server;

    public BluetoothTransport(File receiveDir, Listener listener) { this.receiveDir = receiveDir; this.listener = listener; }

    public synchronized void start() {
        if (running) return;
        try {
            BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
            if (adapter == null || !adapter.isEnabled()) { main.post(() -> listener.onState("بلوتوث خاموش است")); return; }
            running = true;
            server = adapter.listenUsingRfcommWithServiceRecord("NEKROS PRIVATE", SERVICE);
            pool.execute(() -> {
                while (running) {
                    try {
                        BluetoothSocket socket = server.accept();
                        pool.execute(() -> {
                            try (BluetoothSocket s = socket) { TransferProtocol.receive(s.getInputStream(), receiveDir, new TransferProtocol.Listener(){ public void onMessage(String p,String b){main.post(()->listener.onMessage(p,b));} public void onFile(String p,File f){main.post(()->listener.onFile(p,f));} public void onState(String state){main.post(()->listener.onState(state));} }); }
                            catch (Exception e) { main.post(() -> listener.onState("دریافت Bluetooth ناموفق بود")); }
                        });
                    } catch (Exception e) {
                        if (running) main.post(() -> listener.onState("پذیرش Bluetooth متوقف شد"));
                    }
                }
            });
            main.post(() -> listener.onState("دریافت Bluetooth فعال است"));
        } catch (SecurityException e) {
            running = false; main.post(() -> listener.onState("مجوز اتصال Bluetooth لازم است"));
        } catch (Exception e) {
            running = false; main.post(() -> listener.onState("راه‌اندازی Bluetooth ناموفق بود"));
        }
    }

    public void sendMessage(BluetoothDevice device, String peer, String body) {
        pool.execute(() -> {
            try (BluetoothSocket socket = device.createRfcommSocketToServiceRecord(SERVICE)) {
                socket.connect();
                TransferProtocol.sendMessage(socket.getOutputStream(), peer, body);
                main.post(() -> listener.onState("پیام با Bluetooth ارسال شد"));
            } catch (SecurityException e) { main.post(() -> listener.onState("مجوز Bluetooth لازم است")); }
            catch (Exception e) { main.post(() -> listener.onState("ارسال Bluetooth ناموفق؛ Pair بودن و بازبودن دریافت مقصد را بررسی کن")); }
        });
    }

    public void sendFile(BluetoothDevice device, String peer, File file, String name) {
        pool.execute(() -> {
            try (BluetoothSocket socket = device.createRfcommSocketToServiceRecord(SERVICE)) {
                socket.connect();
                TransferProtocol.sendFile(socket.getOutputStream(), peer, file, name);
                main.post(() -> listener.onState("فایل با Bluetooth ارسال شد"));
            } catch (SecurityException e) { main.post(() -> listener.onState("مجوز Bluetooth لازم است")); }
            catch (Exception e) { main.post(() -> listener.onState("ارسال فایل Bluetooth ناموفق بود")); }
        });
    }

    public synchronized void stop() {
        running = false;
        try { if (server != null) server.close(); } catch (Exception ignored) {}
        pool.shutdownNow();
    }
}
