package com.easydopamine.rocklab;

import android.os.Bundle;
import android.webkit.JavascriptInterface;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    private boolean bridgeAttached = false;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        attachBridgeSafely();
    }

    @Override
    public void onStart() {
        super.onStart();
        attachBridgeSafely();
    }

    private void attachBridgeSafely() {
        try {
            if (!bridgeAttached && getBridge() != null && getBridge().getWebView() != null) {
                getBridge().getWebView().addJavascriptInterface(new AdBridge(), "AndroidBridge");
                bridgeAttached = true;
            }
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }

    private void notifyWeb(String jsCall) {
        runOnUiThread(() -> {
            try {
                if (getBridge() != null && getBridge().getWebView() != null) {
                    getBridge().getWebView().evaluateJavascript(jsCall, null);
                }
            } catch (Throwable t) {
                t.printStackTrace();
            }
        });
    }

    private class AdBridge {
        @JavascriptInterface
        public void showRewarded(String adUnitId) {
            notifyWeb("window.__onAndroidRewardedResult(false)");
        }

        @JavascriptInterface
        public void showInterstitial(String adUnitId) {
            notifyWeb("window.__onAndroidInterstitialClosed()");
        }
    }
}
