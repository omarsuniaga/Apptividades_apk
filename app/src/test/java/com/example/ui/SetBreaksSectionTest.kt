package com.example.ui

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import com.example.domain.model.ActivityTimelineOverride
import com.example.ui.components.SetBreaksSection
import com.example.ui.theme.ApptividadesTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SetBreaksSectionTest {

    @get:Rule
    val rule = createComposeRule()

    private var latest: ActivityTimelineOverride? = null

    private fun show() {
        rule.setContent {
            ApptividadesTheme {
                var current by remember { mutableStateOf<ActivityTimelineOverride?>(null) }
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    SetBreaksSection(override = current, playingMinutes = 90) {
                        current = it
                        latest = it
                    }
                }
            }
        }
    }

    private fun tap(tag: String) = rule.onNodeWithTag(tag).performScrollTo().performClick()

    @Test
    fun `the switch adds two sets with 30 minutes and explains the total`() {
        show()
        rule.onNodeWithTag("set_breaks_summary").assertDoesNotExist()

        tap("set_breaks_switch")

        assertEquals(2, latest?.setCount)
        assertEquals(30, latest?.setBreakMinutes)
        rule.onNodeWithTag("set_breaks_summary")
            .assertTextContains("90 min de música en 2 sets + 30 min de intermedio = 120 min de actuación")
    }

    @Test
    fun `sets and break length can be changed and turned off`() {
        show()
        tap("set_breaks_switch")
        tap("set_breaks_sets_3")
        rule.onNodeWithTag("set_breaks_custom_input").performScrollTo().performTextReplacement("25")

        assertEquals(3, latest?.setCount)
        assertEquals(25, latest?.setBreakMinutes)

        tap("set_breaks_switch")

        assertNull(latest)
    }
}
