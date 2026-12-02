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
 * Decisions use this window's remaining constraints rather than a device model or fixed
 * orientation. Expanded windows limit the control cluster's width; wide, short windows spread
 * side controls vertically. Visual pills may be 40 dp high while their slots remain 48 dp.
 *
 * @param modifier Bounds and placement supplied by the inset-aware screen.
 * @param colorPicker Colour slider placed above the selectors, or beside the interval slider.
 * @param intervalPicker Blink interval slider normally placed below the selectors.
 * @param flashButton Upper left control receiving its visual width and height.
 * @param sosButton Lower left control receiving its visual width and height.
 * @param soundButton Upper right control receiving its visual width and height.
 * @param blinkButton Lower right control receiving its visual width and height.
 * @param redSignal Red selector receiving the shared diameter.
 * @param middleSignal Custom-colour selector receiving the shared diameter.
 * @param greenSignal Green selector receiving the shared diameter.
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

/**
 * Places two side actions in separate 48 dp slots, retaining the classic lower-side position.
 *
 * @param width Width reserved for this side column.
 * @param buttonHeight Visual pill height passed to each action; its slot stays 48 dp high.
 * @param spreadVertically True to give the actions more separation in a wide, short window.
 * @param tag Stable semantic test tag for the column.
 * @param upperControl Action rendered in the upper slot.
 * @param lowerControl Action rendered in the lower slot.
 */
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

/**
 * Reserves a full-width slider slot with at least 48 dp of height.
 *
 * Passes minimum constraints to the slider so the whole reserved height can receive touches,
 * rather than leaving an inaccessible strip around a visually narrow track.
 *
 * @param tag Stable semantic test tag for the slot.
 * @param modifier Row weight or horizontal padding selected by the parent layout.
 * @param content Slider drawn inside the reserved slot.
 */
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

/**
 * Measures the final selector region and lays out three equally sized squares within it.
 *
 * Recalculates on constraint or density changes. Reserving side columns before this measurement
 * keeps the green selector from receiving only the space left over by oversized earlier circles.
 *
 * @param modifier Remaining region assigned by the control cluster.
 * @param maximumDiameter Upper visual size chosen for this window.
 * @param redSignal First selector, receiving the calculated diameter.
 * @param middleSignal Custom-colour selector, receiving the same diameter.
 * @param greenSignal Last selector, receiving the same diameter.
 */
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
