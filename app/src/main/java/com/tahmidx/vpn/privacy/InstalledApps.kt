package com.tahmidx.vpn.privacy

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class InstalledApp(
    val packageName: String,
    val label: String,
    val icon: Drawable,
)

/**
 * Enumerates launchable applications without QUERY_ALL_PACKAGES.
 *
 * The manifest declares a `<queries>` launcher intent, so Android 11+ only
 * exposes apps that appear in the launcher. That is exactly the set a user can
 * meaningfully route: no package inventory is collected, stored off-device or
 * transmitted.
 */
object InstalledApps {
    suspend fun load(context: Context): List<InstalledApp> = withContext(Dispatchers.IO) {
        val manager = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        // No MATCH_DEFAULT_ONLY: several valid launcher activities (for example
        // Firefox) do not declare CATEGORY_DEFAULT and were previously omitted.
        val resolved = runCatching {
            manager.queryIntentActivities(intent, 0)
        }.getOrDefault(emptyList())

        resolved.asSequence()
            .mapNotNull { it.activityInfo?.packageName }
            .distinct()
            .filter { it != context.packageName }
            .mapNotNull { pkg ->
                runCatching {
                    InstalledApp(
                        packageName = pkg,
                        label = manager.getApplicationLabel(manager.getApplicationInfo(pkg, 0)).toString(),
                        icon = manager.getApplicationIcon(pkg),
                    )
                }.getOrNull()
            }
            .sortedBy { it.label.lowercase() }
            .toList()
    }

    fun filter(apps: List<InstalledApp>, query: String): List<InstalledApp> {
        val value = query.trim().lowercase()
        if (value.isEmpty()) return apps
        return apps.filter {
            it.label.lowercase().contains(value) || it.packageName.lowercase().contains(value)
        }
    }
}
