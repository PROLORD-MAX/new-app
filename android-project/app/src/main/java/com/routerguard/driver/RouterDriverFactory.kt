package com.routerguard.driver

import com.routerguard.model.RouterModel
import com.routerguard.network.InMemoryCookieJar
import okhttp3.OkHttpClient

object RouterDriverFactory {
    fun create(
        model: RouterModel,
        client: OkHttpClient,
        cookieJar: InMemoryCookieJar,
    ): RouterDriver {
        val rawDriver: RouterDriver = when (model) {
            RouterModel.ZLT_S50 -> ZltS50TozedDriver(client, cookieJar)
            RouterModel.HUAWEI_HG8145V5 -> HuaweiHg8145v5Driver(client, cookieJar)
            RouterModel.ZTE_ZXHN_H188A -> ZteZxhnH188aDriver(client, cookieJar)
            RouterModel.TPLINK_ARCHER_C6 -> TpLinkArcherC6Driver(client, cookieJar)
        }
        return SessionManagedRouterDriver(rawDriver)
    }
}
