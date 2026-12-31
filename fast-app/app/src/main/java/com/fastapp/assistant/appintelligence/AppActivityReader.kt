package com.fastapp.assistant.appintelligence

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Process

data class AppActivity(
    val packageName: String,
    val foregroundMillis: Long,
    val lastUsedMillis: Long
)

fun hasUsageAccess(context: Context): Boolean {
    val appOps = context.getSystemService(AppOpsManager::class.java) ?: return false
    return appOps.checkOpNoThrow(
        AppOpsManager.OPSTR_GET_USAGE_STATS,
        Process.myUid(),
        context.packageName
    ) == AppOpsManager.MODE_ALLOWED
}

fun readRecentAppActivity(context: Context, packageNames: Set<String>): List<AppActivity> {
    if (!hasUsageAccess(context) || packageNames.isEmpty()) return emptyList()
    val manager = context.getSystemService(UsageStatsManager::class.java) ?: return emptyList()
    val end = System.currentTimeMillis()
    val start = end - 24 * 60 * 60 * 1000L
    return manager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, end)
        .asSequence()
        .filter { it.packageName in packageNames }
        .map { AppActivity(it.packageName, it.totalTimeInForeground, it.lastTimeUsed) }
        .groupBy(AppActivity::packageName)
        .map { (_, entries) ->
            AppActivity(
                packageName = entries.first().packageName,
                foregroundMillis = entries.sumOf(AppActivity::foregroundMillis),
                lastUsedMillis = entries.maxOf(AppActivity::lastUsedMillis)
            )
        }
        .sortedByDescending(AppActivity::lastUsedMillis)
}
