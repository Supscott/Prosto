package com.jestk.browser.engine.builder

import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.BuilderScript
import org.junit.Test

/** When a script counts as broken by a site change. */
class BuilderRepairTest {
    private val script =
        BuilderScript(id = "1", name = "n", summary = "s", origin = "https://a.example", paths = listOf("/*"), css = "p{}", selectors = listOf("p"))

    @Test
    fun `three bad loads in a row mark the script broken`() {
        var checked = script
        repeat(2) { checked = checked.checked(ok = false, url = "https://a.example/x") }
        assertThat(checked.isBroken).isFalse()
        checked = checked.checked(ok = false, url = "https://a.example/y")
        assertThat(checked.isBroken).isTrue()
        assertThat(checked.failedUrl).isEqualTo("https://a.example/y")
    }

    @Test
    fun `one good load forgets the failures`() {
        val checked = script.checked(false, "u").checked(false, "u").checked(true, "u").checked(false, "u")
        assertThat(checked.failCount).isEqualTo(1)
    }

    @Test
    fun `rolling back starts the count again`() {
        val broken = script.copy(previousCss = "a{}", failCount = 3, failedUrl = "u")
        assertThat(broken.rolledBack().isBroken).isFalse()
    }

    @Test
    fun `rolling back takes its request back too`() {
        val changed = script.copy(previousCss = "a{}", changes = listOf("bigger", "bold"), previousChanges = listOf("bigger"))
        assertThat(changed.rolledBack().changes).containsExactly("bigger")
        assertThat(changed.rolledBack().rolledBack().changes).containsExactly("bigger", "bold").inOrder()
    }
}
