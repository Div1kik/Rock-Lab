package com.easydopamine.rocklab;

import android.os.Bundle;
import android.util.Log;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import com.getcapacitor.BridgeActivity;
import java.util.ArrayList;
import java.util.List;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLParameters;

public class MainActivity extends BridgeActivity {
    private static final String TAG = "RockLabAds";
    private boolean sdkInitialized = false;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        installCrashGuard();
        cleanTls();
        super.onCreate(savedInstanceState);

        if (getBridge() != null && getBridge().getWebView() != null) {
            WebView webView = getBridge().getWebView();
            webView.addJavascriptInterface(new AndroidBridge(), "AndroidBridge");
        }

        sdkInitialized = true;
    }

    private void installCrashGuard() {
        Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            String msg = e != null && e.getMessage() != null ? e.getMessage() : "";
            String tName = t != null ? t.getName() : "";
            if (msg.contains("TLSv1") || tName.contains("YandexAds")) {
                Log.w(TAG, "Suppressed SDK crash in " + tName, e);
                return;
            }
            if (prev != null) prev.uncaughtException(t, e);
        });
    }

    private void cleanTls() {
        try {
            SSLParameters params = SSLContext.getDefault().getDefaultSSLParameters();
            String[] protocols = params.getProtocols();
            if (protocols != null) {
                List<String> list = new ArrayList<>();
                for (String p : protocols) {
                    if (p != null && !p.equalsIgnoreCase("TLSv1") && !p.equalsIgnoreCase("TLSv1.1")) {
                        list.add(p);
                    }
                }
                if (!list.isEmpty()) params.setProtocols(list.toArray(new String[0]));
            }
        } catch (Exception ex) {
            Log.w(TAG, "TLS clean skipped", ex);
        }
    }

    protected void evalJs(final String code) {
        runOnUiThread(() -> {
            if (getBridge() != null && getBridge().getWebView() != null) {
                getBridge().getWebView().evaluateJavascript(code, null);
            }
        });
    }
    package com.easydopamine.rocklab;

import android.os.Bundle;
import android.util.Log;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import com.getcapacitor.BridgeActivity;
import java.util.ArrayList;
import java.util.List;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLParameters;

public class MainActivity extends BridgeActivity {
    private static final String TAG = "RockLabAds";
    private boolean sdkInitialized = false;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        installCrashGuard();
        cleanTls();
        super.onCreate(savedInstanceState);

        if (getBridge() != null && getBridge().getWebView() != null) {
            WebView webView = getBridge().getWebView();
            webView.addJavascriptInterface(new AndroidBridge(), "AndroidBridge");
        }

        sdkInitialized = true;
    }

    private void installCrashGuard() {
        Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            String msg = e != null && e.getMessage() != null ? e.getMessage() : "";
            String tName = t != null ? t.getName() : "";
            if (msg.contains("TLSv1") || tName.contains("YandexAds")) {
                Log.w(TAG, "Suppressed SDK crash in " + tName, e);
                return;
            }
            if (prev != null) prev.uncaughtException(t, e);
        });
    }

    private void cleanTls() {
        try {
            SSLParameters params = SSLContext.getDefault().getDefaultSSLParameters();
            String[] protocols = params.getProtocols();
            if (protocols != null) {
                List<String> list = new ArrayList<>();
                for (String p : protocols) {
                    if (p != null && !p.equalsIgnoreCase("TLSv1") && !p.equalsIgnoreCase("TLSv1.1")) {
                        list.add(p);
                    }
                }
                if (!list.isEmpty()) params.setProtocols(list.toArray(new String[0]));
            }
        } catch (Exception ex) {
            Log.w(TAG, "TLS clean skipped", ex);
        }
    }

    protected void evalJs(final String code) {
        runOnUiThread(() -> {
            if (getBridge() != null && getBridge().getWebView() != null) {
                getBridge().getWebView().evaluateJavascript(code, null);
            }
        });
    }
    public class AndroidBridge {
        @JavascriptInterface
        public void showRewarded(String adUnitId) {
            final String unitId = (adUnitId != null && !adUnitId.isEmpty())
                ? adUnitId : "R-M-20597854-1";
            runOnUiThread(() -> {
                try {
                    com.yandex.mobile.ads.rewarded.RewardedAdLoader loader =
                        new com.yandex.mobile.ads.rewarded.RewardedAdLoader(MainActivity.this);
                    loader.setAdLoadListener(new com.yandex.mobile.ads.rewarded.RewardedAdLoadListener() {
                        @Override
                        public void onAdLoaded(com.yandex.mobile.ads.rewarded.RewardedAd ad) {
                            ad.setAdEventListener(new com.yandex.mobile.ads.rewarded.RewardedAdEventListener() {
                                private boolean granted = false;

                                @Override
                                public void onAdShown() {}

                                @Override
                                public void onAdFailedToShow(com.yandex.mobile.ads.common.AdError err) {
                                    evalJs("window.__onAndroidRewardedResult && window.__onAndroidRewardedResult(false);");
                                }

                                @Override
                                public void onAdDismissed() {
                                    evalJs("window.__onAndroidRewardedResult && window.__onAndroidRewardedResult(" + granted + ");");
                                }

                                @Override
                                public void onAdClicked() {}

                                @Override
                                public void onImpression(com.yandex.mobile.ads.common.ImpressionData data) {}

                                public void onRewarded(com.yandex.mobile.ads.rewarded.Reward reward) {
                                    granted = true;
                                }
                            });
                            ad.show(MainActivity.this);
                        }

                        @Override
                        public void onAdFailedToLoad(com.yandex.mobile.ads.common.AdRequestError err) {
                            Log.w(TAG, "Rewarded load failed: " + (err != null ? err.getDescription() : ""));
                            evalJs("window.__onAndroidRewardedResult && window.__onAndroidRewardedResult(false);");
                        }
                    });

                    com.yandex.mobile.ads.common.AdRequestConfiguration cfg =
                        new com.yandex.mobile.ads.common.AdRequestConfiguration.Builder(unitId).build();
                    loader.loadAd(cfg);
                } catch (Throwable t) {
                    Log.w(TAG, "Rewarded error", t);
                    evalJs("window.__onAndroidRewardedResult && window.__onAndroidRewardedResult(false);");
                }
            });
        }

        @JavascriptInterface
        public void showInterstitial(String adUnitId) {
            final String unitId = (adUnitId != null && !adUnitId.isEmpty())
                ? adUnitId : "R-M-20597854-2";
            runOnUiThread(() -> {
                try {
                    com.yandex.mobile.ads.interstitial.InterstitialAdLoader loader =
                        new com.yandex.mobile.ads.interstitial.InterstitialAdLoader(MainActivity.this);
                    loader.setAdLoadListener(new com.yandex.mobile.ads.interstitial.InterstitialAdLoadListener() {
                        @Override
                        public void onAdLoaded(com.yandex.mobile.ads.interstitial.InterstitialAd ad) {
                            ad.setAdEventListener(new com.yandex.mobile.ads.interstitial.InterstitialAdEventListener() {
                                @Override
                                public void onAdShown() {}

                                @Override
                                public void onAdFailedToShow(com.yandex.mobile.ads.common.AdError err) {
                                    evalJs("window.__onAndroidInterstitialClosed && window.__onAndroidInterstitialClosed();");
                                }

                                @Override
                                public void onAdDismissed() {
                                    evalJs("window.__onAndroidInterstitialClosed && window.__onAndroidInterstitialClosed();");
                                }

                                @Override
                                public void onAdClicked() {}

                                @Override
                                public void onImpression(com.yandex.mobile.ads.common.ImpressionData data) {}
                            });
                            ad.show(MainActivity.this);
                        }

                        @Override
                        public void onAdFailedToLoad(com.yandex.mobile.ads.common.AdRequestError err) {
                            Log.w(TAG, "Interstitial load failed: " + (err != null ? err.getDescription() : ""));
                            evalJs("window.__onAndroidInterstitialClosed && window.__onAndroidInterstitialClosed();");
                        }
                    });

                    com.yandex.mobile.ads.common.AdRequestConfiguration cfg =
                        new com.yandex.mobile.ads.common.AdRequestConfiguration.Builder(unitId).build();
                    loader.loadAd(cfg);
                } catch (Throwable t) {
                    Log.w(TAG, "Interstitial error", t);
                    evalJs("window.__onAndroidInterstitialClosed && window.__onAndroidInterstitialClosed();");
                }
            });
        }
    }
}
}
