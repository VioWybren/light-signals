package nodomain.greensnowapps.lightsignals.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/**
 * Draws a filled white dot for the selected page and outlined white dots for the others.
 *
 * Dark edging keeps the dots visible over the photograph and signal colours. These are
 * decorative indicators; navigation belongs to the pager and arrow buttons.
 *
 * @param selectedPage Zero-based page whose dot is filled; other dots remain outlined.
 * @param pageCount Number of dots supplied by the pager.
 * @param modifier Placement supplied by the Controls header or Signal overlay.
 */
@Composable
internal fun PhonePageIndicator(selectedPage: Int, pageCount: Int, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(14.dp), contentAlignment = Alignment.Center) {
        Row(horizontalArrangement = Arrangement.Center) {
            repeat(pageCount) { page ->
                Canvas(
                    Modifier.padding(horizontal = 5.dp)
                        .size(10.dp),
                ) {
                    val radius = size.minDimension / 2f
                    val edging = 0.75.dp.toPx()
                    val outline = 1.5.dp.toPx()
                    val whiteRadius = (radius - edging).coerceAtLeast(0f)
                    val darkEdge = Color.Black.copy(alpha = 0.8f)
                    if (selectedPage == page) {
                        drawCircle(darkEdge, radius)
                        drawCircle(Color.White, whiteRadius)
                    } else {
                        val ringRadius = (whiteRadius - outline / 2f).coerceAtLeast(0f)
                        drawCircle(darkEdge, ringRadius, style = Stroke(outline + 2f * edging))
                        drawCircle(Color.White, ringRadius, style = Stroke(outline))
                    }
                }
            }
        }
    }
}
