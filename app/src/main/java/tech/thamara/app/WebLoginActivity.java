package tech.thamara.app;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.webkit.CookieManager;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

// تسجيل الدخول من صفحة الجامعة نفسها. بنفيد لو الجامعة بتحمي موقعها (Cloudflare) أو لو الدخول العادي ما زبط
public class WebLoginActivity extends Activity {
    WebView web;
    String host;
    boolean done;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ping.install(this);
        Ui.theme(this);
        final String base = getIntent().getStringExtra("url");
        if (base == null) { finish(); return; }
        host = Uri.parse(base).getHost();

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(L.dir());
        root.setBackgroundColor(Ui.BG);
        TextView hint = Ui.tv(this, "سجّل دخولك من صفحة الجامعة، ولما تفتح صفحتك الرئيسية التطبيق بيكمل لحاله", 12, Ui.MUTED, false);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 10));
        root.addView(hint);
        final ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        root.addView(bar, new LinearLayout.LayoutParams(-1, Ui.dp(this, 3)));
        web = new WebView(this);
        root.addView(web, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);

        // نبدأ من جلسة نظيفة عشان ما يتخلط حساب بحساب
        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        cm.removeAllCookies(null);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        web.setWebViewClient(new WebViewClient() {
            @Override public void onPageFinished(WebView v, String u) {
                bar.setVisibility(android.view.View.GONE);
                try {
                    Uri x = Uri.parse(u);
                    // لما نطلع من صفحات الدخول على نفس موقع الجامعة يعني دخل
                    if (!done && host.equalsIgnoreCase(x.getHost()) && !u.contains("/login") && !u.contains("/challenge") && !u.contains("/auth/")) {
                        String ck = CookieManager.getInstance().getCookie(u);
                        if (ck != null && ck.contains("MoodleSession")) {
                            done = true;
                            setResult(RESULT_OK, new Intent().putExtra("cookies", ck).putExtra("ua", web.getSettings().getUserAgentString()).putExtra("base", base));
                            finish();
                        }
                    }
                } catch (Exception ignored) { }
            }
        });
        web.setWebChromeClient(new android.webkit.WebChromeClient() {
            @Override public void onProgressChanged(WebView v, int p) { bar.setVisibility(android.view.View.VISIBLE); bar.setProgress(p); }
        });
        web.loadUrl(base + "/login/index.php");
    }

    @Override public void onBackPressed() { if (web != null && web.canGoBack()) web.goBack(); else super.onBackPressed(); }
    @Override protected void onDestroy() { if (web != null) web.destroy(); super.onDestroy(); }
}
