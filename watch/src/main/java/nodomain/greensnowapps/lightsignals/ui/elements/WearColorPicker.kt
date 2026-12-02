package nodomain.greensnowapps.lightsignals.ui.elements


import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import nodomain.greensnowapps.lightsignals.R
import nodomain.greensnowapps.lightsignals.core.signal.SignalColorPalette

/**
 * Displays the ordered shared colour track for the watch.
 *
 * Hoists encoded drag values and drag completion; the caller decides when to persist and
 * synchronize.
 * Maps historical encoded colours to the current thumb position without rewriting settings.
 * Dragging returns the current encoding with shared anchor snapping; the parent keeps its draft
 * and decides when a remote command is sent. The gradient follows the slider's layout direction.
 *
 * @param progress Encoded shared palette position shown by the custom-colour slider.
 * @param onProgressChanged Hoisted callback receiving an encoded shared palette position while
 *     dragging.
 * @param onValueChangeFinished Hoisted callback invoked when the user finishes adjusting the
 *     slider.
 * @param modifier Modifier applied to the custom thumb and track elements.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WearColorPicker(
    progress: Float,
    onProgressChanged: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorLabel = stringResource(R.string.control_custom_light)

    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val gradientBrush = remember(isRtl) {
        val colors = SignalColorPalette.argbStops.map { Color(it) }
        Brush.horizontalGradient(if (isRtl) colors.asReversed() else colors)
    }

    val sliderProgress = remember(progress) { SignalColorPalette.toSliderProgress(progress) }
    val sliderState = remember {
        SliderState(
            value = sliderProgress,
            trackRange = 0f..SignalColorPalette.MAX_SLIDER_PROGRESS.toFloat(),
        )
    }
    // Keep restored drafts and incoming companion updates as the source of the thumb position.
    sliderState.value = sliderProgress

    Slider(
        state = sliderState,
        onValueChange = { onProgressChanged(SignalColorPalette.fromSliderProgress(it)) },
        onValueChangeFinished = onValueChangeFinished,
        modifier = Modifier
            .semantics { contentDescription = colorLabel }
            .fillMaxWidth()
            .padding(start = 0.dp, end = 0.dp, top = 0.dp, bottom = 0.dp),
        thumb = {
            Box(
                modifier = modifier
                    .clip(RoundedCornerShape(10.dp))
                    .height(20.dp)
                    .width(10.dp)
                    .background(Color.Transparent)
                    .border(
                        width = 2.dp,
                        color = Color.White,
                        shape = CircleShape
                    )
            )
        },
        track = {
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .background(
                        brush = gradientBrush,
                        shape = RoundedCornerShape(10.dp)
                    )
                    .border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = 0.5f),
                        shape = CircleShape
                    )
            )
        }
    )
}

