package com.azri.shell;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.webkit.*;
import org.json.JSONObject;
import java.io.*;

public class MainActivity extends Activity {
  WebView web; JSONObject cfg = new JSONObject(); ValueCallback<Uri[]> picker;

  String asset(String n) {
    try (InputStream in = getAssets().open(n)) {
      ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[4096]; int r;
      while ((r = in.read(b)) > 0) o.write(b, 0, r);
      return o.toString("UTF-8");
    } catch (Exception e) { return ""; }
  }
  boolean on(String k) { return cfg.optBoolean(k); }
  void open(Uri u) { try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (Exception ignored) {} }

  public class Bridge { @JavascriptInterface public String source() { return asset("com/azri/shell/MainActivity.java"); } }

  @Override public void onCreate(Bundle s) {
    super.onCreate(s);
    try { cfg = new JSONObject(asset("app.json")); } catch (Exception ignored) {}
    if (on("fullscreen")) getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
    if (on("keepOn")) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    if (on("secure")) getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
    try { getWindow().setStatusBarColor(android.graphics.Color.parseColor(cfg.optString("color", "#111827"))); } catch (Exception ignored) {}
    web = new WebView(this); setContentView(web);
    WebSettings w = web.getSettings();
    w.setJavaScriptEnabled(true); w.setDomStorageEnabled(true); w.setAllowFileAccess(true);
    w.setGeolocationEnabled(on("location"));
    w.setSupportZoom(on("zoom")); w.setBuiltInZoomControls(on("zoom")); w.setDisplayZoomControls(false);
    if (!cfg.optString("ua").isEmpty()) w.setUserAgentString(cfg.optString("ua"));
    final String start = cfg.optString("url", "file:///android_asset/index.html");
    if (on("bridge")) web.addJavascriptInterface(new Bridge(), "Native");
    web.setWebViewClient(new WebViewClient() {
      @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
        Uri u = r.getUrl(); String sc = u.getScheme();
        boolean isWeb = "http".equals(sc) || "https".equals(sc);
        boolean same = isWeb && u.getHost() != null && u.getHost().equals(Uri.parse(start).getHost());
        if ("file".equals(sc) || same || (isWeb && !on("external"))) return false;
        open(u); return true;
      }
    });
    web.setWebChromeClient(new WebChromeClient() {
      @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
        if (picker != null) picker.onReceiveValue(null);
        picker = cb;
        try { startActivityForResult(p.createIntent(), 1); } catch (Exception e) { picker = null; return false; }
        return true;
      }
      @Override public void onPermissionRequest(PermissionRequest r) { r.grant(r.getResources()); }
      @Override public void onGeolocationPermissionsShowPrompt(String o, GeolocationPermissions.Callback c) { c.invoke(o, on("location"), false); }
    });
    web.setDownloadListener((url, ua, cd, mime, len) -> open(Uri.parse(url)));
    java.util.List<String> perms = new java.util.ArrayList<>();
    if (on("camera")) perms.add("android.permission.CAMERA");
    if (on("mic")) perms.add("android.permission.RECORD_AUDIO");
    if (on("location")) perms.add("android.permission.ACCESS_FINE_LOCATION");
    if (!perms.isEmpty()) requestPermissions(perms.toArray(new String[0]), 2);
    web.loadUrl(start);
  }
  @Override protected void onActivityResult(int q, int r, Intent d) {
    if (q == 1 && picker != null) { picker.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(r, d)); picker = null; }
  }
  @Override public void onBackPressed() { if (web.canGoBack()) web.goBack(); else super.onBackPressed(); }
}
