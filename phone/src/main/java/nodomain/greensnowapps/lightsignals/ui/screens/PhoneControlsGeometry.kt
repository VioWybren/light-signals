package nodomain.greensnowapps.lightsignals.ui.screens

/**
 * Equal square selector bounds after sliders and side controls have reserved their space.
 *
 * @property horizontal True for a red/custom/green row, or false for a traffic-light column.
 * @property diameterPx Whole-pixel width and height shared by all three selectors. Can be zero
 *     when the supplied region has no room; the caller owns minimum usable window constraints.
 */
internal data class PhoneControlsGeometry(
    val horizontal: Boolean,
    val diameterPx: Int,
)

/**
 * Chooses the arrangement that gives each signal useful space. Prefer the familiar vertical
 * traffic light when its circles are within 15 percent of the horizontal alternative.
 *
 * Work in whole pixels so three rounded diameters can never exceed the measured region and
 * squeeze the final signal. The caller supplies the actual remaining control-region bounds.
 * This pure calculation does not reserve touch targets, read device orientation or change state.
 *
 * @param widthPx Available selector-region width, after reserving side controls and padding.
 * @param heightPx Available selector-region height, after reserving sliders and padding.
 * @param gapPx Non-negative gap between neighbouring selectors.
 * @param maximumDiameterPx Non-negative size cap for each selector.
 * @return The preferred arrangement and largest equal diameter that fits it.
 * @throws IllegalArgumentException If any supplied dimension is negative.
 */
internal fun calculatePhoneControlsGeometry(
    widthPx: Int,
    heightPx: Int,
    gapPx: Int,
    maximumDiameterPx: Int,
): PhoneControlsGeometry {
    require(widthPx >= 0 && heightPx >= 0 && gapPx >= 0 && maximumDiameterPx >= 0)

    val verticalDiameter = minOf(
        widthPx,
        ((heightPx - 2L * gapPx).coerceAtLeast(0) / 3).toInt(),
        maximumDiameterPx,
    )
    val horizontalDiameter = minOf(
        ((widthPx - 2L * gapPx).coerceAtLeast(0) / 3).toInt(),
        heightPx,
        maximumDiameterPx,
    )
    val horizontal = verticalDiameter < horizontalDiameter * 0.85f
    return PhoneControlsGeometry(
        horizontal = horizontal,
        diameterPx = if (horizontal) horizontalDiameter else verticalDiameter,
    )
}
