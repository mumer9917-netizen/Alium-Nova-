package com.alium.launcher.domain.search

import com.alium.launcher.data.apps.InstalledApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SearchEngineTest {

    private val engine = SearchEngine()

    @Test
    fun `evaluateMath solves operator precedence and parentheses safely`() {
        val result = engine.evaluateMath("(12 + 8) * 3 - 4^2 / 2")
        assertNotNull(result)
        assertEquals("52", result!!.formattedValue)
    }

    @Test
    fun `evaluateMath returns null on division by zero or invalid syntax`() {
        assertNull(engine.evaluateMath("10 / 0"))
        assertNull(engine.evaluateMath("12 + * 4"))
        assertNull(engine.evaluateMath("just words"))
    }

    @Test
    fun `evaluateUnitConversion converts temperature length and data accurately`() {
        val temp = engine.evaluateUnitConversion("212 f to c")
        assertNotNull(temp)
        assertEquals("212 °F = 100 °C", temp!!.formattedResult)

        val data = engine.evaluateUnitConversion("2 gb in mb")
        assertNotNull(data)
        assertEquals("2 GB = 2,048 MB", data!!.formattedResult)
    }

    @Test
    fun `rankApps prioritizes exact and prefix matches`() {
        val apps = listOf(
            InstalledApp("a/b", "com.other", "Main", "My Camera Pro"),
            InstalledApp("c/d", "com.cam", "Main", "Camera"),
            InstalledApp("e/f", "com.tools", "Main", "CamScanner")
        )
        val ranked = engine.rankApps("cam", apps)
        assertEquals(listOf("Camera", "CamScanner", "My Camera Pro"), ranked.map { it.label })
    }
}
