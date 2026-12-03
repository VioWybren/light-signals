package nodomain.greensnowapps.lightsignals.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

/**
 * Retains an uncommitted slider draft through saved-state restoration.
 *
 * A restored draft survives the first effect when the repository value is unchanged. A genuine
 * repository update, including one from a watch, still replaces the local draft. The caller keeps
 * ownership of drag/commit callbacks and signal behavior.
 *
 * @param persistedValue Latest encoded colour or interval value reported by the repository.
 * @return Saveable mutable draft for this call site; separate slider calls retain separate drafts.
 */
@Composable
internal fun rememberPhoneSliderDraft(persistedValue: Float): MutableFloatState {
    val draft = rememberSaveable { mutableFloatStateOf(persistedValue) }
    var lastPersistedValue by rememberSaveable { mutableFloatStateOf(persistedValue) }
    LaunchedEffect(persistedValue) {
        if (lastPersistedValue != persistedValue) {
            draft.floatValue = persistedValue
            lastPersistedValue = persistedValue
        }
    }
    return draft
}
