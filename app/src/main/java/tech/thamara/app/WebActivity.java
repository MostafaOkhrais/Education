package tech.thamara.app;

import android.app.Activity;
import android.app.DownloadManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.Toast;

import java.util.Map;

/** يفتح صفحات الجامعة (الاختبارات والواجبات) داخل التطبيق بنفس الجلسة، فالإجابات تُسجَّل على موقع الجامعة مباشرة. */
public class WebActivity extends Activity {
    WebView web;
    ProgressBar bar;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.theme(this);
        final Store st = new Store(this);
        Moodle mo = new Moodle(st);
        String url = getIntent().getStringExtra("url");
        if (url == null || mo.base == null || !url.startsWith(mo.base)) { finish(); return; }
        final String host = Uri.parse(mo.base).getHost();

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(L.dir());
        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        root.addView(bar, new LinearLayout.LayoutParams(-1, Ui.dp(this, 3)));
        web = new WebView(this);
        root.addView(web, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);

        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        for (Map.Entry<String, String> e : mo.jar().entrySet())
            cm.setCookie(mo.base, e.getKey() + "=" + e.getValue() + "; Secure; Path=/");

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(true);
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                if (host.equalsIgnoreCase(u.getHost())) return false;
                try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (Exception ignored) { }
                return true;
            }
            @Override public void onPageStarted(WebView v, String u, Bitmap f) { bar.setVisibility(View.VISIBLE); }
            @Override public void onPageFinished(WebView v, String u) { bar.setVisibility(View.GONE); }
        });
        web.setWebChromeClient(new android.webkit.WebChromeClient() {
            @Override public void onProgressChanged(WebView v, int p) { bar.setProgress(p); }
            // رفع ملف (تسليم واجب) من ملفات الجوال
            @Override public boolean onShowFileChooser(WebView v, android.webkit.ValueCallback<Uri[]> cb, FileChooserParams fp) {
                if (fileCb != null) fileCb.onReceiveValue(null);
                fileCb = cb;
                try { startActivityForResult(fp.createIntent(), 77); } catch (Exception e) { fileCb = null; return false; }
                return true;
            }
        });
        // التنزيل عبر مدير التنزيلات: يكمّل من المكان اللي وقف فيه ويعيد المحاولة تلقائياً
        web.setDownloadListener((u, ua, cd, mime, len) -> {
            try {
                DownloadManager.Request r = new DownloadManager.Request(Uri.parse(u));
                r.addRequestHeader("Cookie", cm.getCookie(u));
                r.addRequestHeader("User-Agent", ua);
                String name = android.webkit.URLUtil.guessFileName(u, cd, mime);
                r.setTitle(name);
                r.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
                r.setDestinationInExternalFilesDir(this, android.os.Environment.DIRECTORY_DOWNLOADS, name);
                ((DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE)).enqueue(r);
                try {
                    org.json.JSONArray dl = new org.json.JSONArray(st.get("dl") == null ? "[]" : st.get("dl")), n = new org.json.JSONArray();
                    for (int i = Math.max(0, dl.length() - 199); i < dl.length(); i++) if (!name.equals(dl.getString(i))) n.put(dl.getString(i));
                    st.put("dl", n.put(name).toString());
                } catch (Exception ignored) { }
                Toast.makeText(this, L.f("بدأ التنزيل: {0}", name), Toast.LENGTH_SHORT).show();
            } catch (Exception e) { Toast.makeText(this, L.t("تعذّر التنزيل"), Toast.LENGTH_SHORT).show(); }
        });
        web.loadUrl(url);
    }

    android.webkit.ValueCallback<Uri[]> fileCb;

    @Override protected void onActivityResult(int req, int res, Intent data) {
        if (req == 77 && fileCb != null) {
            fileCb.onReceiveValue(android.webkit.WebChromeClient.FileChooserParams.parseResult(res, data));
            fileCb = null;
        } else super.onActivityResult(req, res, data);
    }

    @Override public void onBackPressed() { if (web != null && web.canGoBack()) web.goBack(); else super.onBackPressed(); }
    @Override protected void onDestroy() { if (web != null) web.destroy(); super.onDestroy(); }
}
