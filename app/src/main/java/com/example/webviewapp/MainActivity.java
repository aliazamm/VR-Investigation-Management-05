
package com.eventcalender.webviewapp;

import android.app.Activity;
import android.app.DownloadManager;
import android.content.Intent;
import android.content.ClipData;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.webkit.*;
import android.view.View;
import android.view.Gravity;
import android.widget.*;
import android.util.Base64;
import androidx.core.content.FileProvider;
import java.io.File;
import java.io.FileOutputStream;

public class MainActivity extends Activity {

    private static final String START_URL =
    "https://script.google.com/macros/s/AKfycbx10qxP0XUh3Yke0J2pU2mmDeHxSpeC4UbhluBQv6OJeOeeDXTZDrGEjOkrD_QzdhDq/exec";

    private WebView webView;
    private ProgressBar progressBar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        FrameLayout root = new FrameLayout(this);
        webView = new WebView(this);

        progressBar = new ProgressBar(
                this, null,
                android.R.attr.progressBarStyleHorizontal
        );

        progressBar.setMax(100);

        root.addView(webView);
        root.addView(progressBar,
                new FrameLayout.LayoutParams(
                        -1, dp(3), Gravity.TOP
                ));

        setContentView(root);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);
        settings.setAllowFileAccess(true);

        CookieManager cookies = CookieManager.getInstance();
        cookies.setAcceptCookie(true);
        cookies.setAcceptThirdPartyCookies(webView, true);

        webView.addJavascriptInterface(
                new AndroidShareBridge(),
                "AndroidShare"
        );

        webView.setDownloadListener((url, userAgent,
                contentDisposition, mimeType, contentLength) -> {
            try {
                DownloadManager.Request request =
                        new DownloadManager.Request(Uri.parse(url));

                String fileName = URLUtil.guessFileName(
                        url, contentDisposition, mimeType);

                request.setTitle(fileName);
                request.setNotificationVisibility(
                        DownloadManager.Request
                        .VISIBILITY_VISIBLE_NOTIFY_COMPLETED);

                request.setDestinationInExternalPublicDir(
                        Environment.DIRECTORY_DOWNLOADS,
                        fileName);

                String cookie = CookieManager.getInstance()
                        .getCookie(url);

                if (cookie != null) {
                    request.addRequestHeader("Cookie", cookie);
                }

                request.addRequestHeader("User-Agent", userAgent);

                DownloadManager manager =
                        (DownloadManager) getSystemService(DOWNLOAD_SERVICE);

                manager.enqueue(request);

                Toast.makeText(this,
                        "ডাউনলোড শুরু হয়েছে",
                        Toast.LENGTH_LONG).show();

            } catch (Exception e) {
                Toast.makeText(this,
                        "ডাউনলোড সমস্যা: " + e.getMessage(),
                        Toast.LENGTH_LONG).show();
            }
        });

        webView.setWebViewClient(new WebViewClient());

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int progress) {
                progressBar.setProgress(progress);
                progressBar.setVisibility(
                        progress >= 100 ? View.GONE : View.VISIBLE
                );
            }
        });

        if (savedInstanceState == null) {
            webView.loadUrl(START_URL);
        } else {
            webView.restoreState(savedInstanceState);
        }
    }

    private class AndroidShareBridge {

        @JavascriptInterface
        public void sharePdf(String base64Data, String fileName) {

            runOnUiThread(() -> {
                try {
                    String data = base64Data;

                    if (data.contains(",")) {
                        data = data.substring(data.indexOf(",") + 1);
                    }

                    byte[] bytes = Base64.decode(
                            data, Base64.DEFAULT);

                    String name = (fileName == null ||
                            fileName.trim().isEmpty())
                            ? "Event_Report.pdf" : fileName;

                    if (!name.toLowerCase().endsWith(".pdf")) {
                        name += ".pdf";
                    }

                    name = name.replaceAll(
                            "[^a-zA-Z0-9._-]", "_");

                    File dir = new File(
                            getCacheDir(), "shared_pdfs");

                    if (!dir.exists()) dir.mkdirs();

                    File file = new File(dir, name);

                    try (FileOutputStream out =
                            new FileOutputStream(file)) {
                        out.write(bytes);
                    }

                    Uri uri = FileProvider.getUriForFile(
                            MainActivity.this,
                            getPackageName() + ".fileprovider",
                            file
                    );

                    Intent intent = new Intent(Intent.ACTION_SEND);
                    intent.setType("application/pdf");
                    intent.putExtra(Intent.EXTRA_STREAM, uri);
                    intent.setClipData(
                            ClipData.newUri(
                                    getContentResolver(),
                                    "PDF",
                                    uri
                            )
                    );

                    intent.addFlags(
                            Intent.FLAG_GRANT_READ_URI_PERMISSION);

                    startActivity(Intent.createChooser(
                            intent, "PDF শেয়ার করুন"));

                } catch (Exception e) {
                    Toast.makeText(
                            MainActivity.this,
                            "Share Error: " + e.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                }
            });
        }
    }

    private int dp(int value) {
        return (int) (value *
                getResources().getDisplayMetrics().density + 0.5f);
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
    protected void onDestroy() {
        if (webView != null) {
            webView.stopLoading();
            webView.destroy();
        }
        super.onDestroy();
    }
}
