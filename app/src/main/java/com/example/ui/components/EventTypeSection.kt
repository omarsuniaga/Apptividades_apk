package com.example.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.domain.model.Activity
import com.example.domain.model.ActivityType
import com.example.domain.model.GigCategory
import com.example.domain.rules.EventTypes
import com.example.domain.rules.NameNormalizer
import com.example.domain.rules.ShortcutAction
import com.example.domain.rules.ShortcutChoices
import com.example.domain.rules.ShortcutItem
import com.example.ui.theme.ApptividadesThemeDefaults

/**
 * The event type being chosen in the activity form. It lives outside the form function,
 * which is too large for the Kotlin compiler to analyze more local variables quickly.
 */
class EventTypeSelection(existing: Activity?) {

    private val initialLabel: String =
        existing?.let(EventTypes::label) ?: GigCategory.ACTIVIDAD_FIJA.label

    var label by mutableStateOf(initialLabel)
        private set
    var isCustomFixed by mutableStateOf(existing?.activityType == ActivityType.FIJO)
    var isTyping by mutableStateOf(false)
        private set

    /** Decides whether the activity is saved as fixed or occasional. */
    val category: GigCategory
        get() = EventTypes.categoryFor(label, isCustomFixed)

    fun choose(newLabel: String, isFixed: Boolean) {
        label = newLabel
        isCustomFixed = isFixed
        isTyping = false
    }

    fun startTyping() {
        if (!isTyping) {
            label = ""
            isCustomFixed = false
        }
        isTyping = true
    }

    fun type(text: String) {
        label = text.take(EventTypes.MAX_LENGTH)
    }

    fun labelToSave(): String {
        val clean = EventTypes.clean(label)
        return EventTypes.builtIn(clean)?.label ?: clean.ifEmpty { category.label }
    }

    /** A description that only repeated the old type name follows the new type. */
    fun descriptionToSave(description: String): String? = description.trim()
        .takeUnless { labelToSave() != initialLabel && it == initialLabel }
        ?.ifEmpty { null }
}

@Composable
fun EventTypeSection(
    selection: EventTypeSelection,
    choices: ShortcutChoices,
    knownActivities: List<Activity>,
    onAction: (ShortcutItem, ShortcutAction) -> Unit,
) {
    val colors = ApptividadesThemeDefaults.colors
    ShortcutPicker(
        choices = choices,
        selectedKey = if (selection.isTyping) null else NameNormalizer.normalizeKey(selection.label),
        isOtherOpen = selection.isTyping,
        typedName = if (selection.isTyping) selection.label else "",
        placeholder = stringResource(R.string.form_type_custom_hint),
        chipTagPrefix = "type_chip",
        inputTag = "form_type_custom_input",
        onSelect = { selection.choose(it.label, EventTypes.isFixed(it.label, knownActivities)) },
        onOpenOther = selection::startTyping,
        onType = selection::type,
        onAction = onAction,
    )
    if (selection.isTyping && EventTypes.builtIn(selection.label) == null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = selection.isCustomFixed,
                onCheckedChange = { selection.isCustomFixed = it },
                modifier = Modifier.testTag("form_type_is_fixed"),
            )
            Text(
                text = stringResource(R.string.form_type_is_fixed),
                style = MaterialTheme.typography.bodySmall,
                color = colors.ink,
            )
        }
    }
}
