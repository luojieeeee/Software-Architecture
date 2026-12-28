package com.jianai.customer;

import android.app.Activity;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Collections;

public final class MainActivity extends Activity {
    private static final String APP_HOST = "127.0.0.1";
    private static final String APP_ORIGIN = "http://" + APP_HOST;
    private WebView webView;

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.rgb(26, 54, 93));
        getWindow().setNavigationBarColor(Color.rgb(26, 54, 93));

        webView = new WebView(this);
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        // The bundled loopback page talks to a private-address HTTP backend at the demo venue.
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return !isAppOrigin(request.getUrl());
            }

            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                Uri url = request.getUrl();
                if (isAppOrigin(url)) {
                    if (!"GET".equals(request.getMethod())) return emptyResponse(405, "Method Not Allowed");
                    return readAsset(url.getPath());
                }
                return isPrivateServer(url) ? null : emptyResponse(403, "Forbidden");
            }
        });
        setContentView(webView);
        if (state == null || webView.restoreState(state) == null) {
            webView.loadUrl(APP_ORIGIN + "/");
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        webView.saveState(state);
    }

    @Override
    public void onBackPressed() {
        if (webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    private static boolean isAppOrigin(Uri url) {
        return "http".equals(url.getScheme()) && APP_HOST.equals(url.getAuthority());
    }

    private static boolean isPrivateServer(Uri url) {
        if (!"http".equals(url.getScheme()) && !"https".equals(url.getScheme())) return false;
        String host = url.getHost();
        if (host == null || !host.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}")) return false;
        String[] octets = host.split("\\.");
        for (String octet : octets) {
            if (Integer.parseInt(octet) > 255) return false;
        }
        int first = Integer.parseInt(octets[0]);
        int second = Integer.parseInt(octets[1]);
        return first == 10 || (first == 192 && second == 168)
                || (first == 172 && second >= 16 && second <= 31);
    }

    private WebResourceResponse readAsset(String path) {
        String asset = path == null || "/".equals(path) ? "index.html" : path.substring(1);
        if (asset.contains("..") || asset.contains("\\")) return emptyResponse(404, "Not Found");
        String mime;
        if (asset.endsWith(".js")) {
            mime = "application/javascript";
        } else if (asset.endsWith(".css")) {
            mime = "text/css";
        } else if (asset.endsWith(".html")) {
            mime = "text/html";
        } else {
            mime = java.net.URLConnection.guessContentTypeFromName(asset);
        }
        try {
            return new WebResourceResponse(mime == null ? "application/octet-stream" : mime, "UTF-8",
                    200, "OK", Collections.emptyMap(), getAssets().open("web/" + asset));
        } catch (IOException ex) {
            Log.w("JianAiWebView", "Unable to open bundled asset: " + asset, ex);
            return emptyResponse(404, "Not Found");
        }
    }

    private static WebResourceResponse emptyResponse(int status, String reason) {
        return new WebResourceResponse("text/plain", "UTF-8", status, reason,
                Collections.emptyMap(), new ByteArrayInputStream(new byte[0]));
    }
}
