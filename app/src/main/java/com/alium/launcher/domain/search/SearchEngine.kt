package com.alium.launcher.domain.search

import com.alium.launcher.data.apps.InstalledApp
import java.text.DecimalFormat
import kotlin.math.pow

data class MathEvalResult(
    val expression: String,
    val formattedValue: String,
    val rawValue: Double
)

data class UnitConversionResult(
    val query: String,
    val formattedResult: String
)

class SearchEngine {

    private val numberFormat = DecimalFormat("#,##0.######")

    fun rankApps(query: String, apps: List<InstalledApp>, limit: Int = 12): List<InstalledApp> {
        val clean = query.trim().lowercase()
        if (clean.isBlank()) return emptyList()

        return apps.mapNotNull { app ->
            val labelLower = app.label.lowercase()
            val pkgLower = app.packageName.lowercase()
            val score = when {
                labelLower == clean -> 100
                labelLower.startsWith(clean) -> 80
                labelLower.split(' ', '-', '_').any { it.startsWith(clean) } -> 60
                labelLower.contains(clean) -> 40
                pkgLower.contains(clean) -> 20
                else -> 0
            }
            if (score > 0) app to score else null
        }
            .sortedWith(compareByDescending<Pair<InstalledApp, Int>> { it.second }.thenBy { it.first.label.lowercase() })
            .take(limit)
            .map { it.first }
    }

    fun evaluateMath(input: String): MathEvalResult? {
        val clean = input.trim().replace("×", "*").replace("÷", "/").replace(",", "")
        if (clean.isBlank()) return null
        if (!clean.any { it in "+-*/^%()" }) return null
        if (!clean.all { it.isDigit() || it in ".+-*/^%() " }) return null

        val value = runCatching { MathParser(clean).parseExpression() }.getOrNull() ?: return null
        if (value.isNaN() || value.isInfinite()) return null

        return MathEvalResult(
            expression = clean,
            formattedValue = formatDouble(value),
            rawValue = value
        )
    }

    fun evaluateUnitConversion(input: String): UnitConversionResult? {
        val clean = input.trim().lowercase()
        val match = UNIT_REGEX.matchEntire(clean) ?: return null
        val amount = match.groupValues[1].toDoubleOrNull() ?: return null
        val fromUnit = normalizeUnit(match.groupValues[2]) ?: return null
        val toUnit = normalizeUnit(match.groupValues[3]) ?: return null
        if (fromUnit == toUnit) return null

        val converted = convertUnits(amount, fromUnit, toUnit) ?: return null
        return UnitConversionResult(
            query = input.trim(),
            formattedResult = "${formatDouble(amount)} ${fromUnit.display} = ${formatDouble(converted)} ${toUnit.display}"
        )
    }

    private fun formatDouble(value: Double): String {
        val cleanValue = if (kotlin.math.abs(value) < 1e-12) 0.0 else value
        return numberFormat.format(cleanValue)
    }

    private enum class UnitCategory { LENGTH, MASS, TEMP, DATA, TIME }

    private data class UnitSpec(
        val key: String,
        val display: String,
        val category: UnitCategory,
        val toBaseFactor: Double
    )

    private fun convertUnits(value: Double, from: UnitSpec, to: UnitSpec): Double? {
        if (from.category != to.category) return null
        if (from.category == UnitCategory.TEMP) {
            val celsius = when (from.key) {
                "c" -> value
                "f" -> (value - 32.0) * 5.0 / 9.0
                "k" -> value - 273.15
                else -> return null
            }
            return when (to.key) {
                "c" -> celsius
                "f" -> (celsius * 9.0 / 5.0) + 32.0
                "k" -> celsius + 273.15
                else -> null
            }
        }
        val base = value * from.toBaseFactor
        return base / to.toBaseFactor
    }

    private fun normalizeUnit(token: String): UnitSpec? = UNIT_MAP[token.lowercase()]

    private class MathParser(private val input: String) {
        private var pos = -1
        private var ch = 0

        private fun nextChar() {
            pos++
            ch = if (pos < input.length) input[pos].code else -1
        }

        private fun eat(charToEat: Int): Boolean {
            while (ch == ' '.code) nextChar()
            if (ch == charToEat) {
                nextChar()
                return true
            }
            return false
        }

        fun parseExpression(): Double {
            nextChar()
            val x = parseAddSub()
            while (ch == ' '.code) nextChar()
            if (pos < input.length) error("Unexpected char: ${ch.toChar()}")
            return x
        }

        private fun parseAddSub(): Double {
            var x = parseMulDiv()
            while (true) {
                x = when {
                    eat('+'.code) -> x + parseMulDiv()
                    eat('-'.code) -> x - parseMulDiv()
                    else -> return x
                }
            }
        }

        private fun parseMulDiv(): Double {
            var x = parsePower()
            while (true) {
                when {
                    eat('*'.code) -> x *= parsePower()
                    eat('/'.code) -> {
                        val divisor = parsePower()
                        if (divisor == 0.0) error("Division by zero")
                        x /= divisor
                    }
                    eat('%'.code) -> {
                        val divisor = parsePower()
                        if (divisor == 0.0) error("Modulo by zero")
                        x %= divisor
                    }
                    else -> return x
                }
            }
        }

        private fun parsePower(): Double {
            var x = parseFactor()
            if (eat('^'.code)) {
                x = x.pow(parsePower())
            }
            return x
        }

        private fun parseFactor(): Double {
            if (eat('+'.code)) return parseFactor()
            if (eat('-'.code)) return -parseFactor()

            val startPos = pos
            val x: Double
            if (eat('('.code)) {
                x = parseAddSub()
                if (!eat(')'.code)) error("Missing closing parenthesis")
            } else if ((ch in '0'.code..'9'.code) || ch == '.'.code) {
                while ((ch in '0'.code..'9'.code) || ch == '.'.code) nextChar()
                x = input.substring(startPos, pos).toDouble()
            } else {
                error("Unexpected token")
            }
            return x
        }
    }

    companion object {
        private val UNIT_REGEX = Regex("""^([+-]?\d+(?:\.\d+)?)\s*([a-zA-Z]+)\s+(?:to|in|as)\s+([a-zA-Z]+)$""")

        private val UNIT_MAP: Map<String, UnitSpec> = buildMap {
            fun add(aliases: List<String>, spec: UnitSpec) {
                aliases.forEach { put(it, spec) }
            }
            add(listOf("mm", "millimeter", "millimeters"), UnitSpec("mm", "mm", UnitCategory.LENGTH, 0.001))
            add(listOf("cm", "centimeter", "centimeters"), UnitSpec("cm", "cm", UnitCategory.LENGTH, 0.01))
            add(listOf("m", "meter", "meters"), UnitSpec("m", "m", UnitCategory.LENGTH, 1.0))
            add(listOf("km", "kilometer", "kilometers"), UnitSpec("km", "km", UnitCategory.LENGTH, 1000.0))
            add(listOf("in", "inch", "inches"), UnitSpec("in", "in", UnitCategory.LENGTH, 0.0254))
            add(listOf("ft", "foot", "feet"), UnitSpec("ft", "ft", UnitCategory.LENGTH, 0.3048))
            add(listOf("yd", "yard", "yards"), UnitSpec("yd", "yd", UnitCategory.LENGTH, 0.9144))
            add(listOf("mi", "mile", "miles"), UnitSpec("mi", "mi", UnitCategory.LENGTH, 1609.344))

            add(listOf("mg", "milligram", "milligrams"), UnitSpec("mg", "mg", UnitCategory.MASS, 0.001))
            add(listOf("g", "gram", "grams"), UnitSpec("g", "g", UnitCategory.MASS, 1.0))
            add(listOf("kg", "kilogram", "kilograms"), UnitSpec("kg", "kg", UnitCategory.MASS, 1000.0))
            add(listOf("oz", "ounce", "ounces"), UnitSpec("oz", "oz", UnitCategory.MASS, 28.349523125))
            add(listOf("lb", "lbs", "pound", "pounds"), UnitSpec("lb", "lb", UnitCategory.MASS, 453.59237))

            add(listOf("c", "celsius"), UnitSpec("c", "°C", UnitCategory.TEMP, 1.0))
            add(listOf("f", "fahrenheit"), UnitSpec("f", "°F", UnitCategory.TEMP, 1.0))
            add(listOf("k", "kelvin"), UnitSpec("k", "K", UnitCategory.TEMP, 1.0))

            add(listOf("b", "byte", "bytes"), UnitSpec("b", "B", UnitCategory.DATA, 1.0))
            add(listOf("kb", "kilobyte", "kilobytes"), UnitSpec("kb", "KB", UnitCategory.DATA, 1024.0))
            add(listOf("mb", "megabyte", "megabytes"), UnitSpec("mb", "MB", UnitCategory.DATA, 1024.0 * 1024.0))
            add(listOf("gb", "gigabyte", "gigabytes"), UnitSpec("gb", "GB", UnitCategory.DATA, 1024.0 * 1024.0 * 1024.0))
            add(listOf("tb", "terabyte", "terabytes"), UnitSpec("tb", "TB", UnitCategory.DATA, 1024.0 * 1024.0 * 1024.0 * 1024.0))

            add(listOf("s", "sec", "second", "seconds"), UnitSpec("s", "s", UnitCategory.TIME, 1.0))
            add(listOf("min", "mins", "minute", "minutes"), UnitSpec("min", "min", UnitCategory.TIME, 60.0))
            add(listOf("h", "hr", "hrs", "hour", "hours"), UnitSpec("h", "h", UnitCategory.TIME, 3600.0))
            add(listOf("d", "day", "days"), UnitSpec("d", "days", UnitCategory.TIME, 86400.0))
        }
    }
}
