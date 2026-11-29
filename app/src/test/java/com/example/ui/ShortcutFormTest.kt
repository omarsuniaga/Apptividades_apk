package com.example.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import com.example.domain.model.ActivityDraft
import com.example.domain.model.ActivityType
import com.example.domain.model.Currency
import com.example.domain.rules.ShortcutAction
import com.example.domain.rules.ShortcutChoices
import com.example.domain.rules.ShortcutItem
import com.example.domain.rules.ShortcutKind
import com.example.ui.screens.ActivityFormScreen
import com.example.ui.theme.ApptividadesTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ShortcutFormTest {

    @get:Rule
    val rule = createComposeRule()

    private var saved: ActivityDraft? = null
    private val actions = mutableListOf<Triple<ShortcutKind, String, ShortcutAction>>()

    private fun show() {
        rule.setContent {
            ApptividadesTheme {
                ActivityFormScreen(
                    existingActivity = null,
                    initialDate = LocalDate.of(2026, 11, 28),
                    defaultCurrency = Currency.DOP,
                    frequentSuppliers = emptyList(),
                    venueSuggestions = emptyList(),
                    isMutating = false,
                    usualRateProvider = { _, _ -> null },
                    conflictChecker = { _, _, _, _, _ -> null },
                    onDismiss = {},
                    onSaveNew = { draft, _, _, onResult ->
                        saved = draft
                        onResult(Result.success(Unit))
                    },
                    onUpdateExisting = { _, _, _, _, _, _ -> },
                    onDeleteExisting = { _, _, _, _ -> },
                    supplierChoices = ShortcutChoices(
                        visible = listOf(ShortcutItem("fj", "FJ")),
                        others = listOf(ShortcutItem("nora", "Nora")),
                    ),
                    onShortcutAction = { kind, key, action -> actions += Triple(kind, key, action) },
                )
            }
        }
        rule.waitForIdle()
    }

    private fun fillRequiredFields() {
        rule.onNodeWithTag("form_venue_input").performScrollTo().performTextInput("Club Med")
        rule.onNodeWithTag("form_amount_input").performScrollTo().performTextInput("6000")
    }

    @Test
    fun `a new event type typed in Otro is saved with its fixed choice`() {
        show()
        fillRequiredFields()

        rule.onNodeWithTag("type_chip_other").performScrollTo().performClick()
        rule.onNodeWithTag("form_type_custom_input").performScrollTo().performTextInput("Serenata")
        rule.onNodeWithTag("form_type_is_fixed").performScrollTo().performClick()
        rule.onNodeWithTag("form_save_button").performClick()
        rule.waitForIdle()

        assertEquals("Serenata", saved?.typeLabel)
        assertEquals(ActivityType.FIJO, saved?.category?.activityType)
    }

    @Test
    fun `a supplier that is not shown can be reused from Otro`() {
        show()
        fillRequiredFields()

        rule.onNodeWithTag("supplier_chip_other").performScrollTo().performClick()
        rule.onNodeWithTag("supplier_chip_more_nora").performScrollTo().performClick()
        rule.onNodeWithTag("form_save_button").performClick()
        rule.waitForIdle()

        assertEquals("Nora", saved?.supplierName)
    }

    @Test
    fun `a long press offers to pin or remove the shortcut`() {
        show()

        rule.onNodeWithTag("supplier_chip_fj").performScrollTo().performTouchInput { longClick() }
        rule.onNodeWithTag("shortcut_menu_pin").performClick()
        rule.onNodeWithTag("supplier_chip_fj").performTouchInput { longClick() }
        rule.onNodeWithTag("shortcut_menu_remove").performClick()

        assertEquals(
            listOf(
                Triple(ShortcutKind.SUPPLIER, "fj", ShortcutAction.PIN),
                Triple(ShortcutKind.SUPPLIER, "fj", ShortcutAction.REMOVE),
            ),
            actions,
        )
    }
}
