import React from 'react';
import { Lock, ShieldCheck, Terminal, Wifi } from 'lucide-react';
import { Lang, Translations } from '../i18n/translations';

interface DriverArchitectureGuideProps {
  lang: Lang;
  t: Translations;
}

export const DriverArchitectureGuide: React.FC<DriverArchitectureGuideProps> = ({ lang, t }) => {
  const isAr = lang === 'ar';

  return (
    <div className="space-y-10 max-w-5xl">
      <div className="space-y-2">
        <h1 className="text-2xl sm:text-3xl font-bold text-slate-900 dark:text-slate-100">
          {t.guideTitle}
        </h1>
        <p className="text-sm sm:text-base text-slate-600 dark:text-slate-400 max-w-3xl">
          {t.guideSubtitle}
        </p>
      </div>

      {/* Core Safety Invariants */}
      <section className="grid grid-cols-1 md:grid-cols-2 gap-4">
        <div className="rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900 p-5 space-y-2">
          <div className="flex items-center gap-2 text-sm font-bold text-slate-900 dark:text-slate-100">
            <ShieldCheck className="w-4 h-4 text-teal-600 dark:text-teal-400" />
            <span>
              {isAr ? 'حماية القائمة البيضاء (No Whitelist Lockout)' : 'Strict Blacklist-Only Safety Guard'}
            </span>
          </div>
          <p className="text-xs leading-relaxed text-slate-600 dark:text-slate-400">
            {isAr
              ? 'قبل تنفيذ أي حظر، يقرأ المشغّل حالة الفلتر الحالية من الراوتر. إذا اكتشف أن الراوتر مضبوط على وضع Whitelist (مثل wifi_mac_filter_mode=1 في ZLT S50 أو macFilterPolicy=1 في هواوي) يتوقف فوراً لحماية أجهزتك من الانقطاع، ويحافظ دائماً على جميع القواعد السابقة.'
              : 'Before modifying any rule, every driver reads the current router policy first. If Whitelist mode is detected (ZLT S50 wifi_mac_filter_mode=1/white, Huawei macFilterPolicy=1, ZTE Mode=Permit, TP-Link access_mode=white), the action aborts cleanly and preserves all existing MAC entries.'}
          </p>
        </div>

        <div className="rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900 p-5 space-y-2">
          <div className="flex items-center gap-2 text-sm font-bold text-slate-900 dark:text-slate-100">
            <Lock className="w-4 h-4 text-teal-600 dark:text-teal-400" />
            <span>
              {isAr ? 'شبكة محلية فقط وتشفير Android Keystore' : 'RFC 1918 Private-IP Only + Android Keystore'}
            </span>
          </div>
          <p className="text-xs leading-relaxed text-slate-600 dark:text-slate-400">
            {isAr
              ? 'تمنع إعدادات network_security_config.xml و PrivateNetworkOnlyInterceptor إرسال أي طلب خارج النطاقات الخاصة (192.168.x.x و 10.x.x.x و 172.16–31.x.x). تُحفظ كلمة المرور عند تفعيل التذكر فقط داخل EncryptedSharedPreferences.'
              : 'Both network_security_config.xml and PrivateNetworkOnlyInterceptor reject any non-private host outside 192.168.x.x, 10.x.x.x, and 172.16–31.x.x. Saved credentials stay strictly on-device in AES256-GCM EncryptedSharedPreferences.'}
          </p>
        </div>
      </section>

      {/* Driver Endpoint Reference Table */}
      <section className="space-y-4">
        <h2 className="text-lg font-bold text-slate-900 dark:text-slate-100">
          {isAr ? '01. صفحات ونقاط اتصال الراوترات المدعومة' : '01. Reverse-Engineered Router Endpoints'}
        </h2>

        <div className="overflow-x-auto rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900">
          <table className="w-full text-xs text-start border-collapse">
            <thead>
              <tr className="border-b border-slate-200 dark:border-slate-800 bg-slate-50 dark:bg-slate-950 text-slate-600 dark:text-slate-400">
                <th className="py-3 px-4 font-semibold text-start">{isAr ? 'الموديل' : 'Router Model'}</th>
                <th className="py-3 px-4 font-semibold text-start">{isAr ? 'تشفير كلمة المرور' : 'Password Encoding'}</th>
                <th className="py-3 px-4 font-semibold text-start">{isAr ? 'صفحة الدخول' : 'Login Endpoint'}</th>
                <th className="py-3 px-4 font-semibold text-start">{isAr ? 'قائمة الأجهزة' : 'Devices Endpoint'}</th>
                <th className="py-3 px-4 font-semibold text-start">{isAr ? 'الحظر (Blacklist)' : 'Block / Unblock Endpoint'}</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-200 dark:divide-slate-800 font-mono text-[11px]" dir="ltr">
              <tr className="bg-teal-50/40 dark:bg-teal-950/20">
                <td className="py-3.5 px-4 font-sans font-bold text-teal-800 dark:text-teal-300">
                  ZLT S50 (Tozed LTE CPE)<br />
                  <span className="text-[11px] font-normal text-slate-500 dark:text-slate-400">
                    Etisalat Egypt · Demo-Webs · 192.168.0.1
                  </span>
                </td>
                <td className="py-3.5 px-4 text-slate-700 dark:text-slate-200">
                  base64(sha256_hex(nonce + password))<br />
                  username = base64(user)
                </td>
                <td className="py-3.5 px-4 text-teal-700 dark:text-teal-400">
                  GET /reqproc/proc_get?cmd=get_random_login<br />
                  POST /reqproc/proc_post (goformId=LOGIN)
                </td>
                <td className="py-3.5 px-4 text-slate-700 dark:text-slate-200">
                  GET /reqproc/proc_get?cmd=station_list&amp;isTest=false
                </td>
                <td className="py-3.5 px-4 text-slate-700 dark:text-slate-200">
                  goformId=AIRTEL_SET_TRAFFIC_BLOCK<br />
                  Fallback: wifi_mac_black_list / SET_WIFI_MAC_BLACK_LIST
                </td>
              </tr>
              <tr>
                <td className="py-3.5 px-4 font-sans font-semibold text-slate-900 dark:text-slate-100">
                  Huawei HG8145V5
                </td>
                <td className="py-3.5 px-4 text-slate-600 dark:text-slate-300">
                  Base64(pass) + x.X_HW_Token
                </td>
                <td className="py-3.5 px-4 text-teal-700 dark:text-teal-400">
                  POST /asp/GetRandCount.asp<br />POST /login.cgi
                </td>
                <td className="py-3.5 px-4 text-slate-600 dark:text-slate-300">
                  GET /html/bbsp/common/GetLanUserDevInfo.asp
                </td>
                <td className="py-3.5 px-4 text-slate-600 dark:text-slate-300">
                  /html/bbsp/macfilter/macfilter.asp<br />add.cgi / del.cgi
                </td>
              </tr>
              <tr className="bg-teal-50/25 dark:bg-teal-950/15">
                <td className="py-3.5 px-4 font-sans font-bold text-slate-900 dark:text-slate-100">
                  ZTE ZXHN H188A (V2 &amp; V1)<br />
                  <span className="text-[11px] font-normal text-slate-500 dark:text-slate-400">
                    WE Egypt · HW V2.0.2 · V2.0.1EG1T14_TE
                  </span>
                </td>
                <td className="py-3.5 px-4 text-slate-600 dark:text-slate-300">
                  SHA-256(pass + LoginToken)<br />
                  + SID &amp; _sessionTmpToken
                </td>
                <td className="py-3.5 px-4 text-teal-700 dark:text-teal-400">
                  GET /function_module/login_module/login_page/logintoken_lua.lua<br />
                  POST / (Fallback: /?_type=loginData)
                </td>
                <td className="py-3.5 px-4 text-slate-600 dark:text-slate-300">
                  GET /common_page/home_AssociateDevs_lua.lua<br />
                  Fallback: localnet_lanmgr_lua.lua
                </td>
                <td className="py-3.5 px-4 text-slate-600 dark:text-slate-300">
                  /common_page/firewall_macfilter_lua.lua<br />
                  + urlfilter &amp; wlanbasicadconf Lua
                </td>
              </tr>
              <tr>
                <td className="py-3.5 px-4 font-sans font-semibold text-slate-900 dark:text-slate-100">
                  TP-Link Archer C6
                </td>
                <td className="py-3.5 px-4 text-slate-600 dark:text-slate-300">
                  Base64(pass) + LuCI stok
                </td>
                <td className="py-3.5 px-4 text-teal-700 dark:text-teal-400">
                  POST /cgi-bin/luci/;stok=/login?form=login
                </td>
                <td className="py-3.5 px-4 text-slate-600 dark:text-slate-300">
                  POST /cgi-bin/luci/;stok=…/admin/dhcps?form=client
                </td>
                <td className="py-3.5 px-4 text-slate-600 dark:text-slate-300">
                  /admin/access_control?form=black_list
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </section>

      {/* Adaptation Guide */}
      <section className="space-y-4">
        <h2 className="text-lg font-bold text-slate-900 dark:text-slate-100">
          {isAr ? '02. كيف تعدّل التطبيق لراوتر آخر بخطوات بسيطة' : '02. Adapting RouterDriver to Another Router Model'}
        </h2>

        <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
          <div className="rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900 p-5 space-y-2">
            <div className="flex items-center gap-2 text-xs font-bold text-teal-700 dark:text-teal-400">
              <Terminal className="w-4 h-4" />
              <span>{isAr ? '1. التقط الطلبات المحلية' : '1. Capture Local Requests'}</span>
            </div>
            <p className="text-xs leading-relaxed text-slate-600 dark:text-slate-400">
              {isAr
                ? 'افتح 192.168.0.1 في متصفح الكمبيوتر مع تبويب Network، أو اضغط مطولاً على «حارس الراوتر» داخل التطبيق لنسخ سجل HTTP المخفي ومقارنة ردود /reqproc/proc_get و /reqproc/proc_post.'
                : 'Log into 192.168.0.1 in Chrome DevTools (Network tab) or long-press the Router Guard title inside the app to copy masked HTTP logs and verify exact /reqproc/proc_get & /reqproc/proc_post responses.'}
            </p>
          </div>

          <div className="rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900 p-5 space-y-2">
            <div className="flex items-center gap-2 text-xs font-bold text-teal-700 dark:text-teal-400">
              <Wifi className="w-4 h-4" />
              <span>{isAr ? '2. طبّق واجهة RouterDriver' : '2. Implement RouterDriver'}</span>
            </div>
            <p className="text-xs leading-relaxed text-slate-600 dark:text-slate-400">
              {isAr
                ? 'أضف الموديل في RouterModel وأنشئ كلاس جديد ينفّذ login / getDevices / getBlockedList / block / unblock / logout ثم سجّله في RouterDriverFactory.'
                : 'Add your enum entry in RouterModel, implement the 6 suspend methods of RouterDriver, and register it in RouterDriverFactory. SessionManagedRouterDriver handles silent re-login and post-write verification automatically.'}
            </p>
          </div>

          <div className="rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900 p-5 space-y-2">
            <div className="flex items-center gap-2 text-xs font-bold text-teal-700 dark:text-teal-400">
              <ShieldCheck className="w-4 h-4" />
              <span>{isAr ? '3. استخراج ملف APK (بدون أو بـ Android Studio)' : '3. Build Debug APK (Cloud or Local)'}</span>
            </div>
            <p className="text-xs leading-relaxed text-slate-600 dark:text-slate-400">
              {isAr
                ? 'ارفع المشروع على GitHub ليبني ملف RouterGuard-debug.apk تلقائياً عبر GitHub Actions بدون تثبيت Android Studio، أو افتح RouterGuard-Android.zip في Android Studio واضغط Build APK.'
                : 'Push to GitHub to automatically compile RouterGuard-debug.apk via the bundled GitHub Actions workflow (no Android Studio needed), or open RouterGuard-Android.zip in Android Studio and click Build APK.'}
            </p>
          </div>
        </div>
      </section>
    </div>
  );
};
