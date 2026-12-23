package com.routerguard.network

import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * In-memory CookieJar that persists router session cookies (SID, Cookie, sysauth)
 * across requests for the active local session only.
 */
class InMemoryCookieJar : CookieJar {
    private val store = ConcurrentHashMap<String, MutableList<Cookie>>()

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        val host = url.host
        val existing = store.getOrPut(host) { mutableListOf() }
        synchronized(existing) {
            for (cookie in cookies) {
                existing.removeAll { it.name == cookie.name && it.path == cookie.path }
                if (cookie.expiresAt > System.currentTimeMillis()) {
                    existing.add(cookie)
                }
            }
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val existing = store[url.host] ?: return emptyList()
        val now = System.currentTimeMillis()
        synchronized(existing) {
            existing.removeAll { it.expiresAt <= now }
            return existing.toList()
        }
    }

    fun clear() {
        store.clear()
    }
}

/**
 * Blocks any HTTP call targeting a non-RFC1918 public IP or external domain.
 */
class PrivateNetworkOnlyInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): okhttp3.Response {
        val host = chain.request().url.host
        if (!NetworkGatewayDetector.isPrivateIpv4(host)) {
            throw IOException("Blocked non-private host: $host. Router Guard only communicates with private local IPs.")
        }
        return chain.proceed(chain.request())
    }
}

object RouterHttpClientFactory {
    fun create(
        cookieJar: InMemoryCookieJar,
        debugLogger: HttpDebugLogger,
    ): OkHttpClient {
        return OkHttpClient.Builder()
            .cookieJar(cookieJar)
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(false)
            .addInterceptor(PrivateNetworkOnlyInterceptor())
            .addInterceptor(debugLogger)
            .build()
    }
}
