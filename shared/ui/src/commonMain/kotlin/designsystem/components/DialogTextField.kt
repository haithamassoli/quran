package com.haithamassoli.aywabayan.ui.designsystem.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldLabelPosition
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** The label stays inside the tonal field, clear of the dialog surface and the rounded outline. */
@Composable
internal fun DialogTextField(
    state: TextFieldState,
    label: String,
    lineLimits: TextFieldLineLimits,
    enabled: Boolean = true,
    placeholder: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    onKeyboardAction: KeyboardActionHandler? = null,
) {
    val scheme = MaterialTheme.colorScheme
    // The night palette's translucent onSurfaceVariant is too faint for hints on the tonal fill.
    val hint = scheme.onSurface.copy(alpha = 0.8f)
    OutlinedTextField(
        state = state,
        modifier = Modifier.fillMaxWidth(),
        enabled = enabled,
        textStyle = MaterialTheme.typography.bodyLarge,
        lineLimits = lineLimits,
        labelPosition = TextFieldLabelPosition.Inside(isAlwaysMinimized = placeholder != null),
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        keyboardOptions = keyboardOptions,
        onKeyboardAction = onKeyboardAction,
        shape = OutlinedTextFieldDefaults.roundedShape,
        colors =
            OutlinedTextFieldDefaults.tonalColors().copy(
                focusedIndicatorColor = scheme.primary,
                focusedLabelColor = scheme.primary,
                unfocusedLabelColor = hint,
                focusedPlaceholderColor = hint,
                unfocusedPlaceholderColor = hint,
            ),
    )
}
