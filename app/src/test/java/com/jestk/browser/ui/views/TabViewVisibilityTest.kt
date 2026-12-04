package com.jestk.browser.ui.views

import android.view.View
import android.widget.FrameLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TabViewVisibilityTest {

    private val context = RuntimeEnvironment.getApplication()
    private val container = FrameLayout(context)
    private val tabs = List(3) { View(context) }
    private val paused = mutableListOf<View>()
    private val resumed = mutableListOf<View>()

    init {
        tabs.forEachIndexed { index, view ->
            view.visibility = if (index == 0) View.VISIBLE else View.GONE
            container.addView(view)
        }
    }

    private fun show(number: Int, isHome: Boolean = false) {
        paused.clear()
        resumed.clear()
        showOnlyTabView(container, tabs[number - 1], isHome, { paused += it }, { resumed += it })
    }

    private fun assertShown(number: Int, previous: Int, visibility: Int = View.VISIBLE) {
        val target = tabs[number - 1]
        tabs.forEachIndexed { index, view ->
            val expected = if (view === target) visibility else View.GONE
            assertEquals("tab ${index + 1} after showing $number", expected, view.visibility)
        }
        assertSame("tab $number on top", target, container.getChildAt(container.childCount - 1))
        assertEquals("paused after showing $number", listOf(tabs[previous - 1]), paused)
        assertEquals("resumed after showing $number", listOf(target), resumed)
    }

    @Test
    fun `only the shown tab stays visible when switching back and forth`() {
        var previous = 1
        for (number in listOf(2, 3, 2, 3, 1)) {
            show(number)
            assertShown(number, previous)
            previous = number
        }
    }

    @Test
    fun `showing the shown tab again neither pauses nor resumes`() {
        show(2)
        show(2)

        assertEquals(emptyList<View>(), paused)
        assertEquals(emptyList<View>(), resumed)
    }

    @Test
    fun `on Home the target is invisible and the others are gone`() {
        show(2)
        show(1, isHome = true)
        assertShown(1, previous = 2, visibility = View.INVISIBLE)

        show(1)
        assertEquals(View.VISIBLE, tabs[0].visibility)
        assertEquals(emptyList<View>(), paused)
        assertEquals(emptyList<View>(), resumed)
    }
}
