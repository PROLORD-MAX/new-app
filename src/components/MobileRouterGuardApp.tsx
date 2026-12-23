import React, { useMemo, useRef, useState } from 'react';
import {
  AlertTriangle,
  ArrowDown,
  ArrowUp,
  Bell,
  Check,
  CheckCircle2,
  Clock,
  Copy,
  Download,
  Edit3,
  Eye,
  EyeOff,
  Gamepad2,
  Gauge,
  Globe,
  Home,
  Laptop,
  Lock,
  LogOut,
  Monitor,
  Pause,
  Play,
  Plug,
  Plus,
  Power,
  RefreshCw,
  Router,
  Settings,
  Shield,
  ShieldAlert,
  ShieldCheck,
  Smartphone,
  Tablet,
  Trash2,
  Upload,
  Wifi,
  X,
} from 'lucide-react';
import {
  DeviceCategory,
  DeviceSchedule,
  IspId,
  ROUTER_MODELS,
  RouterModelId,
  RouterTelemetry,
  SavedRouterProfile,
  SimFaultMode,
  SimulatedDevice,
  SimulatedHttpLog,
  SpeedTestResult,
  ThemeMode,
  TrafficSample,
  WifiSettings,
  lookupOuiVendor,
} from '../data/routerSimulator';
import { Lang, Translations } from '../i18n/translations';

type ActiveTab = 'dashboard' | 'devices' | 'security' | 'schedules' | 'settings';
type DeviceFilter = 'all' | 'online' | 'blocked' | 'offline';

interface MobileRouterGuardAppProps {
  lang: Lang;
  t: Translations;
  themeMode: ThemeMode;
  onThemeModeChange: (mode: ThemeMode) => void;
  routerIp: string;
  onRouterIpChange: (ip: string) => void;
  model: RouterModelId;
  onModelChange: (model: RouterModelId) => void;
  isp: IspId;
  onIspChange: (isp: IspId) => void;
  username: string;
  onUsernameChange: (u: string) => void;
  password: string;
  onPasswordChange: (p: string) => void;
  rememberMe: boolean;
  onRememberMeChange: (v: boolean) => void;
  isLoggedIn: boolean;
  isAuthenticating: boolean;
  errorBanner: string | null;
  infoBanner: string | null;
  devices: SimulatedDevice[];
  nicknames: Record<string, string>;
  schedules: DeviceSchedule[];
  savedProfiles: SavedRouterProfile[];
  telemetry: RouterTelemetry;
  trafficSamples: TrafficSample[];
  trafficPaused: boolean;
  onToggleTrafficPaused: () => void;
  wifiSettings: WifiSettings;
  onSaveWifiSettings: (next: WifiSettings) => void;
  blockedUrls: string[];
  onAddBlockedUrl: (domain: string) => void;
  onRemoveBlockedUrl: (domain: string) => void;
  speedTestResult: SpeedTestResult | null;
  isTestingSpeed: boolean;
  speedTestLiveMbps: number;
  onRunSpeedTest: () => void;
  newDeviceAlert: SimulatedDevice | null;
  onDismissNewDeviceAlert: () => void;
  newDeviceAlertsEnabled: boolean;
  onToggleNewDeviceAlerts: (enabled: boolean) => void;
  onRebootRouter: () => void;
  onSelectProfile: (profile: SavedRouterProfile) => void;
  onExportBackup: () => void;
  onImportBackup: (json: string) => void;
  httpLogs: SimulatedHttpLog[];
  busyMac: string | null;
  isRefreshing: boolean;
  secondsToRefresh: number;
  showDebugLog: boolean;
  onOpenDebugLog: () => void;
  onCloseDebugLog: () => void;
  onClearDebugLogs: () => void;
  onLogin: () => void;
  onLogout: () => void;
  onRefresh: () => void;
  onToggleBlock: (mac: string, block: boolean) => void;
  onSaveNickname: (mac: string, nickname: string) => void;
  onAddSchedule: (
    mac: string,
    label: string,
    start: string,
    end: string,
    type: 'BLOCK_DEVICE' | 'DAILY_REBOOT'
  ) => void;
  onToggleSchedule: (id: string) => void;
  onDeleteSchedule: (id: string) => void;
  faultMode: SimFaultMode;
}

function DeviceCategoryIcon({ category, className }: { category: DeviceCategory; className?: string }) {
  switch (category) {
    case 'LAPTOP':
      return <Laptop className={className} />;
    case 'TABLET':
      return <Tablet className={className} />;
    case 'TV':
      return <Monitor className={className} />;
    case 'CONSOLE':
      return <Gamepad2 className={className} />;
    case 'IOT':
      return <Plug className={className} />;
    default:
      return <Smartphone className={className} />;
  }
}

export const MobileRouterGuardApp: React.FC<MobileRouterGuardAppProps> = ({
  lang,
  t,
  themeMode,
  onThemeModeChange,
  routerIp,
  onRouterIpChange,
  model,
  onModelChange,
  username,
  onUsernameChange,
  password,
  onPasswordChange,
  rememberMe,
  onRememberMeChange,
  isLoggedIn,
  isAuthenticating,
  errorBanner,
  infoBanner,
  devices,
  nicknames,
  schedules,
  savedProfiles,
  telemetry,
  trafficSamples,
  trafficPaused,
  onToggleTrafficPaused,
  wifiSettings,
  onSaveWifiSettings,
  blockedUrls,
  onAddBlockedUrl,
  onRemoveBlockedUrl,
  speedTestResult,
  isTestingSpeed,
  speedTestLiveMbps,
  onRunSpeedTest,
  newDeviceAlert,
  onDismissNewDeviceAlert,
  newDeviceAlertsEnabled,
  onToggleNewDeviceAlerts,
  onRebootRouter,
  onSelectProfile,
  onExportBackup,
  onImportBackup,
  httpLogs,
  busyMac,
  isRefreshing,
  secondsToRefresh,
  showDebugLog,
  onOpenDebugLog,
  onCloseDebugLog,
  onClearDebugLogs,
  onLogin,
  onLogout,
  onRefresh,
  onToggleBlock,
  onSaveNickname,
  onAddSchedule,
  onToggleSchedule,
  onDeleteSchedule,
}) => {
  const [activeTab, setActiveTab] = useState<ActiveTab>('dashboard');
  const [showPassword, setShowPassword] = useState(false);
  const [webModeStandalone, setWebModeStandalone] = useState(false);
  const [searchQuery, setSearchQuery] = useState('');
  const [deviceFilter, setDeviceFilter] = useState<DeviceFilter>('all');
  const [ipCopied, setIpCopied] = useState(false);
  const [copiedLogs, setCopiedLogs] = useState(false);

  // Modals & sheets
  const [confirmBlockDevice, setConfirmBlockDevice] = useState<SimulatedDevice | null>(null);
  const [editingDevice, setEditingDevice] = useState<SimulatedDevice | null>(null);
  const [nicknameDraft, setNicknameDraft] = useState('');
  const [showSpeedModal, setShowSpeedModal] = useState(false);
  const [showWifiModal, setShowWifiModal] = useState(false);
  const [wifiDraft, setWifiDraft] = useState<WifiSettings>(wifiSettings);
  const [showRebootConfirm, setShowRebootConfirm] = useState(false);

  // URL filter input
  const [urlInput, setUrlInput] = useState('');

  // Schedule modal
  const [scheduleModalMode, setScheduleModalMode] = useState<'BLOCK_DEVICE' | 'DAILY_REBOOT' | null>(null);
  const [schedMac, setSchedMac] = useState('');
  const [schedStart, setSchedStart] = useState('00:00');
  const [schedEnd, setSchedEnd] = useState('07:00');

  const fileInputRef = useRef<HTMLInputElement | null>(null);

  // Long-press handler on app title -> hidden HTTP Debug Log
  const longPressTimerRef = useRef<number | null>(null);
  const startLongPress = () => {
    longPressTimerRef.current = window.setTimeout(() => {
      onOpenDebugLog();
    }, 600);
  };
  const cancelLongPress = () => {
    if (longPressTimerRef.current !== null) {
      window.clearTimeout(longPressTimerRef.current);
      longPressTimerRef.current = null;
    }
  };

  const displayNameFor = (d: SimulatedDevice) =>
    nicknames[d.mac]?.trim() || d.hostname || lookupOuiVendor(d.mac);

  const filteredDevices = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return devices.filter((d) => {
      const matchesFilter =
        deviceFilter === 'all' ||
        (deviceFilter === 'online' && d.isOnline && !d.isBlocked) ||
        (deviceFilter === 'blocked' && d.isBlocked) ||
        (deviceFilter === 'offline' && !d.isOnline);
      if (!matchesFilter) return false;
      if (!q) return true;
      const vendor = lookupOuiVendor(d.mac).toLowerCase();
      const nick = (nicknames[d.mac] || '').toLowerCase();
      return (
        d.hostname.toLowerCase().includes(q) ||
        d.ip.toLowerCase().includes(q) ||
        d.mac.toLowerCase().includes(q) ||
        vendor.includes(q) ||
        nick.includes(q)
      );
    });
  }, [devices, deviceFilter, searchQuery, nicknames]);

  const onlineCount = devices.filter((d) => d.isOnline).length;
  const blockedCount = devices.filter((d) => d.isBlocked).length;
  const latestSample = trafficSamples[trafficSamples.length - 1] ?? { downKbps: 12.4, upKbps: 4.1 };

  // Build SVG paths for live traffic sparkline
  const trafficChartPaths = useMemo(() => {
    const width = 280;
    const height = 84;
    const samples = trafficSamples.length >= 2 ? trafficSamples : [
      { timestamp: 0, downKbps: 10, upKbps: 4 },
      { timestamp: 1, downKbps: 14, upKbps: 6 },
    ];
    const maxVal = Math.max(40, ...samples.map((s) => Math.max(s.downKbps, s.upKbps)));
    const stepX = width / (samples.length - 1);

    const downPts = samples.map((s, idx) => {
      const x = idx * stepX;
      const y = height - 8 - (s.downKbps / maxVal) * (height - 16);
      return `${x.toFixed(1)},${y.toFixed(1)}`;
    });
    const upPts = samples.map((s, idx) => {
      const x = idx * stepX;
      const y = height - 8 - (s.upKbps / maxVal) * (height - 16);
      return `${x.toFixed(1)},${y.toFixed(1)}`;
    });

    const downLine = `M ${downPts.join(' L ')}`;
    const downArea = `${downLine} L ${width},${height} L 0,${height} Z`;
    const upLine = `M ${upPts.join(' L ')}`;
    return { downLine, downArea, upLine };
  }, [trafficSamples]);

  const handleCopyIp = () => {
    navigator.clipboard?.writeText(routerIp);
    setIpCopied(true);
    window.setTimeout(() => setIpCopied(false), 1600);
  };

  const handleCopyAllLogs = () => {
    const text = httpLogs
      .map(
        (l) =>
          `[${l.timestamp}] ${l.method} ${l.url} -> HTTP ${l.statusCode} (${l.durationMs}ms)\nREQ: ${l.requestBody || '(empty)'}\nRES: ${l.responseBody}\n`
      )
      .join('\n---\n');
    navigator.clipboard?.writeText(text);
    setCopiedLogs(true);
    window.setTimeout(() => setCopiedLogs(false), 1800);
  };

  const openWifiEditor = () => {
    setWifiDraft({ ...wifiSettings, password: '' });
    setShowWifiModal(true);
  };

  const activeGaugeMbps = isTestingSpeed
    ? speedTestLiveMbps
    : speedTestResult?.downloadMbps ?? 0;
  const gaugeProgress = Math.min(1, activeGaugeMbps / 120);
  const gaugeArcLength = 251.2; // semi-circle r=80 -> pi*80

  const renderWebModePanel = () => (
    <div className="p-4 space-y-3.5">
      <div className="flex items-center justify-between gap-2">
        <div className="flex items-center gap-2 text-sm font-bold text-slate-900 dark:text-slate-100">
          <Globe className="w-4 h-4 text-emerald-700 dark:text-emerald-400" />
          <span>{t.webModeTitle}</span>
        </div>
        <button
          type="button"
          onClick={() => setWebModeStandalone(false)}
          className="text-xs font-semibold text-emerald-700 dark:text-emerald-400 hover:underline"
        >
          {t.backToLogin}
        </button>
      </div>
      <div className="rounded-3xl border border-slate-200/80 dark:border-slate-800 bg-white dark:bg-[#111B20] overflow-hidden shadow-xs">
        <div className="px-3.5 py-2.5 bg-slate-50 dark:bg-slate-900/90 border-b border-slate-200/70 dark:border-slate-800 flex items-center gap-2 text-xs font-mono text-slate-600 dark:text-slate-300" dir="ltr">
          <Lock className="w-3.5 h-3.5 text-emerald-600 shrink-0" />
          <span className="truncate">http://{routerIp}/</span>
        </div>
        <div className="p-5 space-y-3 text-center">
          <div className="w-12 h-12 rounded-2xl bg-emerald-50 dark:bg-emerald-950/60 text-emerald-700 dark:text-emerald-400 mx-auto flex items-center justify-center">
            <Router className="w-6 h-6" />
          </div>
          <p className="text-sm font-bold text-slate-900 dark:text-slate-100">
            {ROUTER_MODELS.find((m) => m.id === model)?.name}
          </p>
          <p className="text-xs text-slate-500 dark:text-slate-400 leading-relaxed">
            {t.webModeNotice}
          </p>
          <div className="pt-2 grid grid-cols-2 gap-2 text-xs">
            <div className="p-2.5 rounded-2xl bg-slate-50 dark:bg-slate-900/70">
              <div className="text-slate-400 text-[10px]">Gateway</div>
              <div className="font-mono font-semibold text-slate-800 dark:text-slate-200" dir="ltr">
                {routerIp}
              </div>
            </div>
            <div className="p-2.5 rounded-2xl bg-slate-50 dark:bg-slate-900/70">
              <div className="text-slate-400 text-[10px]">Firmware</div>
              <div className="font-mono font-semibold text-slate-800 dark:text-slate-200 truncate" dir="ltr">
                {telemetry.firmwareVersion}
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  );

  return (
    <div className="w-full max-w-[404px] mx-auto rounded-[2.6rem] border-[6px] border-slate-900 dark:border-slate-800 bg-[#F4F7F6] dark:bg-[#0A1114] shadow-2xl overflow-hidden flex flex-col h-[760px] relative select-none">
      {/* Subtle Top App Bar */}
      <div className="px-5 pt-4 pb-3 bg-[#F4F7F6]/90 dark:bg-[#0A1114]/90 backdrop-blur-md border-b border-slate-200/70 dark:border-slate-800/70 flex items-center justify-between gap-2 shrink-0">
        <button
          type="button"
          onMouseDown={startLongPress}
          onMouseUp={cancelLongPress}
          onMouseLeave={cancelLongPress}
          onTouchStart={startLongPress}
          onTouchEnd={cancelLongPress}
          onDoubleClick={onOpenDebugLog}
          title={t.longPressHint}
          className="flex items-center gap-2.5 text-start group"
        >
          <div className="w-9 h-9 rounded-2xl bg-emerald-700 dark:bg-emerald-500 text-white dark:text-slate-950 flex items-center justify-center shadow-xs">
            <Shield className="w-4.5 h-4.5" />
          </div>
          <div>
            <div className="text-[15px] font-bold tracking-tight text-slate-900 dark:text-slate-100 leading-tight">
              {t.appName}
            </div>
            <div className="text-[11px] text-slate-500 dark:text-slate-400 font-mono leading-tight" dir="ltr">
              {isLoggedIn ? `${routerIp} · ${telemetry.lineType}` : 'Local Wi-Fi Only'}
            </div>
          </div>
        </button>

        {isLoggedIn && !webModeStandalone && (
          <button
            type="button"
            onClick={onRefresh}
            disabled={isRefreshing}
            className="w-9 h-9 rounded-2xl bg-white dark:bg-[#111B20] border border-slate-200/80 dark:border-slate-800 text-slate-700 dark:text-slate-200 hover:bg-slate-50 dark:hover:bg-slate-800 flex items-center justify-center transition-colors"
            title={t.refreshNow}
          >
            <RefreshCw className={`w-4 h-4 ${isRefreshing ? 'animate-spin text-emerald-600' : ''}`} />
          </button>
        )}
      </div>

      {/* Main Scrollable Screen Body */}
      <div className="flex-1 overflow-y-auto">
        {webModeStandalone ? (
          renderWebModePanel()
        ) : !isLoggedIn ? (
          /* ================= LOGIN SCREEN ================= */
          <div className="p-4 space-y-4">
            <div className="px-1 pt-1 space-y-1">
              <h2 className="text-xl font-bold tracking-tight text-slate-900 dark:text-slate-100">
                {t.loginHeading}
              </h2>
              <p className="text-xs text-slate-500 dark:text-slate-400 leading-relaxed">
                {t.loginSubheading}
              </p>
            </div>

            {/* 1-Tap Saved Router Profiles */}
            {savedProfiles.length > 0 && (
              <div className="space-y-2">
                <div className="px-1 text-[11px] font-semibold text-slate-500 dark:text-slate-400">
                  {t.savedRoutersTitle}
                </div>
                <div className="flex gap-2 overflow-x-auto pb-1">
                  {savedProfiles.map((prof) => {
                    const selected = prof.routerIp === routerIp && prof.model === model;
                    return (
                      <button
                        key={prof.id}
                        type="button"
                        onClick={() => onSelectProfile(prof)}
                        className={`shrink-0 px-3.5 py-2 rounded-2xl border text-xs font-semibold flex items-center gap-2 transition-colors ${
                          selected
                            ? 'bg-emerald-700 dark:bg-emerald-500 text-white dark:text-slate-950 border-emerald-700 dark:border-emerald-500'
                            : 'bg-white dark:bg-[#111B20] text-slate-700 dark:text-slate-200 border-slate-200/80 dark:border-slate-800 hover:border-emerald-500/50'
                        }`}
                      >
                        <Router className="w-3.5 h-3.5" />
                        <span>{prof.label}</span>
                      </button>
                    );
                  })}
                </div>
              </div>
            )}

            {errorBanner && (
              <div className="rounded-2xl bg-red-50 dark:bg-red-950/50 border border-red-200 dark:border-red-900/80 p-3.5 flex items-start gap-2.5 text-xs text-red-700 dark:text-red-300">
                <AlertTriangle className="w-4 h-4 shrink-0 mt-0.5" />
                <span className="leading-relaxed">{errorBanner}</span>
              </div>
            )}

            <div className="rounded-3xl bg-white dark:bg-[#111B20] border border-slate-200/80 dark:border-slate-800/90 p-4 space-y-3.5 shadow-xs">
              <div>
                <label className="block text-[11px] font-semibold text-slate-500 dark:text-slate-400 mb-1.5">
                  {t.routerModelLabel}
                </label>
                <select
                  value={model}
                  onChange={(e) => {
                    const nextModel = e.target.value as RouterModelId;
                    onModelChange(nextModel);
                    const meta = ROUTER_MODELS.find((m) => m.id === nextModel);
                    if (meta) onRouterIpChange(meta.defaultIp);
                  }}
                  className="w-full rounded-2xl border border-slate-200 dark:border-slate-700/80 bg-[#F4F7F6] dark:bg-[#0D161A] px-3.5 py-2.5 text-xs font-medium text-slate-900 dark:text-slate-100 focus:outline-none focus:ring-2 focus:ring-emerald-600/40"
                >
                  {ROUTER_MODELS.map((m) => (
                    <option key={m.id} value={m.id}>
                      {m.name}
                    </option>
                  ))}
                </select>
              </div>

              <div>
                <label className="block text-[11px] font-semibold text-slate-500 dark:text-slate-400 mb-1.5">
                  {t.routerIpLabel}
                </label>
                <input
                  type="text"
                  dir="ltr"
                  value={routerIp}
                  onChange={(e) => onRouterIpChange(e.target.value)}
                  className="w-full rounded-2xl border border-slate-200 dark:border-slate-700/80 bg-[#F4F7F6] dark:bg-[#0D161A] px-3.5 py-2.5 text-xs font-mono text-slate-900 dark:text-slate-100 focus:outline-none focus:ring-2 focus:ring-emerald-600/40"
                />
              </div>

              <div className="grid grid-cols-1 gap-3">
                <div>
                  <label className="block text-[11px] font-semibold text-slate-500 dark:text-slate-400 mb-1.5">
                    {t.usernameLabel}
                  </label>
                  <input
                    type="text"
                    dir="ltr"
                    value={username}
                    onChange={(e) => onUsernameChange(e.target.value)}
                    className="w-full rounded-2xl border border-slate-200 dark:border-slate-700/80 bg-[#F4F7F6] dark:bg-[#0D161A] px-3.5 py-2.5 text-xs text-slate-900 dark:text-slate-100 focus:outline-none focus:ring-2 focus:ring-emerald-600/40"
                  />
                </div>

                <div>
                  <label className="block text-[11px] font-semibold text-slate-500 dark:text-slate-400 mb-1.5">
                    {t.passwordLabel}
                  </label>
                  <div className="relative">
                    <input
                      type={showPassword ? 'text' : 'password'}
                      dir="ltr"
                      value={password}
                      onChange={(e) => onPasswordChange(e.target.value)}
                      onKeyDown={(e) => {
                        if (e.key === 'Enter') onLogin();
                      }}
                      placeholder={t.passwordPlaceholder}
                      className="w-full rounded-2xl border border-slate-200 dark:border-slate-700/80 bg-[#F4F7F6] dark:bg-[#0D161A] px-3.5 py-2.5 pe-10 text-xs text-slate-900 dark:text-slate-100 focus:outline-none focus:ring-2 focus:ring-emerald-600/40"
                    />
                    <button
                      type="button"
                      onClick={() => setShowPassword((v) => !v)}
                      className="absolute inset-y-0 end-2.5 flex items-center text-slate-400 hover:text-slate-700 dark:hover:text-slate-200"
                    >
                      {showPassword ? <EyeOff className="w-4 h-4" /> : <Eye className="w-4 h-4" />}
                    </button>
                  </div>
                </div>
              </div>

              <label className="flex items-start gap-2.5 pt-0.5 cursor-pointer">
                <input
                  type="checkbox"
                  checked={rememberMe}
                  onChange={(e) => onRememberMeChange(e.target.checked)}
                  className="mt-0.5 rounded accent-emerald-700"
                />
                <span className="text-[11px] text-slate-500 dark:text-slate-400 leading-snug">
                  {t.rememberMeLabel}
                </span>
              </label>

              <button
                type="button"
                onClick={onLogin}
                disabled={isAuthenticating}
                className="w-full py-3 rounded-2xl bg-emerald-700 hover:bg-emerald-800 dark:bg-emerald-500 dark:hover:bg-emerald-400 text-white dark:text-slate-950 font-semibold text-sm transition-colors disabled:opacity-60"
              >
                {isAuthenticating ? t.signingInBtn : t.signInBtn}
              </button>
            </div>

            <button
              type="button"
              onClick={() => setWebModeStandalone(true)}
              className="w-full py-2.5 rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-[#111B20] text-slate-700 dark:text-slate-200 hover:bg-slate-50 dark:hover:bg-slate-800 text-xs font-semibold flex items-center justify-center gap-2 transition-colors"
            >
              <Globe className="w-3.5 h-3.5" />
              <span>{t.webModeBtn}</span>
            </button>
          </div>
        ) : (
          /* ================= AUTHENTICATED 5-TAB EXPERIENCE ================= */
          <div className="p-4 space-y-4">
            {errorBanner && (
              <div className="rounded-2xl bg-red-50 dark:bg-red-950/50 border border-red-200 dark:border-red-900 p-3 text-xs text-red-700 dark:text-red-300 flex items-start gap-2">
                <AlertTriangle className="w-4 h-4 shrink-0 mt-0.5" />
                <span>{errorBanner}</span>
              </div>
            )}

            {infoBanner && (
              <div className="rounded-2xl bg-emerald-50 dark:bg-emerald-950/50 border border-emerald-200 dark:border-emerald-900 p-3 text-xs text-emerald-800 dark:text-emerald-300 flex items-start gap-2">
                <CheckCircle2 className="w-4 h-4 shrink-0 mt-0.5" />
                <span>{infoBanner}</span>
              </div>
            )}

            {/* ---------- TAB 1: DASHBOARD ---------- */}
            {activeTab === 'dashboard' && (
              <div className="space-y-4">
                {/* Connection Hero Card */}
                <div className="rounded-3xl bg-white dark:bg-[#111B20] border border-slate-200/80 dark:border-slate-800/90 p-4 space-y-3 shadow-xs">
                  <div className="flex items-start justify-between gap-2">
                    <div className="space-y-0.5">
                      <div className="text-[11px] font-semibold text-emerald-700 dark:text-emerald-400">
                        {t.everythingSetUp}
                      </div>
                      <h3 className="text-base font-bold text-slate-900 dark:text-slate-100">
                        {t.connectedToRouter}
                      </h3>
                      <p className="text-[11px] text-slate-500 dark:text-slate-400">
                        {ROUTER_MODELS.find((m) => m.id === model)?.name}
                      </p>
                    </div>
                    <button
                      type="button"
                      onClick={handleCopyIp}
                      className="px-3 py-1.5 rounded-xl bg-[#F4F7F6] dark:bg-[#18252B] text-[11px] font-mono font-semibold text-slate-700 dark:text-slate-200 hover:bg-slate-200/70 dark:hover:bg-slate-700/70 inline-flex items-center gap-1.5 transition-colors"
                      dir="ltr"
                    >
                      {ipCopied ? <Check className="w-3 h-3 text-emerald-600" /> : <Copy className="w-3 h-3" />}
                      <span>{routerIp}</span>
                    </button>
                  </div>

                  <div className="pt-2 border-t border-slate-100 dark:border-slate-800/80 flex items-center justify-between text-[11px] text-slate-500 dark:text-slate-400">
                    <span className="inline-flex items-center gap-1.5 font-medium text-slate-700 dark:text-slate-300">
                      <Wifi className="w-3.5 h-3.5 text-emerald-600 dark:text-emerald-400" />
                      {wifiSettings.ssid24}
                    </span>
                    <span className="font-mono" dir="ltr">
                      {telemetry.lteRsrpDbm
                        ? `4G RSRP ${telemetry.lteRsrpDbm} dBm`
                        : `${telemetry.lineType} ${telemetry.lineDownMbps}/${telemetry.lineUpMbps} Mbps`}
                    </span>
                  </div>
                </div>

                {/* Live Traffic Sparkline Card */}
                <div className="rounded-3xl bg-white dark:bg-[#111B20] border border-slate-200/80 dark:border-slate-800/90 p-4 space-y-3 shadow-xs">
                  <div className="flex items-start justify-between">
                    <div>
                      <div className="flex items-center gap-1 text-[10px] font-semibold uppercase tracking-wide text-slate-400">
                        <ArrowDown className="w-3 h-3 text-emerald-600 dark:text-emerald-400" />
                        <span>{t.downloadLabel}</span>
                      </div>
                      <div className="text-2xl font-bold text-slate-900 dark:text-slate-100 tabular-nums" dir="ltr">
                        {latestSample.downKbps.toFixed(1)}{' '}
                        <span className="text-xs font-medium text-slate-400">KB/s</span>
                      </div>
                    </div>

                    <div className="text-end">
                      <div className="flex items-center justify-end gap-1 text-[10px] font-semibold uppercase tracking-wide text-slate-400">
                        <ArrowUp className="w-3 h-3 text-sky-500" />
                        <span>{t.uploadLabel}</span>
                      </div>
                      <div className="text-2xl font-bold text-slate-900 dark:text-slate-100 tabular-nums" dir="ltr">
                        {latestSample.upKbps.toFixed(1)}{' '}
                        <span className="text-xs font-medium text-slate-400">KB/s</span>
                      </div>
                    </div>
                  </div>

                  {/* SVG Gradient Area Chart */}
                  <div className="relative">
                    <svg viewBox="0 0 280 84" className="w-full h-[84px] overflow-visible">
                      <defs>
                        <linearGradient id="rgTrafficFill" x1="0" y1="0" x2="0" y2="1">
                          <stop offset="0%" stopColor="#0D7A66" stopOpacity="0.32" />
                          <stop offset="100%" stopColor="#0D7A66" stopOpacity="0.0" />
                        </linearGradient>
                      </defs>
                      <path d={trafficChartPaths.downArea} fill="url(#rgTrafficFill)" />
                      <path
                        d={trafficChartPaths.downLine}
                        fill="none"
                        stroke="#0D7A66"
                        strokeWidth="2.5"
                        strokeLinecap="round"
                        strokeLinejoin="round"
                      />
                      <path
                        d={trafficChartPaths.upLine}
                        fill="none"
                        stroke="#38BDF8"
                        strokeWidth="1.8"
                        strokeDasharray="4 4"
                        strokeLinecap="round"
                        strokeLinejoin="round"
                      />
                    </svg>
                  </div>

                  <div className="flex items-center justify-between text-[11px] text-slate-500 dark:text-slate-400">
                    <span>{t.liveTraffic}</span>
                    <button
                      type="button"
                      onClick={onToggleTrafficPaused}
                      className="w-7 h-7 rounded-xl bg-[#F4F7F6] dark:bg-[#18252B] flex items-center justify-center text-slate-600 dark:text-slate-300 hover:text-emerald-700"
                    >
                      {trafficPaused ? <Play className="w-3.5 h-3.5" /> : <Pause className="w-3.5 h-3.5" />}
                    </button>
                  </div>

                  <div className="grid grid-cols-3 pt-3 border-t border-slate-100 dark:border-slate-800/80 text-center">
                    <div>
                      <div className="text-[10px] font-semibold uppercase text-slate-400">{t.devicesCountLabel}</div>
                      <div className="text-base font-bold text-slate-900 dark:text-slate-100 tabular-nums">
                        {onlineCount}
                      </div>
                    </div>
                    <div className="border-x border-slate-100 dark:border-slate-800/80">
                      <div className="text-[10px] font-semibold uppercase text-slate-400">{t.blockedCountLabel}</div>
                      <div className="text-base font-bold text-red-600 dark:text-red-400 tabular-nums">
                        {blockedCount}
                      </div>
                    </div>
                    <div>
                      <div className="text-[10px] font-semibold uppercase text-slate-400">{t.signalLabel}</div>
                      <div className="text-base font-bold text-emerald-700 dark:text-emerald-400 tabular-nums" dir="ltr">
                        {telemetry.signalDbm} dBm
                      </div>
                    </div>
                  </div>
                </div>

                {/* Quick Actions 2x2 Grid */}
                <div className="space-y-2.5">
                  <div className="px-1 text-xs font-bold text-slate-800 dark:text-slate-200">
                    {t.quickActions}
                  </div>
                  <div className="grid grid-cols-2 gap-2.5">
                    <button
                      type="button"
                      onClick={() => setShowSpeedModal(true)}
                      className="rounded-3xl bg-white dark:bg-[#111B20] border border-slate-200/80 dark:border-slate-800/90 p-3.5 text-start space-y-2 hover:border-emerald-600/50 transition-colors"
                    >
                      <div className="w-9 h-9 rounded-2xl bg-emerald-50 dark:bg-emerald-950/60 text-emerald-700 dark:text-emerald-400 flex items-center justify-center">
                        <Gauge className="w-4.5 h-4.5" />
                      </div>
                      <div>
                        <div className="text-xs font-bold text-slate-900 dark:text-slate-100">
                          {t.speedTestTitle}
                        </div>
                        <div className="text-[10px] text-slate-400 tabular-nums" dir="ltr">
                          {speedTestResult ? `${speedTestResult.downloadMbps} Mbps` : `${telemetry.lineDownMbps} Mbps line`}
                        </div>
                      </div>
                    </button>

                    <button
                      type="button"
                      onClick={openWifiEditor}
                      className="rounded-3xl bg-white dark:bg-[#111B20] border border-slate-200/80 dark:border-slate-800/90 p-3.5 text-start space-y-2 hover:border-emerald-600/50 transition-colors"
                    >
                      <div className="w-9 h-9 rounded-2xl bg-sky-50 dark:bg-sky-950/50 text-sky-600 dark:text-sky-400 flex items-center justify-center">
                        <Wifi className="w-4.5 h-4.5" />
                      </div>
                      <div>
                        <div className="text-xs font-bold text-slate-900 dark:text-slate-100">
                          {t.wifiSettingsTitle}
                        </div>
                        <div className="text-[10px] text-slate-400 truncate">{wifiSettings.ssid24}</div>
                      </div>
                    </button>

                    <button
                      type="button"
                      onClick={() => setShowRebootConfirm(true)}
                      className="rounded-3xl bg-white dark:bg-[#111B20] border border-slate-200/80 dark:border-slate-800/90 p-3.5 text-start space-y-2 hover:border-amber-500/50 transition-colors"
                    >
                      <div className="w-9 h-9 rounded-2xl bg-amber-50 dark:bg-amber-950/50 text-amber-600 dark:text-amber-400 flex items-center justify-center">
                        <Power className="w-4.5 h-4.5" />
                      </div>
                      <div>
                        <div className="text-xs font-bold text-slate-900 dark:text-slate-100">
                          {t.rebootRouter}
                        </div>
                        <div className="text-[10px] text-slate-400 font-mono" dir="ltr">
                          {telemetry.uptimeText}
                        </div>
                      </div>
                    </button>

                    <button
                      type="button"
                      onClick={() => setActiveTab('devices')}
                      className="rounded-3xl bg-white dark:bg-[#111B20] border border-slate-200/80 dark:border-slate-800/90 p-3.5 text-start space-y-2 hover:border-emerald-600/50 transition-colors"
                    >
                      <div className="w-9 h-9 rounded-2xl bg-indigo-50 dark:bg-indigo-950/50 text-indigo-600 dark:text-indigo-400 flex items-center justify-center">
                        <Smartphone className="w-4.5 h-4.5" />
                      </div>
                      <div>
                        <div className="text-xs font-bold text-slate-900 dark:text-slate-100">
                          {t.tabDevices}
                        </div>
                        <div className="text-[10px] text-slate-400">
                          {onlineCount} {t.statusOnline} · {blockedCount} {t.statusBlocked}
                        </div>
                      </div>
                    </button>
                  </div>
                </div>
              </div>
            )}

            {/* ---------- TAB 2: CONNECTED DEVICES ---------- */}
            {activeTab === 'devices' && (
              <div className="space-y-3">
                {/* New Device Joined Alert Banner */}
                {newDeviceAlert && (
                  <div className="rounded-3xl bg-amber-50 dark:bg-amber-950/50 border border-amber-200 dark:border-amber-800/70 p-3.5 space-y-2">
                    <div className="flex items-start justify-between gap-2">
                      <div className="flex items-center gap-2 text-xs font-bold text-amber-900 dark:text-amber-200">
                        <Bell className="w-4 h-4 shrink-0" />
                        <span>{t.newDeviceAlertTitle}</span>
                      </div>
                      <button
                        type="button"
                        onClick={onDismissNewDeviceAlert}
                        className="text-amber-700 dark:text-amber-300 text-[11px] font-semibold"
                      >
                        {t.newDeviceAlertDismiss}
                      </button>
                    </div>
                    <div className="text-[11px] text-amber-800 dark:text-amber-300 font-mono" dir="ltr">
                      {newDeviceAlert.hostname} · {newDeviceAlert.ip} · {newDeviceAlert.mac}
                    </div>
                  </div>
                )}

                {/* Search & Refresh timer */}
                <input
                  type="text"
                  value={searchQuery}
                  onChange={(e) => setSearchQuery(e.target.value)}
                  placeholder={t.searchPlaceholder}
                  className="w-full rounded-2xl border border-slate-200/80 dark:border-slate-800 bg-white dark:bg-[#111B20] px-3.5 py-2.5 text-xs text-slate-900 dark:text-slate-100 focus:outline-none focus:ring-2 focus:ring-emerald-600/40"
                />

                <div className="flex items-center justify-between gap-2">
                  <div className="flex gap-1.5 overflow-x-auto pb-0.5">
                    {(
                      [
                        { id: 'all', label: `${t.filterAll} (${devices.length})` },
                        { id: 'online', label: `${t.filterOnline} (${onlineCount})` },
                        { id: 'blocked', label: `${t.filterBlocked} (${blockedCount})` },
                        { id: 'offline', label: t.filterOffline },
                      ] as { id: DeviceFilter; label: string }[]
                    ).map((chip) => (
                      <button
                        key={chip.id}
                        type="button"
                        onClick={() => setDeviceFilter(chip.id)}
                        className={`px-3 py-1.5 rounded-xl text-[11px] font-semibold whitespace-nowrap transition-colors ${
                          deviceFilter === chip.id
                            ? 'bg-emerald-700 dark:bg-emerald-500 text-white dark:text-slate-950'
                            : 'bg-white dark:bg-[#111B20] text-slate-600 dark:text-slate-300 border border-slate-200/80 dark:border-slate-800'
                        }`}
                      >
                        {chip.label}
                      </button>
                    ))}
                  </div>
                  <span className="text-[10px] font-mono text-slate-400 shrink-0 tabular-nums">
                    {secondsToRefresh}s
                  </span>
                </div>

                {filteredDevices.length === 0 ? (
                  <div className="rounded-3xl bg-white dark:bg-[#111B20] border border-slate-200/80 dark:border-slate-800 p-8 text-center text-xs text-slate-500">
                    {t.noDevicesMatch}
                  </div>
                ) : (
                  <div className="space-y-2.5">
                    {filteredDevices.map((d) => {
                      const vendor = lookupOuiVendor(d.mac);
                      const isBusy = busyMac === d.mac;
                      return (
                        <div
                          key={d.mac}
                          className="rounded-3xl bg-white dark:bg-[#111B20] border border-slate-200/80 dark:border-slate-800/90 p-3.5 space-y-2.5 shadow-xs"
                        >
                          <div className="flex items-start justify-between gap-2.5">
                            <div className="flex items-start gap-2.5 min-w-0">
                              <div
                                className={`w-10 h-10 rounded-2xl flex items-center justify-center shrink-0 ${
                                  d.isBlocked
                                    ? 'bg-red-50 dark:bg-red-950/50 text-red-600 dark:text-red-400'
                                    : d.isOnline
                                      ? 'bg-emerald-50 dark:bg-emerald-950/50 text-emerald-700 dark:text-emerald-400'
                                      : 'bg-slate-100 dark:bg-slate-800 text-slate-400'
                                }`}
                              >
                                <DeviceCategoryIcon category={d.category} className="w-4.5 h-4.5" />
                              </div>

                              <div className="min-w-0">
                                <div className="flex items-center gap-1.5">
                                  <span className="text-xs font-bold text-slate-900 dark:text-slate-100 truncate">
                                    {displayNameFor(d)}
                                  </span>
                                  <button
                                    type="button"
                                    onClick={() => {
                                      setEditingDevice(d);
                                      setNicknameDraft(nicknames[d.mac] || '');
                                    }}
                                    className="text-slate-400 hover:text-emerald-700 dark:hover:text-emerald-400"
                                    title={t.editNickname}
                                  >
                                    <Edit3 className="w-3 h-3" />
                                  </button>
                                </div>
                                <div className="text-[11px] text-slate-500 dark:text-slate-400 truncate">
                                  {vendor} ·{' '}
                                  {d.connectionType === 'WIFI_5'
                                    ? t.connWifi5
                                    : d.connectionType === 'LAN'
                                      ? t.connLan
                                      : t.connWifi24}
                                </div>
                                <div className="text-[10px] font-mono text-slate-400 mt-0.5" dir="ltr">
                                  {d.ip} · {d.mac}
                                </div>
                              </div>
                            </div>

                            {d.isThisDevice ? (
                              <span className="px-2.5 py-1 rounded-xl bg-emerald-50 dark:bg-emerald-950/60 text-emerald-700 dark:text-emerald-300 text-[10px] font-bold shrink-0">
                                {t.thisDeviceTag}
                              </span>
                            ) : (
                              <button
                                type="button"
                                disabled={isBusy}
                                onClick={() => {
                                  if (d.isBlocked) {
                                    onToggleBlock(d.mac, false);
                                  } else {
                                    setConfirmBlockDevice(d);
                                  }
                                }}
                                className={`px-3 py-1.5 rounded-xl text-[11px] font-semibold shrink-0 transition-colors disabled:opacity-50 ${
                                  d.isBlocked
                                    ? 'bg-emerald-700 dark:bg-emerald-500 text-white dark:text-slate-950'
                                    : 'bg-red-50 dark:bg-red-950/50 text-red-700 dark:text-red-300 hover:bg-red-100 dark:hover:bg-red-950'
                                }`}
                              >
                                {isBusy ? '...' : d.isBlocked ? t.unblockBtn : t.blockBtn}
                              </button>
                            )}
                          </div>
                        </div>
                      );
                    })}
                  </div>
                )}
              </div>
            )}

            {/* ---------- TAB 3: SECURITY & URL FILTER ---------- */}
            {activeTab === 'security' && (
              <div className="space-y-4">
                {/* Security Audit Card */}
                <div className="rounded-3xl bg-white dark:bg-[#111B20] border border-slate-200/80 dark:border-slate-800/90 p-4 space-y-3 shadow-xs">
                  <div className="flex items-center justify-between">
                    <div className="flex items-center gap-2.5">
                      <div className="w-10 h-10 rounded-2xl bg-emerald-50 dark:bg-emerald-950/60 text-emerald-700 dark:text-emerald-400 flex items-center justify-center">
                        <ShieldCheck className="w-5 h-5" />
                      </div>
                      <div>
                        <h3 className="text-sm font-bold text-slate-900 dark:text-slate-100">
                          {t.securityTitle}
                        </h3>
                        <p className="text-[11px] font-semibold text-emerald-700 dark:text-emerald-400">
                          {t.networkSecureStatus}
                        </p>
                      </div>
                    </div>
                  </div>

                  <div className="space-y-2 pt-1">
                    {[
                      t.securityCheckPassword,
                      t.securityCheckEncryption,
                      t.securityCheckWps,
                      t.securityCheckWhitelistGuard,
                    ].map((item, idx) => (
                      <div
                        key={idx}
                        className="flex items-center gap-2 text-xs text-slate-600 dark:text-slate-300 bg-[#F4F7F6] dark:bg-[#0D161A] px-3 py-2 rounded-2xl"
                      >
                        <CheckCircle2 className="w-3.5 h-3.5 text-emerald-600 dark:text-emerald-400 shrink-0" />
                        <span>{item}</span>
                      </div>
                    ))}
                  </div>
                </div>

                {/* Line vs Actual Speed Card */}
                <div className="rounded-3xl bg-white dark:bg-[#111B20] border border-slate-200/80 dark:border-slate-800/90 p-4 space-y-3 shadow-xs">
                  <div className="flex items-center justify-between">
                    <span className="text-xs font-bold text-slate-900 dark:text-slate-100">
                      {t.lineVsActual}
                    </span>
                    <button
                      type="button"
                      onClick={() => setShowSpeedModal(true)}
                      className="text-[11px] font-semibold text-emerald-700 dark:text-emerald-400 hover:underline"
                    >
                      {t.startSpeedTest}
                    </button>
                  </div>
                  <div className="grid grid-cols-2 gap-2.5">
                    <div className="p-3 rounded-2xl bg-[#F4F7F6] dark:bg-[#0D161A]">
                      <div className="text-[10px] text-slate-400">{t.lineSpeedLabel}</div>
                      <div className="text-lg font-bold text-slate-900 dark:text-slate-100 tabular-nums" dir="ltr">
                        {telemetry.lineDownMbps} <span className="text-[11px] font-normal text-slate-400">Mbps</span>
                      </div>
                    </div>
                    <div className="p-3 rounded-2xl bg-[#F4F7F6] dark:bg-[#0D161A]">
                      <div className="text-[10px] text-slate-400">{t.actualSpeedLabel}</div>
                      <div className="text-lg font-bold text-emerald-700 dark:text-emerald-400 tabular-nums" dir="ltr">
                        {speedTestResult ? speedTestResult.downloadMbps : '—'}{' '}
                        <span className="text-[11px] font-normal text-slate-400">Mbps</span>
                      </div>
                    </div>
                  </div>
                </div>

                {/* Website / URL Filter Card */}
                <div className="rounded-3xl bg-white dark:bg-[#111B20] border border-slate-200/80 dark:border-slate-800/90 p-4 space-y-3 shadow-xs">
                  <div>
                    <h3 className="text-sm font-bold text-slate-900 dark:text-slate-100">
                      {t.urlFilterTitle}
                    </h3>
                    <p className="text-[11px] text-slate-500 dark:text-slate-400 mt-0.5">
                      {t.urlFilterHint}
                    </p>
                  </div>

                  <div className="flex gap-2">
                    <input
                      type="text"
                      dir="ltr"
                      value={urlInput}
                      onChange={(e) => setUrlInput(e.target.value)}
                      placeholder={t.urlFilterPlaceholder}
                      className="flex-1 rounded-2xl border border-slate-200 dark:border-slate-700/80 bg-[#F4F7F6] dark:bg-[#0D161A] px-3 py-2 text-xs text-slate-900 dark:text-slate-100 focus:outline-none"
                    />
                    <button
                      type="button"
                      onClick={() => {
                        if (!urlInput.trim()) return;
                        onAddBlockedUrl(urlInput.trim());
                        setUrlInput('');
                      }}
                      className="px-4 py-2 rounded-2xl bg-emerald-700 dark:bg-emerald-500 text-white dark:text-slate-950 text-xs font-semibold"
                    >
                      {t.addUrlBtn}
                    </button>
                  </div>

                  {blockedUrls.length === 0 ? (
                    <p className="text-xs text-slate-400 text-center py-2">{t.noUrlsBlocked}</p>
                  ) : (
                    <div className="space-y-1.5">
                      {blockedUrls.map((domain) => (
                        <div
                          key={domain}
                          className="flex items-center justify-between px-3 py-2 rounded-2xl bg-[#F4F7F6] dark:bg-[#0D161A]"
                        >
                          <span className="text-xs font-mono text-slate-800 dark:text-slate-200" dir="ltr">
                            {domain}
                          </span>
                          <button
                            type="button"
                            onClick={() => onRemoveBlockedUrl(domain)}
                            className="text-slate-400 hover:text-red-500"
                          >
                            <Trash2 className="w-3.5 h-3.5" />
                          </button>
                        </div>
                      ))}
                    </div>
                  )}
                </div>
              </div>
            )}

            {/* ---------- TAB 4: SCHEDULES & DAILY REBOOT ---------- */}
            {activeTab === 'schedules' && (
              <div className="space-y-3.5">
                <div className="grid grid-cols-2 gap-2">
                  <button
                    type="button"
                    onClick={() => {
                      const firstEligible = devices.find((d) => !d.isThisDevice);
                      setSchedMac(firstEligible?.mac ?? '');
                      setSchedStart('00:00');
                      setSchedEnd('07:00');
                      setScheduleModalMode('BLOCK_DEVICE');
                    }}
                    className="py-2.5 px-3 rounded-2xl bg-emerald-700 dark:bg-emerald-500 text-white dark:text-slate-950 text-xs font-semibold flex items-center justify-center gap-1.5"
                  >
                    <Plus className="w-3.5 h-3.5" />
                    <span>{t.addScheduleBtn}</span>
                  </button>

                  <button
                    type="button"
                    onClick={() => {
                      setSchedStart('04:00');
                      setSchedEnd('04:05');
                      setScheduleModalMode('DAILY_REBOOT');
                    }}
                    className="py-2.5 px-3 rounded-2xl bg-white dark:bg-[#111B20] border border-slate-200/80 dark:border-slate-800 text-slate-800 dark:text-slate-200 text-xs font-semibold flex items-center justify-center gap-1.5"
                  >
                    <Power className="w-3.5 h-3.5 text-amber-600 dark:text-amber-400" />
                    <span>{t.addRebootScheduleBtn}</span>
                  </button>
                </div>

                {schedules.length === 0 ? (
                  <div className="rounded-3xl bg-white dark:bg-[#111B20] border border-slate-200/80 dark:border-slate-800 p-8 text-center text-xs text-slate-500">
                    {t.noSchedulesYet}
                  </div>
                ) : (
                  <div className="space-y-2.5">
                    {schedules.map((s) => (
                      <div
                        key={s.id}
                        className="rounded-3xl bg-white dark:bg-[#111B20] border border-slate-200/80 dark:border-slate-800/90 p-3.5 flex items-center justify-between gap-2.5"
                      >
                        <div className="flex items-center gap-2.5 min-w-0">
                          <div
                            className={`w-9 h-9 rounded-2xl flex items-center justify-center shrink-0 ${
                              s.type === 'DAILY_REBOOT'
                                ? 'bg-amber-50 dark:bg-amber-950/50 text-amber-600 dark:text-amber-400'
                                : 'bg-emerald-50 dark:bg-emerald-950/50 text-emerald-700 dark:text-emerald-400'
                            }`}
                          >
                            {s.type === 'DAILY_REBOOT' ? (
                              <Power className="w-4 h-4" />
                            ) : (
                              <Clock className="w-4 h-4" />
                            )}
                          </div>
                          <div className="min-w-0">
                            <div className="text-xs font-bold text-slate-900 dark:text-slate-100 truncate">
                              {s.type === 'DAILY_REBOOT' ? t.dailyRebootLabel : s.deviceLabel}
                            </div>
                            <div className="text-[11px] font-mono text-slate-500 dark:text-slate-400" dir="ltr">
                              {t.dailyLabel} ·{' '}
                              {s.type === 'DAILY_REBOOT' ? s.startTime : `${s.startTime} → ${s.endTime}`}
                            </div>
                          </div>
                        </div>

                        <div className="flex items-center gap-2 shrink-0">
                          <button
                            type="button"
                            onClick={() => onToggleSchedule(s.id)}
                            className={`w-10 h-6 rounded-full p-0.5 transition-colors ${
                              s.enabled ? 'bg-emerald-600' : 'bg-slate-300 dark:bg-slate-700'
                            }`}
                          >
                            <div
                              className={`w-5 h-5 rounded-full bg-white shadow-xs transition-transform ${
                                s.enabled
                                  ? lang === 'ar'
                                    ? '-translate-x-4'
                                    : 'translate-x-4'
                                  : 'translate-x-0'
                              }`}
                            />
                          </button>
                          <button
                            type="button"
                            onClick={() => onDeleteSchedule(s.id)}
                            className="text-slate-400 hover:text-red-500"
                          >
                            <Trash2 className="w-4 h-4" />
                          </button>
                        </div>
                      </div>
                    ))}
                  </div>
                )}

                <p className="text-[11px] text-slate-500 dark:text-slate-400 px-1 leading-relaxed">
                  {t.workManagerNote}
                </p>
              </div>
            )}

            {/* ---------- TAB 5: SETTINGS ---------- */}
            {activeTab === 'settings' && (
              <div className="space-y-3.5">
                {/* Saved Routers Switcher */}
                <div className="rounded-3xl bg-white dark:bg-[#111B20] border border-slate-200/80 dark:border-slate-800/90 p-4 space-y-2.5 shadow-xs">
                  <div className="text-xs font-bold text-slate-900 dark:text-slate-100">
                    {t.savedRoutersTitle}
                  </div>
                  <div className="space-y-2">
                    {savedProfiles.map((prof) => {
                      const isActive = prof.routerIp === routerIp && prof.model === model;
                      return (
                        <div
                          key={prof.id}
                          className="flex items-center justify-between gap-2 p-2.5 rounded-2xl bg-[#F4F7F6] dark:bg-[#0D161A]"
                        >
                          <div className="min-w-0">
                            <div className="text-xs font-bold text-slate-900 dark:text-slate-100 truncate">
                              {prof.label}
                            </div>
                            <div className="text-[10px] font-mono text-slate-400" dir="ltr">
                              {prof.routerIp} · {prof.username}
                            </div>
                          </div>
                          {isActive ? (
                            <span className="px-2.5 py-1 rounded-xl bg-emerald-100 dark:bg-emerald-950 text-emerald-800 dark:text-emerald-300 text-[10px] font-bold">
                              {t.activeRouterTag}
                            </span>
                          ) : (
                            <button
                              type="button"
                              onClick={() => onSelectProfile(prof)}
                              className="px-3 py-1.5 rounded-xl bg-white dark:bg-[#162229] border border-slate-200 dark:border-slate-700 text-[11px] font-semibold text-slate-800 dark:text-slate-200"
                            >
                              {t.switchRouterBtn}
                            </button>
                          )}
                        </div>
                      );
                    })}
                  </div>
                </div>

                {/* Theme Selector (System / Light / Dark) */}
                <div className="rounded-3xl bg-white dark:bg-[#111B20] border border-slate-200/80 dark:border-slate-800/90 p-4 space-y-2.5 shadow-xs">
                  <div className="text-xs font-bold text-slate-900 dark:text-slate-100">
                    {t.appearanceTitle}
                  </div>
                  <div className="grid grid-cols-3 gap-1.5 p-1 rounded-2xl bg-[#F4F7F6] dark:bg-[#0D161A]">
                    {(
                      [
                        { id: 'SYSTEM', label: t.themeSystem },
                        { id: 'LIGHT', label: t.themeLight },
                        { id: 'DARK', label: t.themeDark },
                      ] as { id: ThemeMode; label: string }[]
                    ).map((opt) => (
                      <button
                        key={opt.id}
                        type="button"
                        onClick={() => onThemeModeChange(opt.id)}
                        className={`py-2 rounded-xl text-[11px] font-semibold transition-colors ${
                          themeMode === opt.id
                            ? 'bg-white dark:bg-[#18262E] text-emerald-700 dark:text-emerald-400 shadow-xs'
                            : 'text-slate-500 dark:text-slate-400'
                        }`}
                      >
                        {opt.label}
                      </button>
                    ))}
                  </div>
                </div>

                {/* Alerts & Backup */}
                <div className="rounded-3xl bg-white dark:bg-[#111B20] border border-slate-200/80 dark:border-slate-800/90 p-4 space-y-3 shadow-xs">
                  <div className="flex items-center justify-between gap-3">
                    <span className="text-xs font-medium text-slate-800 dark:text-slate-200">
                      {t.newDeviceAlertsLabel}
                    </span>
                    <button
                      type="button"
                      onClick={() => onToggleNewDeviceAlerts(!newDeviceAlertsEnabled)}
                      className={`w-10 h-6 rounded-full p-0.5 shrink-0 transition-colors ${
                        newDeviceAlertsEnabled ? 'bg-emerald-600' : 'bg-slate-300 dark:bg-slate-700'
                      }`}
                    >
                      <div
                        className={`w-5 h-5 rounded-full bg-white shadow-xs transition-transform ${
                          newDeviceAlertsEnabled
                            ? lang === 'ar'
                              ? '-translate-x-4'
                              : 'translate-x-4'
                            : 'translate-x-0'
                        }`}
                      />
                    </button>
                  </div>

                  <div className="pt-2.5 border-t border-slate-100 dark:border-slate-800/80 space-y-2">
                    <div className="text-xs font-bold text-slate-900 dark:text-slate-100">
                      {t.backupTitle}
                    </div>
                    <div className="grid grid-cols-2 gap-2">
                      <button
                        type="button"
                        onClick={onExportBackup}
                        className="py-2 rounded-2xl bg-[#F4F7F6] dark:bg-[#0D161A] text-slate-800 dark:text-slate-200 text-xs font-semibold inline-flex items-center justify-center gap-1.5"
                      >
                        <Download className="w-3.5 h-3.5" />
                        <span>{t.exportBackupBtn}</span>
                      </button>
                      <button
                        type="button"
                        onClick={() => fileInputRef.current?.click()}
                        className="py-2 rounded-2xl bg-[#F4F7F6] dark:bg-[#0D161A] text-slate-800 dark:text-slate-200 text-xs font-semibold inline-flex items-center justify-center gap-1.5"
                      >
                        <Upload className="w-3.5 h-3.5" />
                        <span>{t.importBackupBtn}</span>
                      </button>
                      <input
                        ref={fileInputRef}
                        type="file"
                        accept="application/json"
                        className="hidden"
                        onChange={(e) => {
                          const file = e.target.files?.[0];
                          if (!file) return;
                          const reader = new FileReader();
                          reader.onload = () => {
                            if (typeof reader.result === 'string') {
                              onImportBackup(reader.result);
                            }
                          };
                          reader.readAsText(file);
                          e.target.value = '';
                        }}
                      />
                    </div>
                  </div>
                </div>

                {/* Fallback Web Mode & Logout */}
                <div className="grid grid-cols-2 gap-2">
                  <button
                    type="button"
                    onClick={() => setWebModeStandalone(true)}
                    className="py-2.5 rounded-2xl bg-white dark:bg-[#111B20] border border-slate-200/80 dark:border-slate-800 text-xs font-semibold text-slate-700 dark:text-slate-200 inline-flex items-center justify-center gap-1.5"
                  >
                    <Globe className="w-3.5 h-3.5" />
                    <span>Web Mode</span>
                  </button>
                  <button
                    type="button"
                    onClick={onLogout}
                    className="py-2.5 rounded-2xl bg-red-50 dark:bg-red-950/40 border border-red-200/70 dark:border-red-900/60 text-xs font-semibold text-red-700 dark:text-red-300 inline-flex items-center justify-center gap-1.5"
                  >
                    <LogOut className="w-3.5 h-3.5" />
                    <span>{t.simLogout}</span>
                  </button>
                </div>
              </div>
            )}
          </div>
        )}
      </div>

      {/* 5-Tab Material 3 Bottom Navigation Bar */}
      {isLoggedIn && !webModeStandalone && (
        <div className="px-2 py-2 bg-white/95 dark:bg-[#101A1F]/95 backdrop-blur-md border-t border-slate-200/80 dark:border-slate-800/80 grid grid-cols-5 gap-1 shrink-0">
          {(
            [
              { id: 'dashboard', label: t.tabDashboard, icon: Home },
              { id: 'devices', label: t.tabDevices, icon: Smartphone },
              { id: 'security', label: t.tabSecurity, icon: ShieldCheck },
              { id: 'schedules', label: t.tabSchedules, icon: Clock },
              { id: 'settings', label: t.tabSettings, icon: Settings },
            ] as { id: ActiveTab; label: string; icon: React.ComponentType<{ className?: string }> }[]
          ).map((tab) => {
            const Icon = tab.icon;
            const active = activeTab === tab.id;
            return (
              <button
                key={tab.id}
                type="button"
                onClick={() => setActiveTab(tab.id)}
                className="flex flex-col items-center justify-center py-1 gap-1"
              >
                <div
                  className={`px-3 py-1 rounded-2xl transition-colors ${
                    active
                      ? 'bg-emerald-100 dark:bg-emerald-950/80 text-emerald-800 dark:text-emerald-300'
                      : 'text-slate-500 dark:text-slate-400'
                  }`}
                >
                  <Icon className="w-4 h-4" />
                </div>
                <span
                  className={`text-[10px] font-semibold truncate max-w-full ${
                    active
                      ? 'text-emerald-800 dark:text-emerald-300'
                      : 'text-slate-500 dark:text-slate-400'
                  }`}
                >
                  {tab.label}
                </span>
              </button>
            );
          })}
        </div>
      )}

      {/* ================= MODALS & OVERLAYS ================= */}

      {/* Speed Test Gauge Modal (Apple/Google Arabic design) */}
      {showSpeedModal && (
        <div className="absolute inset-0 z-30 bg-slate-950/50 backdrop-blur-xs flex items-end justify-center p-3">
          <div className="w-full rounded-[2rem] bg-white dark:bg-[#111B20] border border-slate-200/80 dark:border-slate-800 p-5 space-y-4 shadow-2xl">
            <div className="flex items-center justify-between">
              <div>
                <h3 className="text-base font-bold text-slate-900 dark:text-slate-100">
                  {t.speedTestTitle}
                </h3>
                <p className="text-[11px] text-slate-500 dark:text-slate-400">{wifiSettings.ssid24}</p>
              </div>
              <button
                type="button"
                onClick={() => setShowSpeedModal(false)}
                className="w-8 h-8 rounded-full bg-slate-100 dark:bg-slate-800 flex items-center justify-center text-slate-500"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            {/* Circular Semi-Arc Gauge */}
            <div className="flex flex-col items-center pt-2">
              <div className="relative w-52 h-28 flex items-end justify-center">
                <svg viewBox="0 0 200 112" className="w-full h-full overflow-visible">
                  <path
                    d="M 20 100 A 80 80 0 0 1 180 100"
                    fill="none"
                    stroke="currentColor"
                    className="text-slate-200 dark:text-slate-800"
                    strokeWidth="14"
                    strokeLinecap="round"
                  />
                  <path
                    d="M 20 100 A 80 80 0 0 1 180 100"
                    fill="none"
                    stroke="#0D7A66"
                    strokeWidth="14"
                    strokeLinecap="round"
                    strokeDasharray={gaugeArcLength}
                    strokeDashoffset={gaugeArcLength * (1 - gaugeProgress)}
                    style={{ transition: 'stroke-dashoffset 220ms ease-out' }}
                  />
                </svg>
                <div className="absolute bottom-1 text-center">
                  <div className="text-3xl font-extrabold text-slate-900 dark:text-slate-100 tabular-nums" dir="ltr">
                    {activeGaugeMbps.toFixed(0)}
                  </div>
                  <div className="text-[11px] font-medium text-slate-400">Mbps</div>
                </div>
              </div>
            </div>

            <div className="grid grid-cols-3 gap-2 text-center">
              <div className="p-2.5 rounded-2xl bg-[#F4F7F6] dark:bg-[#0D161A]">
                <div className="text-[10px] text-slate-400">{t.downloadLabel}</div>
                <div className="text-xs font-bold text-slate-900 dark:text-slate-100 tabular-nums" dir="ltr">
                  {speedTestResult ? `${speedTestResult.downloadMbps} Mbps` : '—'}
                </div>
              </div>
              <div className="p-2.5 rounded-2xl bg-[#F4F7F6] dark:bg-[#0D161A]">
                <div className="text-[10px] text-slate-400">{t.pingLabel}</div>
                <div className="text-xs font-bold text-slate-900 dark:text-slate-100 tabular-nums" dir="ltr">
                  {speedTestResult ? `${speedTestResult.pingMs} ms` : '—'}
                </div>
              </div>
              <div className="p-2.5 rounded-2xl bg-[#F4F7F6] dark:bg-[#0D161A]">
                <div className="text-[10px] text-slate-400">{t.uploadLabel}</div>
                <div className="text-xs font-bold text-slate-900 dark:text-slate-100 tabular-nums" dir="ltr">
                  {speedTestResult ? `${speedTestResult.uploadMbps} Mbps` : '—'}
                </div>
              </div>
            </div>

            <button
              type="button"
              disabled={isTestingSpeed}
              onClick={onRunSpeedTest}
              className="w-full py-3 rounded-2xl bg-emerald-700 hover:bg-emerald-800 dark:bg-emerald-500 text-white dark:text-slate-950 text-xs font-bold transition-colors disabled:opacity-60"
            >
              {isTestingSpeed ? t.testingSpeed : t.startSpeedTest}
            </button>
          </div>
        </div>
      )}

      {/* Wi-Fi Settings Modal */}
      {showWifiModal && (
        <div className="absolute inset-0 z-30 bg-slate-950/50 backdrop-blur-xs flex items-end justify-center p-3">
          <div className="w-full rounded-[2rem] bg-white dark:bg-[#111B20] border border-slate-200/80 dark:border-slate-800 p-5 space-y-3.5 shadow-2xl">
            <div className="flex items-center justify-between">
              <h3 className="text-sm font-bold text-slate-900 dark:text-slate-100">
                {t.wifiSettingsTitle}
              </h3>
              <button
                type="button"
                onClick={() => setShowWifiModal(false)}
                className="text-slate-400 hover:text-slate-700"
              >
                <X className="w-4 h-4" />
              </button>
            </div>
            <div className="space-y-2.5">
              <div>
                <label className="block text-[11px] font-semibold text-slate-500 mb-1">
                  {t.wifiSsidLabel}
                </label>
                <input
                  type="text"
                  value={wifiDraft.ssid24}
                  onChange={(e) => setWifiDraft({ ...wifiDraft, ssid24: e.target.value })}
                  className="w-full rounded-2xl border border-slate-200 dark:border-slate-700 bg-[#F4F7F6] dark:bg-[#0D161A] px-3 py-2 text-xs text-slate-900 dark:text-slate-100"
                />
              </div>
              <div>
                <label className="block text-[11px] font-semibold text-slate-500 mb-1">
                  {t.wifiPasswordLabel}
                </label>
                <input
                  type="password"
                  value={wifiDraft.password}
                  onChange={(e) => setWifiDraft({ ...wifiDraft, password: e.target.value })}
                  placeholder="••••••••"
                  className="w-full rounded-2xl border border-slate-200 dark:border-slate-700 bg-[#F4F7F6] dark:bg-[#0D161A] px-3 py-2 text-xs text-slate-900 dark:text-slate-100"
                />
              </div>
              <label className="flex items-center justify-between pt-1 cursor-pointer">
                <span className="text-xs text-slate-700 dark:text-slate-300">{t.wifiHideSsid}</span>
                <input
                  type="checkbox"
                  checked={wifiDraft.hidden}
                  onChange={(e) => setWifiDraft({ ...wifiDraft, hidden: e.target.checked })}
                  className="accent-emerald-700"
                />
              </label>
            </div>
            <div className="flex gap-2 pt-1">
              <button
                type="button"
                onClick={() => setShowWifiModal(false)}
                className="flex-1 py-2.5 rounded-2xl bg-slate-100 dark:bg-slate-800 text-xs font-semibold text-slate-700 dark:text-slate-200"
              >
                {t.cancelBtn}
              </button>
              <button
                type="button"
                onClick={() => {
                  onSaveWifiSettings(wifiDraft);
                  setShowWifiModal(false);
                }}
                className="flex-1 py-2.5 rounded-2xl bg-emerald-700 dark:bg-emerald-500 text-white dark:text-slate-950 text-xs font-bold"
              >
                {t.saveBtn}
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Confirm Reboot Modal */}
      {showRebootConfirm && (
        <div className="absolute inset-0 z-30 bg-slate-950/50 backdrop-blur-xs flex items-center justify-center p-5">
          <div className="w-full rounded-3xl bg-white dark:bg-[#111B20] border border-slate-200/80 dark:border-slate-800 p-5 space-y-3 shadow-2xl">
            <h3 className="text-sm font-bold text-slate-900 dark:text-slate-100">
              {t.rebootConfirmTitle}
            </h3>
            <p className="text-xs text-slate-500 dark:text-slate-400 leading-relaxed">
              {t.rebootConfirmBody}
            </p>
            <div className="flex gap-2 pt-1">
              <button
                type="button"
                onClick={() => setShowRebootConfirm(false)}
                className="flex-1 py-2.5 rounded-2xl bg-slate-100 dark:bg-slate-800 text-xs font-semibold text-slate-700 dark:text-slate-200"
              >
                {t.cancelBtn}
              </button>
              <button
                type="button"
                onClick={() => {
                  setShowRebootConfirm(false);
                  onRebootRouter();
                }}
                className="flex-1 py-2.5 rounded-2xl bg-amber-600 text-white text-xs font-bold"
              >
                {t.rebootRouter}
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Confirm Block Device Modal */}
      {confirmBlockDevice && (
        <div className="absolute inset-0 z-30 bg-slate-950/50 backdrop-blur-xs flex items-center justify-center p-5">
          <div className="w-full rounded-3xl bg-white dark:bg-[#111B20] border border-slate-200/80 dark:border-slate-800 p-5 space-y-3 shadow-2xl">
            <div className="flex items-center gap-2 text-red-600 dark:text-red-400">
              <ShieldAlert className="w-5 h-5" />
              <h3 className="text-sm font-bold">{t.confirmBlockTitle}</h3>
            </div>
            <p className="text-xs font-bold text-slate-900 dark:text-slate-100">
              {displayNameFor(confirmBlockDevice)} ({confirmBlockDevice.mac})
            </p>
            <p className="text-xs text-slate-500 dark:text-slate-400 leading-relaxed">
              {t.confirmBlockBody}
            </p>
            <p className="text-[11px] text-emerald-700 dark:text-emerald-400 leading-relaxed">
              {t.confirmBlockPreserve}
            </p>
            <div className="flex gap-2 pt-1">
              <button
                type="button"
                onClick={() => setConfirmBlockDevice(null)}
                className="flex-1 py-2.5 rounded-2xl bg-slate-100 dark:bg-slate-800 text-xs font-semibold text-slate-700 dark:text-slate-200"
              >
                {t.cancelBtn}
              </button>
              <button
                type="button"
                onClick={() => {
                  const mac = confirmBlockDevice.mac;
                  setConfirmBlockDevice(null);
                  onToggleBlock(mac, true);
                }}
                className="flex-1 py-2.5 rounded-2xl bg-red-600 text-white text-xs font-bold"
              >
                {t.blockBtn}
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Edit Device Nickname Modal */}
      {editingDevice && (
        <div className="absolute inset-0 z-30 bg-slate-950/50 backdrop-blur-xs flex items-center justify-center p-5">
          <div className="w-full rounded-3xl bg-white dark:bg-[#111B20] border border-slate-200/80 dark:border-slate-800 p-5 space-y-3 shadow-2xl">
            <h3 className="text-sm font-bold text-slate-900 dark:text-slate-100">
              {t.editNickname}
            </h3>
            <input
              type="text"
              value={nicknameDraft}
              onChange={(e) => setNicknameDraft(e.target.value)}
              placeholder={t.nicknamePlaceholder}
              className="w-full rounded-2xl border border-slate-200 dark:border-slate-700 bg-[#F4F7F6] dark:bg-[#0D161A] px-3.5 py-2.5 text-xs text-slate-900 dark:text-slate-100"
            />
            <div className="flex gap-2">
              <button
                type="button"
                onClick={() => setEditingDevice(null)}
                className="flex-1 py-2.5 rounded-2xl bg-slate-100 dark:bg-slate-800 text-xs font-semibold text-slate-700 dark:text-slate-200"
              >
                {t.cancelBtn}
              </button>
              <button
                type="button"
                onClick={() => {
                  onSaveNickname(editingDevice.mac, nicknameDraft);
                  setEditingDevice(null);
                }}
                className="flex-1 py-2.5 rounded-2xl bg-emerald-700 dark:bg-emerald-500 text-white dark:text-slate-950 text-xs font-bold"
              >
                {t.saveBtn}
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Add Schedule / Daily Reboot Modal */}
      {scheduleModalMode && (
        <div className="absolute inset-0 z-30 bg-slate-950/50 backdrop-blur-xs flex items-end justify-center p-3">
          <div className="w-full rounded-[2rem] bg-white dark:bg-[#111B20] border border-slate-200/80 dark:border-slate-800 p-5 space-y-3 shadow-2xl">
            <h3 className="text-sm font-bold text-slate-900 dark:text-slate-100">
              {scheduleModalMode === 'DAILY_REBOOT' ? t.dailyRebootLabel : t.addScheduleBtn}
            </h3>
            {scheduleModalMode === 'BLOCK_DEVICE' && (
              <div>
                <label className="block text-[11px] font-semibold text-slate-500 mb-1">
                  {t.selectDeviceLabel}
                </label>
                <select
                  value={schedMac}
                  onChange={(e) => setSchedMac(e.target.value)}
                  className="w-full rounded-2xl border border-slate-200 dark:border-slate-700 bg-[#F4F7F6] dark:bg-[#0D161A] px-3 py-2 text-xs text-slate-900 dark:text-slate-100"
                >
                  {devices
                    .filter((d) => !d.isThisDevice)
                    .map((d) => (
                      <option key={d.mac} value={d.mac}>
                        {displayNameFor(d)} ({d.ip})
                      </option>
                    ))}
                </select>
              </div>
            )}

            <div className="grid grid-cols-2 gap-2">
              <div>
                <label className="block text-[11px] font-semibold text-slate-500 mb-1">
                  {t.startTimeLabel}
                </label>
                <input
                  type="time"
                  value={schedStart}
                  onChange={(e) => setSchedStart(e.target.value)}
                  className="w-full rounded-2xl border border-slate-200 dark:border-slate-700 bg-[#F4F7F6] dark:bg-[#0D161A] px-3 py-2 text-xs text-slate-900 dark:text-slate-100"
                />
              </div>
              {scheduleModalMode === 'BLOCK_DEVICE' && (
                <div>
                  <label className="block text-[11px] font-semibold text-slate-500 mb-1">
                    {t.endTimeLabel}
                  </label>
                  <input
                    type="time"
                    value={schedEnd}
                    onChange={(e) => setSchedEnd(e.target.value)}
                    className="w-full rounded-2xl border border-slate-200 dark:border-slate-700 bg-[#F4F7F6] dark:bg-[#0D161A] px-3 py-2 text-xs text-slate-900 dark:text-slate-100"
                  />
                </div>
              )}
            </div>

            <div className="flex gap-2 pt-1">
              <button
                type="button"
                onClick={() => setScheduleModalMode(null)}
                className="flex-1 py-2.5 rounded-2xl bg-slate-100 dark:bg-slate-800 text-xs font-semibold text-slate-700 dark:text-slate-200"
              >
                {t.cancelBtn}
              </button>
              <button
                type="button"
                onClick={() => {
                  if (scheduleModalMode === 'DAILY_REBOOT') {
                    onAddSchedule('ROUTER_REBOOT', t.dailyRebootLabel, schedStart, schedStart, 'DAILY_REBOOT');
                  } else {
                    const dev = devices.find((d) => d.mac === schedMac);
                    if (dev) {
                      onAddSchedule(dev.mac, displayNameFor(dev), schedStart, schedEnd, 'BLOCK_DEVICE');
                    }
                  }
                  setScheduleModalMode(null);
                }}
                className="flex-1 py-2.5 rounded-2xl bg-emerald-700 dark:bg-emerald-500 text-white dark:text-slate-950 text-xs font-bold"
              >
                {t.saveBtn}
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Hidden HTTP Debug Log Drawer */}
      {showDebugLog && (
        <div className="absolute inset-0 z-40 bg-[#0A1114] text-slate-100 flex flex-col">
          <div className="px-4 py-3.5 border-b border-slate-800 flex items-center justify-between gap-2">
            <div>
              <h3 className="text-sm font-bold">{t.debugLogTitle}</h3>
              <p className="text-[10px] text-slate-400">{t.debugLogSubtitle}</p>
            </div>
            <button
              type="button"
              onClick={onCloseDebugLog}
              className="w-8 h-8 rounded-full bg-slate-800 flex items-center justify-center text-slate-300"
            >
              <X className="w-4 h-4" />
            </button>
          </div>
          <div className="px-4 py-2 border-b border-slate-800 flex items-center gap-2">
            <button
              type="button"
              onClick={handleCopyAllLogs}
              className="px-3 py-1.5 rounded-xl bg-emerald-600 text-white text-[11px] font-semibold inline-flex items-center gap-1.5"
            >
              <Copy className="w-3.5 h-3.5" />
              <span>{copiedLogs ? t.copiedLabel : t.copyLogsBtn}</span>
            </button>
            <button
              type="button"
              onClick={onClearDebugLogs}
              className="px-3 py-1.5 rounded-xl bg-slate-800 text-slate-300 text-[11px] font-semibold"
            >
              {t.clearLogsBtn}
            </button>
          </div>
          <div className="flex-1 overflow-y-auto p-3 space-y-2.5 font-mono text-[10px]" dir="ltr">
            {httpLogs.length === 0 ? (
              <div className="text-center text-slate-500 py-10">{t.noLogsYet}</div>
            ) : (
              httpLogs.map((l) => (
                <div key={l.id} className="p-3 rounded-2xl bg-slate-900 border border-slate-800 space-y-1">
                  <div className="flex justify-between">
                    <span className={l.statusCode >= 200 && l.statusCode < 300 ? 'text-emerald-400' : 'text-red-400'}>
                      {l.method} {l.statusCode || 'ERR'} · {l.durationMs}ms
                    </span>
                    <span className="text-slate-500">{l.timestamp}</span>
                  </div>
                  <div className="text-sky-300 break-all">{l.url}</div>
                  {l.requestBody && <div className="text-amber-300/90 break-all">REQ: {l.requestBody}</div>}
                  <div className="text-slate-300 break-all whitespace-pre-wrap">{l.responseBody}</div>
                </div>
              ))
            )}
          </div>
        </div>
      )}
    </div>
  );
};
