package com.example.core

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import java.util.Calendar

data class DeviceContextSnapshot(
    val periodLabel: String,
    val batteryPercent: Int,
    val isCharging: Boolean,
    val networkLabel: String,
    val isOnline: Boolean,
    val availableRamMb: Long,
    val totalRamMb: Long,
    val motionState: String,
    val workspaceFileCount: Int,
    val googleConnectedCount: Int,
    val recentTopic: String?
)

data class ProactiveIntentSuggestion(
    val id: String,
    val title: String,
    val reason: String,
    val badge: String,
    val promptToRun: String
)

/**
 * Context-Aware Proactive Intent Engine.
 * Reads real on-device signals (time, battery, network transport, RAM headroom,
 * foreground motion state, workspace files, connected Google apps, recent topics)
 * to surface instant one-tap task suggestions before the user starts typing.
 */
object ProactiveContextEngine {

    fun collectSnapshot(
        context: Context,
        motionState: String = "Stationary",
        workspaceFileCount: Int = 0,
        googleConnectedCount: Int = 0,
        recentTopic: String? = null
    ): DeviceContextSnapshot {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val period = when (hour) {
            in 5..11 -> "Morning"
            in 12..16 -> "Afternoon"
            in 17..20 -> "Evening"
            else -> "Late Night"
        }

        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val batteryPct = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt() else -1
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL

        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val activeNet = cm?.activeNetwork
        val caps = if (activeNet != null) cm.getNetworkCapabilities(activeNet) else null
        val (networkLabel, isOnline) = when {
            caps == null -> "Offline" to false
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi" to true
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular" to true
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet" to true
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) -> "Connected" to true
            else -> "Offline" to false
        }

        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)
        val availMb = memInfo.availMem / (1024L * 1024L)
        val totalMb = memInfo.totalMem / (1024L * 1024L)

        return DeviceContextSnapshot(
            periodLabel = period,
            batteryPercent = batteryPct,
            isCharging = isCharging,
            networkLabel = networkLabel,
            isOnline = isOnline,
            availableRamMb = availMb,
            totalRamMb = totalMb,
            motionState = motionState,
            workspaceFileCount = workspaceFileCount,
            googleConnectedCount = googleConnectedCount,
            recentTopic = recentTopic?.takeIf { it.isNotBlank() }
        )
    }

    fun buildSuggestions(snapshot: DeviceContextSnapshot): List<ProactiveIntentSuggestion> {
        val out = mutableListOf<ProactiveIntentSuggestion>()

        if (!snapshot.isOnline) {
            out += ProactiveIntentSuggestion(
                id = "offline_mode",
                title = "Switch to Offline Shortcuts",
                reason = "No active internet detected right now",
                badge = "OFFLINE",
                promptToRun = "list files in workspace"
            )
        }

        if (snapshot.batteryPercent in 1..25 && !snapshot.isCharging) {
            out += ProactiveIntentSuggestion(
                id = "low_battery",
                title = "Check Battery Settings",
                reason = "Battery is at ${snapshot.batteryPercent}% and unplugged",
                badge = "POWER",
                promptToRun = "open battery settings"
            )
        }

        if (snapshot.googleConnectedCount > 0) {
            out += ProactiveIntentSuggestion(
                id = "google_brief",
                title = "${snapshot.periodLabel} Workspace Brief",
                reason = "${snapshot.googleConnectedCount} Google apps linked via OAuth",
                badge = "SYNC",
                promptToRun = "Summarize my upcoming Google Calendar events and recent Gmail messages in clean UI tiles and a table."
            )
        }

        when (snapshot.periodLabel) {
            "Morning" -> out += ProactiveIntentSuggestion(
                id = "morning_plan",
                title = "Plan Today's Priorities",
                reason = "Morning context detected",
                badge = "FOCUS",
                promptToRun = "Help me plan today with a checklist, priority table, and time-block breakdown."
            )
            "Afternoon" -> out += ProactiveIntentSuggestion(
                id = "afternoon_focus",
                title = "25-Min Deep Focus Timer",
                reason = "Mid-day productivity window",
                badge = "TIMER",
                promptToRun = "set a 25 minute timer called Focus Sprint"
            )
            "Evening", "Late Night" -> out += ProactiveIntentSuggestion(
                id = "evening_wrap",
                title = "Wrap Up & Audit Notes",
                reason = "${snapshot.periodLabel} review window",
                badge = "REVIEW",
                promptToRun = "List my workspace files and summarize what I should review tomorrow using bullets and tiles."
            )
        }

        if (snapshot.workspaceFileCount > 0) {
            out += ProactiveIntentSuggestion(
                id = "workspace_digest",
                title = "Analyze Local Workspace",
                reason = "${snapshot.workspaceFileCount} local file(s) ready",
                badge = "FILES",
                promptToRun = "Use terminal ls -l and summarize my Aura Workspace files in a clean table."
            )
        }

        if (!snapshot.recentTopic.isNullOrBlank()) {
            out += ProactiveIntentSuggestion(
                id = "continue_topic",
                title = "Continue: ${snapshot.recentTopic.take(28)}",
                reason = "Based on your latest conversation",
                badge = "RESUME",
                promptToRun = "Continue from our topic '${snapshot.recentTopic}' with key action items, UI tiles, and a chart if helpful."
            )
        }

        if (snapshot.isOnline) {
            out += ProactiveIntentSuggestion(
                id = "hf_scout",
                title = "Scout Trending AI Models",
                reason = "On ${snapshot.networkLabel} — fast public API",
                badge = "SCOUT",
                promptToRun = "Use Hugging Face connector (huggingface) to search llama models and compare top picks in a table and bar chart."
            )
        }

        return out.take(6)
    }
}
