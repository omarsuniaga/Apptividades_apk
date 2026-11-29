package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.UtilityIconTile
import com.example.ui.theme.ApptividadesThemeDefaults

@Composable
internal fun ActivityFormTopBar(
    isEditing: Boolean,
    onDismiss: () -> Unit,
    onDeleteClick: () -> Unit,
) {
    val colors = ApptividadesThemeDefaults.colors
    // Top header bar
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        UtilityIconTile(
            icon = Icons.Outlined.Close,
            contentDescription = stringResource(R.string.nav_close),
            onClick = onDismiss,
            testTag = "form_close_button",
            borderColor = colors.line,
            backgroundColor = colors.surface,
            tint = colors.ink,
        )
        Text(
            text = stringResource(
                if (isEditing) R.string.form_edit_title else R.string.form_new_title
            ),
            style = MaterialTheme.typography.headlineMedium,
            color = colors.ink,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (isEditing) {
            UtilityIconTile(
                icon = Icons.Outlined.DeleteOutline,
                contentDescription = stringResource(R.string.form_delete_button),
                onClick = onDeleteClick,
                testTag = "form_delete_button",
                borderColor = colors.dangerBorder,
                backgroundColor = colors.dangerBg,
                tint = colors.danger,
            )
        }
    }
}

@Composable
internal fun ActivityFormSubmitBar(
    isEditing: Boolean,
    isMutating: Boolean,
    onSubmit: () -> Unit,
) {
    val colors = ApptividadesThemeDefaults.colors
    // Sticky submit bar
    Surface(
        color = colors.ground,
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(thickness = 1.dp, color = colors.line)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Button(
                    onClick = onSubmit,
                    enabled = !isMutating,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.ink,
                        contentColor = colors.surface,
                    ),
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("form_save_button"),
                ) {
                    if (isMutating) {
                        CircularProgressIndicator(
                            color = colors.surface,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp),
                        )
                    } else {
                        Text(
                            text = stringResource(
                                if (isEditing) R.string.form_update_button else R.string.form_save_button
                            ),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                }
            }
        }
    }
}
