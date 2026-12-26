@file:Suppress("FunctionNaming")

package com.kingpaging.qwelcome.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentDataType
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDataType
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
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

/**
 * @param errorText marks the field as wrong and takes the place of [supportingText].
 * @param onPasted runs after [onValueChange] when an empty field got its whole text in one step.
 * @param onLeft runs when the cursor leaves the field.
 */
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
    errorText: String? = null,
    supportingText: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    onPasted: () -> Unit = {},
    onLeft: () -> Unit = {},
) {
    // The same bookkeeping as in the text field that takes a String. That one keeps to itself whether
    // the keyboard is still composing a word, the only difference between a swiped word and a pasted one.
    var lastFieldValue by remember { mutableStateOf(TextFieldValue(value)) }
    val cursorAtEnd = lastFieldValue.selection == TextRange(lastFieldValue.text.length)
    val fieldValue =
        if (cursorAtEnd) {
            lastFieldValue.copy(text = value, selection = TextRange(value.length))
        } else {
            lastFieldValue.copy(text = value)
        }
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
        isError = errorText != null,
        textStyle = textStyle,
        shape = RoundedCornerShape(12.dp),
        supportingText = if (errorText != null) ({ ErrorLine(errorText) }) else supportingText,
        trailingIcon = trailingIcon,
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        modifier =
            Modifier
                .withoutAutofill()
                // Outside of the text field, which would only say "Invalid input".
                .semantics { if (errorText != null) error(errorText) }
                .showWholeWhen(errorText != null)
                .onLeft(onLeft)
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

/** The screen reader has the sentence from the field itself. */
@Composable
private fun ErrorLine(text: String) = Text(text, modifier = Modifier.semantics { hideFromAccessibility() })

/** Scrolls the line below the field into view, because the button bar covers it while somebody types. */
@Composable
private fun Modifier.showWholeWhen(isError: Boolean): Modifier {
    val requester = remember { BringIntoViewRequester() }
    var isFocused by remember { mutableStateOf(false) }
    LaunchedEffect(isError) {
        if (isError && isFocused) {
            withFrameNanos { }
            requester.bringIntoView()
        }
    }
    return onFocusChanged { isFocused = it.isFocused }.bringIntoViewRequester(requester)
}

@Composable
private fun Modifier.onLeft(action: () -> Unit): Modifier {
    var hadFocus by remember { mutableStateOf(false) }
    return onFocusChanged {
        if (hadFocus && !it.isFocused) action()
        hadFocus = it.isFocused
    }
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
