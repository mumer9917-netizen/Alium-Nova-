package com.alium.launcher.data.apps

import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.content.pm.ShortcutInfo
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.alium.launcher.data.db.AppOverrideEntity
import com.alium.launcher.data.icons.IconPackManager
import com.alium.launcher.data.settings.IconShape

data class AppShortcutItem(
    val id: String,
    val packageName: String,
    val shortLabel: String,
    val longLabel: String,
    val isPinned: Boolean,
    val isDynamic: Boolean,
    val isManifest: Boolean
)

class LauncherPackageHelper(
    private val context: Context,
    private val iconCache: IconCache,
    private val iconPackManager: IconPackManager
) {

    private val launcherApps: LauncherApps?
        get() = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps

    fun queryInstalledApps(): List<InstalledApp> {
        val appsService = launcherApps
        val pm = context.packageManager
        val user = Process.myUserHandle()
        val installTimeCache = mutableMapOf<String, Long>()

        fun resolveInstallTime(pkg: String): Long {
            return installTimeCache.getOrPut(pkg) {
                runCatching {
                    val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0L))
                    } else {
                        @Suppress("DEPRECATION")
                        pm.getPackageInfo(pkg, 0)
                    }
                    info.firstInstallTime
                }.getOrDefault(0L)
            }
        }

        val result = if (appsService != null) {
            appsService.getActivityList(null, user).mapNotNull { info ->
                val comp = info.componentName
                if (comp.packageName == context.packageName) return@mapNotNull null
                InstalledApp(
                    componentName = comp.flattenToString(),
                    packageName = comp.packageName,
                    activityName = comp.className,
                    label = info.label?.toString().orEmpty().ifBlank { comp.packageName },
                    firstInstallTime = resolveInstallTime(comp.packageName)
                )
            }
        } else {
            queryViaPackageManager(::resolveInstallTime)
        }

        return result
            .distinctBy { it.componentName }
            .sortedBy { it.label.lowercase() }
    }

    private fun queryViaPackageManager(resolveInstallTime: (String) -> Long): List<InstalledApp> {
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
                label = label,
                firstInstallTime = resolveInstallTime(activityInfo.packageName)
            )
        }
    }

    fun loadAppIcon(
        componentNameString: String,
        packageName: String,
        override: AppOverrideEntity? = null,
        globalIconPackPkg: String? = null,
        iconShape: IconShape = IconShape.SQUIRCLE,
        monochrome: Boolean = false,
        accentArgb: Int = 0xFFE2E8F0.toInt()
    ): ImageBitmap? {
        val cacheKey = buildIconCacheKey(
            componentNameString = componentNameString,
            override = override,
            globalIconPackPkg = globalIconPackPkg,
            iconShape = iconShape,
            monochrome = monochrome,
            accentArgb = accentArgb
        )
        iconCache.get(cacheKey)?.let { return it }

        val rawBitmap: Bitmap? = resolveRawIconBitmap(
            componentNameString = componentNameString,
            packageName = packageName,
            override = override,
            globalIconPackPkg = globalIconPackPkg
        ) ?: return null

        val styled = iconPackManager.styleIconBitmap(
            source = rawBitmap!!,
            shape = iconShape,
            monochrome = monochrome,
            accentArgb = accentArgb
        )
        val imageBitmap = styled.asImageBitmap()
        iconCache.put(cacheKey, imageBitmap)
        return imageBitmap
    }

    private fun resolveRawIconBitmap(
        componentNameString: String,
        packageName: String,
        override: AppOverrideEntity?,
        globalIconPackPkg: String?
    ): Bitmap? {
        val customUri = override?.customIconUri?.takeIf { it.isNotBlank() }
        if (customUri != null) {
            iconPackManager.loadCustomUriBitmap(customUri, MAX_ICON_PX)?.let {
                return it
            }
        }

        val effectivePack = override?.customIconPackPkg?.takeIf { it.isNotBlank() } ?: globalIconPackPkg
        if (!effectivePack.isNullOrBlank()) {
            val named = override?.customIconDrawable?.takeIf { it.isNotBlank() }
            val packDrawable: Drawable? = if (named != null) {
                iconPackManager.loadPackNamedDrawable(effectivePack, named)
            } else {
                iconPackManager.loadPackIconForComponent(effectivePack, componentNameString)
            }
            if (packDrawable != null) {
                return iconPackManager.drawableToBoundedBitmap(packDrawable, MAX_ICON_PX)
            }
        }

        val comp = ComponentName.unflattenFromString(componentNameString) ?: return null
        val densityDpi = context.resources.displayMetrics.densityDpi
        val drawable: Drawable? = runCatching {
            val appsService = launcherApps
            val user = Process.myUserHandle()
            val activityInfo = appsService?.getActivityList(packageName, user)
                ?.firstOrNull { it.componentName == comp }
            activityInfo?.getBadgedIcon(densityDpi) ?: context.packageManager.getActivityIcon(comp)
        }.getOrNull()

        return drawable?.let { iconPackManager.drawableToBoundedBitmap(it, MAX_ICON_PX) }
    }

    fun buildIconCacheKey(
        componentNameString: String,
        override: AppOverrideEntity?,
        globalIconPackPkg: String?,
        iconShape: IconShape,
        monochrome: Boolean,
        accentArgb: Int
    ): String {
        val pack = override?.customIconPackPkg ?: globalIconPackPkg.orEmpty()
        val drawable = override?.customIconDrawable.orEmpty()
        val uri = override?.customIconUri.orEmpty()
        val accentPart = if (monochrome) accentArgb.toString() else "0"
        return "$componentNameString|$pack|$drawable|$uri|${iconShape.name}|$monochrome|$accentPart"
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

    fun queryAppShortcuts(packageName: String, componentNameString: String? = null): List<AppShortcutItem> {
        val appsService = launcherApps ?: return emptyList()
        if (!appsService.hasShortcutHostPermission()) return emptyList()

        val query = LauncherApps.ShortcutQuery().apply {
            setQueryFlags(
                LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                    LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                    LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED
            )
            setPackage(packageName)
            componentNameString?.let { compStr ->
                ComponentName.unflattenFromString(compStr)?.let { setActivity(it) }
            }
        }
        val rawShortcuts: List<ShortcutInfo> = runCatching {
            appsService.getShortcuts(query, Process.myUserHandle())
        }.getOrNull().orEmpty()

        return rawShortcuts
            .filter { it.isEnabled }
            .distinctBy { it.id }
            .map { info ->
                AppShortcutItem(
                    id = info.id,
                    packageName = info.`package`,
                    shortLabel = info.shortLabel?.toString().orEmpty()
                        .ifBlank { info.longLabel?.toString().orEmpty() }
                        .ifBlank { info.id },
                    longLabel = info.longLabel?.toString().orEmpty()
                        .ifBlank { info.shortLabel?.toString().orEmpty() },
                    isPinned = info.isPinned,
                    isDynamic = info.isDynamic,
                    isManifest = info.isDeclaredInManifest
                )
            }
    }

    fun launchShortcut(packageName: String, shortcutId: String): Boolean {
        val appsService = launcherApps ?: return false
        return runCatching {
            appsService.startShortcut(
                packageName,
                shortcutId,
                null,
                null,
                Process.myUserHandle()
            )
            true
        }.getOrDefault(false)
    }

    fun openAppInfo(packageName: String): Boolean {
        val appsService = launcherApps
        if (appsService != null) {
            val comp = context.packageManager.getLaunchIntentForPackage(packageName)?.component
            if (comp != null) {
                val started = runCatching {
                    appsService.startAppDetailsActivity(comp, Process.myUserHandle(), null, null)
                    true
                }.getOrDefault(false)
                if (started) return true
            }
        }
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun createUninstallIntent(packageName: String): Intent {
        return Intent(Intent.ACTION_DELETE).apply {
            data = Uri.fromParts("package", packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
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

    companion object {
        private const val MAX_ICON_PX = 192
    }
}
