package com.alium.launcher.data.widgets

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import androidx.compose.runtime.Immutable
import kotlin.math.ceil

@Immutable
data class WidgetProviderItem(
    val provider: ComponentName,
    val packageName: String,
    val appLabel: String,
    val widgetLabel: String,
    val minWidthDp: Int,
    val minHeightDp: Int,
    val targetCellWidth: Int,
    val targetCellHeight: Int,
    val resizeMode: Int,
    val canReconfigure: Boolean,
    val info: AppWidgetProviderInfo
)

class AliumWidgetHostManager(private val context: Context) {

    private val appWidgetManager: AppWidgetManager? = runCatching {
        AppWidgetManager.getInstance(context)
    }.getOrNull()

    private val appWidgetHost: AppWidgetHost = AppWidgetHost(context, HOST_ID)

    @Volatile
    private var isListening = false

    fun startListening() {
        if (!isListening) {
            runCatching {
                appWidgetHost.startListening()
                isListening = true
            }
        }
    }

    fun stopListening() {
        if (isListening) {
            runCatching {
                appWidgetHost.stopListening()
            }
            isListening = false
        }
    }

    fun allocateAppWidgetId(): Int {
        return appWidgetHost.allocateAppWidgetId()
    }

    fun deleteAppWidgetId(appWidgetId: Int) {
        if (appWidgetId <= 0) return
        runCatching {
            appWidgetHost.deleteAppWidgetId(appWidgetId)
        }
    }

    fun getInstalledWidgetProviders(): List<WidgetProviderItem> {
        val manager = appWidgetManager ?: return emptyList()
        val pm = context.packageManager
        val providers = runCatching { manager.installedProviders }.getOrNull().orEmpty()
        return providers.mapNotNull { info ->
            val provider = info.provider ?: return@mapNotNull null
            val appLabel = runCatching {
                val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getApplicationInfo(
                        provider.packageName,
                        PackageManager.ApplicationInfoFlags.of(0L)
                    )
                } else {
                    @Suppress("DEPRECATION")
                    pm.getApplicationInfo(provider.packageName, 0)
                }
                pm.getApplicationLabel(appInfo).toString()
            }.getOrDefault(provider.packageName)

            val widgetLabel = info.loadLabel(pm).orEmpty().ifBlank { provider.shortClassName }
            val cellW = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && info.targetCellWidth > 0) {
                info.targetCellWidth
            } else {
                ceil((info.minWidth + 30f) / 70f).toInt().coerceIn(1, 4)
            }
            val cellH = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && info.targetCellHeight > 0) {
                info.targetCellHeight
            } else {
                ceil((info.minHeight + 30f) / 70f).toInt().coerceIn(1, 4)
            }

            WidgetProviderItem(
                provider = provider,
                packageName = provider.packageName,
                appLabel = appLabel,
                widgetLabel = widgetLabel,
                minWidthDp = info.minWidth,
                minHeightDp = info.minHeight,
                targetCellWidth = cellW,
                targetCellHeight = cellH,
                resizeMode = info.resizeMode,
                canReconfigure = info.configure != null,
                info = info
            )
        }.sortedWith(compareBy({ it.appLabel.lowercase() }, { it.widgetLabel.lowercase() }))
    }

    fun loadWidgetPreviewDrawable(info: AppWidgetProviderInfo): Drawable? {
        val densityDpi = context.resources.displayMetrics.densityDpi
        return runCatching {
            info.loadPreviewImage(context, densityDpi) ?: info.loadIcon(context, densityDpi)
        }.getOrNull()
    }

    fun bindWidgetIfAllowed(appWidgetId: Int, provider: ComponentName): Boolean {
        val manager = appWidgetManager ?: return false
        return runCatching {
            manager.bindAppWidgetIdIfAllowed(appWidgetId, provider)
        }.getOrDefault(false)
    }

    fun createBindWidgetIntent(appWidgetId: Int, provider: ComponentName): Intent {
        return Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider)
        }
    }

    fun getAppWidgetInfo(appWidgetId: Int): AppWidgetProviderInfo? {
        if (appWidgetId <= 0) return null
        return runCatching {
            appWidgetManager?.getAppWidgetInfo(appWidgetId)
        }.getOrNull()
    }

    fun createConfigureIntent(info: AppWidgetProviderInfo, appWidgetId: Int): Intent? {
        val configure = info.configure ?: return null
        return Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).apply {
            component = configure
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        }
    }

    fun createHostView(hostContext: Context, appWidgetId: Int): AppWidgetHostView? {
        val info = getAppWidgetInfo(appWidgetId) ?: return null
        return runCatching {
            appWidgetHost.createView(hostContext, appWidgetId, info)
        }.getOrNull()
    }

    fun updateWidgetSize(view: AppWidgetHostView, widthDp: Int, heightDp: Int) {
        val w = widthDp.coerceAtLeast(48)
        val h = heightDp.coerceAtLeast(48)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                view.updateAppWidgetSize(Bundle(), listOf(SizeF(w.toFloat(), h.toFloat())))
            } else {
                @Suppress("DEPRECATION")
                view.updateAppWidgetSize(Bundle(), w, h, w, h)
            }
        }
    }

    fun computeInitialSpan(
        info: AppWidgetProviderInfo,
        maxCols: Int,
        maxRows: Int
    ): Pair<Int, Int> {
        val rawCols = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && info.targetCellWidth > 0) {
            info.targetCellWidth
        } else {
            ceil((info.minWidth + 30f) / 70f).toInt()
        }
        val rawRows = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && info.targetCellHeight > 0) {
            info.targetCellHeight
        } else {
            ceil((info.minHeight + 30f) / 70f).toInt()
        }
        return rawCols.coerceIn(1, maxCols) to rawRows.coerceIn(1, maxRows)
    }

    companion object {
        const val HOST_ID = 0x414C4955
    }
}
