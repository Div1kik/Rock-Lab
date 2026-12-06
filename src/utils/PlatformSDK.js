import { Storage } from './Storage.js';

const CLOUD_CONFIG = {
  url: 'https://oybvcejgsooezgdcidnc.supabase.co',
  anonKey: 'eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6Im95YnZjZWpnc29vZXpnZGNpZG5jIiwicm9sZSI6ImFub24iLCJpYXQiOjE3OTY1MjUwNDIsImV4cCI6MjExMjEwMTA0Mn0.AnVk16GR8ypeIXIfPQw4D3zvtJe-jhz3T86gbaqqPOU'
};

const SEED_LABS = [
  {
    playerId: 'seed_norilsk_01',
    name: 'ТаймырГеоТест',
    score: 1480,
    reputation: 46,
    labLevel: 5,
    completedMegas: 4,
    snapshot: {
      labLevel: 5,
      theme: 'arctic',
      skin: 'arctic',
      decor: ['geomap', 'cooler', 'plants', 'robo_rover', 'robo_dog'],
      rnd: ['rnd_gold_press', 'rnd_iso_center', 'branch_norilsk', 'branch_ural'],
      completedMegas: ['mega_bridge', 'mega_metro', 'mega_tower', 'mega_dam'],
      displayedGems: ['diamond_kimberlite', 'native_gold', 'pyrite', 'quartz'],
      staffCount: 3
    }
  },
  {
    playerId: 'seed_ural_02',
    name: 'УралСкалаЛаб',
    score: 1120,
    reputation: 34,
    labLevel: 4,
    completedMegas: 2,
    snapshot: {
      labLevel: 4,
      theme: 'loft',
      skin: 'miner',
      decor: ['geomap', 'plants', 'archive_desk', 'robo_arm'],
      rnd: ['rnd_iso_center', 'branch_ural'],
      completedMegas: ['mega_bridge', 'mega_metro'],
      displayedGems: ['malachite', 'amethyst', 'agate', 'calcite'],
      staffCount: 2
    }
  },
  {
    playerId: 'seed_krasnodar_03',
    name: 'ЮгИнжГрунт',
    score: 790,
    reputation: 24,
    labLevel: 3,
    completedMegas: 1,
    snapshot: {
      labLevel: 3,
      theme: 'default',
      skin: 'default',
      decor: ['plants', 'lounge_sofa'],
      rnd: ['branch_norilsk'],
      completedMegas: ['mega_bridge'],
      displayedGems: ['ammonite', 'quartz', 'calcite'],
      staffCount: 1
    }
  },
  {
    playerId: 'seed_volga_04',
    name: 'ВолгаКернСервис',
    score: 490,
    reputation: 16,
    labLevel: 2,
    completedMegas: 0,
    snapshot: {
      labLevel: 2,
      theme: 'default',
      skin: 'default',
      decor: ['cooler'],
      rnd: [],
      completedMegas: [],
      displayedGems: ['calcite', 'pyrite'],
      staffCount: 0
    }
  },
  {
    playerId: 'seed_baikal_05',
    name: 'БайкалГеотех',
    score: 260,
    reputation: 12,
    labLevel: 1,
    completedMegas: 0,
    snapshot: {
      labLevel: 1,
      theme: 'default',
      skin: 'default',
      decor: [],
      rnd: [],
      completedMegas: [],
      displayedGems: ['calcite'],
      staffCount: 0
    }
  }
];

const AD_IDS = {
  rewarded: 'R-M-20597854-1',
  interstitial: 'R-M-20597854-2'
};

const REWARDED_TIMEOUT_MS = 30000;
const INTERSTITIAL_TIMEOUT_MS = 10000;

class PlatformSDKService {
  constructor() {
    this.platform = 'web';
    this.playerName = 'Инженер';
    this.contractsSinceAd = 0;
    this.lastInterstitialTime = 0;
    this.interstitialMinContracts = 4;
    this.interstitialCooldownMs = 270000;
    this._rewardedCallback = null;
    this._interstitialCallback = null;
    this._rewardedTimer = null;
    this._interstitialTimer = null;
  }

  _clearRewardedTimer() {
    if (this._rewardedTimer) {
      clearTimeout(this._rewardedTimer);
      this._rewardedTimer = null;
    }
  }

  _clearInterstitialTimer() {
    if (this._interstitialTimer) {
      clearTimeout(this._interstitialTimer);
      this._interstitialTimer = null;
    }
  }

  _getAndroidBridge() {
    return window.AndroidBridge || window.androidBridge || null;
  }

  init() {
    this.playerName = Storage.getPlayerName();
    if (window.Capacitor && typeof window.Capacitor.getPlatform === 'function') {
      const capPlat = window.Capacitor.getPlatform();
      if (capPlat === 'android' || capPlat === 'ios') {
        this.platform = capPlat;
      }
    } else if (/android/i.test(navigator.userAgent || '')) {
      this.platform = 'android';
    }

    window.__onAndroidRewardedResult = (rewarded) => {
      this._clearRewardedTimer();
      const cb = this._rewardedCallback;
      this._rewardedCallback = null;
      if (typeof cb === 'function') {
        cb(Boolean(rewarded));
      }
    };

    window.__onAndroidInterstitialClosed = () => {
      this._clearInterstitialTimer();
      const cb = this._interstitialCallback;
      this._interstitialCallback = null;
      if (typeof cb === 'function') {
        cb();
      }
    };
  }

  getAdIds() {
    return { ...AD_IDS };
  }

  isTutorialInProgress() {
    try {
      const raw = localStorage.getItem('rocklab_save_v1');
      if (!raw) return false;
      const parsed = JSON.parse(raw);
      return Boolean(parsed && parsed.tutorialActive);
    } catch (_e) {
      return false;
    }
  }

  showRewarded(onRewarded, onSkippedOrFailed) {
    let settled = false;
    const finish = (granted) => {
      if (settled) return;
      settled = true;
      this._clearRewardedTimer();
      this._rewardedCallback = null;
      if (granted) {
        if (typeof onRewarded === 'function') onRewarded();
      } else if (typeof onSkippedOrFailed === 'function') {
        onSkippedOrFailed();
      }
    };

    const bridge = this._getAndroidBridge();
    const hasNativeRewarded = Boolean(bridge && typeof bridge.showRewarded === 'function');

    if ((this.platform === 'android' || hasNativeRewarded) && hasNativeRewarded) {
      this._rewardedCallback = (granted) => finish(granted);
      this._rewardedTimer = setTimeout(() => {
        finish(false);
      }, REWARDED_TIMEOUT_MS);

      try {
        bridge.showRewarded(AD_IDS.rewarded);
        return;
      } catch (_err) {
        this._clearRewardedTimer();
        this._rewardedCallback = null;
      }
    }

    this.showSimulatedAdModal('Реклама за вознаграждение', () => finish(true));
  }

  showInterstitial(onClosed) {
    let settled = false;
    const done = () => {
      if (settled) return;
      settled = true;
      this._clearInterstitialTimer();
      this._interstitialCallback = null;
      this.lastInterstitialTime = Date.now();
      this.contractsSinceAd = 0;
      if (typeof onClosed === 'function') onClosed();
    };

    const bridge = this._getAndroidBridge();
    const hasNativeInterstitial = Boolean(bridge && typeof bridge.showInterstitial === 'function');

    if ((this.platform === 'android' || hasNativeInterstitial) && hasNativeInterstitial) {
      this._interstitialCallback = done;
      this._interstitialTimer = setTimeout(() => {
        done();
      }, INTERSTITIAL_TIMEOUT_MS);

      try {
        bridge.showInterstitial(AD_IDS.interstitial);
        return;
      } catch (_err) {
        this._clearInterstitialTimer();
        this._interstitialCallback = null;
      }
    }

    this.showSimulatedAdModal('Межстраничный блок', done);
  }

  onContractFinished() {
    this.contractsSinceAd += 1;
    if (this.isTutorialInProgress()) return;

    const now = Date.now();
    const cooldownPassed = now - this.lastInterstitialTime >= this.interstitialCooldownMs;
    const enoughContracts = this.contractsSinceAd >= this.interstitialMinContracts;

    if (enoughContracts && cooldownPassed) {
      this.showInterstitial();
    }
  }

  showSimulatedAdModal(label, onDone) {
    let secondsLeft = 3;
    const overlay = document.createElement('div');
    overlay.style.cssText = [
      'position:fixed',
      'inset:0',
      'z-index:99999',
      'background:rgba(9,13,22,0.94)',
      'display:flex',
      'flex-direction:column',
      'align-items:center',
      'justify-content:center',
      'color:#f8fafc',
      'font-family:"Rubik",sans-serif',
      'text-align:center',
      'padding:24px'
    ].join(';');

    const badge = document.createElement('div');
    badge.textContent = 'EASY DOPAMINE · РСЯ';
    badge.style.cssText = 'font-size:11px;letter-spacing:2px;color:#38bdf8;margin-bottom:10px;font-weight:700;';

    const title = document.createElement('div');
    title.textContent = label;
    title.style.cssText = 'font-size:20px;font-weight:700;color:#facc15;margin-bottom:8px;';

    const timerTxt = document.createElement('div');
    timerTxt.textContent = `Награда будет начислена через ${secondsLeft} сек...`;
    timerTxt.style.cssText = 'font-size:14px;color:#cbd5e1;margin-bottom:20px;';

    const skipBtn = document.createElement('button');
    skipBtn.textContent = 'ЗАБРАТЬ НАГРАДУ';
    skipBtn.disabled = true;
    skipBtn.style.cssText = [
      'padding:11px 22px',
      'border:none',
      'border-radius:10px',
      'font-size:14px',
      'font-weight:700',
      'background:#475569',
      'color:#94a3b8',
      'cursor:not-allowed'
    ].join(';');

    let finished = false;
    const completeOnce = () => {
      if (finished) return;
      finished = true;
      clearInterval(iv);
      if (overlay.parentNode) overlay.parentNode.removeChild(overlay);
      if (typeof onDone === 'function') onDone();
    };

    skipBtn.addEventListener('click', completeOnce);
    overlay.appendChild(badge);
    overlay.appendChild(title);
    overlay.appendChild(timerTxt);
    overlay.appendChild(skipBtn);
    document.body.appendChild(overlay);

    const iv = setInterval(() => {
      secondsLeft -= 1;
      if (secondsLeft > 0) {
        timerTxt.textContent = `Награда будет начислена через ${secondsLeft} сек...`;
      } else {
        clearInterval(iv);
        timerTxt.textContent = 'Просмотр засчитан!';
        skipBtn.disabled = false;
        skipBtn.style.background = '#22c55e';
        skipBtn.style.color = '#0f172a';
        skipBtn.style.cursor = 'pointer';
      }
    }, 1000);
  }

  isCloudEnabled() {
    return Boolean(
      CLOUD_CONFIG.url &&
      CLOUD_CONFIG.anonKey &&
      !CLOUD_CONFIG.url.includes('YOUR-PROJECT')
    );
  }

  async submitLabProfile(profile) {
    if (!this.isCloudEnabled() || !profile || !profile.playerId) return false;
    try {
      const endpoint = `${CLOUD_CONFIG.url}/rest/v1/rocklab_leaderboard?on_conflict=player_id`;
      const payload = {
        player_id: profile.playerId,
        name: profile.name,
        score: profile.score,
        reputation: profile.reputation,
        lab_level: profile.labLevel,
        completed_megas: profile.completedMegas,
        snapshot: profile.snapshot || {},
        updated_at: new Date().toISOString()
      };

      const res = await fetch(endpoint, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'apikey': CLOUD_CONFIG.anonKey,
          'Authorization': `Bearer ${CLOUD_CONFIG.anonKey}`,
          'Prefer': 'resolution=merge-duplicates,return=minimal'
        },
        body: JSON.stringify(payload)
      });
      return res.ok;
    } catch (_err) {
      return false;
    }
  }

  async fetchLeaderboard(myProfile) {
    const merged = new Map();

    SEED_LABS.forEach((item) => {
      merged.set(item.playerId, { ...item, isSelf: false });
    });

    if (this.isCloudEnabled()) {
      try {
        const endpoint = `${CLOUD_CONFIG.url}/rest/v1/rocklab_leaderboard?select=player_id,name,score,reputation,lab_level,completed_megas,snapshot&order=score.desc&limit=50`;
        const res = await fetch(endpoint, {
          headers: {
            'apikey': CLOUD_CONFIG.anonKey,
            'Authorization': `Bearer ${CLOUD_CONFIG.anonKey}`
          }
        });

        if (res.ok) {
          const rows = await res.json();
          if (Array.isArray(rows)) {
            rows.forEach((r) => {
              if (!r.player_id) return;
              merged.set(r.player_id, {
                playerId: r.player_id,
                name: r.name || 'Лаборатория',
                score: Number(r.score) || 0,
                reputation: Number(r.reputation) || 10,
                labLevel: Number(r.lab_level) || 1,
                completedMegas: Number(r.completed_megas) || 0,
                snapshot: r.snapshot || {},
                isSelf: myProfile ? r.player_id === myProfile.playerId : false
              });
            });
          }
        }
      } catch (_err) {
        // При отсутствии сети остаётся локальный список и текущий игрок
      }
    }

    if (myProfile && myProfile.playerId) {
      merged.set(myProfile.playerId, {
        ...myProfile,
        isSelf: true
      });
    }

    return Array.from(merged.values()).sort((a, b) => (b.score || 0) - (a.score || 0));
  }
}

export const PlatformSDK = new PlatformSDKService();
