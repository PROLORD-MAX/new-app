package com.routerguard.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.routerguard.data.AppDatabase
import com.routerguard.data.BlockScheduleEntity
import com.routerguard.data.CredentialStore
import com.routerguard.data.KnownDeviceEntity
import com.routerguard.driver.RouterDriverFactory
import com.routerguard.model.DriverResult
import com.routerguard.model.ScheduleType
import com.routerguard.network.HttpDebugLogger
import com.routerguard.network.InMemoryCookieJar
import com.routerguard.network.NetworkGatewayDetector
import com.routerguard.network.RouterHttpClientFactory
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * Periodic WorkManager job over local Wi-Fi that:
 * 1. Enforces device internet block schedules (e.g. 00:00 -> 07:00).
 * 2. Executes scheduled daily router reboots (DAILY_REBOOT).
 * 3. Detects brand-new unknown MAC addresses joining your Wi-Fi and posts a local Android notification.
 */
class ScheduleWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val db = AppDatabase.getInstance(applicationContext)
        val credStore = CredentialStore(applicationContext)
        val schedules = db.scheduleDao().getEnabledSchedules()
        val alertsEnabled = credStore.isNewDeviceAlertsEnabled()

        if (schedules.isEmpty() && !alertsEnabled) return Result.success()

        val activeProfile = credStore.getActiveProfile() ?: return Result.success()
        if (activeProfile.password.isBlank()) return Result.success()
        if (!NetworkGatewayDetector.isPrivateIpv4(activeProfile.routerIp)) return Result.success()

        val cookieJar = InMemoryCookieJar()
        val logger = HttpDebugLogger()
        val client = RouterHttpClientFactory.create(cookieJar, logger)
        val driver = RouterDriverFactory.create(activeProfile.model, client, cookieJar)

        val baseUrl = NetworkGatewayDetector.normalizeBaseUrl(activeProfile.routerIp)
        val loginRes = driver.login(baseUrl, activeProfile.username, activeProfile.password)
        if (loginRes !is DriverResult.Success) {
            return Result.retry()
        }

        val now = Calendar.getInstance()
        val currentMinuteOfDay = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)

        // 1. New unknown device local notification check
        if (alertsEnabled) {
            val devRes = driver.getDevices()
            if (devRes is DriverResult.Success) {
                val knownMacs = db.knownDeviceDao().getAllKnownMacs().map { it.uppercase() }.toSet()
                val currentDevices = devRes.data
                if (knownMacs.isNotEmpty()) {
                    val brandNew = currentDevices.filter { it.normalizedMac !in knownMacs }
                    if (brandNew.isNotEmpty()) {
                        val first = brandNew.first()
                        postNewDeviceNotification(
                            title = "جهاز جديد دخل الشبكة",
                            body = "${first.displayName} (${first.ip.ifBlank { first.normalizedMac }})",
                        )
                    }
                }
                db.knownDeviceDao().insertAll(
                    currentDevices.map {
                        KnownDeviceEntity(mac = it.normalizedMac, lastHostname = it.hostname)
                    }
                )
            }
        }

        // 2. Enforce schedules (BLOCK_DEVICE + DAILY_REBOOT)
        if (schedules.isNotEmpty()) {
            val blockedRes = driver.getBlockedList()
            val currentlyBlocked = if (blockedRes is DriverResult.Success) {
                blockedRes.data.map { it.normalizedMac }.toSet()
            } else {
                emptySet()
            }

            for (schedule in schedules) {
                if (schedule.type == ScheduleType.DAILY_REBOOT.name) {
                    val targetMinute = schedule.startHour * 60 + schedule.startMinute
                    if (kotlin.math.abs(currentMinuteOfDay - targetMinute) <= 8) {
                        driver.rebootRouter()
                        break
                    }
                } else {
                    val mac = schedule.mac.trim().uppercase()
                    val shouldBeBlocked = isWithinWindow(schedule, currentMinuteOfDay)
                    if (shouldBeBlocked && mac !in currentlyBlocked) {
                        driver.block(mac)
                    } else if (!shouldBeBlocked && mac in currentlyBlocked) {
                        driver.unblock(mac)
                    }
                }
            }
        }

        driver.logout()
        return Result.success()
    }

    private fun postNewDeviceNotification(title: String, body: String) {
        runCatching {
            val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Router Guard Alerts",
                    NotificationManager.IMPORTANCE_HIGH,
                )
                nm.createNotificationChannel(channel)
            }
            val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_lock_lock)
                .setContentTitle(title)
                .setContentText(body)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .build()
            nm.notify(1042, notification)
        }
    }

    companion object {
        private const val WORK_NAME = "router_guard_schedule_enforcer"
        private const val CHANNEL_ID = "router_guard_new_device_alerts"

        fun isWithinWindow(schedule: BlockScheduleEntity, nowMinuteOfDay: Int): Boolean {
            val start = schedule.startHour * 60 + schedule.startMinute
            val end = schedule.endHour * 60 + schedule.endMinute
            return if (start <= end) {
                nowMinuteOfDay in start until end
            } else {
                nowMinuteOfDay >= start || nowMinuteOfDay < end
            }
        }

        fun enqueuePeriodic(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.UNMETERED) // Local Wi-Fi only
                .build()

            val request = PeriodicWorkRequestBuilder<ScheduleWorker>(15, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }
    }
}
