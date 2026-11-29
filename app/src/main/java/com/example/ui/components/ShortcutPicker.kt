package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.rules.NameNormalizer
import com.example.domain.rules.ShortcutAction
import com.example.domain.rules.ShortcutChoices
import com.example.domain.rules.ShortcutItem
import com.example.ui.theme.ApptividadesThemeDefaults

private const val MAX_SUGGESTIONS = 8

/**
 * Shortcut chips plus "+ Otro", which searches the ones not shown or takes a new name.
 * A long press pins a shortcut or removes it from this list.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShortcutPicker(
    choices: ShortcutChoices,
    selectedKey: String?,
    isOtherOpen: Boolean,
    typedName: String,
    placeholder: String,
    chipTagPrefix: String,
    inputTag: String,
    onSelect: (ShortcutItem) -> Unit,
    onOpenOther: () -> Unit,
    onType: (String) -> Unit,
    onAction: (ShortcutItem, ShortcutAction) -> Unit,
) {
    val colors = ApptividadesThemeDefaults.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            choices.visible.forEach { item ->
                ShortcutChip(
                    item = item,
                    selected = item.key == selectedKey,
                    testTag = "${chipTagPrefix}_${item.key}",
                    onSelect = { onSelect(item) },
                    onAction = { onAction(item, it) },
                )
            }
            ShortcutSurface(
                selected = isOtherOpen,
                modifier = Modifier.testTag("${chipTagPrefix}_other"),
                onClick = onOpenOther,
                onLongClick = null,
            ) { Text(stringResource(R.string.form_supplier_other), style = MaterialTheme.typography.labelLarge, color = it) }
        }

        if (isOtherOpen) {
            OutlinedTextField(
                value = typedName,
                onValueChange = onType,
                placeholder = { Text(placeholder) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(inputTag),
            )
            val query = NameNormalizer.normalizeKey(typedName)
            val matches = choices.others
                .filter { query.isEmpty() || it.key.contains(query) }
                .take(MAX_SUGGESTIONS)
            if (matches.isNotEmpty()) {
                Text(stringResource(R.string.shortcut_others), style = MaterialTheme.typography.labelSmall, color = colors.muted)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    matches.forEach { item ->
                        ShortcutChip(
                            item = item,
                            selected = false,
                            testTag = "${chipTagPrefix}_more_${item.key}",
                            onSelect = { onSelect(item) },
                            onAction = { onAction(item, it) },
                        )
                    }
                }
            }
        }
        Text(stringResource(R.string.shortcut_help), style = MaterialTheme.typography.labelSmall, color = colors.muted)
    }
}

@Composable
private fun ShortcutChip(
    item: ShortcutItem,
    selected: Boolean,
    testTag: String,
    onSelect: () -> Unit,
    onAction: (ShortcutAction) -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Box {
        ShortcutSurface(
            selected = selected,
            modifier = Modifier.testTag(testTag),
            onClick = onSelect,
            onLongClick = { menuOpen = true },
        ) { contentColor ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                if (item.isPinned) {
                    Icon(
                        Icons.Filled.PushPin,
                        contentDescription = stringResource(R.string.shortcut_pinned_cd),
                        tint = contentColor,
                        modifier = Modifier.size(14.dp),
                    )
                }
                Text(item.label, style = MaterialTheme.typography.labelLarge, color = contentColor)
            }
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = {
                    Text(stringResource(if (item.isPinned) R.string.shortcut_unpin else R.string.shortcut_pin))
                },
                onClick = {
                    menuOpen = false
                    onAction(if (item.isPinned) ShortcutAction.UNPIN else ShortcutAction.PIN)
                },
                modifier = Modifier.testTag("shortcut_menu_pin"),
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.shortcut_remove)) },
                onClick = {
                    menuOpen = false
                    onAction(ShortcutAction.REMOVE)
                },
                modifier = Modifier.testTag("shortcut_menu_remove"),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ShortcutSurface(
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    content: @Composable (androidx.compose.ui.graphics.Color) -> Unit,
) {
    val colors = ApptividadesThemeDefaults.colors
    val shape = RoundedCornerShape(999.dp)
    Surface(
        shape = shape,
        color = if (selected) colors.ink else colors.surface,
        border = BorderStroke(1.dp, if (selected) colors.ink else colors.line),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .clip(shape)
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .height(44.dp)
                .padding(horizontal = 16.dp),
        ) { content(if (selected) colors.surface else colors.ink) }
    }
}
