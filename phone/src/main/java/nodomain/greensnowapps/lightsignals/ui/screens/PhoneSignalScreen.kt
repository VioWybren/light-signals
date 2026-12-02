package nodomain.greensnowapps.lightsignals.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme.typography
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nodomain.greensnowapps.lightsignals.R
import nodomain.greensnowapps.lightsignals.ui.viewmodels.PhoneMainViewModel


/**
 * Displays the selected phone screen signal, using Blink/SOS phases and a dark screen for torch
 * output.
 *
 * Collects signal state with the lifecycle; the host owns page navigation and the Activity owns
 * immersive bars. The background covers the full window, while only the Back action is inset
 * away from bars and cutouts. Composition does not start timing, torch writes or sound playback;
 * those remain owned by repositories, the service and sound ViewModel.
 *
 * @param viewModel ViewModel supplying observable signal state and handling control events.
 * @param onBack Host-provided callback returning to the controls page.
 */
@Composable
fun PhoneSignalScreen(
    viewModel: PhoneMainViewModel,
    onBack: () -> Unit
) {
    val color by viewModel.activeColor.collectAsStateWithLifecycle()
    val blinkOn by viewModel.blinkOn.collectAsStateWithLifecycle()
    val sosOn by viewModel.sosOn.collectAsStateWithLifecycle()
    val flashOn by viewModel.flashOn.collectAsStateWithLifecycle()

    val colorBlinkActive by viewModel.colorBlinkActive.collectAsStateWithLifecycle()

    val background =
        if (flashOn) {
            Color.Black
        } else {
            if (blinkOn) {
                if (colorBlinkActive) color else Color.Black
            } else {
                if (sosOn) {
                    if (colorBlinkActive) color else Color.Black
                } else {
                    color
                }
            }
        }

    val screenText = if (!sosOn) {
        stringResource(R.string.app_name)
    } else {
        stringResource(R.string.sos_label)
    }

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = Modifier
            .fillMaxSize()
            .background(color = background)
            .testTag("phone_signal_viewport")
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.union(WindowInsets.systemBarsIgnoringVisibility)
                        .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                )
                .padding(8.dp),
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = ImageVector.vectorResource(R.drawable.ic_arrow_forward_24),
                    contentDescription = stringResource(R.string.back_to_controls),
                    modifier = Modifier.rotate(180f),
                    // Keep the action visible in both lit and dark signal phases.
                    tint = if (background.luminance() > 0.179f) Color.Black else Color.White,
                )
            }
        }
        Text(
            text = screenText,
            color = Color.Gray,
            fontSize = 32.sp,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 100.dp),
            textAlign = TextAlign.Center,
            style = typography.bodyLarge
        )
    }
}
