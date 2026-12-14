package com.alium.launcher.data.apps

import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Process
import android.provider.Settings
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.createBitmap
import kotlin.math.roundToInt

class LauncherPackageHelper(
    private val context: Context,
    private val iconCache: IconCache
) {

    private val launcherApps: LauncherApps?
        get() = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps

    fun queryInstalledApps(): List<InstalledApp> {
        val appsService = launcherApps
        val user = Process.myUserHandle()
        val result = if (appsService != null) {
            appsService.getActivityList(null, user).mapNotNull { info ->
                val comp = info.componentName
                if (comp.packageName == context.packageName) return@mapNotNull null
                InstalledApp(
                    componentName = comp.flattenToString(),
                    packageName = comp.packageName,
                    activityName = comp.className,
                    label = info.label?.toString().orEmpty().ifBlank { comp.packageName }
                )
            }
        } else {
            queryViaPackageManager()
        }

        return result
            .distinctBy { it.componentName }
            .sortedBy { it.label.lowercase() }
    }

    private fun queryViaPackageManager(): List<InstalledApp> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
        return resolved.mapNotNull { info ->
            val activityInfo = info.activityInfo ?: return@mapNotNull null
            if (activityInfo.packageName == context.packageName) return@mapNotNull null
            val comp = ComponentName(activityInfo.packageName, activityInfo.name)
            val label = info.loadLabel(pm).toString().ifBlank { activityInfo.packageName }
            InstalledApp(
                componentName = comp.flattenToString(),
                packageName = activityInfo.packageName,
                activityName = activityInfo.name,
                label = label
            )
        }
    }

    fun loadAppIcon(componentNameString: String, packageName: String): ImageBitmap? {
        iconCache.get(componentNameString)?.let { return it }

        val comp = ComponentName.unflattenFromString(componentNameString) ?: return null
        val densityDpi = context.resources.displayMetrics.densityDpi
        val drawable: Drawable? = runCatching {
            val appsService = launcherApps
            val user = Process.myUserHandle()
            val activityInfo = appsService?.getActivityList(packageName, user)
                ?.firstOrNull { it.componentName == comp }
            activityInfo?.getBadgedIcon(densityDpi) ?: context.packageManager.getActivityIcon(comp)
        }.getOrNull()

        val bitmap = drawable?.let { drawableToBoundedBitmap(it, MAX_ICON_PX) } ?: return null
        val imageBitmap = bitmap.asImageBitmap()
        iconCache.put(componentNameString, imageBitmap)
        return imageBitmap
    }

    fun launchApp(componentNameString: String, packageName: String): Boolean {
        val comp = ComponentName.unflattenFromString(componentNameString)
        val appsService = launcherApps
        if (comp != null && appsService != null) {
            val launched = runCatching {
                appsService.startMainActivity(comp, Process.myUserHandle(), null, null)
                true
            }.getOrDefault(false)
            if (launched) return true
        }

        val fallbackIntent = context.packageManager.getLaunchIntentForPackage(packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } ?: return false

        return try {
            context.startActivity(fallbackIntent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    fun isDefaultLauncher(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(RoleManager::class.java)
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_HOME)) {
                return roleManager.isRoleHeld(RoleManager.ROLE_HOME)
            }
        }
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.resolveActivity(
                homeIntent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
        }
        return resolved?.activityInfo?.packageName == context.packageName
    }

    fun createDefaultHomeChooserIntent(): Intent {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(RoleManager::class.java)
            if (roleManager != null &&
                roleManager.isRoleAvailable(RoleManager.ROLE_HOME) &&
                !roleManager.isRoleHeld(RoleManager.ROLE_HOME)
            ) {
                return roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME)
            }
        }
        return Intent(Settings.ACTION_HOME_SETTINGS)
    }

    fun registerPackageCallback(callback: LauncherApps.Callback) {
        launcherApps?.registerCallback(callback)
    }

    fun unregisterPackageCallback(callback: LauncherApps.Callback) {
        runCatching {
            launcherApps?.unregisterCallback(callback)
        }
    }

    private fun drawableToBoundedBitmap(drawable: Drawable, maxPx: Int): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            val src = drawable.bitmap
            if (src.config != Bitmap.Config.HARDWARE &&
                src.width <= maxPx &&
                src.height <= maxPx
            ) {
                return src
            }
        }
        val rawW = drawable.intrinsicWidth.takeIf { it > 0 } ?: maxPx
        val rawH = drawable.intrinsicHeight.takeIf { it > 0 } ?: maxPx
        val scale = minOf(1f, maxPx.toFloat() / maxOf(rawW, rawH).toFloat())
        val width = (rawW * scale).roundToInt().coerceIn(1, maxPx)
        val height = (rawH * scale).roundToInt().coerceIn(1, maxPx)
        val bitmap = createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }

    companion object {
        private const val MAX_ICON_PX = 192
    }
}
