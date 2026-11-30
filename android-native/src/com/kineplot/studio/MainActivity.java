package com.kineplot.studio;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.ClipData;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.res.AssetManager;
import android.graphics.Color;
import android.media.MediaCodecInfo;
import android.media.MediaCodecList;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.view.View;
import android.view.Window;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final int FILE_CHOOSER_REQ = 4091;
    private static final int PREFERRED_PORT = 18473;

    private WebView webView;
    private ValueCallback<Uri[]> filePathCallback;
    private LocalAssetServer assetServer;
    private final ExecutorService ioPool = Executors.newCachedThreadPool();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Window win = getWindow();
        win.setStatusBarColor(Color.parseColor("#08090C"));
        win.setNavigationBarColor(Color.parseColor("#08090C"));

        assetServer = new LocalAssetServer(getAssets(), PREFERRED_PORT);
        int port = assetServer.start();

        webView = new WebView(this);
        webView.setBackgroundColor(Color.parseColor("#08090C"));
        webView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        webView.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        setContentView(webView);

        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(true);
        s.setAllowContentAccess(true);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        s.setDisplayZoomControls(false);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);

        webView.addJavascriptInterface(new KinePlotBridge(), "KinePlotAndroid");

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri u = request.getUrl();
                if (u != null && "127.0.0.1".equals(u.getHost())) {
                    return false;
                }
                if (u != null && ("http".equals(u.getScheme()) || "https".equals(u.getScheme()))) {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, u));
                    } catch (Exception ignored) {}
                    return true;
                }
                return false;
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> cb, FileChooserParams params) {
                if (filePathCallback != null) {
                    filePathCallback.onReceiveValue(null);
                }
                filePathCallback = cb;
                try {
                    Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
                    intent.addCategory(Intent.CATEGORY_OPENABLE);
                    String[] types = params.getAcceptTypes();
                    String mime = "*/*";
                    if (types != null && types.length > 0 && types[0] != null && !types[0].trim().isEmpty()) {
                        String t0 = types[0].trim();
                        if (t0.startsWith(".json") || t0.contains("json")) {
                            mime = "*/*";
                        } else if (t0.contains("/")) {
                            mime = t0;
                        }
                    }
                    intent.setType(mime);
                    if (params.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE) {
                        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                    }
                    startActivityForResult(Intent.createChooser(intent, "Select Media"), FILE_CHOOSER_REQ);
                    return true;
                } catch (Exception e) {
                    filePathCallback = null;
                    return false;
                }
            }
        });

        webView.loadUrl("http://127.0.0.1:" + port + "/index.html?app=1");
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == FILE_CHOOSER_REQ && filePathCallback != null) {
            Uri[] results = null;
            if (resultCode == Activity.RESULT_OK && data != null) {
                ClipData clip = data.getClipData();
                if (clip != null && clip.getItemCount() > 0) {
                    results = new Uri[clip.getItemCount()];
                    for (int i = 0; i < clip.getItemCount(); i++) {
                        results[i] = clip.getItemAt(i).getUri();
                    }
                } else if (data.getData() != null) {
                    results = new Uri[]{ data.getData() };
                }
            }
            filePathCallback.onReceiveValue(results);
            filePathCallback = null;
        }
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (webView != null) webView.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (webView != null) webView.onResume();
    }

    @Override
    protected void onDestroy() {
        if (assetServer != null) assetServer.stop();
        ioPool.shutdownNow();
        if (webView != null) webView.destroy();
        super.onDestroy();
    }

    private String probeDeviceCapabilitiesJson() {
        JSONObject obj = new JSONObject();
        long totalRamMB = 4096;
        long availRamMB = 2048;
        boolean lowRam = false;
        int cpuCores = Math.max(1, Runtime.getRuntime().availableProcessors());
        boolean hw4k = false;
        boolean hw2k = false;
        boolean hw1080 = false;

        try {
            ActivityManager am = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
            if (am != null) {
                ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
                am.getMemoryInfo(mi);
                if (mi.totalMem > 0) totalRamMB = mi.totalMem / (1024L * 1024L);
                if (mi.availMem > 0) availRamMB = mi.availMem / (1024L * 1024L);
                lowRam = am.isLowRamDevice();
            }
        } catch (Exception ignored) {}

        try {
            MediaCodecList mcl = new MediaCodecList(MediaCodecList.REGULAR_CODECS);
            MediaCodecInfo[] infos = mcl.getCodecInfos();
            if (infos != null) {
                for (MediaCodecInfo info : infos) {
                    if (!info.isEncoder()) continue;
                    String name = info.getName() != null ? info.getName().toLowerCase(Locale.US) : "";
                    boolean isSw = name.startsWith("omx.google.")
                            || name.startsWith("c2.android.")
                            || name.startsWith("omx.ffmpeg.")
                            || name.contains(".sw.");
                    if (Build.VERSION.SDK_INT >= 29) {
                        if (!info.isHardwareAccelerated()) isSw = true;
                    }
                    if (isSw) continue;

                    String[] types = info.getSupportedTypes();
                    if (types == null) continue;
                    boolean supportsAvc = false;
                    for (String t : types) {
                        if ("video/avc".equalsIgnoreCase(t)) {
                            supportsAvc = true;
                            break;
                        }
                    }
                    if (!supportsAvc) continue;

                    try {
                        MediaCodecInfo.CodecCapabilities caps = info.getCapabilitiesForType("video/avc");
                        MediaCodecInfo.VideoCapabilities vc = caps != null ? caps.getVideoCapabilities() : null;
                        if (vc != null) {
                            if (vc.isSizeSupported(1920, 1080) && vc.areSizeAndRateSupported(1920, 1080, 24.0)) {
                                hw1080 = true;
                            }
                            if (vc.isSizeSupported(2560, 1440) && vc.areSizeAndRateSupported(2560, 1440, 24.0)) {
                                hw2k = true;
                            }
                            if (vc.isSizeSupported(3840, 2160) && vc.areSizeAndRateSupported(3840, 2160, 24.0)) {
                                hw4k = true;
                            }
                        }
                    } catch (Exception ignored) {}
                }
            }
        } catch (Exception ignored) {}

        try {
            obj.put("totalRamMB", totalRamMB);
            obj.put("availRamMB", availRamMB);
            obj.put("lowRam", lowRam);
            obj.put("cpuCores", cpuCores);
            obj.put("hw4k", hw4k);
            obj.put("hw2k", hw2k);
            obj.put("hw1080", hw1080);
            obj.put("sdkInt", Build.VERSION.SDK_INT);
            obj.put("model", (Build.MANUFACTURER != null ? Build.MANUFACTURER + " " : "") + (Build.MODEL != null ? Build.MODEL : "Android"));
        } catch (Exception ignored) {}

        return obj.toString();
    }

    private class KinePlotBridge {
        @JavascriptInterface
        public String getDeviceCapabilities() {
            return probeDeviceCapabilitiesJson();
        }

        @JavascriptInterface
        public void saveFile(final String base64Data, final String filename, final String mimeType) {
            ioPool.execute(() -> {
                Uri saved = writeFileToDownloads(base64Data, filename, mimeType);
                final String msg = (saved != null)
                        ? ("Saved to Downloads/KinePlot/" + filename)
                        : ("Could not save " + filename);
                runOnUiThread(() -> Toast.makeText(MainActivity.this, msg, Toast.LENGTH_LONG).show());
            });
        }

        @JavascriptInterface
        public void shareFile(final String base64Data, final String filename, final String mimeType) {
            ioPool.execute(() -> {
                Uri uri = writeFileToDownloads(base64Data, filename, mimeType);
                if (uri == null) {
                    runOnUiThread(() -> Toast.makeText(MainActivity.this, "Could not prepare file for sharing", Toast.LENGTH_SHORT).show());
                    return;
                }
                final Uri shareUri = uri;
                runOnUiThread(() -> {
                    try {
                        Intent share = new Intent(Intent.ACTION_SEND);
                        share.setType(mimeType != null && !mimeType.isEmpty() ? mimeType : "*/*");
                        share.putExtra(Intent.EXTRA_STREAM, shareUri);
                        share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        startActivity(Intent.createChooser(share, "Share " + filename));
                    } catch (Exception e) {
                        Toast.makeText(MainActivity.this, "Saved to Downloads/KinePlot/" + filename, Toast.LENGTH_LONG).show();
                    }
                });
            });
        }
    }

    private Uri writeFileToDownloads(String base64Data, String rawName, String mimeType) {
        try {
            byte[] bytes = Base64.decode(base64Data, Base64.DEFAULT);
            String safeName = (rawName == null || rawName.trim().isEmpty())
                    ? ("kineplot-" + System.currentTimeMillis() + ".mp4")
                    : rawName.replaceAll("[^A-Za-z0-9._-]", "_");
            String mime = (mimeType == null || mimeType.trim().isEmpty()) ? "application/octet-stream" : mimeType;

            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues cv = new ContentValues();
                cv.put(MediaStore.MediaColumns.DISPLAY_NAME, safeName);
                cv.put(MediaStore.MediaColumns.MIME_TYPE, mime);
                cv.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/KinePlot");
                ContentResolver cr = getContentResolver();
                Uri uri = cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                if (uri == null) return null;
                try (OutputStream out = cr.openOutputStream(uri)) {
                    if (out == null) return null;
                    out.write(bytes);
                    out.flush();
                }
                return uri;
            } else {
                File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "KinePlot");
                if (!dir.exists()) dir.mkdirs();
                File outFile = new File(dir, safeName);
                try (FileOutputStream fos = new FileOutputStream(outFile)) {
                    fos.write(bytes);
                    fos.flush();
                }
                return Uri.fromFile(outFile);
            }
        } catch (Exception e) {
            return null;
        }
    }

    private static class LocalAssetServer {
        private final AssetManager assets;
        private final int preferredPort;
        private ServerSocket serverSocket;
        private volatile boolean running;
        private final ExecutorService workers = Executors.newCachedThreadPool();

        LocalAssetServer(AssetManager assets, int preferredPort) {
            this.assets = assets;
            this.preferredPort = preferredPort;
        }

        int start() {
            try {
                serverSocket = new ServerSocket();
                serverSocket.setReuseAddress(true);
                try {
                    serverSocket.bind(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), preferredPort));
                } catch (IOException busy) {
                    serverSocket.bind(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0));
                }
                running = true;
                int actualPort = serverSocket.getLocalPort();
                Thread acceptThread = new Thread(() -> {
                    while (running) {
                        try {
                            final Socket client = serverSocket.accept();
                            workers.execute(() -> handleClient(client));
                        } catch (IOException ignored) {
                            break;
                        }
                    }
                }, "KinePlotAssetServer");
                acceptThread.setDaemon(true);
                acceptThread.start();
                return actualPort;
            } catch (IOException e) {
                return preferredPort;
            }
        }

        void stop() {
            running = false;
            try { if (serverSocket != null) serverSocket.close(); } catch (IOException ignored) {}
            workers.shutdownNow();
        }

        private void handleClient(Socket sock) {
            try (Socket s = sock) {
                s.setSoTimeout(5000);
                BufferedReader br = new BufferedReader(new InputStreamReader(s.getInputStream(), "UTF-8"));
                String reqLine = br.readLine();
                if (reqLine == null || reqLine.isEmpty()) return;
                String[] parts = reqLine.split(" ");
                String rawPath = parts.length > 1 ? parts[1] : "/";
                int q = rawPath.indexOf('?');
                if (q >= 0) rawPath = rawPath.substring(0, q);
                rawPath = URLDecoder.decode(rawPath, "UTF-8");
                while (rawPath.startsWith("/")) rawPath = rawPath.substring(1);
                if (rawPath.isEmpty()) rawPath = "index.html";
                if (rawPath.contains("..")) {
                    sendSimple(s.getOutputStream(), 403, "Forbidden");
                    return;
                }

                byte[] body;
                try (InputStream in = new BufferedInputStream(assets.open("www/" + rawPath))) {
                    ByteArrayOutputStream bos = new ByteArrayOutputStream();
                    byte[] buf = new byte[16384];
                    int n;
                    while ((n = in.read(buf)) != -1) bos.write(buf, 0, n);
                    body = bos.toByteArray();
                } catch (IOException notFound) {
                    sendSimple(s.getOutputStream(), 404, "Not Found");
                    return;
                }

                OutputStream out = s.getOutputStream();
                String hdr = "HTTP/1.1 200 OK\r\n" +
                        "Content-Type: " + guessMime(rawPath) + "\r\n" +
                        "Content-Length: " + body.length + "\r\n" +
                        "Cache-Control: no-cache\r\n" +
                        "Connection: close\r\n\r\n";
                out.write(hdr.getBytes("UTF-8"));
                out.write(body);
                out.flush();
            } catch (Exception ignored) {}
        }

        private static void sendSimple(OutputStream out, int code, String msg) throws IOException {
            byte[] b = msg.getBytes("UTF-8");
            String hdr = "HTTP/1.1 " + code + " " + msg + "\r\nContent-Type: text/plain\r\nContent-Length: " + b.length + "\r\nConnection: close\r\n\r\n";
            out.write(hdr.getBytes("UTF-8"));
            out.write(b);
            out.flush();
        }

        private static String guessMime(String path) {
            String p = path.toLowerCase();
            if (p.endsWith(".html")) return "text/html; charset=utf-8";
            if (p.endsWith(".js") || p.endsWith(".mjs")) return "application/javascript; charset=utf-8";
            if (p.endsWith(".json")) return "application/json; charset=utf-8";
            if (p.endsWith(".css")) return "text/css; charset=utf-8";
            if (p.endsWith(".png")) return "image/png";
            if (p.endsWith(".svg")) return "image/svg+xml";
            if (p.endsWith(".webp")) return "image/webp";
            return "application/octet-stream";
        }
    }
}
