package com.easydopamine.rocklab;

import android.os.Bundle;
import android.webkit.JavascriptInterface;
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
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLParameters;

public class MainActivity extends BridgeActivity {
    private RewardedAdLoader rewardedLoader;
    private InterstitialAdLoader interstitialLoader;
    private boolean bridgeAttached = false;
    private boolean sdkReady = false;
    private boolean crashGuardInstalled = false;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        installYandexCrashGuard();
        super.onCreate(savedInstanceState);
        attachBridgeSafely();
    }

    @Override
    public void onStart() {
        super.onStart();
        attachBridgeSafely();
    }

    private void installYandexCrashGuard() {
        if (crashGuardInstalled) return;
        crashGuardInstalled = true;
        try {
            final Thread.UncaughtExceptionHandler previousHandler = Thread.getDefaultUncaughtExceptionHandler();
            Thread.setDefaultUncaughtExceptionHandler((thread, throwable) -> {
                String threadName = thread != null ? thread.getName() : "";
                String stack = android.util.Log.getStackTraceString(throwable);
                boolean isYandexTlsCrash =
                    threadName.contains("YandexAds")
                    || stack.contains("com.yandex.mobile.ads")
                    || stack.contains("com.monetization.ads")
                    || stack.contains("protocol TLSv1 is not supported");

                if (isYandexTlsCrash) {
                    android.util.Log.w("RockLabAds", "Suppressed Yandex SDK crash on thread " + threadName, throwable);
                    return;
                }
                if (previousHandler != null) {
                    previousHandler.uncaughtException(thread, throwable);
                }
            });
        } catch (Throwable ignored) {
        }
    }

    private void sanitizeTlsProtocols() {
        try {
            SSLContext context = SSLContext.getDefault();
            if (context != null) {
                SSLParameters params = context.getDefaultSSLParameters();
                String[] protocols = params.getProtocols();
                if (protocols != null && protocols.length > 0) {
                    List<String> filtered = new ArrayList<>();
                    for (String p : protocols) {
                        if (p != null && !p.equalsIgnoreCase("TLSv1") && !p.equalsIgnoreCase("SSLv3")) {
                            filtered.add(p);
                        }
                    }
                    if (!filtered.isEmpty()) {
                        params.setProtocols(filtered.toArray(new String[0]));
                    }
                }
            }
        } catch (Throwable ignored) {
        }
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

    private boolean ensureSdkInitialized() {
        if (sdkReady) return true;
        try {
            sanitizeTlsProtocols();
            MobileAds.initialize(getApplicationContext(), () -> {});
            rewardedLoader = new RewardedAdLoader(this);
            interstitialLoader = new InterstitialAdLoader(this);
            sdkReady = true;
            return true;
        } catch (Throwable t) {
            t.printStackTrace();
            return false;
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
            runOnUiThread(() -> {
                if (!ensureSdkInitialized() || rewardedLoader == null) {
                    notifyWeb("window.__onAndroidRewardedResult(false)");
                    return;
                }
                final boolean[] rewardedFlag = {false};
                try {
                    rewardedLoader.setAdLoadListener(new RewardedAdLoadListener() {
                        @Override
                        public void onAdLoaded(RewardedAd ad) {
                            ad.setAdEventListener(new RewardedAdEventListener() {
                                @Override
                                public void onAdShown() {}

                                @Override
                                public void onAdFailedToShow(AdError adError) {
                                    notifyWeb("window.__onAndroidRewardedResult(false)");
                                }

                                @Override
                                public void onAdDismissed() {
                                    notifyWeb("window.__onAndroidRewardedResult(" + rewardedFlag[0] + ")");
                                }

                                @Override
                                public void onAdClicked() {}

                                @Override
                                public void onAdImpression(ImpressionData impressionData) {}

                                @Override
                                public void onRewarded(Reward reward) {
                                    rewardedFlag[0] = true;
                                }
                            });
                            ad.show(MainActivity.this);
                        }

                        @Override
                        public void onAdFailedToLoad(AdRequestError adRequestError) {
                            notifyWeb("window.__onAndroidRewardedResult(false)");
                        }
                    });

                    AdRequestConfiguration config = new AdRequestConfiguration.Builder(adUnitId).build();
                    rewardedLoader.loadAd(config);
                } catch (Throwable t) {
                    t.printStackTrace();
                    notifyWeb("window.__onAndroidRewardedResult(false)");
                }
            });
        }

        @JavascriptInterface
        public void showInterstitial(String adUnitId) {
            runOnUiThread(() -> {
                if (!ensureSdkInitialized() || interstitialLoader == null) {
                    notifyWeb("window.__onAndroidInterstitialClosed()");
                    return;
                }
                try {
                    interstitialLoader.setAdLoadListener(new InterstitialAdLoadListener() {
                        @Override
                        public void onAdLoaded(InterstitialAd ad) {
                            ad.setAdEventListener(new InterstitialAdEventListener() {
                                @Override
                                public void onAdShown() {}

                                @Override
                                public void onAdFailedToShow(AdError adError) {
                                    notifyWeb("window.__onAndroidInterstitialClosed()");
                                }

                                @Override
                                public void onAdDismissed() {
                                    notifyWeb("window.__onAndroidInterstitialClosed()");
                                }

                                @Override
                                public void onAdClicked() {}

                                @Override
                                public void onAdImpression(ImpressionData impressionData) {}
                            });
                            ad.show(MainActivity.this);
                        }

                        @Override
                        public void onAdFailedToLoad(AdRequestError adRequestError) {
                            notifyWeb("window.__onAndroidInterstitialClosed()");
                        }
                    });

                    AdRequestConfiguration config = new AdRequestConfiguration.Builder(adUnitId).build();
                    interstitialLoader.loadAd(config);
                } catch (Throwable t) {
                    t.printStackTrace();
                    notifyWeb("window.__onAndroidInterstitialClosed()");
                }
            });
        }
    }
}
