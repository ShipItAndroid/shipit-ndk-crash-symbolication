package dev.shipit.demo

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build

class NativeCrashReport(
    val timestamp: Long,
    val description: String,
    val tombstone: Tombstone?,
)

object LastNativeCrash {

    fun read(context: Context): NativeCrashReport? {
        val activityManager = context.getSystemService(
            ActivityManager::class.java,
        )
        val exits = activityManager.getHistoricalProcessExitReasons(
            context.packageName,
            0,
            0,
        )
        val crash = exits.firstOrNull {
            it.reason == ApplicationExitInfo.REASON_CRASH_NATIVE
        }
        if (crash == null) {
            return null
        }
        return NativeCrashReport(
            timestamp = crash.timestamp,
            description = crash.description.orEmpty(),
            tombstone = readTombstone(crash),
        )
    }

    private fun readTombstone(crash: ApplicationExitInfo): Tombstone? {
        // Tombstone protobuf is attached from API 31 onward.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            return null
        }
        val stream = crash.traceInputStream ?: return null
        val bytes = stream.use { it.readBytes() }
        return TombstoneParser.parse(bytes)
    }
}
