package com.easydopamine.rocklab;

import android.os.Bundle;
import android.util.Log;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;

import com.getcapacitor.BridgeActivity;
import com.yandex.mobile.ads.common.AdError;
import com.yandex.mobile.ads.common.AdRequestConfiguration;
import com.yandex.mobile.ads.common.AdRequestError;
import com.yandex.mobile.ads.common.ImpressionData;
import com.yandex.mobile.ads.common.MobileAds;
import com.yandex.mobile.ads.interstitial.InterstitialAd;
import com.yandex.mobile.ads.interstitial.InterstitialAdEventListener;
import com.yandex.mobile.ads.interstitial.InterstitialAdLoadListener;
import com.yandex.mobile.ads.interstitial.InterstitialAdLoader;
import com.yandex.mobile.ads.rewarded.Reward;
import com.yandex.mobile.ads.rewarded.RewardedAd;
import com.yandex.mobile.ads.rewarded.RewardedAdEventListener;
import com.yandex.mobile.ads.rewarded.RewardedAdLoadListener;
import com.yandex.mobile.ads.rewarded.RewardedAdLoader;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLParameters;

public class MainActivity extends BridgeActivity {
    private static final String TAG = "RockLabAds";

    @Override
    public void onCreate(Bundle savedInstanceState) {
        installCrashGuard();
        cleanTls();
        super.onCreate(savedInstanceState);

        try {
            MobileAds.initialize(this, () -> Log.d(TAG, "Yandex SDK initialized"));
        } catch (Throwable t) {
            Log.w(TAG, "Yandex SDK initialization failed; continuing without ads", t);
        }

        try {
            if (getBridge() != null && getBridge().getWebView() != null) {
                WebView webView = getBridge().getWebView();
                webView.addJavascriptInterface(new AndroidBridge(), "AndroidBridge");
            } else {
                Log.w(TAG, "Capacitor WebView is not available; AndroidBridge was not registered");
            }
        } catch (Throwable t) {
            Log.w(TAG, "AndroidBridge registration failed", t);
        }
    }

    private void installCrashGuard() {
        try {
            Thread.UncaughtExceptionHandler previousHandler =
                Thread.getDefaultUncaughtExceptionHandler();

            Thread.setDefaultUncaughtExceptionHandler((thread, throwable) -> {
                String message = throwable != null && throwable.getMessage() != null
                    ? throwable.getMessage()
                    : "";
                String threadName = thread != null ? thread.getName() : "";
                String stack = throwable != null
                    ? Log.getStackTraceString(throwable)
                    : "";

                boolean isYandexTlsCrash =
                    message.contains("TLSv1")
                        || stack.contains("TLSv1")
                        || threadName.contains("YandexAds");

                if (isYandexTlsCrash) {
                    Log.w(TAG, "Suppressed Yandex SDK crash in thread " + threadName, throwable);
                    return;
                }

                if (previousHandler != null) {
                    previousHandler.uncaughtException(thread, throwable);
                }
            });
        } catch (Throwable t) {
            Log.w(TAG, "Crash guard could not be installed", t);
        }
    }

    private void cleanTls() {
        try {
            SSLParameters params = SSLContext.getDefault().getDefaultSSLParameters();
            String[] protocols = params.getProtocols();

            if (protocols != null) {
                List<String> filteredProtocols = new ArrayList<>();
                for (String protocol : protocols) {
                    if (protocol != null
                        && !protocol.equalsIgnoreCase("TLSv1")
                        && !protocol.equalsIgnoreCase("TLSv1.1")) {
                        filteredProtocols.add(protocol);
                    }
                }

                if (!filteredProtocols.isEmpty()) {
                    params.setProtocols(filteredProtocols.toArray(new String[0]));
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "TLS protocol cleanup skipped", e);
        }
    }

    private void evalJs(String code) {
        runOnUiThread(() -> {
            try {
                if (getBridge() != null && getBridge().getWebView() != null) {
                    getBridge().getWebView().evaluateJavascript(code, null);
                } else {
                    Log.w(TAG, "Cannot deliver ad callback: Capacitor WebView is unavailable");
                }
            } catch (Throwable t) {
                Log.w(TAG, "Failed to deliver ad callback to WebView", t);
            }
        });
    }

    private void notifyOnce(AtomicBoolean settled, String jsCall) {
        if (settled.compareAndSet(false, true)) {
            evalJs(jsCall);
        }
    }

    public class AndroidBridge {
        @JavascriptInterface
        public void showRewarded(String adUnitId) {
            final String unitId = adUnitId != null && !adUnitId.isEmpty()
                ? adUnitId
                : "R-M-20597854-1";
            final AtomicBoolean settled = new AtomicBoolean(false);
            final AtomicBoolean rewarded = new AtomicBoolean(false);

            runOnUiThread(() -> {
                try {
                    RewardedAdLoader loader = new RewardedAdLoader(MainActivity.this);
                    loader.setAdLoadListener(new RewardedAdLoadListener() {
                        @Override
                        public void onAdLoaded(RewardedAd ad) {
                            try {
                                ad.setAdEventListener(new RewardedAdEventListener() {
                                    @Override
                                    public void onAdShown() {}

                                    @Override
                                    public void onAdFailedToShow(AdError error) {
                                        notifyOnce(
                                            settled,
                                            "window.__onAndroidRewardedResult && "
                                                + "window.__onAndroidRewardedResult(false);"
                                        );
                                    }

                                    @Override
                                    public void onAdDismissed() {
                                        notifyOnce(
                                            settled,
                                            "window.__onAndroidRewardedResult && "
                                                + "window.__onAndroidRewardedResult("
                                                + rewarded.get()
                                                + ");"
                                        );
                                    }

                                    @Override
                                    public void onAdClicked() {}

                                    @Override
                                    public void onAdImpression(ImpressionData data) {}

                                    @Override
                                    public void onRewarded(Reward reward) {
                                        rewarded.set(true);
                                    }
                                });

                                ad.show(MainActivity.this);
                            } catch (Throwable t) {
                                Log.w(TAG, "Rewarded ad display failed", t);
                                notifyOnce(
                                    settled,
                                    "window.__onAndroidRewardedResult && "
                                        + "window.__onAndroidRewardedResult(false);"
                                );
                            }
                        }

                        @Override
                        public void onAdFailedToLoad(AdRequestError error) {
                            Log.w(
                                TAG,
                                "Rewarded ad load failed: "
                                    + (error != null ? error.getDescription() : "")
                            );
                            notifyOnce(
                                settled,
                                "window.__onAndroidRewardedResult && "
                                    + "window.__onAndroidRewardedResult(false);"
                            );
                        }
                    });

                    AdRequestConfiguration config =
                        new AdRequestConfiguration.Builder(unitId).build();
                    loader.loadAd(config);
                } catch (Throwable t) {
                    Log.w(TAG, "Rewarded ad request failed", t);
                    notifyOnce(
                        settled,
                        "window.__onAndroidRewardedResult && "
                            + "window.__onAndroidRewardedResult(false);"
                    );
                }
            });
        }

        @JavascriptInterface
        public void showInterstitial(String adUnitId) {
            final String unitId = adUnitId != null && !adUnitId.isEmpty()
                ? adUnitId
                : "R-M-20597854-2";
            final AtomicBoolean settled = new AtomicBoolean(false);

            runOnUiThread(() -> {
                try {
                    InterstitialAdLoader loader = new InterstitialAdLoader(MainActivity.this);
                    loader.setAdLoadListener(new InterstitialAdLoadListener() {
                        @Override
                        public void onAdLoaded(InterstitialAd ad) {
                            try {
                                ad.setAdEventListener(new InterstitialAdEventListener() {
                                    @Override
                                    public void onAdShown() {}

                                    @Override
                                    public void onAdFailedToShow(AdError error) {
                                        notifyOnce(
                                            settled,
                                            "window.__onAndroidInterstitialClosed && "
                                                + "window.__onAndroidInterstitialClosed();"
                                        );
                                    }

                                    @Override
                                    public void onAdDismissed() {
                                        notifyOnce(
                                            settled,
                                            "window.__onAndroidInterstitialClosed && "
                                                + "window.__onAndroidInterstitialClosed();"
                                        );
                                    }

                                    @Override
                                    public void onAdClicked() {}

                                    @Override
                                    public void onAdImpression(ImpressionData data) {}
                                });

                                ad.show(MainActivity.this);
                            } catch (Throwable t) {
                                Log.w(TAG, "Interstitial ad display failed", t);
                                notifyOnce(
                                    settled,
                                    "window.__onAndroidInterstitialClosed && "
                                        + "window.__onAndroidInterstitialClosed();"
                                );
                            }
                        }

                        @Override
                        public void onAdFailedToLoad(AdRequestError error) {
                            Log.w(
                                TAG,
                                "Interstitial ad load failed: "
                                    + (error != null ? error.getDescription() : "")
                            );
                            notifyOnce(
                                settled,
                                "window.__onAndroidInterstitialClosed && "
                                    + "window.__onAndroidInterstitialClosed();"
                            );
                        }
                    });

                    AdRequestConfiguration config =
                        new AdRequestConfiguration.Builder(unitId).build();
                    loader.loadAd(config);
                } catch (Throwable t) {
                    Log.w(TAG, "Interstitial ad request failed", t);
                    notifyOnce(
                        settled,
                        "window.__onAndroidInterstitialClosed && "
                            + "window.__onAndroidInterstitialClosed();"
                    );
                }
            });
        }
    }
}
