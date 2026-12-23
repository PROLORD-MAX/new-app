package com.routerguard

import android.app.Application
import com.routerguard.data.AppDatabase
import com.routerguard.data.CredentialStore
import com.routerguard.network.HttpDebugLogger
import com.routerguard.network.InMemoryCookieJar
import com.routerguard.network.RouterHttpClientFactory
import com.routerguard.worker.ScheduleWorker

class RouterGuardApp : Application() {
    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
    val credentialStore: CredentialStore by lazy { CredentialStore(this) }
    val cookieJar: InMemoryCookieJar by lazy { InMemoryCookieJar() }
    val debugLogger: HttpDebugLogger by lazy { HttpDebugLogger() }
    val httpClient by lazy { RouterHttpClientFactory.create(cookieJar, debugLogger) }

    override fun onCreate() {
        super.onCreate()
        ScheduleWorker.enqueuePeriodic(this)
    }
}
