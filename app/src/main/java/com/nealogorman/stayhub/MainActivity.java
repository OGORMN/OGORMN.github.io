package com.nealogorman.stayhub;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.TextView;

/**
 * Full-screen WebView showing the Guest Hub TV page.
 *
 * First launch asks for the address, e.g. http://192.168.1.50:8099/tv?key=YOUR_TV_KEY
 * To change it later: press MENU on the remote, or hold BACK for 3 seconds.
 */
public class MainActivity extends Activity {

    private static final String PREFS = "stayhub";
    private static final String KEY_URL = "url";
    private static final String DEFAULT_URL = "http://192.168.1.";

    private WebView web;
    private TextView status;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean loadFailed = false;
    private long backDownAt = 0;
    private boolean backLongHandled = false;

    private final Runnable retry = new Runnable() {
        @Override public void run() {
            if (loadFailed) loadPage();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.parseColor("#17130F"));

        web = new WebView(this);
        web.setBackgroundColor(Color.parseColor("#17130F"));
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setCacheMode(WebSettings.LOAD_NO_CACHE);
        s.setMediaPlaybackRequiresUserGesture(true);
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                return false; // stay inside the app
            }
            @Override public void onPageFinished(WebView v, String url) {
                if (!loadFailed) status.setVisibility(View.GONE);
                web.requestFocus();
            }
            @Override public void onReceivedError(WebView v, WebResourceRequest r, WebResourceError e) {
                if (r.isForMainFrame()) showError();
            }
            @SuppressWarnings("deprecation")
            @Override public void onReceivedError(WebView v, int code, String desc, String url) {
                showError();
            }
        });
        root.addView(web, new FrameLayout.LayoutParams(-1, -1));

        status = new TextView(this);
        status.setTextColor(Color.parseColor("#F4ECE3"));
        status.setTextSize(22);
        status.setPadding(80, 80, 80, 80);
        status.setBackgroundColor(Color.parseColor("#17130F"));
        status.setVisibility(View.GONE);
        root.addView(status, new FrameLayout.LayoutParams(-1, -1));

        setContentView(root);

        if (getUrl() == null) askForUrl();
        else loadPage();
    }

    private String getUrl() {
        return getSharedPreferences(PREFS, MODE_PRIVATE).getString(KEY_URL, null);
    }

    private void loadPage() {
        loadFailed = false;
        String url = getUrl();
        if (url != null) web.loadUrl(url);
    }

    private void showError() {
        loadFailed = true;
        status.setText("Connecting to the house system…\n\nIf this doesn't clear in a minute, check the Windows PC is switched on.\n\n(Press MENU on the remote to change the address.)");
        status.setVisibility(View.VISIBLE);
        handler.removeCallbacks(retry);
        handler.postDelayed(retry, 15000);
    }

    private void askForUrl() {
        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        String current = getUrl();
        input.setText(current != null ? current : DEFAULT_URL);
        input.setSelection(input.getText().length());
        new AlertDialog.Builder(this)
            .setTitle("Guest Hub address")
            .setMessage("Shown on the admin page, e.g.\nhttp://192.168.1.50:8099/tv?key=…")
            .setView(input)
            .setCancelable(current != null)
            .setPositiveButton("Save", (d, w) -> {
                String u = input.getText().toString().trim();
                if (!u.startsWith("http")) u = "http://" + u;
                getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString(KEY_URL, u).apply();
                loadPage();
            })
            .show();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_MENU) {
            askForUrl();
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            if (event.getRepeatCount() == 0) {
                backDownAt = System.currentTimeMillis();
                backLongHandled = false;
            } else if (!backLongHandled && System.currentTimeMillis() - backDownAt > 3000) {
                backLongHandled = true;
                askForUrl();
            }
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            boolean shortPress = !backLongHandled && System.currentTimeMillis() - backDownAt < 1000;
            if (shortPress) finish(); // a normal BACK press leaves the app as usual
            return true;
        }
        return super.onKeyUp(keyCode, event);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (web != null) {
            web.onResume();
            if (getUrl() != null) web.reload(); // fresh greeting each time it's opened
        }
    }

    @Override
    protected void onPause() {
        web.onPause();
        super.onPause();
    }
}
