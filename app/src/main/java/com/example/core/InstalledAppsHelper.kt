package com.example.core

import android.content.Context
import android.content.Intent

data class LaunchableApp(
    val label: String,
    val packageName: String
)

object InstalledAppsHelper {
    fun listLaunchableApps(context: Context): List<LaunchableApp> {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val selfPkg = context.packageName
        return pm.queryIntentActivities(mainIntent, 0)
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == selfPkg) return@mapNotNull null
                val label = info.loadLabel(pm).toString().trim()
                if (label.isBlank()) null else LaunchableApp(label = label, packageName = pkg)
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    fun resolveLaunchablePackage(context: Context, appNameOrPackage: String): LaunchableApp? {
        val normalized = appNameOrPackage.trim().lowercase()
        if (normalized.isBlank()) return null
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = pm.queryIntentActivities(mainIntent, 0)
        val matched = resolved.firstOrNull { info ->
            val label = info.loadLabel(pm).toString().lowercase()
            val pkg = info.activityInfo.packageName.lowercase()
            label == normalized || pkg == normalized
        } ?: resolved.firstOrNull { info ->
            val label = info.loadLabel(pm).toString().lowercase()
            val pkg = info.activityInfo.packageName.lowercase()
            label.contains(normalized) || pkg.contains(normalized)
        } ?: return null
        return LaunchableApp(
            label = matched.loadLabel(pm).toString(),
            packageName = matched.activityInfo.packageName
        )
    }

    fun launchApp(context: Context, appNameOrPackage: String): Result<String> {
        val normalized = appNameOrPackage.trim().lowercase()
        return try {
            val pm = context.packageManager
            val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val resolved = pm.queryIntentActivities(mainIntent, 0)
            val matched = resolved.firstOrNull { info ->
                val label = info.loadLabel(pm).toString().lowercase()
                val pkg = info.activityInfo.packageName.lowercase()
                label == normalized || pkg == normalized
            } ?: resolved.firstOrNull { info ->
                val label = info.loadLabel(pm).toString().lowercase()
                val pkg = info.activityInfo.packageName.lowercase()
                label.contains(normalized) || pkg.contains(normalized)
            }

            if (matched != null) {
                val pkg = matched.activityInfo.packageName
                val launch = (pm.getLaunchIntentForPackage(pkg)
                    ?: Intent(Intent.ACTION_MAIN).apply {
                        addCategory(Intent.CATEGORY_LAUNCHER)
                        setClassName(pkg, matched.activityInfo.name)
                    }).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launch)
                Result.success(matched.loadLabel(pm).toString())
            } else {
                Result.failure(IllegalStateException("No installed Android app matched \"$appNameOrPackage\"."))
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Failed to open $appNameOrPackage: ${e.localizedMessage}"))
        }
    }
}
