package com.nekros.privateapp;

import android.app.*;
import android.content.*;
import android.os.Build;
import java.io.*;
import java.net.*;
import org.json.JSONObject;

public final class CallSignalServer {
    public static final String ACTION_SIGNAL = "com.nekros.privateapp.CALL_SIGNAL";
    public static final int PORT = 47823;
    private final Context context;
    private volatile boolean running;
    private ServerSocket server;
    private Thread thread;

    public CallSignalServer(Context context) { this.context = context.getApplicationContext(); }

    public synchronized void start() {
        if (running) return;
        running = true;
        thread = new Thread(() -> {
            try {
                server = new ServerSocket();
                server.setReuseAddress(true);
                server.bind(new InetSocketAddress(PORT));
                while (running) {
                    Socket socket = server.accept();
                    socket.setSoTimeout(10000);
                    new Thread(() -> receive(socket), "nekros-call-signal-client").start();
                }
            } catch (IOException e) {
                if (running) android.util.Log.e("NEKROS_CALL", "Signaling server failed", e);
            }
        }, "nekros-call-signal-server");
        thread.start();
    }

    private void receive(Socket socket) {
        try (Socket s = socket; DataInputStream in = new DataInputStream(s.getInputStream())) {
            String raw = in.readUTF();
            JSONObject data = new JSONObject(raw);
            String type = data.optString("type", "");
            String host = s.getInetAddress().getHostAddress();
            if ("offer".equals(type)) {
                Intent open = new Intent(context, CallActivity.class);
                open.putExtra("mode", "incoming");
                open.putExtra("host", host);
                open.putExtra("peer", data.optString("peer", "مخاطب"));
                open.putExtra("video", data.optBoolean("video", false));
                open.putExtra("sdp", data.optString("sdp", ""));
                open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                PendingIntent pi = PendingIntent.getActivity(context, (int)System.currentTimeMillis(), open,
                    PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0));
                Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                    ? new Notification.Builder(context, "nekros_messages")
                    : new Notification.Builder(context);
                Notification n = builder.setSmallIcon(android.R.drawable.sym_call_incoming)
                    .setContentTitle("تماس ورودی از " + data.optString("peer", "مخاطب"))
                    .setContentText(data.optBoolean("video", false) ? "تماس تصویری" : "تماس صوتی")
                    .setCategory(Notification.CATEGORY_CALL).setAutoCancel(true).setContentIntent(pi).build();
                NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
                if (nm != null) nm.notify(47823, n);
            } else {
                Intent event = new Intent(ACTION_SIGNAL);
                event.setPackage(context.getPackageName());
                event.putExtra("signal", raw);
                event.putExtra("host", host);
                context.sendBroadcast(event);
            }
        } catch (Exception e) {
            android.util.Log.w("NEKROS_CALL", "Invalid call signal", e);
        }
    }

    public static void send(String host, JSONObject payload) throws IOException {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, PORT), 5000);
            DataOutputStream out = new DataOutputStream(socket.getOutputStream());
            out.writeUTF(payload.toString());
            out.flush();
        }
    }

    public synchronized void stop() {
        running = false;
        try { if (server != null) server.close(); } catch (Exception ignored) {}
        if (thread != null) thread.interrupt();
    }
}
