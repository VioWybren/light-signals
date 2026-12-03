package nodomain.greensnowapps.lightsignals.ui.elements

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import nodomain.greensnowapps.lightsignals.COLOR_CHECKED_BUTTON
import nodomain.greensnowapps.lightsignals.COLOR_UNCHECKED_BUTTON

/**
 * Displays the original phone pill proportions inside an accessible Material toggle target.
 *
 * The painted pill keeps the supplied proportions while the surrounding input target is at
 * least 48 dp in each dimension. Checked state is supplied by the caller; a click requests a
 * new value without owning persistence, signal timing or output.
 *
 * @param toggleBtnWidth Visual width of the pill.
 * @param toggleBtnHeight Visual height of the pill; the input target is at least 48dp high.
 * @param checkedBtn Whether the toggle currently appears selected.
 * @param onCheckedChange Hoisted callback receiving the requested checked state after a toggle.
 * @param icon Vector icon displayed inside the toggle.
 * @param contentDescriptionRes String resource used for the icon's accessibility description.
 * @param modifier Modifier applied to the icon inside the toggle.
 */
@Composable
fun LSToggleButton(
    toggleBtnWidth: Dp,
    toggleBtnHeight: Dp,
    checkedBtn: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    icon: ImageVector,
    @StringRes contentDescriptionRes: Int,
    modifier: Modifier,
) {
    IconToggleButton(
        checked = checkedBtn,
        onCheckedChange = onCheckedChange,
        colors = IconButtonDefaults.iconToggleButtonColors(
            containerColor = Color.Transparent,
            contentColor = Color.White,
            checkedContainerColor = Color.Transparent,
            checkedContentColor = Color.White,
        ),
        modifier = Modifier
            .width(toggleBtnWidth.coerceAtLeast(48.dp))
            .height(toggleBtnHeight.coerceAtLeast(48.dp)),
        shape = IconButtonDefaults.outlinedShape,
    ) {
        Box(
            modifier = Modifier
                .size(toggleBtnWidth, toggleBtnHeight)
                .background(
                    color = Color(if (checkedBtn) COLOR_CHECKED_BUTTON else COLOR_UNCHECKED_BUTTON),
                    shape = IconButtonDefaults.outlinedShape,
                )
                .border(BorderStroke(1.dp, Color.White), shape = IconButtonDefaults.standardShape)
                .testTag("phone_toggle_surface"),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = stringResource(contentDescriptionRes),
                modifier = modifier,
            )
        }
    }
}
