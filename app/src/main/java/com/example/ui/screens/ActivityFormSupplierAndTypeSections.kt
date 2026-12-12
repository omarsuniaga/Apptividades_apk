package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.Activity
import com.example.domain.rules.NameNormalizer
import com.example.domain.rules.ShortcutAction
import com.example.domain.rules.ShortcutChoices
import com.example.domain.rules.ShortcutKind
import com.example.ui.components.EventTypeSection
import com.example.ui.components.EventTypeSelection
import com.example.ui.components.ShortcutPicker
import com.example.ui.theme.ApptividadesThemeDefaults

@Composable
internal fun ActivityFormSupplierSection(
    supplierChoices: ShortcutChoices,
    selectedSupplierName: String,
    customSupplierMode: Boolean,
    onSelectSupplier: (String) -> Unit,
    onOpenOther: () -> Unit,
    onType: (String) -> Unit,
    onShortcutAction: (ShortcutKind, String, ShortcutAction) -> Unit,
) {
    val colors = ApptividadesThemeDefaults.colors
    // Proveedor chips
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.form_supplier_label),
            style = MaterialTheme.typography.labelLarge,
            color = colors.muted,
        )
        ShortcutPicker(
            choices = supplierChoices,
            selectedKey = if (customSupplierMode) null else NameNormalizer.normalizeKey(selectedSupplierName),
            isOtherOpen = customSupplierMode || supplierChoices.visible.isEmpty(),
            typedName = if (customSupplierMode || supplierChoices.visible.isEmpty()) selectedSupplierName else "",
            placeholder = stringResource(R.string.form_supplier_custom_hint),
            chipTagPrefix = "supplier_chip",
            inputTag = "form_supplier_custom_input",
            onSelect = { onSelectSupplier(it.label) },
            onOpenOther = onOpenOther,
            onType = onType,
            onAction = { item, action -> onShortcutAction(ShortcutKind.SUPPLIER, item.key, action) },
        )
    }
}

@Composable
internal fun ActivityFormTypeSection(
    typeSelection: EventTypeSelection,
    typeChoices: ShortcutChoices,
    knownActivities: List<Activity>,
    onShortcutAction: (ShortcutKind, String, ShortcutAction) -> Unit,
) {
    val colors = ApptividadesThemeDefaults.colors
    // Tipo chips
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.form_type_label),
            style = MaterialTheme.typography.labelLarge,
            color = colors.muted,
        )
        EventTypeSection(
            selection = typeSelection,
            choices = typeChoices,
            knownActivities = knownActivities,
            onAction = { item, action -> onShortcutAction(ShortcutKind.EVENT_TYPE, item.key, action) },
        )
    }
}
