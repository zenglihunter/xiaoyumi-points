package com.xiaoyumi.points;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.AssetFileDescriptor;
import android.graphics.Color;
import android.graphics.Insets;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.JsResult;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {

    private static final int REQ_PICK_FILE = 1001;
    private static final int REQ_EXPORT_FILE = 1002;
    private static final String PREFS_NAME = "xiaoyumi_prefs";
    private static final String KEY_IS_LIGHT = "is_light_theme";

    // Legacy WorkBuddy table IDs kept solely for one-time copy migration so upgrades preserve data.
    private static final String LEGACY_RECORDS_DB = "31wBhRyyaBpk6OfqrGcvbG";
    private static final String LEGACY_CUSTOM_DB = "ETrma91OSUmaet0yvdVEJg";
    private static final String NEW_RECORDS_DB = "points_records";
    private static final String NEW_CUSTOM_DB = "custom_items";

    private FrameLayout rootLayout;
    private WebView webView;
    private ValueCallback<Uri[]> filePathCallback;
    private String pendingExportContent;

    private volatile int safeTopDp = 0;
    private volatile int safeBottomDp = 0;
    private volatile int safeLeftDp = 0;
    private volatile int safeRightDp = 0;
    private volatile boolean pageLoaded = false;

    private MediaPlayer activeMediaPlayer;
    private final Object audioLock = new Object();
    private final ExecutorService audioExecutor = Executors.newSingleThreadExecutor();

    @SuppressLint({"SetJavaScriptEnabled", "JavascriptInterface"})
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        migrateLegacyTableIfNeeded(LEGACY_RECORDS_DB, NEW_RECORDS_DB);
        migrateLegacyTableIfNeeded(LEGACY_CUSTOM_DB, NEW_CUSTOM_DB);

        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        boolean initialLight = prefs.getBoolean(KEY_IS_LIGHT, false);

        rootLayout = new FrameLayout(this);
        rootLayout.setLayoutParams(new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
        ));

        webView = new WebView(this);
        webView.setLayoutParams(new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
        ));
        rootLayout.addView(webView);
        setContentView(rootLayout);

        applySystemBarTheme(initialLight);

        // True edge-to-edge: WebView fills behind transparent status bar, cutout,
        // and gesture navigation bar so the CSS nebula background fuses seamlessly
        // with zero horizontal seam. Only extra IME height pads rootLayout bottom.
        rootLayout.setOnApplyWindowInsetsListener((v, windowInsets) -> {
            int barLeft = 0;
            int barTop = 0;
            int barRight = 0;
            int barBottom = 0;
            int imeExtraBottom = 0;

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Insets bars = windowInsets.getInsets(
                        WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout()
                );
                Insets ime = windowInsets.getInsets(WindowInsets.Type.ime());
                barLeft = bars.left;
                barTop = bars.top;
                barRight = bars.right;
                barBottom = bars.bottom;
                imeExtraBottom = Math.max(0, ime.bottom - bars.bottom);
            } else {
                barLeft = windowInsets.getSystemWindowInsetLeft();
                barTop = windowInsets.getSystemWindowInsetTop();
                barRight = windowInsets.getSystemWindowInsetRight();
                barBottom = windowInsets.getSystemWindowInsetBottom();
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && windowInsets.getDisplayCutout() != null) {
                    barLeft = Math.max(barLeft, windowInsets.getDisplayCutout().getSafeInsetLeft());
                    barTop = Math.max(barTop, windowInsets.getDisplayCutout().getSafeInsetTop());
                    barRight = Math.max(barRight, windowInsets.getDisplayCutout().getSafeInsetRight());
                    barBottom = Math.max(barBottom, windowInsets.getDisplayCutout().getSafeInsetBottom());
                }
            }

            float density = getResources().getDisplayMetrics().density;
            if (density <= 0f) density = 1f;
            safeTopDp = (int) Math.ceil(barTop / density);
            safeBottomDp = (int) Math.ceil(barBottom / density);
            safeLeftDp = (int) Math.ceil(barLeft / density);
            safeRightDp = (int) Math.ceil(barRight / density);

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                v.setPadding(0, 0, 0, imeExtraBottom);
            } else {
                v.setPadding(0, 0, 0, 0);
            }

            injectSafeAreaInsets();

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                return WindowInsets.CONSUMED;
            }
            return windowInsets.consumeSystemWindowInsets();
        });
        rootLayout.requestApplyInsets();

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        settings.setAllowFileAccessFromFileURLs(true);
        settings.setAllowUniversalAccessFromFileURLs(false);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);

        webView.addJavascriptInterface(new AndroidBridge(), "AndroidBridge");

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                pageLoaded = true;
                injectSafeAreaInsets();
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                String scheme = uri.getScheme();
                if ("file".equals(scheme) || "blob".equals(scheme) || "data".equals(scheme)) {
                    return false;
                }
                return true;
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onJsAlert(WebView view, String url, String message, final JsResult result) {
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("提示")
                        .setMessage(message)
                        .setPositiveButton("确定", (d, w) -> result.confirm())
                        .setOnCancelListener(d -> result.cancel())
                        .show();
                return true;
            }

            @Override
            public boolean onJsConfirm(WebView view, String url, String message, final JsResult result) {
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("请确认")
                        .setMessage(message)
                        .setPositiveButton("确定", (d, w) -> result.confirm())
                        .setNegativeButton("取消", (d, w) -> result.cancel())
                        .setOnCancelListener(d -> result.cancel())
                        .show();
                return true;
            }

            @Override
            public boolean onShowFileChooser(
                    WebView view,
                    ValueCallback<Uri[]> callback,
                    FileChooserParams params
            ) {
                if (filePathCallback != null) {
                    filePathCallback.onReceiveValue(null);
                }
                filePathCallback = callback;

                boolean isImage = false;
                boolean isJson = false;
                if (params != null && params.getAcceptTypes() != null) {
                    for (String type : params.getAcceptTypes()) {
                        if (type == null) continue;
                        String low = type.toLowerCase();
                        if (low.contains("image")) {
                            isImage = true;
                            break;
                        }
                        if (low.contains("json")) {
                            isJson = true;
                        }
                    }
                }

                // For CSV/JSON, use */* so files labeled as application/octet-stream
                // remain selectable across all Android ROMs.
                // For avatars, use image/* so the system photo picker opens directly.
                Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType(isImage ? "image/*" : "*/*");
                String chooserTitle = isImage
                        ? "选择宝贝头像图片"
                        : (isJson ? "选择完整备份 JSON 文件" : "选择备份 CSV 文件");
                try {
                    startActivityForResult(Intent.createChooser(intent, chooserTitle), REQ_PICK_FILE);
                    return true;
                } catch (Exception e) {
                    filePathCallback = null;
                    Toast.makeText(MainActivity.this, "无法打开文件选择器", Toast.LENGTH_SHORT).show();
                    return false;
                }
            }
        });

        if (savedInstanceState != null) {
            webView.restoreState(savedInstanceState);
        } else {
            webView.loadUrl("file:///android_asset/www/index.html");
        }
    }

    // Copy legacy JSON table file once to the new clean table name without deleting
    // the original file, preserving upgrade safety and rollback compatibility.
    private void migrateLegacyTableIfNeeded(String oldId, String newId) {
        File oldFile = tableFile(oldId);
        File newFile = tableFile(newId);
        if (newFile.exists() || !oldFile.exists()) {
            return;
        }
        File tmp = new File(getFilesDir(), newFile.getName() + ".tmp");
        try (FileInputStream in = new FileInputStream(oldFile);
             FileOutputStream out = new FileOutputStream(tmp)) {
            byte[] buf = new byte[4096];
            int len;
            while ((len = in.read(buf)) != -1) {
                out.write(buf, 0, len);
            }
            out.flush();
            out.getFD().sync();
            tmp.renameTo(newFile);
        } catch (Exception ignored) {
            // Keep running cleanly; legacy file remains intact.
        }
    }

    private void injectSafeAreaInsets() {
        if (webView == null || !pageLoaded) return;
        final String js = "window.__applySafeArea&&window.__applySafeArea("
                + safeTopDp + "," + safeBottomDp + "," + safeLeftDp + "," + safeRightDp + ");";
        webView.post(() -> {
            if (webView != null) {
                webView.evaluateJavascript(js, null);
            }
        });
    }

    @SuppressWarnings("deprecation")
    private void applySystemBarTheme(boolean isLight) {
        int baseColor = Color.parseColor(isLight ? "#eef2fc" : "#0a0c26");
        if (rootLayout != null) {
            rootLayout.setBackgroundColor(baseColor);
        }
        if (webView != null) {
            webView.setBackgroundColor(baseColor);
        }

        Window window = getWindow();
        if (window == null) return;

        window.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS
                | WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION);
        window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.setStatusBarContrastEnforced(false);
            window.setNavigationBarContrastEnforced(false);
        }

        window.setStatusBarColor(Color.TRANSPARENT);
        window.setNavigationBarColor(Color.TRANSPARENT);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false);
            WindowInsetsController controller = window.getInsetsController();
            if (controller != null) {
                int mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                controller.setSystemBarsAppearance(isLight ? mask : 0, mask);
            }
        } else {
            View decor = window.getDecorView();
            int flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
            if (isLight) {
                flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                }
            }
            decor.setSystemUiVisibility(flags);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (webView != null) {
            webView.saveState(outState);
        }
    }

    @Override
    public void onBackPressed() {
        if (webView != null && pageLoaded) {
            webView.evaluateJavascript(
                    "window.__handleBackPress?window.__handleBackPress():false",
                    value -> {
                        if ("true".equals(value)) {
                            return;
                        }
                        if (webView != null && webView.canGoBack()) {
                            webView.goBack();
                        } else if (!isFinishing() && !isDestroyed()) {
                            finish();
                        }
                    }
            );
            return;
        }
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == REQ_PICK_FILE) {
            if (filePathCallback == null) {
                return;
            }
            Uri[] results = null;
            if (resultCode == RESULT_OK && data != null && data.getData() != null) {
                results = new Uri[]{data.getData()};
            }
            filePathCallback.onReceiveValue(results);
            filePathCallback = null;
            return;
        }

        if (requestCode == REQ_EXPORT_FILE) {
            if (resultCode == RESULT_OK && data != null && data.getData() != null && pendingExportContent != null) {
                Uri uri = data.getData();
                try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                    if (out != null) {
                        out.write(pendingExportContent.getBytes(StandardCharsets.UTF_8));
                        out.flush();
                        Toast.makeText(this, "备份文件已保存", Toast.LENGTH_SHORT).show();
                    }
                } catch (Exception e) {
                    Toast.makeText(this, "保存失败：" + e.getMessage(), Toast.LENGTH_LONG).show();
                }
            }
            pendingExportContent = null;
        }
    }

    @Override
    protected void onPause() {
        stopActiveAudio();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        stopActiveAudio();
        audioExecutor.shutdownNow();
        if (webView != null) {
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }

    private void stopActiveAudio() {
        synchronized (audioLock) {
            if (activeMediaPlayer != null) {
                try {
                    if (activeMediaPlayer.isPlaying()) {
                        activeMediaPlayer.stop();
                    }
                } catch (Exception ignored) {
                }
                try {
                    activeMediaPlayer.reset();
                } catch (Exception ignored) {
                }
                try {
                    activeMediaPlayer.release();
                } catch (Exception ignored) {
                }
                activeMediaPlayer = null;
            }
        }
    }

    private void playBundledAudio(String fileName) {
        if (fileName == null || !fileName.matches("^[a-zA-Z0-9_-]+\\.mp3$")) {
            return;
        }
        synchronized (audioLock) {
            stopActiveAudio();
            MediaPlayer mp = null;
            try (AssetFileDescriptor afd = getAssets().openFd("www/assets/audio/" + fileName)) {
                mp = new MediaPlayer();
                mp.setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build());
                mp.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
                final MediaPlayer current = mp;
                mp.setOnCompletionListener(player -> {
                    synchronized (audioLock) {
                        if (activeMediaPlayer == current) {
                            activeMediaPlayer = null;
                        }
                    }
                    try {
                        player.release();
                    } catch (Exception ignored) {
                    }
                });
                mp.setOnErrorListener((player, what, extra) -> {
                    synchronized (audioLock) {
                        if (activeMediaPlayer == current) {
                            activeMediaPlayer = null;
                        }
                    }
                    try {
                        player.release();
                    } catch (Exception ignored) {
                    }
                    return true;
                });
                mp.prepare();
                activeMediaPlayer = mp;
                mp.start();
            } catch (Exception ignored) {
                if (mp != null) {
                    if (activeMediaPlayer == mp) {
                        activeMediaPlayer = null;
                    }
                    try {
                        mp.release();
                    } catch (Exception ignored2) {
                    }
                }
            }
        }
    }

    private File tableFile(String dbId) {
        String safe = dbId == null ? "default" : dbId.replaceAll("[^a-zA-Z0-9_-]", "_");
        return new File(getFilesDir(), "db_" + safe + ".json");
    }

    public class AndroidBridge {

        @JavascriptInterface
        public String getSafeAreaJson() {
            return "{\"top\":" + safeTopDp
                    + ",\"bottom\":" + safeBottomDp
                    + ",\"left\":" + safeLeftDp
                    + ",\"right\":" + safeRightDp + "}";
        }

        @JavascriptInterface
        public synchronized String loadTable(String dbId) {
            File file = tableFile(dbId);
            if (!file.exists()) {
                return "[]";
            }
            try (FileInputStream in = new FileInputStream(file);
                 ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                byte[] buf = new byte[4096];
                int len;
                while ((len = in.read(buf)) != -1) {
                    out.write(buf, 0, len);
                }
                return out.toString("UTF-8");
            } catch (Exception e) {
                return "[]";
            }
        }

        @JavascriptInterface
        public synchronized boolean saveTable(String dbId, String json) {
            File target = tableFile(dbId);
            File tmp = new File(getFilesDir(), target.getName() + ".tmp");
            try (FileOutputStream out = new FileOutputStream(tmp)) {
                out.write((json == null ? "[]" : json).getBytes(StandardCharsets.UTF_8));
                out.flush();
                out.getFD().sync();
            } catch (Exception e) {
                return false;
            }
            if (target.exists() && !target.delete()) {
                // ignore, renameTo below will overwrite on POSIX
            }
            return tmp.renameTo(target);
        }

        @JavascriptInterface
        public void setTheme(final boolean isLight) {
            getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                    .edit()
                    .putBoolean(KEY_IS_LIGHT, isLight)
                    .apply();
            runOnUiThread(() -> applySystemBarTheme(isLight));
        }

        @JavascriptInterface
        public void saveFile(final String filename, final String content, final String mimeType) {
            runOnUiThread(() -> {
                pendingExportContent = content == null ? "" : content;
                String safeMime = (mimeType == null || mimeType.isEmpty()) ? "application/octet-stream" : mimeType;
                String safeTitle = (filename == null || filename.isEmpty()) ? "xiaoyumi_backup" : filename;
                Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType(safeMime);
                intent.putExtra(Intent.EXTRA_TITLE, safeTitle);
                try {
                    startActivityForResult(intent, REQ_EXPORT_FILE);
                } catch (Exception e) {
                    pendingExportContent = null;
                    Toast.makeText(MainActivity.this, "无法打开保存对话框", Toast.LENGTH_SHORT).show();
                }
            });
        }

        @JavascriptInterface
        public void saveCsv(final String filename, final String content) {
            saveFile(filename, content, "text/csv");
        }

        @JavascriptInterface
        public void playAssetAudio(final String fileName) {
            try {
                audioExecutor.execute(() -> playBundledAudio(fileName));
            } catch (Exception ignored) {
            }
        }

        @JavascriptInterface
        public void stopAssetAudio() {
            stopActiveAudio();
        }
    }
}
