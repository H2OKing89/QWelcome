@file:Suppress("FunctionNaming")

package com.kingpaging.qwelcome.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentDataType
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDataType
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import java.text.BreakIterator

/**
 * Keeps the phone's password manager away from a text field. It would take a customer's Wi-Fi password
 * for a login of the technician and offer to save it in the technician's account.
 *
 * Has to come first. A text field describes itself as something to fill in, and only a modifier outside
 * of it overrules that.
 */
internal fun Modifier.withoutAutofill(): Modifier = semantics { contentDataType = ContentDataType.None }

/** @param onPasted runs after [onValueChange] when an empty field got its whole text in one step. */
@Composable
fun NeonOutlinedField(
    value: String,
    onValueChange: (String) -> Unit,
    label: @Composable (() -> Unit),
    modifier: Modifier = Modifier,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    textStyle: TextStyle = MaterialTheme.typography.bodyLarge,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    isError: Boolean = false,
    supportingText: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    onPasted: () -> Unit = {},
) {
    // The same bookkeeping as in the text field that takes a String. That one keeps to itself whether
    // the keyboard is still composing a word, the only difference between a swiped word and a pasted one.
    var lastFieldValue by remember { mutableStateOf(TextFieldValue(value)) }
    val fieldValue = lastFieldValue.copy(text = value)
    var lastText by remember { mutableStateOf(value) }
    SideEffect {
        lastFieldValue = fieldValue
        // What the field shows. It differs from what came in when the form drops a pasted line break.
        lastText = value
    }

    OutlinedTextField(
        value = fieldValue,
        onValueChange = { newValue ->
            val oldText = lastText
            lastFieldValue = newValue
            lastText = newValue.text
            if (newValue.text != oldText) {
                onValueChange(newValue.text)
                if (oldText.isEmpty() && newValue.composition == null && newValue.text.isMoreThanOneKey()) onPasted()
            }
        },
        label = label,
        enabled = enabled,
        singleLine = singleLine,
        isError = isError,
        textStyle = textStyle,
        shape = RoundedCornerShape(12.dp),
        supportingText =
            if (supportingText != null) {
                {
                    Box(
                        modifier =
                            Modifier.semantics {
                                liveRegion = if (isError) LiveRegionMode.Assertive else LiveRegionMode.Polite
                            },
                    ) {
                        supportingText()
                    }
                }
            } else {
                null
            },
        trailingIcon = trailingIcon,
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        modifier =
            Modifier
                .withoutAutofill()
                .then(modifier)
                .fillMaxWidth(),
        colors = neonFieldColors(accentColor),
    )
}

/** One emoji can be several characters long, but it is still one tap on the keyboard. */
private fun String.isMoreThanOneKey(): Boolean {
    val visibleCharacters = BreakIterator.getCharacterInstance()
    visibleCharacters.setText(this)
    return visibleCharacters.next() in 1 until length
}

@Composable
private fun neonFieldColors(accentColor: Color): TextFieldColors {
    val colorScheme = MaterialTheme.colorScheme
    return OutlinedTextFieldDefaults.colors(
        focusedBorderColor = accentColor,
        focusedLabelColor = accentColor,
        focusedTextColor = colorScheme.onSurface,
        cursorColor = accentColor,
        unfocusedBorderColor = colorScheme.outline,
        unfocusedLabelColor = colorScheme.onSurfaceVariant,
        unfocusedTextColor = colorScheme.onSurface,
        disabledBorderColor = colorScheme.outlineVariant,
        disabledLabelColor = colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
        disabledTextColor = colorScheme.onSurface.copy(alpha = 0.5f),
        disabledSupportingTextColor = colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
        errorBorderColor = colorScheme.error,
        errorLabelColor = colorScheme.error,
        errorCursorColor = colorScheme.error,
    )
}
