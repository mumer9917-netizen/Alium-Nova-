package com.alium.launcher.data.backup

import android.content.Context
import android.net.Uri
import com.alium.launcher.data.db.AppOverrideEntity
import com.alium.launcher.data.db.FolderEntity
import com.alium.launcher.data.db.HomeDao
import com.alium.launcher.data.db.HomeItemEntity
import com.alium.launcher.data.db.HomePageEntity
import com.alium.launcher.data.settings.AliumSettings
import com.alium.launcher.data.settings.BadgeStyle
import com.alium.launcher.data.settings.DrawerMode
import com.alium.launcher.data.settings.FolderLayoutMode
import com.alium.launcher.data.settings.GestureAction
import com.alium.launcher.data.settings.IconShape
import com.alium.launcher.data.settings.PageIndicatorStyle
import com.alium.launcher.data.settings.PageTransitionType
import com.alium.launcher.data.settings.PerformanceMode
import com.alium.launcher.data.settings.SearchProvider
import com.alium.launcher.data.settings.SettingsRepository
import com.alium.launcher.data.settings.ThemeMode
import com.alium.launcher.data.settings.ThemePreset
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class BackupPreview(
    val schemaVersion: Int,
    val exportedAt: Long,
    val pageCount: Int,
    val itemCount: Int,
    val folderCount: Int,
    val widgetCount: Int
)

sealed interface BackupValidationResult {
    data class Valid(
        val preview: BackupPreview,
        val payload: ParsedBackupPayload
    ) : BackupValidationResult

    data class Invalid(val reason: String) : BackupValidationResult
}

data class ParsedBackupPayload(
    val settings: AliumSettings,
    val pages: List<HomePageEntity>,
    val folders: List<FolderEntity>,
    val items: List<HomeItemEntity>,
    val overrides: List<AppOverrideEntity>
)

sealed interface RestoreResult {
    data class Success(
        val pagesRestored: Int,
        val itemsRestored: Int,
        val widgetsRemovedCount: Int
    ) : RestoreResult

    data class Failure(val reason: String) : RestoreResult
}

class BackupManager(
    private val context: Context,
    private val homeDao: HomeDao,
    private val settingsRepository: SettingsRepository,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {

    suspend fun exportToJsonString(): String = withContext(ioDispatcher) {
        val settings = settingsRepository.settingsFlow.first()
        val pages = homeDao.getPagesOnce()
        val folders = homeDao.getFoldersOnce()
        val items = homeDao.getAllItemsOnce()
        val overrides = homeDao.getAppOverridesOnce()
        serializeToJson(settings, pages, folders, items, overrides)
    }

    suspend fun exportToUri(uri: Uri): Result<BackupPreview> = withContext(ioDispatcher) {
        runCatching {
            val settings = settingsRepository.settingsFlow.first()
            val pages = homeDao.getPagesOnce()
            val folders = homeDao.getFoldersOnce()
            val items = homeDao.getAllItemsOnce()
            val overrides = homeDao.getAppOverridesOnce()
            val json = serializeToJson(settings, pages, folders, items, overrides)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(json.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: error("Unable to open output stream for selected backup file")

            BackupPreview(
                schemaVersion = CURRENT_SCHEMA_VERSION,
                exportedAt = System.currentTimeMillis(),
                pageCount = pages.size,
                itemCount = items.size,
                folderCount = folders.size,
                widgetCount = items.count { it.itemType == HomeItemEntity.TYPE_WIDGET }
            )
        }
    }

    suspend fun validateBackupUri(uri: Uri): BackupValidationResult = withContext(ioDispatcher) {
        val raw = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                stream.bufferedReader(Charsets.UTF_8).readText()
            }
        }.getOrNull() ?: return@withContext BackupValidationResult.Invalid("Could not read backup file")
        parseAndValidate(raw)
    }

    suspend fun restoreFromUri(
        uri: Uri,
        onWidgetsCleared: (List<Int>) -> Unit = {}
    ): RestoreResult = withContext(ioDispatcher) {
        val validation = validateBackupUri(uri)
        if (validation is BackupValidationResult.Invalid) {
            return@withContext RestoreResult.Failure(validation.reason)
        }
        val valid = validation as BackupValidationResult.Valid
        applyValidatedBackup(valid.payload, onWidgetsCleared)
    }

    internal suspend fun applyValidatedBackup(
        payload: ParsedBackupPayload,
        onWidgetsCleared: (List<Int>) -> Unit = {}
    ): RestoreResult {
        val previousSettings = settingsRepository.settingsFlow.first()
        val previousPages = homeDao.getPagesOnce()
        val previousFolders = homeDao.getFoldersOnce()
        val previousItems = homeDao.getAllItemsOnce()
        val previousOverrides = homeDao.getAppOverridesOnce()

        val oldWidgetIds = previousItems
            .filter {
                it.itemType == HomeItemEntity.TYPE_WIDGET &&
                    it.appWidgetId != HomeItemEntity.NO_WIDGET_ID
            }
            .map { it.appWidgetId }

        return try {
            // Strip widget items whose OS-allocated widget IDs cannot safely transfer across installs/restores
            val widgetCount = payload.items.count { it.itemType == HomeItemEntity.TYPE_WIDGET }
            val safeItems = payload.items.filter { it.itemType != HomeItemEntity.TYPE_WIDGET }

            homeDao.replaceEntireSnapshot(
                pages = payload.pages,
                folders = payload.folders,
                items = safeItems,
                overrides = payload.overrides
            )
            settingsRepository.applySettingsSnapshot(payload.settings)
            onWidgetsCleared(oldWidgetIds)

            RestoreResult.Success(
                pagesRestored = payload.pages.size,
                itemsRestored = safeItems.size,
                widgetsRemovedCount = widgetCount
            )
        } catch (t: Throwable) {
            runCatching {
                homeDao.replaceEntireSnapshot(
                    pages = previousPages,
                    folders = previousFolders,
                    items = previousItems,
                    overrides = previousOverrides
                )
                settingsRepository.applySettingsSnapshot(previousSettings)
            }
            RestoreResult.Failure("Restore failed and rolled back cleanly: ${t.message ?: "unknown error"}")
        }
    }

    fun parseAndValidate(rawJson: String): BackupValidationResult {
        if (rawJson.isBlank()) {
            return BackupValidationResult.Invalid("Backup file is empty")
        }
        val root = runCatching { JSONObject(rawJson) }.getOrNull()
            ?: return BackupValidationResult.Invalid("Backup file is not valid JSON")

        val appTag = root.optString("app", "")
        if (appTag != APP_IDENTIFIER) {
            return BackupValidationResult.Invalid("Not a valid ALIUM backup file")
        }

        val version = root.optInt("schemaVersion", -1)
        if (version !in 1..CURRENT_SCHEMA_VERSION) {
            return BackupValidationResult.Invalid("Unsupported backup version: $version")
        }

        val settingsObj = root.optJSONObject("settings")
            ?: return BackupValidationResult.Invalid("Missing settings block in backup")
        val pagesArray = root.optJSONArray("pages")
            ?: return BackupValidationResult.Invalid("Missing pages array in backup")
        val itemsArray = root.optJSONArray("items")
            ?: return BackupValidationResult.Invalid("Missing items array in backup")
        val foldersArray = root.optJSONArray("folders") ?: JSONArray()
        val overridesArray = root.optJSONArray("overrides") ?: JSONArray()

        val settings = parseSettings(settingsObj)
        val pages = parsePages(pagesArray)
        if (pages.isEmpty()) {
            return BackupValidationResult.Invalid("Backup must contain at least one home page")
        }
        val folders = parseFolders(foldersArray)
        val items = parseItems(itemsArray)
        val overrides = parseOverrides(overridesArray)

        val preview = BackupPreview(
            schemaVersion = version,
            exportedAt = root.optLong("exportedAt", 0L),
            pageCount = pages.size,
            itemCount = items.size,
            folderCount = folders.size,
            widgetCount = items.count { it.itemType == HomeItemEntity.TYPE_WIDGET }
        )
        return BackupValidationResult.Valid(
            preview = preview,
            payload = ParsedBackupPayload(
                settings = settings,
                pages = pages,
                folders = folders,
                items = items,
                overrides = overrides
            )
        )
    }

    internal fun serializeToJson(
        settings: AliumSettings,
        pages: List<HomePageEntity>,
        folders: List<FolderEntity>,
        items: List<HomeItemEntity>,
        overrides: List<AppOverrideEntity>
    ): String {
        val root = JSONObject().apply {
            put("app", APP_IDENTIFIER)
            put("schemaVersion", CURRENT_SCHEMA_VERSION)
            put("exportedAt", System.currentTimeMillis())
            put("settings", serializeSettings(settings))
            put(
                "pages",
                JSONArray().apply {
                    pages.forEach { p ->
                        put(
                            JSONObject().apply {
                                put("id", p.id)
                                put("orderIndex", p.orderIndex)
                                put("isDefault", p.isDefault)
                            }
                        )
                    }
                }
            )
            put(
                "folders",
                JSONArray().apply {
                    folders.forEach { f ->
                        put(
                            JSONObject().apply {
                                put("id", f.id)
                                put("title", f.title)
                                put("layoutStyle", f.layoutStyle)
                                put("backgroundArgb", f.backgroundArgb)
                                put("createdAt", f.createdAt)
                            }
                        )
                    }
                }
            )
            put(
                "items",
                JSONArray().apply {
                    items.forEach { item ->
                        put(
                            JSONObject().apply {
                                put("container", item.container)
                                put("pageId", item.pageId)
                                put("folderId", item.folderId)
                                put("itemType", item.itemType)
                                put("componentName", item.componentName)
                                put("packageName", item.packageName)
                                put("label", item.label)
                                put("cellX", item.cellX)
                                put("cellY", item.cellY)
                                put("spanX", item.spanX)
                                put("spanY", item.spanY)
                                put("appWidgetId", item.appWidgetId)
                                put("uniqueSlotKey", item.uniqueSlotKey)
                                put("customOrder", item.customOrder)
                                put("swipeAction", item.swipeAction)
                            }
                        )
                    }
                }
            )
            put(
                "overrides",
                JSONArray().apply {
                    overrides.forEach { ov ->
                        put(
                            JSONObject().apply {
                                put("componentName", ov.componentName)
                                put("customLabel", ov.customLabel)
                                put("customIconUri", ov.customIconUri)
                                put("customIconPackPkg", ov.customIconPackPkg)
                                put("customIconDrawable", ov.customIconDrawable)
                                put("isHidden", ov.isHidden)
                                put("categoryTag", ov.categoryTag)
                                put("usageCount", ov.usageCount)
                                put("lastLaunchedAt", ov.lastLaunchedAt)
                                put("badgesEnabled", ov.badgesEnabled)
                            }
                        )
                    }
                }
            )
        }
        return root.toString(2)
    }

    private fun serializeSettings(s: AliumSettings): JSONObject = JSONObject().apply {
        put("themeMode", s.themeMode.name)
        put("themePreset", s.themePreset.name)
        put("accentColorArgb", s.accentColorArgb)
        put("useWallpaperAccent", s.useWallpaperAccent)
        put("scheduledThemeEnabled", s.scheduledThemeEnabled)
        put("darkStartHour", s.darkStartHour)
        put("darkEndHour", s.darkEndHour)
        put("customWallpaperUri", s.customWallpaperUri)
        put("wallpaperBlurDp", s.wallpaperBlurDp)
        put("wallpaperDimAlpha", s.wallpaperDimAlpha.toDouble())
        put("wallpaperParallax", s.wallpaperParallax)
        put("gridColumns", s.gridColumns)
        put("gridRows", s.gridRows)
        put("showHomeLabels", s.showHomeLabels)
        put("iconSizeDp", s.iconSizeDp)
        put("gridHorizontalPaddingDp", s.gridHorizontalPaddingDp)
        put("infinitePageScroll", s.infinitePageScroll)
        put("pageIndicatorStyle", s.pageIndicatorStyle.name)
        put("homeLocked", s.homeLocked)
        put("drawerMode", s.drawerMode.name)
        put("drawerColumns", s.drawerColumns)
        put("showDrawerSearchBar", s.showDrawerSearchBar)
        put("showAZSidebar", s.showAZSidebar)
        put("showFrequentApps", s.showFrequentApps)
        put("showRecentApps", s.showRecentApps)
        put("drawerLabels", s.drawerLabels)
        put("drawerBackgroundOpacity", s.drawerBackgroundOpacity.toDouble())
        put("dockEnabled", s.dockEnabled)
        put("dockPages", s.dockPages)
        put("dockColumns", s.dockColumns)
        put("showDockLabels", s.showDockLabels)
        put("dockBackgroundEnabled", s.dockBackgroundEnabled)
        put("dockOpacity", s.dockOpacity.toDouble())
        put("folderLayout", s.folderLayout.name)
        put("folderAutoClose", s.folderAutoClose)
        put("iconPackPackage", s.iconPackPackage)
        put("iconShape", s.iconShape.name)
        put("monochromeThemedIcons", s.monochromeThemedIcons)
        put("labelSizeSp", s.labelSizeSp)
        put("widgetCornerRadiusDp", s.widgetCornerRadiusDp)
        put("widgetBackgroundOpacity", s.widgetBackgroundOpacity.toDouble())
        put("widgetPaddingDp", s.widgetPaddingDp)
        put("swipeUpAction", s.swipeUpAction.name)
        put("swipeDownAction", s.swipeDownAction.name)
        put("doubleTapAction", s.doubleTapAction.name)
        put("pinchInAction", s.pinchInAction.name)
        put("pinchOutAction", s.pinchOutAction.name)
        put("twoFingerSwipeUpAction", s.twoFingerSwipeUpAction.name)
        put("twoFingerSwipeDownAction", s.twoFingerSwipeDownAction.name)
        put("gestureSensitivity", s.gestureSensitivity.toDouble())
        put("badgesEnabled", s.badgesEnabled)
        put("badgeStyle", s.badgeStyle.name)
        put("badgeColorArgb", s.badgeColorArgb)
        put("badgeScale", s.badgeScale.toDouble())
        put("showMediaCard", s.showMediaCard)
        put("searchProvider", s.searchProvider.name)
        put("searchContactsEnabled", s.searchContactsEnabled)
        put("searchCalculatorEnabled", s.searchCalculatorEnabled)
        put("searchUnitConverterEnabled", s.searchUnitConverterEnabled)
        put("searchSaveHistory", s.searchSaveHistory)
        put("pageTransition", s.pageTransition.name)
        put("animationSpeed", s.animationSpeed.toDouble())
        put("gyroParallaxEnabled", s.gyroParallaxEnabled)
        put("appLaunchZoomAnimation", s.appLaunchZoomAnimation)
        put("performanceMode", s.performanceMode.name)
        put("followSystemBatterySaver", s.followSystemBatterySaver)
        put("enableGlassBlur", s.enableGlassBlur)
        put("glassOpacity", s.glassOpacity.toDouble())
        put("reducedMotion", s.reducedMotion)
        put("highContrast", s.highContrast)
        put("fontScale", s.fontScale.toDouble())
        put("hapticFeedback", s.hapticFeedback)
    }

    private fun parseSettings(o: JSONObject): AliumSettings {
        val d = AliumSettings()
        return AliumSettings(
            themeMode = enumOrDefault(o.optString("themeMode"), d.themeMode),
            themePreset = enumOrDefault(o.optString("themePreset"), d.themePreset),
            accentColorArgb = o.optLong("accentColorArgb", d.accentColorArgb),
            useWallpaperAccent = o.optBoolean("useWallpaperAccent", d.useWallpaperAccent),
            scheduledThemeEnabled = o.optBoolean("scheduledThemeEnabled", d.scheduledThemeEnabled),
            darkStartHour = o.optInt("darkStartHour", d.darkStartHour).coerceIn(0, 23),
            darkEndHour = o.optInt("darkEndHour", d.darkEndHour).coerceIn(0, 23),
            customWallpaperUri = o.optString("customWallpaperUri").takeIf { it.isNotBlank() && it != "null" },
            wallpaperBlurDp = o.optInt("wallpaperBlurDp", d.wallpaperBlurDp).coerceIn(0, 25),
            wallpaperDimAlpha = o.optDouble("wallpaperDimAlpha", d.wallpaperDimAlpha.toDouble()).toFloat().coerceIn(0f, 0.75f),
            wallpaperParallax = o.optBoolean("wallpaperParallax", d.wallpaperParallax),
            gridColumns = o.optInt("gridColumns", d.gridColumns).coerceIn(3, 8),
            gridRows = o.optInt("gridRows", d.gridRows).coerceIn(4, 10),
            showHomeLabels = o.optBoolean("showHomeLabels", d.showHomeLabels),
            iconSizeDp = o.optInt("iconSizeDp", d.iconSizeDp).coerceIn(36, 80),
            gridHorizontalPaddingDp = o.optInt("gridHorizontalPaddingDp", d.gridHorizontalPaddingDp).coerceIn(4, 24),
            infinitePageScroll = o.optBoolean("infinitePageScroll", d.infinitePageScroll),
            pageIndicatorStyle = enumOrDefault(o.optString("pageIndicatorStyle"), d.pageIndicatorStyle),
            homeLocked = o.optBoolean("homeLocked", d.homeLocked),
            drawerMode = enumOrDefault(o.optString("drawerMode"), d.drawerMode),
            drawerColumns = o.optInt("drawerColumns", d.drawerColumns).coerceIn(3, 7),
            showDrawerSearchBar = o.optBoolean("showDrawerSearchBar", d.showDrawerSearchBar),
            showAZSidebar = o.optBoolean("showAZSidebar", d.showAZSidebar),
            showFrequentApps = o.optBoolean("showFrequentApps", d.showFrequentApps),
            showRecentApps = o.optBoolean("showRecentApps", d.showRecentApps),
            drawerLabels = o.optBoolean("drawerLabels", d.drawerLabels),
            drawerBackgroundOpacity = o.optDouble("drawerBackgroundOpacity", d.drawerBackgroundOpacity.toDouble()).toFloat().coerceIn(0.35f, 0.96f),
            dockEnabled = o.optBoolean("dockEnabled", d.dockEnabled),
            dockPages = o.optInt("dockPages", d.dockPages).coerceIn(1, 3),
            dockColumns = o.optInt("dockColumns", d.dockColumns).coerceIn(3, 7),
            showDockLabels = o.optBoolean("showDockLabels", d.showDockLabels),
            dockBackgroundEnabled = o.optBoolean("dockBackgroundEnabled", d.dockBackgroundEnabled),
            dockOpacity = o.optDouble("dockOpacity", d.dockOpacity.toDouble()).toFloat().coerceIn(0.25f, 0.95f),
            folderLayout = enumOrDefault(o.optString("folderLayout"), d.folderLayout),
            folderAutoClose = o.optBoolean("folderAutoClose", d.folderAutoClose),
            iconPackPackage = o.optString("iconPackPackage").takeIf { it.isNotBlank() && it != "null" },
            iconShape = enumOrDefault(o.optString("iconShape"), d.iconShape),
            monochromeThemedIcons = o.optBoolean("monochromeThemedIcons", d.monochromeThemedIcons),
            labelSizeSp = o.optInt("labelSizeSp", d.labelSizeSp).coerceIn(9, 15),
            widgetCornerRadiusDp = o.optInt("widgetCornerRadiusDp", d.widgetCornerRadiusDp).coerceIn(8, 28),
            widgetBackgroundOpacity = o.optDouble("widgetBackgroundOpacity", d.widgetBackgroundOpacity.toDouble()).toFloat().coerceIn(0f, 0.9f),
            widgetPaddingDp = o.optInt("widgetPaddingDp", d.widgetPaddingDp).coerceIn(2, 16),
            swipeUpAction = enumOrDefault(o.optString("swipeUpAction"), d.swipeUpAction),
            swipeDownAction = enumOrDefault(o.optString("swipeDownAction"), d.swipeDownAction),
            doubleTapAction = enumOrDefault(o.optString("doubleTapAction"), d.doubleTapAction),
            pinchInAction = enumOrDefault(o.optString("pinchInAction"), d.pinchInAction),
            pinchOutAction = enumOrDefault(o.optString("pinchOutAction"), d.pinchOutAction),
            twoFingerSwipeUpAction = enumOrDefault(o.optString("twoFingerSwipeUpAction"), d.twoFingerSwipeUpAction),
            twoFingerSwipeDownAction = enumOrDefault(o.optString("twoFingerSwipeDownAction"), d.twoFingerSwipeDownAction),
            gestureSensitivity = o.optDouble("gestureSensitivity", d.gestureSensitivity.toDouble()).toFloat().coerceIn(0.5f, 1.8f),
            badgesEnabled = o.optBoolean("badgesEnabled", d.badgesEnabled),
            badgeStyle = enumOrDefault(o.optString("badgeStyle"), d.badgeStyle),
            badgeColorArgb = o.optLong("badgeColorArgb", d.badgeColorArgb),
            badgeScale = o.optDouble("badgeScale", d.badgeScale.toDouble()).toFloat().coerceIn(0.75f, 1.4f),
            showMediaCard = o.optBoolean("showMediaCard", d.showMediaCard),
            searchProvider = enumOrDefault(o.optString("searchProvider"), d.searchProvider),
            searchContactsEnabled = o.optBoolean("searchContactsEnabled", d.searchContactsEnabled),
            searchCalculatorEnabled = o.optBoolean("searchCalculatorEnabled", d.searchCalculatorEnabled),
            searchUnitConverterEnabled = o.optBoolean("searchUnitConverterEnabled", d.searchUnitConverterEnabled),
            searchSaveHistory = o.optBoolean("searchSaveHistory", d.searchSaveHistory),
            pageTransition = enumOrDefault(o.optString("pageTransition"), d.pageTransition),
            animationSpeed = o.optDouble("animationSpeed", d.animationSpeed.toDouble()).toFloat().coerceIn(0.5f, 2.0f),
            gyroParallaxEnabled = o.optBoolean("gyroParallaxEnabled", d.gyroParallaxEnabled),
            appLaunchZoomAnimation = o.optBoolean("appLaunchZoomAnimation", d.appLaunchZoomAnimation),
            performanceMode = enumOrDefault(o.optString("performanceMode"), d.performanceMode),
            followSystemBatterySaver = o.optBoolean("followSystemBatterySaver", d.followSystemBatterySaver),
            enableGlassBlur = o.optBoolean("enableGlassBlur", d.enableGlassBlur),
            glassOpacity = o.optDouble("glassOpacity", d.glassOpacity.toDouble()).toFloat().coerceIn(0.25f, 0.95f),
            reducedMotion = o.optBoolean("reducedMotion", d.reducedMotion),
            highContrast = o.optBoolean("highContrast", d.highContrast),
            fontScale = o.optDouble("fontScale", d.fontScale.toDouble()).toFloat().coerceIn(0.85f, 1.35f),
            hapticFeedback = o.optBoolean("hapticFeedback", d.hapticFeedback)
        )
    }

    private fun parsePages(array: JSONArray): List<HomePageEntity> {
        val list = mutableListOf<HomePageEntity>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            list += HomePageEntity(
                id = obj.optLong("id", (i + 1).toLong()),
                orderIndex = obj.optInt("orderIndex", i),
                isDefault = obj.optBoolean("isDefault", i == 0)
            )
        }
        return list
    }

    private fun parseFolders(array: JSONArray): List<FolderEntity> {
        val list = mutableListOf<FolderEntity>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            list += FolderEntity(
                id = obj.optLong("id", (i + 1).toLong()),
                title = obj.optString("title", "Folder").ifBlank { "Folder" },
                layoutStyle = obj.optString("layoutStyle", FolderEntity.LAYOUT_GRID),
                backgroundArgb = obj.optLong("backgroundArgb", 0xCC171C24L),
                createdAt = obj.optLong("createdAt", System.currentTimeMillis())
            )
        }
        return list
    }

    private fun parseItems(array: JSONArray): List<HomeItemEntity> {
        val list = mutableListOf<HomeItemEntity>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val componentName = obj.optString("componentName", "")
            val slotKey = obj.optString("uniqueSlotKey", "")
            if (componentName.isBlank() || slotKey.isBlank()) continue
            list += HomeItemEntity(
                id = 0L,
                container = obj.optString("container", HomeItemEntity.CONTAINER_HOME),
                pageId = obj.optLong("pageId", 1L),
                folderId = obj.optLong("folderId", HomeItemEntity.NO_FOLDER),
                itemType = obj.optString("itemType", HomeItemEntity.TYPE_APP),
                componentName = componentName,
                packageName = obj.optString("packageName", ""),
                label = obj.optString("label", ""),
                cellX = obj.optInt("cellX", 0).coerceAtLeast(0),
                cellY = obj.optInt("cellY", 0).coerceAtLeast(0),
                spanX = obj.optInt("spanX", 1).coerceIn(1, 8),
                spanY = obj.optInt("spanY", 1).coerceIn(1, 10),
                appWidgetId = HomeItemEntity.NO_WIDGET_ID,
                uniqueSlotKey = slotKey,
                customOrder = obj.optInt("customOrder", i),
                swipeAction = obj.optString("swipeAction").takeIf { it.isNotBlank() && it != "null" }
            )
        }
        return list
    }

    private fun parseOverrides(array: JSONArray): List<AppOverrideEntity> {
        val list = mutableListOf<AppOverrideEntity>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val comp = obj.optString("componentName", "")
            if (comp.isBlank()) continue
            list += AppOverrideEntity(
                componentName = comp,
                customLabel = obj.optString("customLabel").takeIf { it.isNotBlank() && it != "null" },
                customIconUri = obj.optString("customIconUri").takeIf { it.isNotBlank() && it != "null" },
                customIconPackPkg = obj.optString("customIconPackPkg").takeIf { it.isNotBlank() && it != "null" },
                customIconDrawable = obj.optString("customIconDrawable").takeIf { it.isNotBlank() && it != "null" },
                isHidden = obj.optBoolean("isHidden", false),
                categoryTag = obj.optString("categoryTag").takeIf { it.isNotBlank() && it != "null" },
                usageCount = obj.optInt("usageCount", 0).coerceAtLeast(0),
                lastLaunchedAt = obj.optLong("lastLaunchedAt", 0L).coerceAtLeast(0L),
                badgesEnabled = obj.optBoolean("badgesEnabled", true)
            )
        }
        return list
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(raw: String?, default: T): T {
        if (raw.isNullOrBlank()) return default
        return runCatching { enumValueOf<T>(raw) }.getOrDefault(default)
    }

    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
        private const val APP_IDENTIFIER = "ALIUM"
    }
}
