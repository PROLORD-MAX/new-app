# Router Guard (حارس الراوتر)

A local-only native Android application built with **Kotlin**, **Jetpack Compose (Material 3)**, **Room**, **OkHttp**, **EncryptedSharedPreferences**, and **WorkManager** to manage your own home Wi-Fi router over your local network.

- **100% Local**: No cloud, no external servers, no telemetry, no analytics.
- **Strict Private-IP Guard**: Both `network_security_config.xml` and `NetworkGatewayDetector.isPrivateIpv4()` restrict traffic strictly to RFC 1918 private addresses (`192.168.x.x`, `10.x.x.x`, `172.16–31.x.x`).
- **Safety First**:
  - Automatically detects your phone ("This device") via local IP and prevents accidental self-blocking.
  - Refuses to switch a router's MAC filter into Whitelist mode.
  - Reads existing MAC filter / parental control rules before every change and preserves them.
  - Re-reads router state after every block/unblock action to verify the change actually took effect.

---

## Building the Debug APK

### Option A — Build APK Online (Free via GitHub Actions, No Android Studio Needed)
1. Upload this folder (or push the repo) to a free **GitHub** repository.
2. Open the **Actions** tab -> select **Build Router Guard APK** -> click **Run workflow**.
3. Wait ~2 minutes, then download **`RouterGuard-debug-apk`** (`app-debug.apk`) directly to your Android phone and install it.

### Option B — Build Locally with Android Studio
1. Open the `android-project/` folder in **Android Studio Ladybug (2024.2+)** with **JDK 17**.
2. Let Gradle sync download dependencies.
3. Click **Build > Build Bundle(s) / APK(s) > Build APK(s)** (or run `gradle assembleDebug`).
4. Install `app/build/outputs/apk/debug/app-debug.apk` on your Android phone connected to your ZLT S50 Wi-Fi.

---

## How the Router Drivers Work

Every router model implements the `RouterDriver` interface (`driver/RouterDriver.kt`):

```kotlin
interface RouterDriver {
    suspend fun login(baseUrl: String, username: String, password: String): DriverResult<Unit>
    suspend fun getDevices(): DriverResult<List<ConnectedDevice>>
    suspend fun getBlockedList(): DriverResult<List<BlockedRule>>
    suspend fun block(mac: String): DriverResult<Unit>
    suspend fun unblock(mac: String): DriverResult<Unit>
    suspend fun logout(): DriverResult<Unit>
}
```

All drivers are wrapped by `SessionManagedRouterDriver`, which:
- Maintains session cookies automatically via `InMemoryCookieJar`.
- Detects expired sessions and silently re-authenticates once using the active session credentials.
- Re-reads router state after `block()` and `unblock()` to confirm the rule applied.

### 1. ZLT S50 — Tozed / Guangzhou Tozed Kangwei (`ZltS50TozedDriver.kt`) — Etisalat Egypt (Default)
Default gateway: `http://192.168.0.1` (auto-detected from Wi-Fi, editable). Default username: `admin` (password is always typed by the user and never hardcoded).

| Action | Endpoint | Details |
|---|---|---|
| Detection | `GET /reqproc/proc_get?cmd=cr_version&isTest=false`<br>`GET /reqproc/proc_get?cmd=tz_customer_code&isTest=false` | Verifies HTTP `Server: Demo-Webs` header, firmware version (`cr_version`), and customer code (`tz_customer_code`). |
| Login (Step 1) | `GET /reqproc/proc_get?cmd=get_random_login&isTest=false` | Fetches one-time nonce `random_login`. |
| Login (Step 2) | `POST /reqproc/proc_post` (`form-urlencoded`) | Sends `goformId=LOGIN`, `username=base64(username)`, `password=base64(sha256_hex(nonce + password))`, `unique_login_credentials=<UUID>`, `isTest=false`. Parses `result`: `"0"` = success, `"3"` = wrong password, `"1"` = format error. |
| Connected devices | `GET /reqproc/proc_get?cmd=station_list&isTest=false` | Parses `station_list` entries (`hostname`, `ip_addr`, `mac_addr`, `connect_time`, `dev_type`). |
| Block / Unblock | `POST /reqproc/proc_post` | Primary: `goformId=AIRTEL_SET_TRAFFIC_BLOCK` (`operate_mac`, `block_flag=1/0`). Fallback: reads `cmd=wifi_mac_black_list` + checks filter mode is NOT Whitelist, preserves existing MACs, posts `goformId=SET_WIFI_MAC_BLACK_LIST`. |

### 2. Huawei HG8145V5 (`HuaweiHg8145v5Driver.kt`) — WE / Vodafone / Orange / Etisalat
| Action | Endpoint | Details |
|---|---|---|
| Fetch CSRF token | `POST /asp/GetRandCount.asp` | Returns `x.X_HW_Token` |
| Login | `POST /login.cgi` | Sends `UserName`, `PassWord = Base64(password)`, `x.X_HW_Token`, cookie `body:Language:arabic:id=-1`. Detects `errloginlock` / duplicate admin session. |
| Connected devices | `GET /html/bbsp/common/GetLanUserDevInfo.asp` | Parses `USERDevice(...)` JS array (IP, MAC, hostname, port/SSID `2.4G`/`5G`/`LAN`, online status). |
| Read blocked rules | `GET /html/bbsp/parentalctrl/parentalctrlmac.asp` then `GET /html/bbsp/macfilter/macfilter.asp` | Checks `macFilterPolicy == 0` (Blacklist). Aborts with `WhitelistGuardException` if set to Whitelist (`1`). |
| Block / Unblock | `POST /html/bbsp/macfilter/add.cgi?x=InternetGatewayDevice.X_HW_Security.MacFilter...` / `del.cgi` | Fetches fresh `x.X_HW_Token` from `/html/ssmp/common/getRandString.asp`, adds or removes only the target MAC while preserving existing entries. |

### 3. ZTE ZXHN H188A V2 & V1 (`ZteZxhnH188aDriver.kt`) — WE / Vodafone / Etisalat
Verified against **WE Egypt H188A Hardware V2.0.2 / Software `V2.0.1EG1T14_TE`** (`Server: ZTE web server 1.0 ZTE corp 2015.`) with automatic fallback to older V1/H168N query endpoints:

| Action | Endpoint (H188A V2 Primary -> V1 Fallback) | Details |
|---|---|---|
| Session bootstrap | `GET /` | Captures `SID` session cookie and `_sessionTmpToken` (decodes `\xHH` escapes). |
| Fetch login salt | `GET /function_module/login_module/login_page/logintoken_lua.lua`<br>Fallback: `/common_page/login_token_lua.lua` -> `/?_type=loginData&_tag=login_token` | Extracts `<ajax_response_xml_root>` `LoginToken` without 404 on V2 firmware. |
| Login | `POST /` (V2) or `POST /?_type=loginData&_tag=login_entry` (V1) | Computes `SHA-256(password + LoginToken)`, attaches `Frm_Logintoken` / `_sessionTmpToken`, detects duplicate admin session. |
| Connected devices | `GET /common_page/home_AssociateDevs_lua.lua`<br>Fallback: `/common_page/localnet_lanmgr_lua.lua` -> `/?_type=menuData&_tag=localnet_lanmgr_lua.lua` | Parses LAN & WLAN (`SSID1` 2.4 GHz, `SSID5` 5 GHz) client XML nodes. |
| Block / Unblock | `GET/POST /common_page/firewall_macfilter_lua.lua`<br>Fallback: `/?_type=menuData&_tag=firewall_macfilter_lua.lua` | Reads `_sessionTOKEN` and existing `OBJ_MACFILTER_ID` instances, verifies Blacklist (`Discard`) mode, adds or deletes only the selected MAC. |
| Telemetry, Wi-Fi & URL Filter | `internet_dsl_status_lua.lua`, `wlan_wlanbasicadconf_lua.lua`, `firewall_urlfilter_lua.lua`, `manager_dev_conf_t.lua` | Reads VDSL sync rates, edits Wi-Fi SSID/password/hide, manages website blocklist, and triggers router reboot. |

### 4. TP-Link Archer C6 (`TpLinkArcherC6Driver.kt`)
| Action | Endpoint | Details |
|---|---|---|
| Login | `POST /cgi-bin/luci/;stok=/login?form=login` | Submits encoded admin password, captures session `stok` token & `sysauth` cookie. |
| Connected devices | `POST /cgi-bin/luci/;stok=<stok>/admin/dhcps?form=client` | Parses JSON `data` array (`name`, `ipaddr`, `macaddr`, `wire_type`). |
| Block / Unblock | `POST /cgi-bin/luci/;stok=<stok>/admin/access_control?form=black_list` | Reads existing blacklist + verifies `access_mode=black`, appends or deletes the single target MAC. |

---

## How to Adapt Router Guard to Another Router Model

1. **Open the Hidden Debug Log**: Long-press the **Router Guard** title in the top app bar. All HTTP requests and responses (with passwords automatically masked as `********`) are recorded in real time.
2. **Capture your router's login flow**: On a desktop browser connected to your Wi-Fi, open DevTools -> Network tab, log into `http://192.168.1.1`, and inspect:
   - The login POST URL and form field names.
   - Any JS function that transforms the password (Base64, MD5, SHA-256 + salt, or RSA).
   - Any CSRF token fetched before form submission.
3. **Inspect the Connected Devices & MAC Filter pages**: Open your router's LAN/DHCP client list and Parental Control / MAC Filter Blacklist pages in DevTools Network tab to find the XHR/ASP/Lua/JSON endpoints.
4. **Create a new driver class**:
   - Add a new enum entry in `model/Models.kt` -> `RouterModel`.
   - Create `driver/YourRouterDriver.kt` implementing `RouterDriver`.
   - Register it in `driver/RouterDriverFactory.kt`.
   - Preserve the safety rule: **always read current filter mode first and refuse to write if Whitelist mode is active**.
5. **Fallback Web Mode**: If your firmware changes unexpectedly, tap **Web Mode** (`وضع المتصفح`) to manage the router directly inside the app's local WebView.
