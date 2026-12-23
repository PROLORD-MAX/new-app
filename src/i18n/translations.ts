export type Lang = 'ar' | 'en';

export interface Translations {
  appName: string;
  navInteractive: string;
  navAndroidProject: string;
  navDriverGuide: string;
  downloadZip: string;
  downloadingZip: string;
  // Language & Theme
  langLabel: string;
  themeDark: string;
  themeLight: string;
  themeSystem: string;
  // Login screen
  loginHeading: string;
  loginSubheading: string;
  routerIpLabel: string;
  autoDetectedHint: string;
  routerModelLabel: string;
  ispLabel: string;
  usernameLabel: string;
  passwordLabel: string;
  passwordPlaceholder: string;
  rememberMeLabel: string;
  signInBtn: string;
  signingInBtn: string;
  webModeBtn: string;
  localOnlyBadge: string;
  // 5-Tab Bottom Navigation
  tabDashboard: string;
  tabDevices: string;
  tabSecurity: string;
  tabSchedules: string;
  tabSettings: string;
  // Dashboard
  connectedToRouter: string;
  everythingSetUp: string;
  copyIp: string;
  liveTraffic: string;
  downloadLabel: string;
  uploadLabel: string;
  signalLabel: string;
  devicesCountLabel: string;
  blockedCountLabel: string;
  quickActions: string;
  rebootRouter: string;
  rebootConfirmTitle: string;
  rebootConfirmBody: string;
  rebootSent: string;
  speedTestTitle: string;
  speedTestSubtitle: string;
  startSpeedTest: string;
  testingSpeed: string;
  pingLabel: string;
  lineVsActual: string;
  lineSpeedLabel: string;
  actualSpeedLabel: string;
  wifiSettingsTitle: string;
  wifiSsidLabel: string;
  wifiPasswordLabel: string;
  wifiHideSsid: string;
  wifiSavedBanner: string;
  // Devices screen
  searchPlaceholder: string;
  filterAll: string;
  filterOnline: string;
  filterBlocked: string;
  filterOffline: string;
  refreshNow: string;
  autoRefreshIn: string;
  thisDeviceTag: string;
  selfBlockProtected: string;
  statusOnline: string;
  statusBlocked: string;
  statusOffline: string;
  connWifi24: string;
  connWifi5: string;
  connLan: string;
  editNickname: string;
  nicknamePlaceholder: string;
  confirmBlockTitle: string;
  confirmBlockBody: string;
  confirmBlockPreserve: string;
  blockBtn: string;
  unblockBtn: string;
  cancelBtn: string;
  saveBtn: string;
  verifyingRouterState: string;
  noDevicesMatch: string;
  noBlockedYet: string;
  offlineBlockedNote: string;
  newDeviceAlertTitle: string;
  newDeviceAlertDismiss: string;
  simulateNewDeviceBtn: string;
  // Security & URL Filter
  securityTitle: string;
  networkSecureStatus: string;
  securityCheckPassword: string;
  securityCheckEncryption: string;
  securityCheckWps: string;
  securityCheckWhitelistGuard: string;
  urlFilterTitle: string;
  urlFilterHint: string;
  urlFilterPlaceholder: string;
  addUrlBtn: string;
  noUrlsBlocked: string;
  // Schedules
  schedulesTitle: string;
  addScheduleBtn: string;
  addRebootScheduleBtn: string;
  dailyRebootLabel: string;
  dailyLabel: string;
  selectDeviceLabel: string;
  startTimeLabel: string;
  endTimeLabel: string;
  noSchedulesYet: string;
  workManagerNote: string;
  // Settings
  savedRoutersTitle: string;
  switchRouterBtn: string;
  activeRouterTag: string;
  appearanceTitle: string;
  alertsTitle: string;
  newDeviceAlertsLabel: string;
  backupTitle: string;
  exportBackupBtn: string;
  importBackupBtn: string;
  backupExportedMsg: string;
  backupImportedMsg: string;
  // Web mode
  webModeTitle: string;
  webModeNotice: string;
  backToLogin: string;
  // Debug log
  debugLogTitle: string;
  debugLogSubtitle: string;
  longPressHint: string;
  copyLogsBtn: string;
  copiedLabel: string;
  clearLogsBtn: string;
  noLogsYet: string;
  // Simulator panel
  simPanelTitle: string;
  simPanelSubtitle: string;
  simConditionLabel: string;
  simNormal: string;
  simWrongPass: string;
  simUnreachable: string;
  simSessionActive: string;
  simSessionExpired: string;
  simWhitelistGuard: string;
  simOwnPhoneIp: string;
  simLiveHttpTitle: string;
  simOpenDebugLog: string;
  simLogout: string;
  // Errors
  errWrongPassword: string;
  errEmptyPassword: string;
  errUnreachable: string;
  errSessionActive: string;
  errNonPrivateIp: string;
  errWhitelistGuard: string;
  errSessionRelogged: string;
  // Explorer & Guide
  explorerTitle: string;
  explorerSubtitle: string;
  filesCount: string;
  copyFileBtn: string;
  guideTitle: string;
  guideSubtitle: string;
}

export const TRANSLATIONS: Record<Lang, Translations> = {
  ar: {
    appName: 'حارس الراوتر',
    navInteractive: 'التطبيق التفاعلي',
    navAndroidProject: 'مشروع أندرويد',
    navDriverGuide: 'دليل المشغّلات',
    downloadZip: 'تحميل مشروع Gradle',
    downloadingZip: 'جارٍ التجهيز...',
    langLabel: 'English',
    themeDark: 'داكن',
    themeLight: 'فاتح',
    themeSystem: 'تلقائي',
    loginHeading: 'تسجيل الدخول إلى الراوتر',
    loginSubheading: 'اتصال مباشر عبر الواي فاي المنزلي فقط — بدون سحابة أو خوادم خارجية.',
    routerIpLabel: 'عنوان الراوتر (Gateway IP)',
    autoDetectedHint: 'تم اكتشافه تلقائياً من اتصال Wi-Fi (قابل للتعديل)',
    routerModelLabel: 'موديل الراوتر',
    ispLabel: 'مزود الخدمة (ISP)',
    usernameLabel: 'اسم المستخدم (Admin)',
    passwordLabel: 'كلمة المرور',
    passwordPlaceholder: 'أدخل كلمة مرور الراوتر (غير محفوظة مسبقاً)',
    rememberMeLabel: 'تذكر بيانات الدخول (مشفّرة عبر Android Keystore على الجهاز فقط)',
    signInBtn: 'تسجيل الدخول',
    signingInBtn: 'جارٍ المصادقة مع الراوتر...',
    webModeBtn: 'فتح وضع المتصفح (Web Mode)',
    localOnlyBadge: 'شبكة محلية فقط · بدون تتبع',
    tabDashboard: 'الرئيسية',
    tabDevices: 'الأجهزة',
    tabSecurity: 'الأمان',
    tabSchedules: 'الجدولة',
    tabSettings: 'الإعدادات',
    connectedToRouter: 'متصل بالراوتر',
    everythingSetUp: 'كل شيء جاهز',
    copyIp: 'نسخ IP',
    liveTraffic: 'الاستهلاك اللحظي',
    downloadLabel: 'التنزيل',
    uploadLabel: 'الرفع',
    signalLabel: 'الإشارة',
    devicesCountLabel: 'الأجهزة',
    blockedCountLabel: 'المحظورة',
    quickActions: 'إجراءات سريعة',
    rebootRouter: 'إعادة التشغيل',
    rebootConfirmTitle: 'إعادة تشغيل الراوتر؟',
    rebootConfirmBody: 'سينقطع الواي فاي لمدة 60 إلى 90 ثانية تقريباً حتى يعيد الراوتر التشغيل.',
    rebootSent: 'تم إرسال أمر إعادة التشغيل إلى الراوتر بنجاح.',
    speedTestTitle: 'اختبار السرعة',
    speedTestSubtitle: 'اختبار يدوي اختياري لقياس سرعة التنزيل والرفع والاستجابة (Ping).',
    startSpeedTest: 'ابدأ الاختبار',
    testingSpeed: 'جارٍ قياس السرعة...',
    pingLabel: 'البينغ',
    lineVsActual: 'مقارنة سرعة الخط بالسرعة الفعلية',
    lineSpeedLabel: 'سرعة الخط',
    actualSpeedLabel: 'السرعة الفعلية',
    wifiSettingsTitle: 'إعدادات الواي فاي',
    wifiSsidLabel: 'اسم الشبكة (SSID)',
    wifiPasswordLabel: 'كلمة مرور الواي فاي الجديدة (اختياري)',
    wifiHideSsid: 'إخفاء اسم الشبكة (Hidden SSID)',
    wifiSavedBanner: 'تم حفظ إعدادات الواي فاي على الراوتر بنجاح.',
    searchPlaceholder: 'ابحث بالاسم أو IP أو MAC أو الشركة...',
    filterAll: 'الكل',
    filterOnline: 'متصل',
    filterBlocked: 'محظور',
    filterOffline: 'غير متصل',
    refreshNow: 'تحديث الآن',
    autoRefreshIn: 'تحديث تلقائي خلال',
    thisDeviceTag: 'هذا الجهاز',
    selfBlockProtected: 'محمي من الحظر التلقائي لتجنب قطع الاتصال عن هاتفك',
    statusOnline: 'متصل',
    statusBlocked: 'محظور',
    statusOffline: 'غير متصل',
    connWifi24: 'واي فاي 2.4G',
    connWifi5: 'واي فاي 5G',
    connLan: 'كابل LAN',
    editNickname: 'تعديل اسم الجهاز',
    nicknamePlaceholder: 'مثال: موبايل أحمد',
    confirmBlockTitle: 'تأكيد حظر الإنترنت؟',
    confirmBlockBody: 'سيتم قطع الإنترنت عن هذا الجهاز فوراً باستخدام القائمة السوداء (MAC Blacklist) في الراوتر.',
    confirmBlockPreserve: 'سيتم قراءة القواعد الحالية أولاً والحفاظ عليها، ولن يتم أبداً تفعيل وضع القائمة البيضاء.',
    blockBtn: 'حظر الجهاز',
    unblockBtn: 'إلغاء الحظر',
    cancelBtn: 'إلغاء',
    saveBtn: 'حفظ',
    verifyingRouterState: 'جارٍ إعادة قراءة حالة الراوتر للتأكيد...',
    noDevicesMatch: 'لا توجد أجهزة مطابقة للبحث الحالي.',
    noBlockedYet: 'لا توجد أجهزة محظورة حالياً.',
    offlineBlockedNote: 'محظور حتى لو كان غير متصل بالشبكة حالياً',
    newDeviceAlertTitle: 'انضم جهاز جديد إلى شبكتك',
    newDeviceAlertDismiss: 'حسناً',
    simulateNewDeviceBtn: 'محاكاة دخول جهاز جديد للواي فاي',
    securityTitle: 'فحص أمان الشبكة',
    networkSecureStatus: 'شبكتك محمية وآمنة',
    securityCheckPassword: 'كلمة مرور الدخول مُفعّلة ومشفّرة عبر Keystore',
    securityCheckEncryption: 'تشفير الواي فاي WPA2/WPA3 مفعل',
    securityCheckWps: 'ثغرة WPS معطّلة لحماية الشبكة',
    securityCheckWhitelistGuard: 'حماية منع القائمة البيضاء مفعّلة',
    urlFilterTitle: 'حجب المواقع (URL Filter)',
    urlFilterHint: 'أضف نطاقاً لحجبه على مستوى الراوتر لجميع الأجهزة المتصلة.',
    urlFilterPlaceholder: 'مثال: example.com',
    addUrlBtn: 'حجب',
    noUrlsBlocked: 'لا توجد مواقع محجوبة حالياً.',
    schedulesTitle: 'الجداول التلقائية',
    addScheduleBtn: 'جدول حظر جهاز',
    addRebootScheduleBtn: 'إعادة تشغيل يومية',
    dailyRebootLabel: 'إعادة تشغيل يومية للراوتر',
    dailyLabel: 'يومياً',
    selectDeviceLabel: 'اختر الجهاز',
    startTimeLabel: 'من الساعة',
    endTimeLabel: 'إلى الساعة',
    noSchedulesYet: 'لم تقم بإنشاء جداول بعد.',
    workManagerNote: 'تُنفّذ تلقائياً على الهاتف عبر WorkManager عند الاتصال بالواي فاي المنزلي.',
    savedRoutersTitle: 'الراوترات المحفوظة',
    switchRouterBtn: 'تبديل',
    activeRouterTag: 'نشط الآن',
    appearanceTitle: 'المظهر واللغة',
    alertsTitle: 'التنبيهات المحلية',
    newDeviceAlertsLabel: 'تنبيه فوري عند دخول جهاز جديد للشبكة',
    backupTitle: 'النسخ الاحتياطي المحلي (JSON)',
    exportBackupBtn: 'نسخ احتياطي',
    importBackupBtn: 'استعادة',
    backupExportedMsg: 'تم تصدير النسخة الاحتياطية بنجاح (بدون كلمات المرور).',
    backupImportedMsg: 'تمت استعادة الأسماء والجداول بنجاح.',
    webModeTitle: 'وضع المتصفح المحلي (Fallback)',
    webModeNotice: 'عرض مباشر لصفحة إدارة الراوتر داخل التطبيق في حال اختلاف إصدار السوفتوير.',
    backToLogin: 'العودة لتسجيل الدخول',
    debugLogTitle: 'سجل HTTP التشخيصي المخفي',
    debugLogSubtitle: 'جميع الطلبات والردود المحلية مع إخفاء كلمة المرور تلقائياً (********).',
    longPressHint: 'اضغط مطولاً على «حارس الراوتر» في شريط التطبيق لفتح سجل HTTP المخفي',
    copyLogsBtn: 'نسخ السجل',
    copiedLabel: 'تم النسخ',
    clearLogsBtn: 'مسح السجل',
    noLogsYet: 'لا توجد طلبات HTTP مسجلة بعد. سجّل الدخول أو حدّث الأجهزة لالتقاط الطلبات.',
    simPanelTitle: 'مختبر الراوتر المحلي (ZLT S50 + ZTE H188A V2)',
    simPanelSubtitle: 'جرّب التطبيق بواجهته الاحترافية الجديدة واختبر مشغّل ZLT S50 ومشغّل ZTE H188A V2 (V2.0.1EG1T14_TE) المعدّل مع مراقبة حزم HTTP لحظياً.',
    simConditionLabel: 'محاكاة حالة الراوتر',
    simNormal: 'اتصال طبيعي (نجاح)',
    simWrongPass: 'كلمة مرور خاطئة',
    simUnreachable: 'الراوتر غير متاح',
    simSessionActive: 'جلسة مسؤول أخرى مفتوحة',
    simSessionExpired: 'انتهاء الجلسة (إعادة دخول تلقائية)',
    simWhitelistGuard: 'وضع Whitelist (حماية المنع)',
    simOwnPhoneIp: 'عنوان هاتفك المكتشف تلقائياً',
    simLiveHttpTitle: 'آخر طلبات HTTP المرسلة للراوتر',
    simOpenDebugLog: 'فتح سجل Debug الكامل',
    simLogout: 'تسجيل الخروج',
    errWrongPassword: 'اسم المستخدم أو كلمة المرور غير صحيحة. تأكد من البيانات الموجودة على ملصق الراوتر.',
    errEmptyPassword: 'يرجى إدخال كلمة مرور الراوتر أولاً.',
    errUnreachable: 'تعذر الوصول إلى الراوتر. تأكد من اتصالك بشبكة الواي فاي المنزلية وصحة عنوان IP.',
    errSessionActive: 'توجد جلسة مسؤول أخرى مفتوحة بالفعل على الراوتر. أغلق صفحة الراوتر من الأجهزة الأخرى أو انتظر دقيقتين ثم حاول مجدداً.',
    errNonPrivateIp: 'مسموح فقط بعناوين الشبكة المحلية الخاصة (192.168.x.x أو 10.x.x.x أو 172.16–31.x.x).',
    errWhitelistGuard: 'فلتر الـ MAC في الراوتر مضبوط على القائمة البيضاء (Whitelist). أوقف التطبيق العملية لحمايتك من حظر جميع أجهزتك.',
    errSessionRelogged: 'انتهت جلسة الراوتر — قام التطبيق بإعادة تسجيل الدخول تلقائياً وتحديث التوكن بنجاح.',
    explorerTitle: 'ملفات مشروع أندرويد (Kotlin + Jetpack Compose)',
    explorerSubtitle: 'مشروع Gradle متكامل يضم التحديث الجديد (إصلاح ZTE H188A V2 + الواجهة الجديدة + ملف GitHub Actions لبناء الـ APK).',
    filesCount: 'ملفاً في المشروع',
    copyFileBtn: 'نسخ الكود',
    guideTitle: 'بنية مشغّلات الراوتر ودليل التعديل',
    guideSubtitle: 'تفاصيل بروتوكول ZLT S50 (Demo-Webs) وإصلاح ZTE ZXHN H188A V2 (V2.0.1EG1T14_TE) Lua.',
  },
  en: {
    appName: 'Router Guard',
    navInteractive: 'Interactive App',
    navAndroidProject: 'Android Project',
    navDriverGuide: 'Driver Guide',
    downloadZip: 'Download Gradle ZIP',
    downloadingZip: 'Packaging...',
    langLabel: 'العربية',
    themeDark: 'Dark',
    themeLight: 'Light',
    themeSystem: 'System',
    loginHeading: 'Sign in to your router',
    loginSubheading: 'Strictly local home Wi-Fi communication — no cloud, no external servers.',
    routerIpLabel: 'Router Gateway IP',
    autoDetectedHint: 'Auto-detected from Wi-Fi LinkProperties (editable)',
    routerModelLabel: 'Router Model',
    ispLabel: 'ISP Preset',
    usernameLabel: 'Admin Username',
    passwordLabel: 'Admin Password',
    passwordPlaceholder: 'Enter your router admin password (never hardcoded)',
    rememberMeLabel: 'Remember credentials (EncryptedSharedPreferences + Android Keystore)',
    signInBtn: 'Sign In',
    signingInBtn: 'Authenticating with router...',
    webModeBtn: 'Open Fallback Web Mode',
    localOnlyBadge: 'Local Wi-Fi only · Zero tracking',
    tabDashboard: 'Home',
    tabDevices: 'Devices',
    tabSecurity: 'Security',
    tabSchedules: 'Schedules',
    tabSettings: 'Settings',
    connectedToRouter: 'Connected to router',
    everythingSetUp: 'Everything is set up',
    copyIp: 'Copy IP',
    liveTraffic: 'Live traffic',
    downloadLabel: 'Download',
    uploadLabel: 'Upload',
    signalLabel: 'Signal',
    devicesCountLabel: 'Devices',
    blockedCountLabel: 'Blocked',
    quickActions: 'Quick actions',
    rebootRouter: 'Reboot Router',
    rebootConfirmTitle: 'Reboot router now?',
    rebootConfirmBody: 'Wi-Fi will disconnect for roughly 60–90 seconds while your router restarts.',
    rebootSent: 'Reboot command sent to your router.',
    speedTestTitle: 'Speed Test',
    speedTestSubtitle: 'Manual opt-in test measuring download, upload, and ping latency.',
    startSpeedTest: 'Start Test',
    testingSpeed: 'Measuring speed...',
    pingLabel: 'Ping',
    lineVsActual: 'Line vs Actual Speed',
    lineSpeedLabel: 'Router Line Sync',
    actualSpeedLabel: 'Measured Speed',
    wifiSettingsTitle: 'Wi-Fi Settings',
    wifiSsidLabel: 'Network Name (SSID)',
    wifiPasswordLabel: 'New Wi-Fi Password (optional)',
    wifiHideSsid: 'Hide SSID Broadcast',
    wifiSavedBanner: 'Wi-Fi settings saved on your router.',
    searchPlaceholder: 'Search by name, IP, MAC, or vendor...',
    filterAll: 'All',
    filterOnline: 'Online',
    filterBlocked: 'Blocked',
    filterOffline: 'Offline',
    refreshNow: 'Refresh now',
    autoRefreshIn: 'Auto-refresh in',
    thisDeviceTag: 'This device',
    selfBlockProtected: 'Protected from accidental self-blocking',
    statusOnline: 'Online',
    statusBlocked: 'Blocked',
    statusOffline: 'Offline',
    connWifi24: 'Wi-Fi 2.4 GHz',
    connWifi5: 'Wi-Fi 5 GHz',
    connLan: 'LAN Ethernet',
    editNickname: 'Edit Device Nickname',
    nicknamePlaceholder: "e.g. Ahmed's phone",
    confirmBlockTitle: 'Block internet access?',
    confirmBlockBody: 'This device will immediately lose internet access via the router MAC Blacklist.',
    confirmBlockPreserve: 'Existing router rules are read and preserved first. Whitelist mode is never enabled.',
    blockBtn: 'Block Device',
    unblockBtn: 'Unblock',
    cancelBtn: 'Cancel',
    saveBtn: 'Save',
    verifyingRouterState: 'Re-reading router state to confirm rule applied...',
    noDevicesMatch: 'No devices match the current filter.',
    noBlockedYet: 'No blocked devices right now.',
    offlineBlockedNote: 'Stays blocked even while currently offline',
    newDeviceAlertTitle: 'New device joined your Wi-Fi',
    newDeviceAlertDismiss: 'Got it',
    simulateNewDeviceBtn: 'Simulate New Device Joined Wi-Fi',
    securityTitle: 'Network Security Check',
    networkSecureStatus: 'Your network is protected',
    securityCheckPassword: 'Admin credentials encrypted via Android Keystore',
    securityCheckEncryption: 'Wi-Fi WPA2/WPA3 encryption enabled',
    securityCheckWps: 'WPS vulnerability disabled',
    securityCheckWhitelistGuard: 'Anti-lockout Whitelist safety guard active',
    urlFilterTitle: 'Website Filter (URL Block)',
    urlFilterHint: 'Block a domain at the router level for all connected devices.',
    urlFilterPlaceholder: 'e.g. example.com',
    addUrlBtn: 'Block',
    noUrlsBlocked: 'No blocked websites right now.',
    schedulesTitle: 'Automated Schedules',
    addScheduleBtn: 'Device Block',
    addRebootScheduleBtn: 'Daily Reboot',
    dailyRebootLabel: 'Daily Router Auto-Reboot',
    dailyLabel: 'Daily',
    selectDeviceLabel: 'Target Device',
    startTimeLabel: 'Start Time',
    endTimeLabel: 'End Time',
    noSchedulesYet: 'No schedules configured yet.',
    workManagerNote: 'Executed locally on-device by WorkManager whenever connected to home Wi-Fi.',
    savedRoutersTitle: 'Saved Routers',
    switchRouterBtn: 'Switch',
    activeRouterTag: 'Active',
    appearanceTitle: 'Appearance & Language',
    alertsTitle: 'Local Notifications',
    newDeviceAlertsLabel: 'Alert immediately when a new device joins Wi-Fi',
    backupTitle: 'Local JSON Backup',
    exportBackupBtn: 'Export JSON',
    importBackupBtn: 'Import JSON',
    backupExportedMsg: 'Backup JSON exported (credentials excluded for safety).',
    backupImportedMsg: 'Nicknames and schedules restored locally.',
    webModeTitle: 'Local Web Mode (Fallback)',
    webModeNotice: 'In-app WebView pointing strictly to your local private router IP if firmware differs.',
    backToLogin: 'Back to Login',
    debugLogTitle: 'Hidden HTTP Debug Log',
    debugLogSubtitle: 'Raw local HTTP requests and responses with passwords automatically masked (********).',
    longPressHint: 'Long-press "Router Guard" in the mobile app bar to open the hidden HTTP Debug Log',
    copyLogsBtn: 'Copy Logs',
    copiedLabel: 'Copied',
    clearLogsBtn: 'Clear',
    noLogsYet: 'No HTTP requests captured yet. Sign in or toggle a device to inspect traffic.',
    simPanelTitle: 'Local Router Lab (ZLT S50 + ZTE H188A V2)',
    simPanelSubtitle: 'Explore the redesigned 5-tab interface and inspect live masked HTTP packets for both ZLT S50 (Etisalat) and the fixed ZTE H188A V2 (WE Egypt) Lua driver.',
    simConditionLabel: 'Simulate Router Condition',
    simNormal: 'Normal local router',
    simWrongPass: 'Wrong admin password',
    simUnreachable: 'Router unreachable',
    simSessionActive: 'Another admin session active',
    simSessionExpired: 'Expired session (auto re-login)',
    simWhitelistGuard: 'Whitelist mode active (safety abort)',
    simOwnPhoneIp: 'Auto-detected phone IP',
    simLiveHttpTitle: 'Recent Local HTTP Calls',
    simOpenDebugLog: 'Open Full Debug Log',
    simLogout: 'Log Out',
    errWrongPassword: 'Incorrect username or password. Check the sticker on the back of your router.',
    errEmptyPassword: 'Please enter your router admin password first.',
    errUnreachable: 'Cannot reach the router. Make sure you are connected to home Wi-Fi and the IP is correct.',
    errSessionActive: 'Another admin session is already active on this router. Close other router tabs or wait 2 minutes and retry.',
    errNonPrivateIp: 'Only private RFC 1918 local IPs (192.168.x.x, 10.x.x.x, 172.16–31.x.x) are allowed.',
    errWhitelistGuard: 'Router MAC filter is in Whitelist mode. Aborted to avoid locking out all devices including yours.',
    errSessionRelogged: 'Router session expired — Router Guard silently re-authenticated and refreshed the token.',
    explorerTitle: 'Native Android Project (Kotlin + Jetpack Compose)',
    explorerSubtitle: 'Complete Gradle project with the ZTE H188A V2 fix, redesigned 5-tab UI, and bundled GitHub Actions APK builder.',
    filesCount: 'project files',
    copyFileBtn: 'Copy File',
    guideTitle: 'Router Driver Architecture & Adaptation Guide',
    guideSubtitle: 'Protocol breakdown for ZLT S50 (Demo-Webs) and the fixed ZTE ZXHN H188A V2 (V2.0.1EG1T14_TE) Lua endpoints.',
  },
};
