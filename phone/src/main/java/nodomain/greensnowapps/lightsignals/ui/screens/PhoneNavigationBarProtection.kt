package nodomain.greensnowapps.lightsignals.ui.screens

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.tappableElement
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color

/** Adds a modest light-theme contrast boost behind visible navigation buttons on Controls. */
@Composable
internal fun PhoneNavigationBarProtection() {
    // API 26-28 use the equivalent versioned window colour; older releases need light icons.
    if (Build.VERSION.SDK_INT < 29 || isSystemInDarkTheme()) return
    val navigation = WindowInsets.navigationBars
    val tappable = WindowInsets.tappableElement
    Canvas(Modifier.fillMaxSize()) {
        val bottom = minOf(navigation.getBottom(this), tappable.getBottom(this)).toFloat()
        val left = minOf(navigation.getLeft(this, layoutDirection), tappable.getLeft(this, layoutDirection)).toFloat()
        val right = minOf(navigation.getRight(this, layoutDirection), tappable.getRight(this, layoutDirection)).toFloat()
        val scrim = Color.White.copy(alpha = 0.40f)
        if (bottom > 0f) drawRect(scrim, Offset(0f, size.height - bottom), Size(size.width, bottom))
        if (left > 0f) drawRect(scrim, Offset.Zero, Size(left, size.height))
        if (right > 0f) drawRect(scrim, Offset(size.width - right, 0f), Size(right, size.height))
    }
}
