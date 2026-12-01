package nodomain.greensnowapps.lightsignals.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Keeps the original side controls and central signals in one viewport without scrolling.
 *
 * The sliders and both side columns reserve their space before the selectors are measured.
 * All three selectors share one square size calculated from the remaining region, so none
 * can consume the next selector's space. Sliders share a row only in short windows where
 * separate rows would squeeze the selectors and their scaled SOS labels.
 */
@Composable
internal fun PhoneControlsLayout(
    modifier: Modifier = Modifier,
    colorPicker: @Composable () -> Unit,
    intervalPicker: @Composable () -> Unit,
    flashButton: @Composable (Dp, Dp) -> Unit,
    sosButton: @Composable (Dp, Dp) -> Unit,
    soundButton: @Composable (Dp, Dp) -> Unit,
    blinkButton: @Composable (Dp, Dp) -> Unit,
    redSignal: @Composable (Dp) -> Unit,
    middleSignal: @Composable (Dp) -> Unit,
    greenSignal: @Composable (Dp) -> Unit,
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("phone_controls_viewport"),
    ) {
        val density = LocalDensity.current
        val reference = minOf(maxWidth, maxHeight)
        val expanded = reference >= 600.dp
        val wideShort = maxWidth > maxHeight && maxHeight <= 480.dp
        val sideWidth = if (expanded) 100.dp else 80.dp
        val buttonHeight = if (expanded) 48.dp else 40.dp
        val maximumDiameter = when {
            wideShort -> maxHeight
            expanded -> 200.dp
            reference > 360.dp -> 160.dp
            else -> 120.dp
        }
        val selectorMaximumWidth = maximumDiameter + 48.dp
        val stackedGeometry = with(density) {
            val availableSelectorWidth = (
                constraints.maxWidth - 2 * 12.dp.roundToPx() -
                    2 * sideWidth.roundToPx() - 2 * 8.dp.roundToPx()
                ).coerceAtLeast(0)
            calculatePhoneControlsGeometry(
                widthPx = if (expanded) minOf(availableSelectorWidth, selectorMaximumWidth.roundToPx()) else availableSelectorWidth,
                heightPx = (constraints.maxHeight - 2 * 4.dp.roundToPx() - 2 * 48.dp.roundToPx() - 2 * 8.dp.roundToPx()).coerceAtLeast(0),
                gapPx = 8.dp.roundToPx(),
                maximumDiameterPx = maximumDiameter.roundToPx(),
            )
        }
        val spreadSideControls = wideShort && stackedGeometry.horizontal
        // Place each unfolded side control halfway between the window edge and colour column.
        val clusterMaximumWidth = if (expanded) {
            (maxWidth + with(density) { stackedGeometry.diameterPx.toDp() }) / 2 + sideWidth
        } else {
            Dp.Infinity
        }
        // Leave room for the single-line SOS label at large font settings.
        val pairSliders = stackedGeometry.diameterPx < with(density) { 56.dp.roundToPx() }
        // Classic phone portrait sliders span the safe viewport. Keep the action/selector
        // cluster inset independently so widening the sliders does not move its controls.
        val pickerHorizontalPadding = if (!expanded && maxHeight > maxWidth) 0.dp else 12.dp
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (pairSliders) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = pickerHorizontalPadding),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PickerSlot(
                        tag = "phone_controls_color_picker",
                        modifier = Modifier.weight(1f),
                        content = colorPicker,
                    )
                    PickerSlot(
                        tag = "phone_controls_interval_picker",
                        modifier = Modifier.weight(1f),
                        content = intervalPicker,
                    )
                }
            } else {
                PickerSlot(
                    tag = "phone_controls_color_picker",
                    modifier = Modifier.padding(horizontal = pickerHorizontalPadding),
                    content = colorPicker,
                )
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp)
                    .widthIn(max = clusterMaximumWidth)
                    .fillMaxWidth()
                    .testTag("phone_controls_cluster"),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SideControls(
                    width = sideWidth,
                    buttonHeight = buttonHeight,
                    spreadVertically = spreadSideControls,
                    tag = "phone_controls_left_actions",
                    upperControl = flashButton,
                    lowerControl = sosButton,
                )
                SignalSelectors(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .then(
                            if (expanded) Modifier.wrapContentWidth().widthIn(max = selectorMaximumWidth)
                            else Modifier,
                        ),
                    maximumDiameter = maximumDiameter,
                    redSignal = redSignal,
                    middleSignal = middleSignal,
                    greenSignal = greenSignal,
                )
                SideControls(
                    width = sideWidth,
                    buttonHeight = buttonHeight,
                    spreadVertically = spreadSideControls,
                    tag = "phone_controls_right_actions",
                    upperControl = soundButton,
                    lowerControl = blinkButton,
                )
            }

            if (!pairSliders) {
                PickerSlot(
                    tag = "phone_controls_interval_picker",
                    modifier = Modifier.padding(horizontal = pickerHorizontalPadding),
                    content = intervalPicker,
                )
            }
        }
    }
}

/** Keeps classic lower-side placement and spreads landscape pairs through the available height. */
@Composable
private fun SideControls(
    width: Dp,
    buttonHeight: Dp,
    spreadVertically: Boolean,
    tag: String,
    upperControl: @Composable (Dp, Dp) -> Unit,
    lowerControl: @Composable (Dp, Dp) -> Unit,
) {
    Column(
        modifier = Modifier.width(width).fillMaxHeight().testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(if (spreadVertically) 1f else 7f))
        Box(Modifier.height(48.dp), contentAlignment = Alignment.Center) { upperControl(width, buttonHeight) }
        Spacer(Modifier.weight(if (spreadVertically) 2f else 1f))
        Box(Modifier.height(48.dp), contentAlignment = Alignment.Center) { lowerControl(width, buttonHeight) }
        Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun PickerSlot(
    tag: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center,
        propagateMinConstraints = true,
    ) {
        content()
    }
}

@Composable
private fun SignalSelectors(
    modifier: Modifier,
    maximumDiameter: Dp,
    redSignal: @Composable (Dp) -> Unit,
    middleSignal: @Composable (Dp) -> Unit,
    greenSignal: @Composable (Dp) -> Unit,
) {
    BoxWithConstraints(
        modifier = modifier.testTag("phone_controls_selectors"),
        contentAlignment = Alignment.Center,
    ) {
        val density = LocalDensity.current
        val gap = 8.dp
        val geometry = calculatePhoneControlsGeometry(
            widthPx = constraints.maxWidth,
            heightPx = constraints.maxHeight,
            gapPx = with(density) { gap.roundToPx() },
            maximumDiameterPx = with(density) { maximumDiameter.roundToPx() },
        )
        val diameter = with(density) { geometry.diameterPx.toDp() }
        if (geometry.horizontal) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(gap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                redSignal(diameter)
                middleSignal(diameter)
                greenSignal(diameter)
            }
        } else {
            Column(
                verticalArrangement = Arrangement.spacedBy(gap),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                redSignal(diameter)
                middleSignal(diameter)
                greenSignal(diameter)
            }
        }
    }
}
