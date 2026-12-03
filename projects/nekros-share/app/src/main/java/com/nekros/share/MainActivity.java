package com.nekros.share;

import android.app.Activity;
import android.content.ClipData;
import android.content.Intent;
import android.content.res.AssetFileDescriptor;
import android.database.Cursor;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

public class MainActivity extends Activity {
    private static final int PICK_FILES = 1201;
    private static final int PORT = 8765;
    private static final int RED = Color.rgb(255, 48, 72);
    private static final int BACKGROUND = Color.rgb(9, 9, 13);
    private static final int PANEL = Color.rgb(23, 23, 30);

    private final ArrayList<SharedFile> selectedFiles = new ArrayList<>();
    private TextView fileListView;
    private TextView statusView;
    private TextView addressView;
    private Button startButton;
    private Button stopButton;
    private LocalHttpServer server;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(BACKGROUND);
        getWindow().setNavigationBarColor(BACKGROUND);
        buildInterface();
        refreshFileList();
    }

    private void buildInterface() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BACKGROUND);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(22), dp(26), dp(22), dp(28));
        scroll.addView(root);

        TextView brand = text("NEKROS", 14, RED, true);
        brand.setLetterSpacing(0.22f);
        root.addView(brand);

        TextView title = text("SHARE", 34, Color.WHITE, true);
        root.addView(title);

        TextView subtitle = text("PHONE  →  KINDLE FIRE", 13, Color.LTGRAY, true);
        subtitle.setPadding(0, dp(2), 0, dp(20));
        root.addView(subtitle);

        TextView explanation = text(
                "انتقال فایل از گوشی به Kindle از طریق Wi‑Fi محلی؛ بدون اینترنت و بدون بلوتوث.",
                15, Color.WHITE, false);
        explanation.setPadding(dp(14), dp(14), dp(14), dp(14));
        explanation.setBackgroundColor(PANEL);
        root.addView(explanation);

        Button choose = makeButton("۱. انتخاب فایل‌ها");
        root.addView(choose);
        choose.setOnClickListener(v -> openFilePicker());

        fileListView = text("هنوز فایلی انتخاب نشده است.", 14, Color.LTGRAY, false);
        fileListView.setPadding(dp(12), dp(12), dp(12), dp(12));
        fileListView.setBackgroundColor(PANEL);
        root.addView(fileListView);

        startButton = makeButton("۲. شروع اشتراک‌گذاری");
        root.addView(startButton);
        startButton.setOnClickListener(v -> startSharing());

        stopButton = makeButton("توقف اشتراک‌گذاری");
        stopButton.setBackgroundColor(Color.rgb(75, 25, 34));
        root.addView(stopButton);
        stopButton.setOnClickListener(v -> stopSharing(true));

        TextView connectionTitle = text("اطلاعات اتصال", 18, RED, true);
        connectionTitle.setPadding(0, dp(20), 0, dp(8));
        root.addView(connectionTitle);

        addressView = text("پس از شروع، آدرس اتصال اینجا نمایش داده می‌شود.", 14, Color.WHITE, false);
        addressView.setPadding(dp(14), dp(14), dp(14), dp(14));
        addressView.setBackgroundColor(PANEL);
        root.addView(addressView);

        statusView = text("وضعیت: آماده", 14, Color.LTGRAY, false);
        statusView.setPadding(0, dp(16), 0, dp(8));
        root.addView(statusView);

        TextView instructions = text(
                "روش استفاده:\n" +
                "• هات‌اسپات گوشی را روشن کنید.\n" +
                "• Kindle را به هات‌اسپات گوشی وصل کنید.\n" +
                "• فایل‌ها را انتخاب و اشتراک‌گذاری را شروع کنید.\n" +
                "• یکی از آدرس‌های نمایش‌داده‌شده را در مرورگر Kindle باز کنید.\n" +
                "• روی نام فایل بزنید تا دانلود شود.\n\n" +
                "نکته: تا پایان دانلود، برنامه را باز نگه دارید. پس از اتمام، اشتراک‌گذاری را متوقف کنید.",
                13, Color.LTGRAY, false);
        instructions.setPadding(0, dp(12), 0, dp(10));
        root.addView(instructions);

        TextView version = text("NEKROS SHARE  •  v1.0.0", 11, Color.GRAY, true);
        version.setGravity(Gravity.CENTER);
        version.setPadding(0, dp(20), 0, 0);
        root.addView(version);

        setContentView(scroll);
        setStopEnabled(false);
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(null, android.graphics.Typeface.BOLD);
        return view;
    }

    private Button makeButton(String label) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextColor(Color.WHITE);
        button.setAllCaps(false);
        button.setTextSize(15);
        button.setBackgroundTintList(android.content.res.ColorStateList.valueOf(RED));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(52));
        params.topMargin = dp(14);
        button.setLayoutParams(params);
        return button;
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void openFilePicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(intent, PICK_FILES);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != PICK_FILES || resultCode != RESULT_OK || data == null) return;

        ArrayList<SharedFile> newlySelected = new ArrayList<>();
        ClipData clip = data.getClipData();
        if (clip != null) {
            for (int i = 0; i < clip.getItemCount(); i++) {
                Uri uri = clip.getItemAt(i).getUri();
                addUri(newlySelected, uri, data);
            }
        } else if (data.getData() != null) {
            addUri(newlySelected, data.getData(), data);
        }

        if (!newlySelected.isEmpty()) {
            if (server != null) stopSharing(false);
            selectedFiles.clear();
            selectedFiles.addAll(newlySelected);
            refreshFileList();
            setStatus("تعداد " + selectedFiles.size() + " فایل انتخاب شد.");
        }
    }

    private void addUri(List<SharedFile> target, Uri uri, Intent result) {
        if (uri == null) return;
        try {
            getContentResolver().takePersistableUriPermission(
                    uri, result.getFlags() & Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (Exception ignored) {
            // Some document providers do not offer persistable permissions.
        }
        for (SharedFile file : target) {
            if (file.uri.equals(uri)) return;
        }
        target.add(new SharedFile(uri, queryDisplayName(uri)));
    }

    private String queryDisplayName(Uri uri) {
        Cursor cursor = null;
        try {
            cursor = getContentResolver().query(uri, null, null, null, null);
            if (cursor != null && cursor.moveToFirst()) {
                int index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (index >= 0) {
                    String name = cursor.getString(index);
                    if (name != null && !name.trim().isEmpty()) return name;
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (cursor != null) cursor.close();
        }
        return "file";
    }

    private void refreshFileList() {
        if (fileListView == null) return;
        if (selectedFiles.isEmpty()) {
            fileListView.setText("هنوز فایلی انتخاب نشده است.");
            return;
        }
        StringBuilder list = new StringBuilder("فایل‌های آماده ارسال:\n");
        for (int i = 0; i < selectedFiles.size(); i++) {
            list.append(i + 1).append(". ").append(selectedFiles.get(i).name).append("\n");
        }
        fileListView.setText(list.toString());
    }

    private void startSharing() {
        if (selectedFiles.isEmpty()) {
            setStatus("ابتدا حداقل یک فایل انتخاب کنید.");
            return;
        }
        if (server != null) {
            setStatus("اشتراک‌گذاری از قبل فعال است.");
            return;
        }

        try {
            server = new LocalHttpServer();
            server.startServer();
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            addressView.setText(server.getAddressText());
            setStopEnabled(true);
            setStatus("سرور فعال است؛ Kindle را به هات‌اسپات وصل کنید.");
        } catch (Exception error) {
            server = null;
            setStatus("شروع سرور ناموفق بود: " + error.getMessage());
        }
    }

    private void stopSharing(boolean updateStatus) {
        if (server != null) {
            server.stopServer();
            server = null;
        }
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setStopEnabled(false);
        if (addressView != null) addressView.setText("اشتراک‌گذاری متوقف است.");
        if (updateStatus) setStatus("اشتراک‌گذاری متوقف شد.");
    }

    private void setStopEnabled(boolean enabled) {
        if (stopButton != null) stopButton.setEnabled(enabled);
        if (startButton != null) startButton.setEnabled(!enabled);
    }

    private void setStatus(String value) {
        if (statusView != null) statusView.setText("وضعیت: " + value);
    }

    @Override
    protected void onDestroy() {
        stopSharing(false);
        super.onDestroy();
    }

    private ArrayList<String> findLocalAddresses() {
        ArrayList<String> addresses = new ArrayList<>();
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces != null && interfaces.hasMoreElements()) {
                NetworkInterface network = interfaces.nextElement();
                if (!network.isUp() || network.isLoopback()) continue;
                Enumeration<InetAddress> values = network.getInetAddresses();
                while (values.hasMoreElements()) {
                    InetAddress address = values.nextElement();
                    if (address instanceof Inet4Address && !address.isLoopbackAddress()
                            && address.isSiteLocalAddress()) {
                        String ip = address.getHostAddress();
                        if (!addresses.contains(ip)) addresses.add(ip);
                    }
                }
            }
        } catch (Exception ignored) {
        }
        Collections.sort(addresses, (a, b) -> {
            if (a.equals("192.168.43.1")) return -1;
            if (b.equals("192.168.43.1")) return 1;
            if (a.startsWith("192.168.")) return -1;
            if (b.startsWith("192.168.")) return 1;
            return a.compareTo(b);
        });
        return addresses;
    }

    private final class SharedFile {
        final Uri uri;
        final String name;

        SharedFile(Uri uri, String name) {
            this.uri = uri;
            this.name = name;
        }
    }

    private final class LocalHttpServer {
        private final AtomicBoolean running = new AtomicBoolean(false);
        private final String accessKey = String.format(Locale.US, "%08d", new SecureRandom().nextInt(100000000));
        private final ExecutorService clients = Executors.newCachedThreadPool();
        private ServerSocket serverSocket;
        private Thread acceptThread;

        void startServer() throws Exception {
            serverSocket = new ServerSocket(PORT, 12, InetAddress.getByName("0.0.0.0"));
            serverSocket.setReuseAddress(true);
            running.set(true);
            acceptThread = new Thread(() -> {
                while (running.get()) {
                    try {
                        final Socket socket = serverSocket.accept();
                        clients.execute(() -> handleClient(socket));
                    } catch (SocketException closed) {
                        break;
                    } catch (Exception error) {
                        if (running.get()) runOnUiThread(() -> setStatus("اتصال شبکه با خطا روبه‌رو شد."));
                    }
                }
            }, "NekrosShare-Acceptor");
            acceptThread.start();
        }

        String getAddressText() {
            ArrayList<String> ips = findLocalAddresses();
            if (ips.isEmpty()) {
                return "سرور روشن است، اما IP پیدا نشد. هات‌اسپات را روشن کنید و دوباره تلاش کنید.";
            }
            StringBuilder result = new StringBuilder("این آدرس را در مرورگر Kindle باز کنید:\n");
            for (String ip : ips) {
                result.append("http://").append(ip).append(":").append(PORT)
                        .append("/?key=").append(accessKey).append("\n");
            }
            result.append("\nکد دسترسی: ").append(accessKey);
            return result.toString();
        }

        void handleClient(Socket socket) {
            try (Socket client = socket) {
                client.setSoTimeout(20000);
                BufferedInputStream input = new BufferedInputStream(client.getInputStream());
                String requestLine = readLine(input);
                if (requestLine == null) return;
                String[] parts = requestLine.split(" ");
                if (parts.length < 2 || !"GET".equals(parts[0])) {
                    sendText(client.getOutputStream(), "405 Method Not Allowed", "Only GET is supported.");
                    return;
                }
                String target = parts[1];
                String path = target;
                String query = "";
                int question = target.indexOf('?');
                if (question >= 0) {
                    path = target.substring(0, question);
                    query = target.substring(question + 1);
                }
                while (readLine(input) != null) {
                    // Consume request headers before sending the response.
                    // Empty line marks the end of headers.
                    break;
                }
                Map<String, String> params = parseQuery(query);
                if (!accessKey.equals(params.get("key"))) {
                    sendText(client.getOutputStream(), "403 Forbidden", "Access denied. Open the exact address shown in NEKROS SHARE.");
                    return;
                }
                if ("/".equals(path) || "/index.html".equals(path)) {
                    sendHomePage(client.getOutputStream());
                } else if ("/download".equals(path)) {
                    String indexValue = params.get("i");
                    int index;
                    try {
                        index = Integer.parseInt(indexValue);
                    } catch (Exception invalid) {
                        sendText(client.getOutputStream(), "400 Bad Request", "Invalid file number.");
                        return;
                    }
                    if (index < 0 || index >= selectedFiles.size()) {
                        sendText(client.getOutputStream(), "404 Not Found", "File not found.");
                        return;
                    }
                    sendFile(client.getOutputStream(), selectedFiles.get(index));
                } else {
                    sendText(client.getOutputStream(), "404 Not Found", "Not found.");
                }
            } catch (Exception ignored) {
                // A browser may close a connection after completing a download.
            }
        }

        private String readLine(InputStream input) throws Exception {
            ByteArrayOutputStream line = new ByteArrayOutputStream();
            int value;
            while ((value = input.read()) != -1) {
                if (value == '\n') break;
                if (value != '\r') line.write(value);
                if (line.size() > 8192) throw new Exception("HTTP header too long");
            }
            if (value == -1 && line.size() == 0) return null;
            return new String(line.toByteArray(), StandardCharsets.UTF_8);
        }

        private Map<String, String> parseQuery(String query) {
            HashMap<String, String> result = new HashMap<>();
            if (query == null || query.isEmpty()) return result;
            String[] pairs = query.split("&");
            for (String pair : pairs) {
                int split = pair.indexOf('=');
                if (split < 0) continue;
                try {
                    result.put(URLDecoder.decode(pair.substring(0, split), "UTF-8"),
                            URLDecoder.decode(pair.substring(split + 1), "UTF-8"));
                } catch (Exception ignored) {
                }
            }
            return result;
        }

        private void sendHomePage(OutputStream output) throws Exception {
            StringBuilder html = new StringBuilder();
            html.append("<!doctype html><html><head><meta charset=\"utf-8\">");
            html.append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">");
            html.append("<title>NEKROS SHARE</title></head>");
            html.append("<body style=\"font-family:Arial,sans-serif;background:#101015;color:#f5f5f5;padding:22px;\">");
            html.append("<h2 style=\"color:#ff3048\">NEKROS SHARE</h2>");
            html.append("<p>فایل موردنظر را برای دریافت انتخاب کنید:</p><ol>");
            for (int i = 0; i < selectedFiles.size(); i++) {
                SharedFile file = selectedFiles.get(i);
                html.append("<li style=\"margin:18px 0;word-wrap:break-word;\">");
                html.append(escapeHtml(file.name));
                html.append("<br><a style=\"display:inline-block;margin-top:8px;background:#ff3048;color:white;padding:11px 18px;text-decoration:none;border-radius:4px;\" href=\"/download?i=");
                html.append(i).append("&amp;key=").append(accessKey).append("\">دانلود فایل</a></li>");
            }
            html.append("</ol><p style=\"color:#aaa;font-size:12px\">پس از پایان دریافت، اشتراک‌گذاری را در گوشی متوقف کنید.</p>");
            html.append("</body></html>");
            byte[] body = html.toString().getBytes(StandardCharsets.UTF_8);
            writeHeaders(output, "200 OK", "text/html; charset=utf-8", body.length, null);
            output.write(body);
            output.flush();
        }

        private void sendFile(OutputStream output, SharedFile file) throws Exception {
            String mime = getContentResolver().getType(file.uri);
            if (mime == null || mime.trim().isEmpty()) mime = "application/octet-stream";
            long length = -1;
            try (AssetFileDescriptor descriptor = getContentResolver().openAssetFileDescriptor(file.uri, "r")) {
                if (descriptor != null) length = descriptor.getLength();
            } catch (Exception ignored) {
            }

            String safeName = file.name.replace("\"", "_").replace("\r", "_").replace("\n", "_");
            String encodedName = URLEncoder.encode(file.name, "UTF-8").replace("+", "%20");
            String disposition = "attachment; filename=\"" + safeName + "\"; filename*=UTF-8''" + encodedName;
            writeHeaders(output, "200 OK", mime, length, disposition);

            try (InputStream stream = getContentResolver().openInputStream(file.uri)) {
                if (stream == null) throw new IllegalStateException("Cannot open selected file");
                byte[] buffer = new byte[16384];
                int count;
                while ((count = stream.read(buffer)) != -1) {
                    output.write(buffer, 0, count);
                }
                output.flush();
            }
        }

        private void writeHeaders(OutputStream output, String status, String mime, long length,
                                  String disposition) throws Exception {
            StringBuilder headers = new StringBuilder();
            headers.append("HTTP/1.1 ").append(status).append("\r\n");
            headers.append("Content-Type: ").append(mime).append("\r\n");
            if (length >= 0) headers.append("Content-Length: ").append(length).append("\r\n");
            if (disposition != null) headers.append("Content-Disposition: ").append(disposition).append("\r\n");
            headers.append("Cache-Control: no-store\r\n");
            headers.append("Connection: close\r\n\r\n");
            output.write(headers.toString().getBytes(StandardCharsets.UTF_8));
        }

        private void sendText(OutputStream output, String status, String message) throws Exception {
            byte[] body = ("<!doctype html><html><body><h3>" + escapeHtml(message) + "</h3></body></html>")
                    .getBytes(StandardCharsets.UTF_8);
            writeHeaders(output, status, "text/html; charset=utf-8", body.length, null);
            output.write(body);
            output.flush();
        }

        private String escapeHtml(String value) {
            if (value == null) return "";
            return value.replace("&", "&amp;").replace("<", "&lt;")
                    .replace(">", "&gt;").replace("\"", "&quot;")
                    .replace("'", "&#39;");
        }

        void stopServer() {
            running.set(false);
            try {
                if (serverSocket != null) serverSocket.close();
            } catch (Exception ignored) {
            }
            clients.shutdownNow();
        }
    }
}
