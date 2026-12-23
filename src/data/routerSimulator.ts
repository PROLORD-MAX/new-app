export type RouterModelId =
  | 'ZLT_S50'
  | 'ZTE_ZXHN_H188A'
  | 'HUAWEI_HG8145V5'
  | 'TPLINK_ARCHER_C6';
export type IspId = 'Etisalat' | 'WE' | 'Vodafone' | 'Orange';
export type ConnectionType = 'WIFI_24' | 'WIFI_5' | 'LAN';
export type DeviceCategory = 'PHONE' | 'LAPTOP' | 'TABLET' | 'TV' | 'CONSOLE' | 'IOT';
export type ScheduleType = 'BLOCK_DEVICE' | 'DAILY_REBOOT';
export type ThemeMode = 'SYSTEM' | 'LIGHT' | 'DARK';

export type SimFaultMode =
  | 'normal'
  | 'wrong_password'
  | 'unreachable'
  | 'session_active'
  | 'session_expired'
  | 'whitelist_guard';

export interface SimulatedDevice {
  mac: string;
  ip: string;
  hostname: string;
  connectionType: ConnectionType;
  category: DeviceCategory;
  isOnline: boolean;
  isBlocked: boolean;
  isThisDevice?: boolean;
  connectTime?: string;
}

export interface DeviceSchedule {
  id: string;
  type: ScheduleType;
  mac: string;
  deviceLabel: string;
  startTime: string;
  endTime: string;
  enabled: boolean;
}

export interface SavedRouterProfile {
  id: string;
  label: string;
  routerIp: string;
  model: RouterModelId;
  isp: IspId;
  username: string;
}

export interface WifiSettings {
  ssid24: string;
  ssid5: string;
  password: string;
  hidden: boolean;
  encryption: 'WPA2/WPA3-PSK' | 'WPA2-PSK' | 'OPEN';
  wpsEnabled: boolean;
}

export interface TrafficSample {
  timestamp: number;
  downKbps: number;
  upKbps: number;
}

export interface SpeedTestResult {
  downloadMbps: number;
  uploadMbps: number;
  pingMs: number;
  timestamp: string;
}

export interface RouterTelemetry {
  firmwareVersion: string;
  lineType: '4G LTE' | 'VDSL2' | 'Fiber' | 'Ethernet';
  lineDownMbps: number;
  lineUpMbps: number;
  signalDbm: number;
  lteRsrpDbm?: number;
  uptimeText: string;
}

export interface SimulatedHttpLog {
  id: number;
  timestamp: string;
  method: 'GET' | 'POST';
  url: string;
  requestHeaders: string;
  requestBody: string;
  statusCode: number;
  durationMs: number;
  responseBody: string;
}

export const ROUTER_MODELS: {
  id: RouterModelId;
  name: string;
  defaultIp: string;
  encoding: string;
  isps: string;
}[] = [
  {
    id: 'ZLT_S50',
    name: 'ZLT S50 (Tozed LTE 4G CPE)',
    defaultIp: '192.168.0.1',
    encoding: 'base64(sha256_hex(nonce + password)) · Demo-Webs',
    isps: 'Etisalat Egypt',
  },
  {
    id: 'ZTE_ZXHN_H188A',
    name: 'ZTE ZXHN H188A (V2 & V1)',
    defaultIp: '192.168.1.1',
    encoding: 'SHA-256(password + LoginToken) · Lua V2.0.1EG1T14_TE',
    isps: 'WE Egypt / Vodafone / Etisalat',
  },
  {
    id: 'HUAWEI_HG8145V5',
    name: 'Huawei HG8145V5',
    defaultIp: '192.168.1.1',
    encoding: 'Base64(password) + x.X_HW_Token',
    isps: 'WE / Vodafone / Orange / Etisalat',
  },
  {
    id: 'TPLINK_ARCHER_C6',
    name: 'TP-Link Archer C6',
    defaultIp: '192.168.0.1',
    encoding: 'Base64 + LuCI stok session',
    isps: 'Universal / Dual-Band',
  },
];

export const INITIAL_PROFILES: SavedRouterProfile[] = [
  {
    id: 'zlt-s50-home',
    label: 'ZLT S50 · اتصالات',
    routerIp: '192.168.0.1',
    model: 'ZLT_S50',
    isp: 'Etisalat',
    username: 'admin',
  },
  {
    id: 'zte-h188a-v2',
    label: 'ZTE H188A V2 · WE',
    routerIp: '192.168.1.1',
    model: 'ZTE_ZXHN_H188A',
    isp: 'WE',
    username: 'admin',
  },
];

export const OUI_VENDORS: Record<string, string> = {
  'B4:EF:39': 'Samsung',
  'A4:83:E7': 'Apple',
  '64:09:80': 'Xiaomi',
  '88:B4:A6': 'Oppo',
  '48:46:FB': 'Huawei',
  '4C:49:E3': 'Realme',
  '7C:B2:7D': 'Infinix',
  '50:C7:BF': 'TP-Link',
  '70:9E:29': 'Sony PlayStation',
  '3C:52:82': 'HP',
  'CC:2D:83': 'LG Smart TV',
};

export function lookupOuiVendor(mac: string): string {
  const prefix = mac.trim().toUpperCase().slice(0, 8);
  return OUI_VENDORS[prefix] ?? 'Unknown';
}

export function inferDeviceCategory(hostname: string, vendor: string): DeviceCategory {
  const text = `${hostname} ${vendor}`.toLowerCase();
  if (text.includes('ps5') || text.includes('playstation') || text.includes('xbox')) return 'CONSOLE';
  if (text.includes('tv') || text.includes('bravia') || text.includes('chromecast')) return 'TV';
  if (text.includes('ipad') || text.includes('matepad') || text.includes('tab')) return 'TABLET';
  if (text.includes('macbook') || text.includes('laptop') || text.includes('hp') || text.includes('thinkpad')) return 'LAPTOP';
  if (text.includes('plug') || text.includes('tapo') || text.includes('cam') || text.includes('esp')) return 'IOT';
  return 'PHONE';
}

export function isPrivateIpv4(input: string): boolean {
  const clean = input
    .trim()
    .replace(/^https?:\/\//i, '')
    .split('/')[0]
    .split(':')[0];
  const parts = clean.split('.');
  if (parts.length !== 4) return false;
  const nums = parts.map((p) => Number(p));
  if (nums.some((n) => !Number.isInteger(n) || n < 0 || n > 255)) return false;
  if (nums[0] === 192 && nums[1] === 168) return true;
  if (nums[0] === 10) return true;
  if (nums[0] === 172 && nums[1] >= 16 && nums[1] <= 31) return true;
  return false;
}

export function getTelemetryForModel(model: RouterModelId): RouterTelemetry {
  if (model === 'ZLT_S50') {
    return {
      firmwareVersion: 'ZLT_S50_ETISALAT_EG_V2.04',
      lineType: '4G LTE',
      lineDownMbps: 85,
      lineUpMbps: 24,
      signalDbm: -46,
      lteRsrpDbm: -78,
      uptimeText: '3d 14h 22m',
    };
  }
  if (model === 'ZTE_ZXHN_H188A') {
    return {
      firmwareVersion: 'V2.0.1EG1T14_TE (HW V2.0.2)',
      lineType: 'VDSL2',
      lineDownMbps: 70,
      lineUpMbps: 10,
      signalDbm: -44,
      uptimeText: '5d 08h 11m',
    };
  }
  if (model === 'HUAWEI_HG8145V5') {
    return {
      firmwareVersion: 'V5R019C20S115',
      lineType: 'Fiber',
      lineDownMbps: 100,
      lineUpMbps: 20,
      signalDbm: -42,
      uptimeText: '9d 02h 47m',
    };
  }
  return {
    firmwareVersion: 'Archer C6 v4.0',
    lineType: 'Ethernet',
    lineDownMbps: 100,
    lineUpMbps: 30,
    signalDbm: -45,
    uptimeText: '2d 19h 05m',
  };
}

export const INITIAL_WIFI_SETTINGS: WifiSettings = {
  ssid24: 'Home-WiFi',
  ssid5: 'Home-WiFi-5G',
  password: '',
  hidden: false,
  encryption: 'WPA2/WPA3-PSK',
  wpsEnabled: false,
};

export const INITIAL_DEVICES: SimulatedDevice[] = [
  {
    mac: 'B4:EF:39:4A:11:9C',
    ip: '192.168.0.104',
    hostname: 'Galaxy-S24-Ultra',
    connectionType: 'WIFI_5',
    category: 'PHONE',
    isOnline: true,
    isBlocked: false,
    isThisDevice: true,
    connectTime: '03:18:42',
  },
  {
    mac: 'A4:83:E7:91:20:4F',
    ip: '192.168.0.108',
    hostname: 'iPhone-15-Pro',
    connectionType: 'WIFI_5',
    category: 'PHONE',
    isOnline: true,
    isBlocked: false,
    connectTime: '01:47:10',
  },
  {
    mac: '64:09:80:33:E1:0B',
    ip: '192.168.0.112',
    hostname: 'Redmi-Note-13',
    connectionType: 'WIFI_24',
    category: 'PHONE',
    isOnline: true,
    isBlocked: false,
    connectTime: '05:02:19',
  },
  {
    mac: '48:46:FB:8C:55:2E',
    ip: '192.168.0.117',
    hostname: 'HUAWEI-MatePad-11',
    connectionType: 'WIFI_5',
    category: 'TABLET',
    isOnline: true,
    isBlocked: false,
    connectTime: '00:54:08',
  },
  {
    mac: '70:9E:29:1D:04:A2',
    ip: '192.168.0.120',
    hostname: 'PS5-LivingRoom',
    connectionType: 'LAN',
    category: 'CONSOLE',
    isOnline: true,
    isBlocked: false,
    connectTime: '02:11:03',
  },
  {
    mac: 'CC:2D:83:14:90:1F',
    ip: '192.168.0.124',
    hostname: 'LG-WebOS-OLED-TV',
    connectionType: 'WIFI_5',
    category: 'TV',
    isOnline: true,
    isBlocked: false,
    connectTime: '06:30:12',
  },
  {
    mac: '3C:52:82:AA:41:09',
    ip: '192.168.0.129',
    hostname: 'HP-Spectre-Laptop',
    connectionType: 'WIFI_5',
    category: 'LAPTOP',
    isOnline: false,
    isBlocked: false,
  },
  {
    mac: '7C:B2:7D:2F:8E:63',
    ip: '192.168.0.131',
    hostname: 'Infinix-Note-40',
    connectionType: 'WIFI_24',
    category: 'PHONE',
    isOnline: false,
    isBlocked: true,
  },
  {
    mac: '50:C7:BF:9A:02:18',
    ip: '192.168.0.140',
    hostname: 'Tapo-SmartPlug-Hall',
    connectionType: 'WIFI_24',
    category: 'IOT',
    isOnline: true,
    isBlocked: false,
    connectTime: '14:22:55',
  },
];

export const INITIAL_NICKNAMES: Record<string, string> = {
  '64:09:80:33:E1:0B': 'موبايل أحمد',
  '48:46:FB:8C:55:2E': 'تابلت الأولاد',
  'CC:2D:83:14:90:1F': 'شاشة الريسبشن',
};

export const INITIAL_SCHEDULES: DeviceSchedule[] = [
  {
    id: 'sched-1',
    type: 'BLOCK_DEVICE',
    mac: '48:46:FB:8C:55:2E',
    deviceLabel: 'تابلت الأولاد',
    startTime: '00:00',
    endTime: '07:00',
    enabled: true,
  },
  {
    id: 'sched-reboot-1',
    type: 'DAILY_REBOOT',
    mac: 'ROUTER_REBOOT',
    deviceLabel: 'إعادة تشغيل يومية للراوتر',
    startTime: '04:00',
    endTime: '04:05',
    enabled: true,
  },
];

export const INITIAL_BLOCKED_URLS: string[] = ['tiktok.com', 'doubleclick.net'];

let logSeq = 1;

function nowTimeStr(): string {
  const d = new Date();
  return d.toTimeString().slice(0, 8) + '.' + String(d.getMilliseconds()).padStart(3, '0');
}

export function buildLoginTrace(
  model: RouterModelId,
  gatewayIp: string,
  username: string,
  outcome: 'ok' | 'wrong_password' | 'unreachable' | 'session_active'
): SimulatedHttpLog[] {
  const base = `http://${gatewayIp.replace(/^https?:\/\//i, '').replace(/\/+$/, '')}`;

  if (outcome === 'unreachable') {
    return [
      {
        id: logSeq++,
        timestamp: nowTimeStr(),
        method: 'GET',
        url:
          model === 'ZLT_S50'
            ? `${base}/reqproc/proc_get?cmd=get_random_login&isTest=false`
            : model === 'HUAWEI_HG8145V5'
              ? `${base}/asp/GetRandCount.asp`
              : model === 'ZTE_ZXHN_H188A'
                ? `${base}/function_module/login_module/login_page/logintoken_lua.lua`
                : `${base}/cgi-bin/luci/;stok=/login?form=login`,
        requestHeaders: `Host: ${gatewayIp}\nReferer: ${base}/`,
        requestBody: '',
        statusCode: 0,
        durationMs: 10002,
        responseBody:
          'NETWORK_ERROR: SocketTimeoutException: failed to connect to ' +
          gatewayIp +
          ' after 10000ms',
      },
    ];
  }

  if (model === 'ZLT_S50') {
    const nonce = '69420817';
    const b64User = typeof btoa !== 'undefined' ? btoa(username) : 'YWRtaW4=';
    return [
      {
        id: logSeq++,
        timestamp: nowTimeStr(),
        method: 'GET',
        url: `${base}/reqproc/proc_get?cmd=cr_version&isTest=false`,
        requestHeaders: `Host: ${gatewayIp}\nX-Requested-With: XMLHttpRequest`,
        requestBody: '',
        statusCode: 200,
        durationMs: 24,
        responseBody: 'Server: Demo-Webs\n{"cr_version":"ZLT_S50_ETISALAT_EG_V2.04"}',
      },
      {
        id: logSeq++,
        timestamp: nowTimeStr(),
        method: 'GET',
        url: `${base}/reqproc/proc_get?cmd=get_random_login&isTest=false`,
        requestHeaders: `Host: ${gatewayIp}\nReferer: ${base}/index.html\nX-Requested-With: XMLHttpRequest`,
        requestBody: '',
        statusCode: 200,
        durationMs: 31,
        responseBody: `Server: Demo-Webs\n{"random_login":"${nonce}"}`,
      },
      {
        id: logSeq++,
        timestamp: nowTimeStr(),
        method: 'POST',
        url: `${base}/reqproc/proc_post`,
        requestHeaders: `Host: ${gatewayIp}\nContent-Type: application/x-www-form-urlencoded\nReferer: ${base}/index.html`,
        requestBody: `goformId=LOGIN&username=${encodeURIComponent(b64User)}&password=********&unique_login_credentials=a18f40c29e7b41d09120&isTest=false`,
        statusCode: 200,
        durationMs: 76,
        responseBody:
          outcome === 'ok'
            ? 'Server: Demo-Webs\nSet-Cookie: stok=tz_session_9814; Path=/\n{"result":"0"}'
            : outcome === 'session_active'
              ? 'Server: Demo-Webs\n{"result":"4","msg":"another admin session active"}'
              : 'Server: Demo-Webs\n{"result":"3"}',
      },
    ];
  }

  if (model === 'ZTE_ZXHN_H188A') {
    const salt = '74910284';
    return [
      {
        id: logSeq++,
        timestamp: nowTimeStr(),
        method: 'GET',
        url: `${base}/`,
        requestHeaders: `Host: ${gatewayIp}`,
        requestBody: '',
        statusCode: 200,
        durationMs: 34,
        responseBody:
          'Server: ZTE web server 1.0 ZTE corp 2015.\nSet-Cookie: SID=9d72b1c40e; HttpOnly\n_sessionTmpToken="3941a0b2c810"; // H188A V2.0.1EG1T14_TE',
      },
      {
        id: logSeq++,
        timestamp: nowTimeStr(),
        method: 'GET',
        url: `${base}/function_module/login_module/login_page/logintoken_lua.lua`,
        requestHeaders: `Host: ${gatewayIp}\nReferer: ${base}/\nX-Requested-With: XMLHttpRequest`,
        requestBody: '',
        statusCode: 200,
        durationMs: 28,
        responseBody: `Server: ZTE web server 1.0 ZTE corp 2015.\n<ajax_response_xml_root>${salt}</ajax_response_xml_root>`,
      },
      {
        id: logSeq++,
        timestamp: nowTimeStr(),
        method: 'POST',
        url: `${base}/`,
        requestHeaders: `Host: ${gatewayIp}\nReferer: ${base}/\nContent-Type: application/x-www-form-urlencoded`,
        requestBody: `action=login&Username=${encodeURIComponent(username)}&Password=********&Frm_Logintoken=${salt}&_sessionTOKEN=3941a0b2c810`,
        statusCode: 200,
        durationMs: 82,
        responseBody:
          outcome === 'ok'
            ? 'Server: ZTE web server 1.0 ZTE corp 2015.\nSet-Cookie: SID=a82c910f4412; HttpOnly\nvar _sessionTOKEN="a82c910f4412"; // V2 Lua login OK'
            : outcome === 'session_active'
              ? '{"login_need_refresh":1,"other_user":1}'
              : '{"loginErrMsg":"Incorrect username or password"}',
      },
    ];
  }

  if (model === 'HUAWEI_HG8145V5') {
    const token = '8f3c91a4d7e201b552c87190ab44e119';
    return [
      {
        id: logSeq++,
        timestamp: nowTimeStr(),
        method: 'POST',
        url: `${base}/asp/GetRandCount.asp`,
        requestHeaders: `Host: ${gatewayIp}\nReferer: ${base}/`,
        requestBody: '',
        statusCode: 200,
        durationMs: 38,
        responseBody: token,
      },
      {
        id: logSeq++,
        timestamp: nowTimeStr(),
        method: 'POST',
        url: `${base}/login.cgi`,
        requestHeaders: `Host: ${gatewayIp}\nCookie: body:Language:english:id=-1\nReferer: ${base}/`,
        requestBody: `UserName=${encodeURIComponent(username)}&PassWord=********&Language=english&x.X_HW_Token=${token}`,
        statusCode: 200,
        durationMs: 92,
        responseBody:
          outcome === 'ok'
            ? 'Set-Cookie: Cookie=body:Language:english:id=-1; Path=/\nwindow.location="/index.asp";'
            : outcome === 'session_active'
              ? '<script>var errloginlock="user already login";</script>'
              : '<script>var LoginFlag="errpassword";</script>',
      },
    ];
  }

  return [
    {
      id: logSeq++,
      timestamp: nowTimeStr(),
      method: 'POST',
      url: `${base}/cgi-bin/luci/;stok=/login?form=login`,
      requestHeaders: `Host: ${gatewayIp}\nContent-Type: application/x-www-form-urlencoded`,
      requestBody: `operation=login&username=${encodeURIComponent(username)}&password=********`,
      statusCode: 200,
      durationMs: 67,
      responseBody:
        outcome === 'ok'
          ? '{"success":true,"data":{"stok":"7e4f8a1b92c03d55e1a0"}}'
          : outcome === 'session_active'
            ? '{"success":false,"errorcode":"712","msg":"other user logged in"}'
            : '{"success":false,"errorcode":"700","msg":"invalid password"}',
    },
  ];
}

export function buildDevicePollTrace(
  model: RouterModelId,
  gatewayIp: string,
  devices: SimulatedDevice[]
): SimulatedHttpLog[] {
  const base = `http://${gatewayIp.replace(/^https?:\/\//i, '').replace(/\/+$/, '')}`;
  const blocked = devices.filter((d) => d.isBlocked);

  if (model === 'ZLT_S50') {
    return [
      {
        id: logSeq++,
        timestamp: nowTimeStr(),
        method: 'GET',
        url: `${base}/reqproc/proc_get?cmd=station_list&isTest=false`,
        requestHeaders: `Host: ${gatewayIp}\nReferer: ${base}/index.html\nX-Requested-With: XMLHttpRequest`,
        requestBody: '',
        statusCode: 200,
        durationMs: 44,
        responseBody: JSON.stringify({
          station_list: devices.slice(0, 3).map((d) => ({
            hostname: d.hostname,
            ip_addr: d.ip,
            mac_addr: d.mac,
            connect_time: d.connectTime ?? '00:12:00',
            dev_type: d.connectionType === 'LAN' ? 'LAN' : d.connectionType === 'WIFI_5' ? 'WIFI_5G' : 'WIFI_2.4G',
          })),
        }),
      },
      {
        id: logSeq++,
        timestamp: nowTimeStr(),
        method: 'GET',
        url: `${base}/reqproc/proc_get?cmd=wifi_mac_black_list&isTest=false`,
        requestHeaders: `Host: ${gatewayIp}\nX-Requested-With: XMLHttpRequest`,
        requestBody: '',
        statusCode: 200,
        durationMs: 28,
        responseBody: JSON.stringify({
          wifi_mac_filter_mode: '2',
          wifi_mac_black_list: blocked.map((b) => b.mac).join(';'),
        }),
      },
    ];
  }

  if (model === 'ZTE_ZXHN_H188A') {
    return [
      {
        id: logSeq++,
        timestamp: nowTimeStr(),
        method: 'GET',
        url: `${base}/common_page/home_AssociateDevs_lua.lua`,
        requestHeaders: `Host: ${gatewayIp}\nReferer: ${base}/\nX-Requested-With: XMLHttpRequest`,
        requestBody: '',
        statusCode: 200,
        durationMs: 56,
        responseBody: `Server: ZTE web server 1.0 ZTE corp 2015.\n<ajax_response_xml_root><OBJ_ACCESSDEV_ID>${devices.length} hosts parsed</OBJ_ACCESSDEV_ID></ajax_response_xml_root>`,
      },
      {
        id: logSeq++,
        timestamp: nowTimeStr(),
        method: 'GET',
        url: `${base}/common_page/firewall_macfilter_lua.lua`,
        requestHeaders: `Host: ${gatewayIp}\nX-Requested-With: XMLHttpRequest`,
        requestBody: '',
        statusCode: 200,
        durationMs: 44,
        responseBody: `<OBJ_MACFILTER_ID><Mode>Discard</Mode><Count>${blocked.length}</Count></OBJ_MACFILTER_ID>`,
      },
    ];
  }

  if (model === 'HUAWEI_HG8145V5') {
    return [
      {
        id: logSeq++,
        timestamp: nowTimeStr(),
        method: 'GET',
        url: `${base}/html/bbsp/common/GetLanUserDevInfo.asp`,
        requestHeaders: `Host: ${gatewayIp}\nReferer: ${base}/index.asp`,
        requestBody: '',
        statusCode: 200,
        durationMs: 54,
        responseBody: devices
          .slice(0, 3)
          .map(
            (d, i) =>
              `new USERDevice("InternetGatewayDevice.LANDevice.1.X_HW_UserDev.${i + 1}","${d.ip}","${d.mac}","${d.connectionType === 'LAN' ? 'LAN1' : d.connectionType === 'WIFI_5' ? 'SSID5' : 'SSID1'}","DHCP","PC","${d.isOnline ? 'Online' : 'Offline'}","${d.connectionType === 'LAN' ? 'ETH' : 'WIFI'}","","${d.hostname}");`
          )
          .join('\n'),
      },
    ];
  }

  return [
    {
      id: logSeq++,
      timestamp: nowTimeStr(),
      method: 'POST',
      url: `${base}/cgi-bin/luci/;stok=7e4f8a1b92c03d55e1a0/admin/dhcps?form=client`,
      requestHeaders: `Host: ${gatewayIp}`,
      requestBody: 'operation=load',
      statusCode: 200,
      durationMs: 46,
      responseBody: JSON.stringify({
        success: true,
        data: devices.slice(0, 3).map((d) => ({
          name: d.hostname,
          ipaddr: d.ip,
          macaddr: d.mac,
          wire_type: d.connectionType,
        })),
      }),
    },
  ];
}

export function buildBlockActionTrace(
  model: RouterModelId,
  gatewayIp: string,
  mac: string,
  action: 'block' | 'unblock',
  whitelistAborted: boolean
): SimulatedHttpLog[] {
  const base = `http://${gatewayIp.replace(/^https?:\/\//i, '').replace(/\/+$/, '')}`;

  if (whitelistAborted) {
    return [
      {
        id: logSeq++,
        timestamp: nowTimeStr(),
        method: 'GET',
        url:
          model === 'ZLT_S50'
            ? `${base}/reqproc/proc_get?cmd=wifi_mac_filter_mode&isTest=false`
            : model === 'HUAWEI_HG8145V5'
              ? `${base}/html/bbsp/macfilter/macfilter.asp`
              : model === 'ZTE_ZXHN_H188A'
                ? `${base}/common_page/firewall_macfilter_lua.lua`
                : `${base}/cgi-bin/luci/;stok=7e4f8a1b92c03d55e1a0/admin/access_control?form=mode`,
        requestHeaders: `Host: ${gatewayIp}`,
        requestBody: '',
        statusCode: 200,
        durationMs: 39,
        responseBody:
          model === 'ZLT_S50'
            ? `{"wifi_mac_filter_mode":"1"} // WHITELIST DETECTED -> SAFETY ABORT`
            : model === 'HUAWEI_HG8145V5'
              ? `var macFilterPolicy = '1'; // WHITELIST DETECTED -> SAFETY ABORT`
              : model === 'ZTE_ZXHN_H188A'
                ? `<ParaName>Mode</ParaName><ParaValue>Permit</ParaValue> // WHITELIST SAFETY ABORT`
                : `{"success":true,"data":{"access_mode":"white"}} // WHITELIST SAFETY ABORT`,
      },
    ];
  }

  if (model === 'ZLT_S50') {
    const flag = action === 'block' ? '1' : '0';
    return [
      {
        id: logSeq++,
        timestamp: nowTimeStr(),
        method: 'POST',
        url: `${base}/reqproc/proc_post`,
        requestHeaders: `Host: ${gatewayIp}\nContent-Type: application/x-www-form-urlencoded`,
        requestBody: `goformId=AIRTEL_SET_TRAFFIC_BLOCK&operate_mac=${encodeURIComponent(mac)}&block_flag=${flag}&isTest=false`,
        statusCode: 200,
        durationMs: 68,
        responseBody: 'Server: Demo-Webs\n{"result":"0"} // Re-read confirmed',
      },
    ];
  }

  if (model === 'ZTE_ZXHN_H188A') {
    return [
      {
        id: logSeq++,
        timestamp: nowTimeStr(),
        method: 'POST',
        url: `${base}/common_page/firewall_macfilter_lua.lua`,
        requestHeaders: `Host: ${gatewayIp}\nReferer: ${base}/`,
        requestBody:
          action === 'block'
            ? `IF_ACTION=Apply&_InstID=-1&SrcMac=${encodeURIComponent(mac)}&Mode=Discard&Enable=1&_sessionTOKEN=a82c910f4412`
            : `IF_ACTION=Delete&_InstID=IGD.FWMacFilter.2&_sessionTOKEN=a82c910f4412`,
        statusCode: 200,
        durationMs: 74,
        responseBody: `<IF_ERRORSTR>SUCC</IF_ERRORSTR> // V2 Lua re-read verified`,
      },
    ];
  }

  if (model === 'HUAWEI_HG8145V5') {
    return [
      {
        id: logSeq++,
        timestamp: nowTimeStr(),
        method: 'POST',
        url:
          action === 'block'
            ? `${base}/html/bbsp/macfilter/add.cgi?x=InternetGatewayDevice.X_HW_Security.MacFilter`
            : `${base}/html/bbsp/macfilter/del.cgi`,
        requestHeaders: `Host: ${gatewayIp}`,
        requestBody: `x.SourceMACAddress=${encodeURIComponent(mac)}&x.X_HW_Token=51b2c0a9f3e4821d`,
        statusCode: 200,
        durationMs: 88,
        responseBody: `HTTP 200 OK — Verified in macfilter.asp (macFilterPolicy=0)`,
      },
    ];
  }

  return [
    {
      id: logSeq++,
      timestamp: nowTimeStr(),
      method: 'POST',
      url: `${base}/cgi-bin/luci/;stok=7e4f8a1b92c03d55e1a0/admin/access_control?form=black_list`,
      requestHeaders: `Host: ${gatewayIp}`,
      requestBody: `operation=${action === 'block' ? 'insert' : 'remove'}&mac=${encodeURIComponent(mac)}`,
      statusCode: 200,
      durationMs: 62,
      responseBody: `{"success":true,"verified":true,"mac":"${mac}"}`,
    },
  ];
}

export function buildSystemActionTrace(
  model: RouterModelId,
  gatewayIp: string,
  action: 'reboot' | 'wifi_update' | 'url_add' | 'url_remove',
  detail: string
): SimulatedHttpLog {
  const base = `http://${gatewayIp.replace(/^https?:\/\//i, '').replace(/\/+$/, '')}`;
  const isZlt = model === 'ZLT_S50';

  if (action === 'reboot') {
    return {
      id: logSeq++,
      timestamp: nowTimeStr(),
      method: 'POST',
      url: isZlt ? `${base}/reqproc/proc_post` : `${base}/common_page/manager_dev_conf_t.lua`,
      requestHeaders: `Host: ${gatewayIp}`,
      requestBody: isZlt ? 'goformId=REBOOT_DEVICE&isTest=false' : 'IF_ACTION=devrestart&_sessionTOKEN=a82c910f4412',
      statusCode: 200,
      durationMs: 52,
      responseBody: isZlt ? '{"result":"0"} // Reboot triggered' : '<IF_ERRORSTR>SUCC</IF_ERRORSTR>',
    };
  }

  if (action === 'wifi_update') {
    return {
      id: logSeq++,
      timestamp: nowTimeStr(),
      method: 'POST',
      url: isZlt ? `${base}/reqproc/proc_post` : `${base}/common_page/wlan_wlanbasicadconf_lua.lua`,
      requestHeaders: `Host: ${gatewayIp}`,
      requestBody: isZlt
        ? `goformId=SET_WIFI_INFO&SSID1=${encodeURIComponent(detail)}&passphrase=********&isTest=false`
        : `IF_ACTION=Apply&ESSID=${encodeURIComponent(detail)}&KeyPassphrase=********&_sessionTOKEN=a82c910f4412`,
      statusCode: 200,
      durationMs: 91,
      responseBody: isZlt ? '{"result":"0"} // Wi-Fi updated' : '<IF_ERRORSTR>SUCC</IF_ERRORSTR>',
    };
  }

  return {
    id: logSeq++,
    timestamp: nowTimeStr(),
    method: 'POST',
    url: isZlt ? `${base}/reqproc/proc_post` : `${base}/common_page/firewall_urlfilter_lua.lua`,
    requestHeaders: `Host: ${gatewayIp}`,
    requestBody: isZlt
      ? `goformId=SET_URL_FILTER_LIST&url_filter_enable=1&domain=${encodeURIComponent(detail)}&op=${action}`
      : `IF_ACTION=${action === 'url_add' ? 'Apply' : 'Delete'}&Url=${encodeURIComponent(detail)}&_sessionTOKEN=a82c910f4412`,
    statusCode: 200,
    durationMs: 64,
    responseBody: isZlt ? '{"result":"0"} // URL filter updated' : '<IF_ERRORSTR>SUCC</IF_ERRORSTR>',
  };
}
