package nodomain.greensnowapps.lightsignals.ui.screens

/** Equal square signal bounds calculated after sliders and side controls have reserved their space. */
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
