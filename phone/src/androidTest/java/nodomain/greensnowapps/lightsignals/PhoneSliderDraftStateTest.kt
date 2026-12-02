@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package nodomain.greensnowapps.lightsignals

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import nodomain.greensnowapps.lightsignals.ui.screens.rememberPhoneSliderDraft
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Checks save/restore and incoming repository updates without committing a drag. */
@RunWith(AndroidJUnit4::class)
class PhoneSliderDraftStateTest {
    /** Compose host used to restore saved state and inspect each independent slider draft. */
    @get:Rule val compose = createComposeRule()

    /**
     * Restores two uncommitted drafts, then verifies a new repository value replaces only its
     * matching draft. The test does not commit a slider or change device settings.
     */
    @Test fun independentDraftsSurviveRestorationAndFollowNewRepositoryValues() {
        var persistedColor by mutableFloatStateOf(100f)
        var persistedFrequency by mutableFloatStateOf(400f)
        lateinit var colorDraft: MutableFloatState
        lateinit var frequencyDraft: MutableFloatState
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            val color = rememberPhoneSliderDraft(persistedColor)
            val frequency = rememberPhoneSliderDraft(persistedFrequency)
            SideEffect {
                colorDraft = color
                frequencyDraft = frequency
            }
            Column {
                BasicText("Color draft: ${color.floatValue}")
                BasicText("Frequency draft: ${frequency.floatValue}")
            }
        }
        compose.runOnIdle {
            colorDraft.floatValue = 650f
            frequencyDraft.floatValue = 800f
        }
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Color draft: 650.0").assertExists()
        compose.onNodeWithText("Frequency draft: 800.0").assertExists()

        // An incoming watch/repository change must still win over a restored local draft.
        compose.runOnIdle { persistedColor = 321f }
        compose.onNodeWithText("Color draft: 321.0").assertExists()
        compose.onNodeWithText("Frequency draft: 800.0").assertExists()
        compose.runOnIdle { persistedFrequency = 450f }
        compose.onNodeWithText("Frequency draft: 450.0").assertExists()
    }
}
