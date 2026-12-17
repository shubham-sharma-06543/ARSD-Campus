package com.arsdportal.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.AutofillNode
import androidx.compose.ui.autofill.AutofillType
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalAutofill
import androidx.compose.ui.platform.LocalAutofillTree

/**
 * What a field is, for the phone's password manager.
 *
 * Compose does not tell the autofill service what a text field holds unless the screen says so, so
 * a password manager has nothing to match and the student types a password they already saved. This
 * names the field to the service, and hands back whatever it fills in.
 */
enum class AutofillKind { USERNAME, PASSWORD }

/**
 * Marks a field for autofill and fills it from whatever the student's password manager offers.
 *
 * Compose's autofill API is still marked experimental, so it is used in this one place and the
 * screens only see [AutofillKind]. Every call is optional: a phone with no autofill service, and
 * every test render, simply gets nothing back.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun Modifier.autofillField(kind: AutofillKind, onFill: (String) -> Unit): Modifier {
    val manager = LocalAutofill.current
    val tree = LocalAutofillTree.current
    // The service can answer long after this field was first drawn, so the callback is read at
    // the moment it is called rather than captured once.
    val fill = rememberUpdatedState(onFill)
    val node = remember(kind) {
        AutofillNode(
            autofillTypes = listOf(
                when (kind) {
                    AutofillKind.USERNAME -> AutofillType.Username
                    AutofillKind.PASSWORD -> AutofillType.Password
                }
            ),
            onFill = { value -> fill.value(value) }
        )
    }
    DisposableEffect(node, tree) {
        tree += node
        onDispose { tree.children.remove(node.id) }
    }
    return this
        .onGloballyPositioned { node.boundingBox = it.boundsInWindow() }
        .onFocusChanged { focusState ->
            if (focusState.isFocused) {
                manager?.requestAutofillForNode(node)
            } else {
                manager?.cancelAutofillForNode(node)
            }
        }
}
