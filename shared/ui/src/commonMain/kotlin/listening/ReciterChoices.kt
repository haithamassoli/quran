package com.haithamassoli.aywabayan.ui.listening

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.haithamassoli.aywabayan.core.practice.Reciter

/** What is typed in the search of the reciters, and the voices it leaves. */
internal class ReciterChoices(
    val field: TextFieldState,
    val found: List<Reciter>,
)

/** The voice chosen when the list opens leads it, and stays there while it is open. */
@Composable
internal fun rememberReciterChoices(chosen: Reciter): ReciterChoices {
    val field = rememberTextFieldState()
    val opened = remember { chosen }
    val query = field.text.toString()
    return remember(query) { ReciterChoices(field, reciterOrder(searchReciters(query), opened)) }
}
