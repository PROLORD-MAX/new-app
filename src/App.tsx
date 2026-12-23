import { useEffect, useState } from 'react';
import {
  BellPlus,
  Bug,
  Download,
  Globe,
  Monitor,
  Moon,
  Sun,
  Terminal,
} from 'lucide-react';
import { ANDROID_PROJECT_FILES } from './data/androidFiles';
import {
  DeviceSchedule,
  INITIAL_BLOCKED_URLS,
  INITIAL_DEVICES,
  INITIAL_NICKNAMES,
  INITIAL_PROFILES,
  INITIAL_SCHEDULES,
  INITIAL_WIFI_SETTINGS,
  IspId,
  ROUTER_MODELS,
  RouterModelId,
  SavedRouterProfile,
  SimFaultMode,
  SimulatedDevice,
  SimulatedHttpLog,
  SpeedTestResult,
  ThemeMode,
  TrafficSample,
  WifiSettings,
  buildBlockActionTrace,
  buildDevicePollTrace,
  buildLoginTrace,
  buildSystemActionTrace,
  getTelemetryForModel,
  isPrivateIpv4,
} from './data/routerSimulator';
import { Lang, TRANSLATIONS } from './i18n/translations';
import { triggerZipDownload } from './utils/zipBuilder';
import { MobileRouterGuardApp } from './components/MobileRouterGuardApp';
import { AndroidProjectExplorer } from './components/AndroidProjectExplorer';
import { DriverArchitectureGuide } from './components/DriverArchitectureGuide';

type WorkspaceView = 'interactive' | 'project' | 'guide';

const LS_NICKNAMES_KEY = 'router_guard_nicknames_v2';
const LS_SCHEDULES_KEY = 'router_guard_schedules_v2';
const LS_PREFS_KEY = 'router_guard_prefs_v2';
const LS_URLS_KEY = 'router_guard_urls_v2';

export default function App() {
  const [lang, setLang] = useState<Lang>('ar');
  const [themeMode, setThemeMode] = useState<ThemeMode>('LIGHT');
  const [view, setView] = useState<WorkspaceView>('interactive');

  // Router session & credentials state (ZLT S50 Etisalat default; password NEVER hardcoded)
  const [routerIp, setRouterIp] = useState('192.168.0.1');
  const [model, setModel] = useState<RouterModelId>('ZLT_S50');
  const [isp, setIsp] = useState<IspId>('Etisalat');
  const [username, setUsername] = useState('admin');
  const [password, setPassword] = useState('');
  const [rememberMe, setRememberMe] = useState(true);
  const [savedProfiles] = useState<SavedRouterProfile[]>(INITIAL_PROFILES);

  // Simulator runtime states
  const [faultMode, setFaultMode] = useState<SimFaultMode>('normal');
  const [isLoggedIn, setIsLoggedIn] = useState(false);
  const [isAuthenticating, setIsAuthenticating] = useState(false);
  const [errorBanner, setErrorBanner] = useState<string | null>(null);
  const [infoBanner, setInfoBanner] = useState<string | null>(null);
  const [devices, setDevices] = useState<SimulatedDevice[]>(INITIAL_DEVICES);
  const [busyMac, setBusyMac] = useState<string | null>(null);
  const [isRefreshing, setIsRefreshing] = useState(false);
  const [secondsToRefresh, setSecondsToRefresh] = useState(30);
  const [showDebugLog, setShowDebugLog] = useState(false);
  const [httpLogs, setHttpLogs] = useState<SimulatedHttpLog[]>([]);

  // V2 Dashboard, Traffic, Speed Test, Wi-Fi, Alerts, URL Filter
  const [wifiSettings, setWifiSettings] = useState<WifiSettings>(INITIAL_WIFI_SETTINGS);
  const [trafficPaused, setTrafficPaused] = useState(false);
  const [trafficSamples, setTrafficSamples] = useState<TrafficSample[]>([
    { timestamp: 1, downKbps: 18.2, upKbps: 5.4 },
    { timestamp: 2, downKbps: 34.6, upKbps: 9.1 },
    { timestamp: 3, downKbps: 26.8, upKbps: 7.5 },
    { timestamp: 4, downKbps: 51.2, upKbps: 14.3 },
    { timestamp: 5, downKbps: 42.9, upKbps: 11.8 },
    { timestamp: 6, downKbps: 63.4, upKbps: 16.2 },
    { timestamp: 7, downKbps: 48.7, upKbps: 12.6 },
  ]);
  const [speedTestResult, setSpeedTestResult] = useState<SpeedTestResult | null>(null);
  const [isTestingSpeed, setIsTestingSpeed] = useState(false);
  const [speedTestLiveMbps, setSpeedTestLiveMbps] = useState(0);
  const [newDeviceAlertsEnabled, setNewDeviceAlertsEnabled] = useState(true);
  const [newDeviceAlert, setNewDeviceAlert] = useState<SimulatedDevice | null>(null);

  const [nicknames, setNicknames] = useState<Record<string, string>>(() => {
    try {
      const raw = localStorage.getItem(LS_NICKNAMES_KEY);
      return raw ? JSON.parse(raw) : INITIAL_NICKNAMES;
    } catch {
      return INITIAL_NICKNAMES;
    }
  });

  const [schedules, setSchedules] = useState<DeviceSchedule[]>(() => {
    try {
      const raw = localStorage.getItem(LS_SCHEDULES_KEY);
      return raw ? JSON.parse(raw) : INITIAL_SCHEDULES;
    } catch {
      return INITIAL_SCHEDULES;
    }
  });

  const [blockedUrls, setBlockedUrls] = useState<string[]>(() => {
    try {
      const raw = localStorage.getItem(LS_URLS_KEY);
      return raw ? JSON.parse(raw) : INITIAL_BLOCKED_URLS;
    } catch {
      return INITIAL_BLOCKED_URLS;
    }
  });

  const t = TRANSLATIONS[lang];
  const telemetry = getTelemetryForModel(model);

  // Sync HTML lang & RTL/LTR dir
  useEffect(() => {
    document.documentElement.lang = lang;
    document.documentElement.dir = lang === 'ar' ? 'rtl' : 'ltr';
  }, [lang]);

  // Sync ThemeMode (SYSTEM / LIGHT / DARK)
  useEffect(() => {
    const applyTheme = () => {
      const prefersDark =
        typeof window !== 'undefined' &&
        window.matchMedia('(prefers-color-scheme: dark)').matches;
      const shouldBeDark = themeMode === 'DARK' || (themeMode === 'SYSTEM' && prefersDark);
      document.documentElement.classList.toggle('dark', shouldBeDark);
    };
    applyTheme();
    const mq = window.matchMedia('(prefers-color-scheme: dark)');
    mq.addEventListener?.('change', applyTheme);
    return () => mq.removeEventListener?.('change', applyTheme);
  }, [themeMode]);

  // Local persistence
  useEffect(() => {
    try {
      localStorage.setItem(LS_NICKNAMES_KEY, JSON.stringify(nicknames));
      localStorage.setItem(LS_SCHEDULES_KEY, JSON.stringify(schedules));
      localStorage.setItem(LS_URLS_KEY, JSON.stringify(blockedUrls));
    } catch {
      // ignore storage quota errors
    }
  }, [nicknames, schedules, blockedUrls]);

  useEffect(() => {
    try {
      const raw = localStorage.getItem(LS_PREFS_KEY);
      if (raw) {
        const parsed = JSON.parse(raw);
        if (parsed.routerIp) setRouterIp(parsed.routerIp);
        if (parsed.username) setUsername(parsed.username);
        if (parsed.model) setModel(parsed.model);
      }
    } catch {
      // ignore
    }
  }, []);

  // Live traffic sparkline ticks every 3s while logged in
  useEffect(() => {
    if (!isLoggedIn || trafficPaused) return;
    const timer = window.setInterval(() => {
      setTrafficSamples((prev) => {
        const last = prev[prev.length - 1] ?? { downKbps: 35, upKbps: 10 };
        const nextDown = Math.max(8, Math.min(180, last.downKbps + (Math.random() - 0.48) * 24));
        const nextUp = Math.max(3, Math.min(60, last.upKbps + (Math.random() - 0.5) * 8));
        return [...prev.slice(-11), { timestamp: Date.now(), downKbps: nextDown, upKbps: nextUp }];
      });
    }, 3000);
    return () => window.clearInterval(timer);
  }, [isLoggedIn, trafficPaused]);

  // 30-second auto-refresh loop when logged in
  useEffect(() => {
    if (!isLoggedIn) return;
    const interval = window.setInterval(() => {
      setSecondsToRefresh((prev) => {
        if (prev <= 1) {
          const pollLogs = buildDevicePollTrace(model, routerIp, devices);
          setHttpLogs((curr) => [...pollLogs, ...curr].slice(0, 60));
          return 30;
        }
        return prev - 1;
      });
    }, 1000);
    return () => window.clearInterval(interval);
  }, [isLoggedIn, model, routerIp, devices]);

  const prependLogs = (entries: SimulatedHttpLog[]) => {
    setHttpLogs((curr) => [...entries, ...curr].slice(0, 80));
  };

  const handleLogin = () => {
    setErrorBanner(null);
    setInfoBanner(null);

    if (!isPrivateIpv4(routerIp)) {
      setErrorBanner(t.errNonPrivateIp);
      return;
    }
    if (!password.trim()) {
      setErrorBanner(t.errEmptyPassword);
      return;
    }

    setIsAuthenticating(true);
    window.setTimeout(() => {
      setIsAuthenticating(false);

      if (faultMode === 'wrong_password') {
        prependLogs(buildLoginTrace(model, routerIp, username, 'wrong_password'));
        setErrorBanner(t.errWrongPassword);
        return;
      }
      if (faultMode === 'unreachable') {
        prependLogs(buildLoginTrace(model, routerIp, username, 'unreachable'));
        setErrorBanner(t.errUnreachable);
        return;
      }
      if (faultMode === 'session_active') {
        prependLogs(buildLoginTrace(model, routerIp, username, 'session_active'));
        setErrorBanner(t.errSessionActive);
        return;
      }

      const loginTrace = buildLoginTrace(model, routerIp, username, 'ok');
      const pollTrace = buildDevicePollTrace(model, routerIp, devices);
      prependLogs([...pollTrace, ...loginTrace]);

      if (rememberMe) {
        try {
          localStorage.setItem(LS_PREFS_KEY, JSON.stringify({ routerIp, username, model }));
        } catch {
          // ignore
        }
      }

      setIsLoggedIn(true);
      setSecondsToRefresh(30);
    }, 300);
  };

  const handleSelectProfile = (prof: SavedRouterProfile) => {
    setRouterIp(prof.routerIp);
    setModel(prof.model);
    setIsp(prof.isp);
    setUsername(prof.username);
    setErrorBanner(null);
    setInfoBanner(null);
    if (isLoggedIn) {
      const loginTrace = buildLoginTrace(prof.model, prof.routerIp, prof.username, 'ok');
      const pollTrace = buildDevicePollTrace(prof.model, prof.routerIp, devices);
      prependLogs([...pollTrace, ...loginTrace]);
      setInfoBanner(`${prof.label} (${prof.routerIp})`);
    }
  };

  const handleLogout = () => {
    setIsLoggedIn(false);
    setErrorBanner(null);
    setInfoBanner(null);
  };

  const handleRefresh = () => {
    if (!isLoggedIn) return;
    setIsRefreshing(true);
    setErrorBanner(null);
    setInfoBanner(null);

    window.setTimeout(() => {
      setIsRefreshing(false);
      if (faultMode === 'unreachable') {
        prependLogs(buildLoginTrace(model, routerIp, username, 'unreachable'));
        setErrorBanner(t.errUnreachable);
        return;
      }
      if (faultMode === 'session_expired') {
        const reloginTrace = buildLoginTrace(model, routerIp, username, 'ok');
        const pollTrace = buildDevicePollTrace(model, routerIp, devices);
        prependLogs([...pollTrace, ...reloginTrace]);
        setInfoBanner(t.errSessionRelogged);
        setFaultMode('normal');
      } else {
        prependLogs(buildDevicePollTrace(model, routerIp, devices));
      }
      setSecondsToRefresh(30);
    }, 260);
  };

  const handleToggleBlock = (mac: string, shouldBlock: boolean) => {
    const target = devices.find((d) => d.mac === mac);
    if (!target || (target.isThisDevice && shouldBlock)) return;

    setBusyMac(mac);
    setErrorBanner(null);
    setInfoBanner(null);

    window.setTimeout(() => {
      setBusyMac(null);

      if (faultMode === 'whitelist_guard' && shouldBlock) {
        prependLogs(buildBlockActionTrace(model, routerIp, mac, 'block', true));
        setErrorBanner(t.errWhitelistGuard);
        return;
      }
      if (faultMode === 'unreachable') {
        prependLogs(buildLoginTrace(model, routerIp, username, 'unreachable'));
        setErrorBanner(t.errUnreachable);
        return;
      }

      const actionLogs = buildBlockActionTrace(
        model,
        routerIp,
        mac,
        shouldBlock ? 'block' : 'unblock',
        false
      );

      if (faultMode === 'session_expired') {
        const relogin = buildLoginTrace(model, routerIp, username, 'ok');
        prependLogs([...actionLogs, ...relogin]);
        setInfoBanner(t.errSessionRelogged);
        setFaultMode('normal');
      } else {
        prependLogs(actionLogs);
      }

      setDevices((prev) =>
        prev.map((d) => (d.mac === mac ? { ...d, isBlocked: shouldBlock } : d))
      );
    }, 320);
  };

  const handleRunSpeedTest = () => {
    if (isTestingSpeed) return;
    setIsTestingSpeed(true);
    setSpeedTestLiveMbps(0);

    const targetDown = Math.round((telemetry.lineDownMbps * (0.86 + Math.random() * 0.1)) * 10) / 10;
    const targetUp = Math.round((telemetry.lineUpMbps * (0.82 + Math.random() * 0.12)) * 10) / 10;
    const targetPing = Math.round(11 + Math.random() * 14);

    let step = 0;
    const timer = window.setInterval(() => {
      step += 1;
      const ratio = Math.min(1, step / 10);
      setSpeedTestLiveMbps(Math.round(targetDown * ratio * 10) / 10);
      if (step >= 10) {
        window.clearInterval(timer);
        setIsTestingSpeed(false);
        setSpeedTestResult({
          downloadMbps: targetDown,
          uploadMbps: targetUp,
          pingMs: targetPing,
          timestamp: new Date().toLocaleTimeString(),
        });
      }
    }, 150);
  };

  const handleSaveWifiSettings = (next: WifiSettings) => {
    setWifiSettings(next);
    prependLogs([buildSystemActionTrace(model, routerIp, 'wifi_update', next.ssid24)]);
    setInfoBanner(t.wifiSavedBanner);
  };

  const handleRebootRouter = () => {
    prependLogs([buildSystemActionTrace(model, routerIp, 'reboot', 'now')]);
    setInfoBanner(t.rebootSent);
  };

  const handleAddBlockedUrl = (domain: string) => {
    const clean = domain.replace(/^https?:\/\//i, '').split('/')[0].toLowerCase();
    if (!clean || blockedUrls.includes(clean)) return;
    setBlockedUrls((prev) => [clean, ...prev]);
    prependLogs([buildSystemActionTrace(model, routerIp, 'url_add', clean)]);
  };

  const handleRemoveBlockedUrl = (domain: string) => {
    setBlockedUrls((prev) => prev.filter((u) => u !== domain));
    prependLogs([buildSystemActionTrace(model, routerIp, 'url_remove', domain)]);
  };

  const handleSimulateNewDevice = () => {
    const randHex = () =>
      Math.floor(Math.random() * 255)
        .toString(16)
        .padStart(2, '0')
        .toUpperCase();
    const newDev: SimulatedDevice = {
      mac: `4C:49:E3:${randHex()}:${randHex()}:${randHex()}`,
      ip: `${routerIp.split('.').slice(0, 3).join('.')}.${150 + Math.floor(Math.random() * 80)}`,
      hostname: `Realme-Guest-${Math.floor(10 + Math.random() * 89)}`,
      connectionType: 'WIFI_24',
      category: 'PHONE',
      isOnline: true,
      isBlocked: false,
      connectTime: '00:00:05',
    };
    setDevices((prev) => [newDev, ...prev]);
    if (newDeviceAlertsEnabled) {
      setNewDeviceAlert(newDev);
    }
  };

  const handleExportBackup = () => {
    const payload = {
      exportedAt: new Date().toISOString(),
      nicknames,
      schedules,
      blockedUrls,
      profiles: savedProfiles,
    };
    const blob = new Blob([JSON.stringify(payload, null, 2)], { type: 'application/json' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = 'router-guard-backup.json';
    a.click();
    URL.revokeObjectURL(url);
    setInfoBanner(t.backupExportedMsg);
  };

  const handleImportBackup = (json: string) => {
    try {
      const parsed = JSON.parse(json);
      if (parsed.nicknames) setNicknames(parsed.nicknames);
      if (Array.isArray(parsed.schedules)) setSchedules(parsed.schedules);
      if (Array.isArray(parsed.blockedUrls)) setBlockedUrls(parsed.blockedUrls);
      setInfoBanner(t.backupImportedMsg);
    } catch {
      setErrorBanner('Invalid backup JSON');
    }
  };

  const handleSaveNickname = (mac: string, nickname: string) => {
    setNicknames((prev) => {
      const next = { ...prev };
      if (!nickname.trim()) delete next[mac];
      else next[mac] = nickname.trim();
      return next;
    });
  };

  const handleAddSchedule = (
    mac: string,
    deviceLabel: string,
    startTime: string,
    endTime: string,
    type: 'BLOCK_DEVICE' | 'DAILY_REBOOT'
  ) => {
    setSchedules((prev) => [
      {
        id: `sched-${Date.now()}`,
        type,
        mac,
        deviceLabel,
        startTime,
        endTime,
        enabled: true,
      },
      ...prev,
    ]);
  };

  const handleDownloadZip = () => {
    const entries = ANDROID_PROJECT_FILES.map((file) => ({
      path: `RouterGuard-Android/${file.path}`,
      content: file.content,
    }));
    triggerZipDownload(entries, 'RouterGuard-Android.zip');
  };

  const activeModelMeta = ROUTER_MODELS.find((m) => m.id === model)!;

  return (
    <div className="min-h-screen flex flex-col bg-[#F5F7F6] dark:bg-[#080E11] text-slate-900 dark:text-slate-100">
      {/* Strict 3-Zone Top Navigation Bar */}
      <header className="sticky top-0 z-40 border-b border-slate-200/80 dark:border-slate-800/80 bg-white/95 dark:bg-[#0C1418]/95 backdrop-blur-md">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 h-16 flex items-center justify-between gap-8">
          {/* Zone 1: Brand Wordmark */}
          <button
            type="button"
            onClick={() => setView('interactive')}
            className="text-lg font-bold tracking-tight text-slate-900 dark:text-slate-100 whitespace-nowrap shrink-0"
          >
            {t.appName}
          </button>

          {/* Zone 2: Clean Single-Line Nav Links */}
          <nav className="flex items-center gap-5 sm:gap-7 text-sm font-medium">
            {(
              [
                { id: 'interactive', label: t.navInteractive },
                { id: 'project', label: t.navAndroidProject },
                { id: 'guide', label: t.navDriverGuide },
              ] as { id: WorkspaceView; label: string }[]
            ).map((item) => {
              const active = view === item.id;
              return (
                <button
                  key={item.id}
                  type="button"
                  onClick={() => setView(item.id)}
                  className={`py-1 transition-colors whitespace-nowrap shrink-0 border-b-2 ${
                    active
                      ? 'text-emerald-700 dark:text-emerald-400 border-emerald-700 dark:border-emerald-400'
                      : 'text-slate-600 dark:text-slate-400 border-transparent hover:text-slate-900 dark:hover:text-slate-100'
                  }`}
                >
                  {item.label}
                </button>
              );
            })}
          </nav>

          {/* Zone 3: Single Primary Action CTA */}
          <div className="shrink-0">
            <button
              type="button"
              onClick={handleDownloadZip}
              className="px-4 py-2 rounded-xl bg-emerald-700 hover:bg-emerald-800 dark:bg-emerald-500 dark:hover:bg-emerald-400 text-white dark:text-slate-950 text-xs font-semibold inline-flex items-center gap-2 transition-colors whitespace-nowrap shrink-0"
            >
              <Download className="w-4 h-4" />
              <span className="hidden sm:inline">{t.downloadZip}</span>
              <span className="sm:hidden">ZIP</span>
            </button>
          </div>
        </div>
      </header>

      {/* Secondary Utility Strip */}
      <div className="border-b border-slate-200/70 dark:border-slate-800/70 bg-[#F5F7F6] dark:bg-[#080E11]">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 py-2.5 flex flex-wrap items-center justify-between gap-3 text-xs text-slate-600 dark:text-slate-400">
          <div className="flex flex-wrap items-center gap-2">
            <span>Kotlin + Jetpack Compose (Material 3)</span>
            <span aria-hidden="true">·</span>
            <span>{activeModelMeta.name}</span>
            <span aria-hidden="true">·</span>
            <span>
              {ANDROID_PROJECT_FILES.length} {t.filesCount}
            </span>
          </div>

          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={() => setLang((prev) => (prev === 'ar' ? 'en' : 'ar'))}
              className="px-3 py-1.5 rounded-lg border border-slate-200 dark:border-slate-800 bg-white dark:bg-[#111B20] hover:bg-slate-100 dark:hover:bg-slate-800 text-slate-800 dark:text-slate-200 font-medium inline-flex items-center gap-1.5 transition-colors whitespace-nowrap"
            >
              <Globe className="w-3.5 h-3.5" />
              <span>{t.langLabel}</span>
            </button>

            <button
              type="button"
              onClick={() =>
                setThemeMode((prev) =>
                  prev === 'LIGHT' ? 'DARK' : prev === 'DARK' ? 'SYSTEM' : 'LIGHT'
                )
              }
              className="px-3 py-1.5 rounded-lg border border-slate-200 dark:border-slate-800 bg-white dark:bg-[#111B20] hover:bg-slate-100 dark:hover:bg-slate-800 text-slate-800 dark:text-slate-200 font-medium inline-flex items-center gap-1.5 transition-colors whitespace-nowrap"
            >
              {themeMode === 'DARK' ? (
                <Moon className="w-3.5 h-3.5" />
              ) : themeMode === 'LIGHT' ? (
                <Sun className="w-3.5 h-3.5" />
              ) : (
                <Monitor className="w-3.5 h-3.5" />
              )}
              <span>
                {themeMode === 'DARK'
                  ? t.themeDark
                  : themeMode === 'LIGHT'
                    ? t.themeLight
                    : t.themeSystem}
              </span>
            </button>
          </div>
        </div>
      </div>

      {/* Main Content Canvas */}
      <main className="flex-1 max-w-7xl w-full mx-auto px-4 sm:px-6 py-8">
        {view === 'interactive' ? (
          <div className="grid grid-cols-1 lg:grid-cols-12 gap-8 items-start">
            {/* Primary Focal Anchor: Redesigned 5-Tab Material 3 Router Guard App */}
            <div className="lg:col-span-5">
              <MobileRouterGuardApp
                lang={lang}
                t={t}
                themeMode={themeMode}
                onThemeModeChange={setThemeMode}
                routerIp={routerIp}
                onRouterIpChange={setRouterIp}
                model={model}
                onModelChange={setModel}
                isp={isp}
                onIspChange={setIsp}
                username={username}
                onUsernameChange={setUsername}
                password={password}
                onPasswordChange={setPassword}
                rememberMe={rememberMe}
                onRememberMeChange={setRememberMe}
                isLoggedIn={isLoggedIn}
                isAuthenticating={isAuthenticating}
                errorBanner={errorBanner}
                infoBanner={infoBanner}
                devices={devices}
                nicknames={nicknames}
                schedules={schedules}
                savedProfiles={savedProfiles}
                telemetry={telemetry}
                trafficSamples={trafficSamples}
                trafficPaused={trafficPaused}
                onToggleTrafficPaused={() => setTrafficPaused((v) => !v)}
                wifiSettings={wifiSettings}
                onSaveWifiSettings={handleSaveWifiSettings}
                blockedUrls={blockedUrls}
                onAddBlockedUrl={handleAddBlockedUrl}
                onRemoveBlockedUrl={handleRemoveBlockedUrl}
                speedTestResult={speedTestResult}
                isTestingSpeed={isTestingSpeed}
                speedTestLiveMbps={speedTestLiveMbps}
                onRunSpeedTest={handleRunSpeedTest}
                newDeviceAlert={newDeviceAlert}
                onDismissNewDeviceAlert={() => setNewDeviceAlert(null)}
                newDeviceAlertsEnabled={newDeviceAlertsEnabled}
                onToggleNewDeviceAlerts={setNewDeviceAlertsEnabled}
                onRebootRouter={handleRebootRouter}
                onSelectProfile={handleSelectProfile}
                onExportBackup={handleExportBackup}
                onImportBackup={handleImportBackup}
                httpLogs={httpLogs}
                busyMac={busyMac}
                isRefreshing={isRefreshing}
                secondsToRefresh={secondsToRefresh}
                showDebugLog={showDebugLog}
                onOpenDebugLog={() => setShowDebugLog(true)}
                onCloseDebugLog={() => setShowDebugLog(false)}
                onClearDebugLogs={() => setHttpLogs([])}
                onLogin={handleLogin}
                onLogout={handleLogout}
                onRefresh={handleRefresh}
                onToggleBlock={handleToggleBlock}
                onSaveNickname={handleSaveNickname}
                onAddSchedule={handleAddSchedule}
                onToggleSchedule={(id) =>
                  setSchedules((prev) =>
                    prev.map((s) => (s.id === id ? { ...s, enabled: !s.enabled } : s))
                  )
                }
                onDeleteSchedule={(id) =>
                  setSchedules((prev) => prev.filter((s) => s.id !== id))
                }
                faultMode={faultMode}
              />
              <p className="text-[11px] text-slate-500 dark:text-slate-400 mt-3 text-center">
                {t.longPressHint}
              </p>
            </div>

            {/* Companion Panel: Local Router Lab & Live Masked HTTP Inspector */}
            <div className="lg:col-span-7 space-y-6">
              <div className="space-y-1.5">
                <h1 className="text-2xl font-bold text-slate-900 dark:text-slate-100">
                  {t.simPanelTitle}
                </h1>
                <p className="text-sm text-slate-600 dark:text-slate-400 leading-relaxed">
                  {t.simPanelSubtitle}
                </p>
              </div>

              {/* Router Condition & Simulation Controls */}
              <div className="rounded-3xl border border-slate-200/80 dark:border-slate-800 bg-white dark:bg-[#111B20] p-5 space-y-4">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <span className="text-xs font-semibold text-slate-700 dark:text-slate-300">
                    {t.simConditionLabel}
                  </span>
                  <span className="text-xs font-mono text-slate-500 dark:text-slate-400" dir="ltr">
                    {t.simOwnPhoneIp}: 192.168.0.104
                  </span>
                </div>

                <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
                  {(
                    [
                      { id: 'normal', label: t.simNormal },
                      { id: 'wrong_password', label: t.simWrongPass },
                      { id: 'unreachable', label: t.simUnreachable },
                      { id: 'session_active', label: t.simSessionActive },
                      { id: 'session_expired', label: t.simSessionExpired },
                      { id: 'whitelist_guard', label: t.simWhitelistGuard },
                    ] as { id: SimFaultMode; label: string }[]
                  ).map((opt) => (
                    <button
                      key={opt.id}
                      type="button"
                      onClick={() => {
                        setFaultMode(opt.id);
                        setErrorBanner(null);
                      }}
                      className={`text-start px-3.5 py-2.5 rounded-2xl border text-xs font-medium transition-colors ${
                        faultMode === opt.id
                          ? 'border-emerald-600 bg-emerald-50 dark:bg-emerald-950/50 text-emerald-800 dark:text-emerald-300'
                          : 'border-slate-200/80 dark:border-slate-800 bg-[#F5F7F6] dark:bg-[#0D161A] text-slate-700 dark:text-slate-300 hover:border-slate-300 dark:hover:border-slate-700'
                      }`}
                    >
                      {opt.label}
                    </button>
                  ))}
                </div>

                <div className="pt-3 border-t border-slate-100 dark:border-slate-800 flex flex-wrap items-center justify-between gap-3">
                  <button
                    type="button"
                    onClick={handleSimulateNewDevice}
                    className="px-3.5 py-2 rounded-xl bg-amber-50 dark:bg-amber-950/50 border border-amber-200 dark:border-amber-800/70 text-amber-800 dark:text-amber-300 text-xs font-semibold inline-flex items-center gap-1.5 hover:bg-amber-100 dark:hover:bg-amber-950 transition-colors"
                  >
                    <BellPlus className="w-3.5 h-3.5" />
                    <span>{t.simulateNewDeviceBtn}</span>
                  </button>

                  <button
                    type="button"
                    onClick={() => setShowDebugLog(true)}
                    className="text-emerald-700 dark:text-emerald-400 text-xs font-semibold inline-flex items-center gap-1.5 hover:underline whitespace-nowrap"
                  >
                    <Bug className="w-3.5 h-3.5" />
                    <span>{t.simOpenDebugLog}</span>
                  </button>
                </div>
              </div>

              {/* Live Masked HTTP Feed */}
              <div className="rounded-3xl border border-slate-200/80 dark:border-slate-800 bg-white dark:bg-[#111B20] overflow-hidden">
                <div className="px-5 py-3.5 border-b border-slate-200/80 dark:border-slate-800 flex items-center justify-between">
                  <div className="flex items-center gap-2 text-xs font-bold text-slate-900 dark:text-slate-100">
                    <Terminal className="w-4 h-4 text-emerald-700 dark:text-emerald-400" />
                    <span>{t.simLiveHttpTitle}</span>
                  </div>
                  <span className="text-xs font-mono text-slate-500 dark:text-slate-400 tabular-nums">
                    {httpLogs.length} req
                  </span>
                </div>

                <div className="max-h-[340px] overflow-y-auto divide-y divide-slate-100 dark:divide-slate-800" dir="ltr">
                  {httpLogs.length === 0 ? (
                    <div className="p-8 text-center text-xs text-slate-500 dark:text-slate-400">
                      {t.noLogsYet}
                    </div>
                  ) : (
                    httpLogs.slice(0, 8).map((entry) => (
                      <div key={entry.id} className="p-4 space-y-1.5 font-mono text-[11px]">
                        <div className="flex items-center justify-between gap-2">
                          <span
                            className={`font-semibold ${
                              entry.statusCode >= 200 && entry.statusCode < 300
                                ? 'text-emerald-600 dark:text-emerald-400'
                                : 'text-red-600 dark:text-red-400'
                            }`}
                          >
                            {entry.method} {entry.statusCode || 'TIMEOUT'} · {entry.durationMs}ms
                          </span>
                          <span className="text-slate-400 tabular-nums">{entry.timestamp}</span>
                        </div>
                        <div className="text-slate-800 dark:text-slate-200 break-all">
                          {entry.url}
                        </div>
                        {entry.requestBody && (
                          <div className="text-slate-500 dark:text-slate-400 break-all">
                            {entry.requestBody}
                          </div>
                        )}
                        <div className="text-slate-600 dark:text-slate-300 break-all whitespace-pre-wrap">
                          {entry.responseBody}
                        </div>
                      </div>
                    ))
                  )}
                </div>
              </div>
            </div>
          </div>
        ) : view === 'project' ? (
          <AndroidProjectExplorer t={t} onDownloadZip={handleDownloadZip} />
        ) : (
          <DriverArchitectureGuide lang={lang} t={t} />
        )}
      </main>
    </div>
  );
}
