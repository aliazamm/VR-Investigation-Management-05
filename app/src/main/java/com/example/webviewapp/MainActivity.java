
package com.eventcalender.webviewapp;

import android.app.Activity;
import android.app.DownloadManager;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.URLUtil;
import android.util.Base64;
import android.widget.ProgressBar;
import android.widget.FrameLayout;
import android.view.View;
import android.view.Gravity;
import android.widget.Toast;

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

        FrameLayout.LayoutParams progressParams =
                new FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        dp(3),
                        Gravity.TOP
                );

        root.addView(webView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
        ));

        root.addView(progressBar, progressParams);

        setContentView(root);

        WebSettings settings = webView.getSettings();

        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);
        settings.setBuiltInZoomControls(false);
        settings.setDisplayZoomControls(false);
        settings.setAllowFileAccess(true);
        settings.setJavaScriptCanOpenWindowsAutomatically(true);
        settings.setSupportMultipleWindows(false);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);

        CookieManager cookies = CookieManager.getInstance();

        cookies.setAcceptCookie(true);
        cookies.setAcceptThirdPartyCookies(webView, true);

        // JavaScript থেকে Android PDF Share করার ব্যবস্থা
        webView.addJavascriptInterface(
                new AndroidShareBridge(),
                "AndroidShare"
        );

        // WebView Download Permission
        webView.setDownloadListener(new DownloadListener() {

            @Override
            public void onDownloadStart(
                    String url,
                    String userAgent,
                    String contentDisposition,
                    String mimeType,
                    long contentLength) {

                try {

                    DownloadManager.Request request =
                            new DownloadManager.Request(Uri.parse(url));

                    String fileName = URLUtil.guessFileName(
                            url,
                            contentDisposition,
                            mimeType
                    );

                    request.setTitle(fileName);
                    request.setDescription("ফাইল ডাউনলোড হচ্ছে...");

                    request.setNotificationVisibility(
                            DownloadManager.Request
                                    .VISIBILITY_VISIBLE_NOTIFY_COMPLETED
                    );

                    request.setDestinationInExternalPublicDir(
                            Environment.DIRECTORY_DOWNLOADS,
                            fileName
                    );

                    request.setAllowedOverMetered(true);
                    request.setAllowedOverRoaming(true);

                    String cookie = CookieManager.getInstance()
                            .getCookie(url);

                    if (cookie != null) {
                        request.addRequestHeader("Cookie", cookie);
                    }

                    request.addRequestHeader("User-Agent", userAgent);

                    DownloadManager manager =
                            (DownloadManager) getSystemService(
                                    DOWNLOAD_SERVICE
                            );

                    manager.enqueue(request);

                    Toast.makeText(
                            MainActivity.this,
                            "ডাউনলোড শুরু হয়েছে। Downloads ফোল্ডার দেখুন।",
                            Toast.LENGTH_LONG
                    ).show();

                } catch (Exception e) {

                    Toast.makeText(
                            MainActivity.this,
                            "ডাউনলোড করা যাচ্ছে না: " + e.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();

                }
            }
        });

        // WebView Navigation
        webView.setWebViewClient(new WebViewClient() {

            @Override
            public boolean shouldOverrideUrlLoading(
                    WebView view,
                    WebResourceRequest request) {

                Uri uri = request.getUrl();

                String scheme = uri.getScheme();

                if ("http".equalsIgnoreCase(scheme)
                        || "https".equalsIgnoreCase(scheme)) {
                    return false;
                }

                try {
                    startActivity(
                            new Intent(Intent.ACTION_VIEW, uri)
                    );

                } catch (ActivityNotFoundException ignored) {

                    Toast.makeText(
                            MainActivity.this,
                            "এই লিংকটি খোলা যাচ্ছে না",
                            Toast.LENGTH_SHORT
                    ).show();
                }

                return true;
            }
        });

        // Progress Bar
        webView.setWebChromeClient(new WebChromeClient() {

            @Override
            public void onProgressChanged(
                    WebView view,
                    int newProgress) {

                progressBar.setProgress(newProgress);

                progressBar.setVisibility(
                        newProgress >= 100
                                ? View.GONE
                                : View.VISIBLE
                );
            }
        });

        if (savedInstanceState == null) {
            webView.loadUrl(START_URL);
        } else {
            webView.restoreState(savedInstanceState);
        }
    }

    // JavaScript থেকে PDF গ্রহণ করে Android Share Intent চালু করবে
    private class AndroidShareBridge {

        @JavascriptInterface
        public void sharePdf(String base64Data, String fileName) {

            runOnUiThread(() -> {

                try {

                    if (base64Data == null || base64Data.trim().isEmpty()) {
                        Toast.makeText(
                                MainActivity.this,
                                "PDF ফাইল পাওয়া যায়নি।",
                                Toast.LENGTH_SHORT
                        ).show();
                        return;
                    }

                    // Data URL থাকলে Base64 অংশ আলাদা করা
                    String cleanBase64 = base64Data;

                    if (cleanBase64.contains(",")) {
                        cleanBase64 = cleanBase64.substring(
                                cleanBase64.indexOf(",") + 1
                        );
                    }

                    byte[] pdfBytes = Base64.decode(
                            cleanBase64,
                            Base64.DEFAULT
                    );

                    // নিরাপদ ফাইলের নাম
                    String safeName = (fileName == null || fileName.trim().isEmpty())
                            ? "Event_Report.pdf"
                            : fileName.replaceAll("[^a-zA-Z0-9._-]", "_");

                    if (!safeName.toLowerCase().endsWith(".pdf")) {
                        safeName += ".pdf";
                    }

                    // Cache-এর share ফোল্ডারে PDF সংরক্ষণ
                    File shareDir = new File(
                            getCacheDir(),
                            "shared_pdfs"
                    );

                    if (!shareDir.exists()) {
                        shareDir.mkdirs();
                    }

                    File pdfFile = new File(shareDir, safeName);

                    try (FileOutputStream outputStream =
                                 new FileOutputStream(pdfFile)) {

                        outputStream.write(pdfBytes);
                        outputStream.flush();
                    }

                    // FileProvider URI তৈরি
                    Uri pdfUri = FileProvider.getUriForFile(
                            MainActivity.this,
                            getPackageName() + ".fileprovider",
                            pdfFile
                    );

                    // Android Share Intent
                    Intent shareIntent = new Intent(Intent.ACTION_SEND);

                    shareIntent.setType("application/pdf");
                    shareIntent.putExtra(Intent.EXTRA_STREAM, pdfUri);
                    shareIntent.putExtra(
                            Intent.EXTRA_SUBJECT,
                            "Event Calendar Report"
                    );

                    shareIntent.setClipData(
                            ClipData.newUri(
                                    getContentResolver(),
                                    "PDF Report",
                                    pdfUri
                            )
                    );

                    shareIntent.addFlags(
                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                    );

                    startActivity(
                            Intent.createChooser(
                                    shareIntent,
                                    "PDF শেয়ার করুন"
                            )
                    );

                } catch (Exception e) {

                    Toast.makeText(
                            MainActivity.this,
                            "PDF শেয়ার করা যাচ্ছে না: " + e.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();

                }
            });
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

    private int dp(int value) {
        return (int) (
                value * getResources()
                        .getDisplayMetrics().density + 0.5f
        );
    }
}
