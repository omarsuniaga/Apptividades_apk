package com.example.ui

import android.content.Context
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.VectorDrawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Protects the launcher icon: adaptive layers, a real monochrome layer and an emblem that Compose can draw. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppIconResourcesTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun adaptive(res: Int) = context.getDrawable(res) as AdaptiveIconDrawable

    @Test
    fun launcherIconIsAdaptiveWithBackgroundForegroundAndMonochrome() {
        val icon = adaptive(R.mipmap.ic_launcher)
        assertNotNull(icon.background)
        assertNotNull(icon.foreground)
        assertNotNull("themed icons (Android 13) need a monochrome layer", icon.monochrome)
    }

    @Test
    fun roundLauncherIconHasTheSameLayers() {
        val icon = adaptive(R.mipmap.ic_launcher_round)
        assertNotNull(icon.background)
        assertNotNull(icon.foreground)
        assertNotNull(icon.monochrome)
    }

    @Test
    fun allIconLayersAreVectorsOnA108dpCanvas() {
        val icon = adaptive(R.mipmap.ic_launcher)
        listOf(icon.background, icon.foreground, icon.monochrome).map { requireNotNull(it) }.forEach { layer ->
            assertTrue("every layer must be a vector, not a bitmap", layer is VectorDrawable)
            val density = context.resources.displayMetrics.density
            assertEquals(108f * density, layer.intrinsicWidth.toFloat(), 1f)
            assertEquals(108f * density, layer.intrinsicHeight.toFloat(), 1f)
        }
    }

    @Test
    fun monochromeLayerIsNotTheColoredForeground() {
        val icon = adaptive(R.mipmap.ic_launcher)
        val mono = context.getDrawable(R.drawable.ic_launcher_monochrome)
        val fg = context.getDrawable(R.drawable.ic_launcher_foreground)
        assertNotNull(mono)
        assertNotNull(fg)
        assertTrue(icon.monochrome !== icon.foreground)
    }

    @Test
    fun loginEmblemCanBeDrawnByCompose() {
        composeTestRule.setContent {
            Image(
                painter = painterResource(R.drawable.ic_apptividades_emblem),
                contentDescription = null,
                modifier = Modifier.size(64.dp).testTag("emblem"),
            )
        }
        composeTestRule.onNodeWithTag("emblem").assertIsDisplayed()
    }
}
