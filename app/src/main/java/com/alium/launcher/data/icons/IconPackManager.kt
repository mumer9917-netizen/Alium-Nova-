package com.alium.launcher.data.icons

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.createBitmap
import com.alium.launcher.data.settings.IconShape
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.InputStream
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

data class IconPackInfo(
    val packageName: String,
    val label: String
)

data class IconPackDrawableEntry(
    val drawableName: String,
    val category: String
)

class IconPackManager(private val context: Context) {

    private data class ParsedPack(
        val componentMap: Map<String, String>,
        val packageMap: Map<String, String>,
        val drawableEntries: List<IconPackDrawableEntry>,
        val resources: Resources
    )

    private val parsedCache = ConcurrentHashMap<String, ParsedPack>()

    fun queryInstalledIconPacks(): List<IconPackInfo> {
        val pm = context.packageManager
        val found = linkedMapOf<String, IconPackInfo>()
        for (action in ICON_PACK_ACTIONS) {
            val intent = Intent(action)
            val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, 0)
            }
            for (info in resolved) {
                val pkg = info.activityInfo?.packageName ?: continue
                if (pkg == context.packageName || found.containsKey(pkg)) continue
                val label = info.loadLabel(pm).toString().ifBlank { pkg }
                found[pkg] = IconPackInfo(packageName = pkg, label = label)
            }
        }
        return found.values.sortedBy { it.label.lowercase() }
    }

    fun getPackDrawableEntries(packPackage: String, limit: Int = 240): List<IconPackDrawableEntry> {
        val parsed = getOrParsePack(packPackage) ?: return emptyList()
        return if (parsed.drawableEntries.isNotEmpty()) {
            parsed.drawableEntries.take(limit)
        } else {
            parsed.componentMap.values
                .distinct()
                .take(limit)
                .map { IconPackDrawableEntry(drawableName = it, category = "All") }
        }
    }

    fun loadPackIconForComponent(packPackage: String, componentNameString: String): Drawable? {
        val parsed = getOrParsePack(packPackage) ?: return null
        val comp = ComponentName.unflattenFromString(componentNameString)
        val fullKey = comp?.let { "ComponentInfo{${it.packageName}/${it.className}}" }
        val shortKey = comp?.let { "${it.packageName}/${it.className}" }
        val drawableName = parsed.componentMap[fullKey]
            ?: parsed.componentMap[shortKey]
            ?: comp?.let { parsed.packageMap[it.packageName] }
            ?: return null
        return loadPackNamedDrawable(packPackage, drawableName)
    }

    fun loadPackNamedDrawable(packPackage: String, drawableName: String): Drawable? {
        val parsed = getOrParsePack(packPackage) ?: return null
        val cleanName = drawableName.trim()
        if (cleanName.isBlank()) return null
        val resId = parsed.resources.getIdentifier(cleanName, "drawable", packPackage)
        if (resId == 0) return null
        return runCatching {
            ResourcesCompat.getDrawable(parsed.resources, resId, null)
        }.getOrNull()
    }

    fun loadCustomUriBitmap(uriString: String, maxPx: Int): Bitmap? {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return null
        val resolver = context.contentResolver
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

            var sampleSize = 1
            while (
                (bounds.outWidth / sampleSize) > maxPx * 2 ||
                (bounds.outHeight / sampleSize) > maxPx * 2
            ) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@runCatching null

            scaleBitmapToFit(decoded, maxPx)
        }.getOrNull()
    }

    fun drawableToBoundedBitmap(drawable: Drawable, maxPx: Int): Bitmap {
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

    fun styleIconBitmap(
        source: Bitmap,
        shape: IconShape,
        monochrome: Boolean,
        accentArgb: Int
    ): Bitmap {
        val size = maxOf(source.width, source.height).coerceIn(64, 192)
        val output = createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)

        val rect = RectF(0f, 0f, size.toFloat(), size.toFloat())
        val path = buildShapePath(shape, rect)

        val layerSave = canvas.saveLayer(rect, null)
        val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawPath(path, maskPaint)

        val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
            if (monochrome) {
                val matrix = ColorMatrix().apply { setSaturation(0f) }
                colorFilter = ColorMatrixColorFilter(matrix)
            }
        }

        val scale = minOf(size.toFloat() / source.width, size.toFloat() / source.height)
        val drawW = source.width * scale
        val drawH = source.height * scale
        val left = (size - drawW) / 2f
        val top = (size - drawH) / 2f
        val dst = RectF(left, top, left + drawW, top + drawH)
        canvas.drawBitmap(source, null, dst, iconPaint)

        if (monochrome) {
            val tintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                xfermode = PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)
                colorFilter = PorterDuffColorFilter(accentArgb, PorterDuff.Mode.SRC_IN)
                alpha = 90
            }
            canvas.drawRect(rect, tintPaint)
        }

        canvas.restoreToCount(layerSave)
        return output
    }

    fun invalidateCache() {
        parsedCache.clear()
    }

    private fun getOrParsePack(packPackage: String): ParsedPack? {
        parsedCache[packPackage]?.let { return it }
        val resources = runCatching {
            context.packageManager.getResourcesForApplication(packPackage)
        }.getOrNull() ?: return null

        val componentMap = mutableMapOf<String, String>()
        val packageMap = mutableMapOf<String, String>()
        parseAppFilter(resources, packPackage, componentMap, packageMap)

        val drawableEntries = parseDrawableXml(resources, packPackage)
        val parsed = ParsedPack(
            componentMap = componentMap,
            packageMap = packageMap,
            drawableEntries = drawableEntries,
            resources = resources
        )
        parsedCache[packPackage] = parsed
        return parsed
    }

    private fun parseAppFilter(
        resources: Resources,
        packPackage: String,
        componentMap: MutableMap<String, String>,
        packageMap: MutableMap<String, String>
    ) {
        val xmlResId = resources.getIdentifier("appfilter", "xml", packPackage)
        if (xmlResId != 0) {
            runCatching {
                resources.getXml(xmlResId).use { parser ->
                    readAppFilterParser(parser, componentMap, packageMap)
                }
            }
            if (componentMap.isNotEmpty()) return
        }

        runCatching {
            resources.assets.open("appfilter.xml").use { stream ->
                readAppFilterStream(stream, componentMap, packageMap)
            }
        }
    }

    private fun readAppFilterStream(
        stream: InputStream,
        componentMap: MutableMap<String, String>,
        packageMap: MutableMap<String, String>
    ) {
        val factory = XmlPullParserFactory.newInstance()
        val parser = factory.newPullParser()
        parser.setInput(stream, "UTF-8")
        readAppFilterParser(parser, componentMap, packageMap)
    }

    private fun readAppFilterParser(
        parser: XmlPullParser,
        componentMap: MutableMap<String, String>,
        packageMap: MutableMap<String, String>
    ) {
        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            if (eventType == XmlPullParser.START_TAG && parser.name == "item") {
                val componentAttr = parser.getAttributeValue(null, "component")
                val drawableAttr = parser.getAttributeValue(null, "drawable")
                if (!componentAttr.isNullOrBlank() && !drawableAttr.isNullOrBlank()) {
                    componentMap[componentAttr] = drawableAttr
                    val inside = componentAttr
                        .removePrefix("ComponentInfo{")
                        .removeSuffix("}")
                    componentMap[inside] = drawableAttr
                    val pkg = inside.substringBefore('/')
                    if (pkg.isNotBlank() && !packageMap.containsKey(pkg)) {
                        packageMap[pkg] = drawableAttr
                    }
                }
            }
            eventType = parser.next()
        }
    }

    private fun parseDrawableXml(resources: Resources, packPackage: String): List<IconPackDrawableEntry> {
        val entries = mutableListOf<IconPackDrawableEntry>()
        val xmlResId = resources.getIdentifier("drawable", "xml", packPackage)
        if (xmlResId != 0) {
            runCatching {
                resources.getXml(xmlResId).use { parser ->
                    readDrawableParser(parser, entries)
                }
            }
            if (entries.isNotEmpty()) return entries
        }

        runCatching {
            resources.assets.open("drawable.xml").use { stream ->
                val factory = XmlPullParserFactory.newInstance()
                val parser = factory.newPullParser()
                parser.setInput(stream, "UTF-8")
                readDrawableParser(parser, entries)
            }
        }
        return entries
    }

    private fun readDrawableParser(
        parser: XmlPullParser,
        entries: MutableList<IconPackDrawableEntry>
    ) {
        var currentCategory = "General"
        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            if (eventType == XmlPullParser.START_TAG) {
                when (parser.name) {
                    "category" -> {
                        currentCategory = parser.getAttributeValue(null, "title")
                            ?.takeIf { it.isNotBlank() } ?: currentCategory
                    }
                    "item" -> {
                        val drawableName = parser.getAttributeValue(null, "drawable")
                        if (!drawableName.isNullOrBlank()) {
                            entries += IconPackDrawableEntry(
                                drawableName = drawableName,
                                category = currentCategory
                            )
                        }
                    }
                }
            }
            eventType = parser.next()
        }
    }

    private fun scaleBitmapToFit(src: Bitmap, maxPx: Int): Bitmap {
        val scale = minOf(1f, maxPx.toFloat() / maxOf(src.width, src.height).toFloat())
        if (scale >= 1f && src.config != Bitmap.Config.HARDWARE) return src
        val width = (src.width * scale).roundToInt().coerceIn(1, maxPx)
        val height = (src.height * scale).roundToInt().coerceIn(1, maxPx)
        return Bitmap.createScaledBitmap(src, width, height, true)
    }

    private fun buildShapePath(shape: IconShape, rect: RectF): Path {
        val path = Path()
        val w = rect.width()
        val h = rect.height()
        when (shape) {
            IconShape.CIRCLE -> {
                path.addOval(rect, Path.Direction.CW)
            }
            IconShape.ROUNDED_SQUARE -> {
                val r = minOf(w, h) * 0.22f
                path.addRoundRect(rect, r, r, Path.Direction.CW)
            }
            IconShape.SQUIRCLE -> {
                val r = minOf(w, h) * 0.30f
                path.addRoundRect(rect, r, r, Path.Direction.CW)
            }
            IconShape.TEARDROP -> {
                val r = minOf(w, h) * 0.48f
                val sharp = minOf(w, h) * 0.14f
                val radii = floatArrayOf(r, r, r, r, sharp, sharp, r, r)
                path.addRoundRect(rect, radii, Path.Direction.CW)
            }
        }
        return path
    }

    companion object {
        private val ICON_PACK_ACTIONS = listOf(
            "com.novalauncher.THEME",
            "org.adw.launcher.THEMES",
            "com.anddoes.launcher.THEME",
            "com.gau.go.launcherex.theme",
            "com.teslacoilsw.launcher.THEME"
        )
    }
}
