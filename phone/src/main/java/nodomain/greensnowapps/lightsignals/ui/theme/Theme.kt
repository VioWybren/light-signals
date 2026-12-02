package nodomain.greensnowapps.lightsignals.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

/**
 * Dark Material colour fallback when dynamic colours are disabled or unavailable.
 */
private val DarkColorScheme = darkColorScheme(
    primary = Purple80,
    secondary = PurpleGrey80,
    tertiary = Pink80
)

/**
 * Light Material colour fallback when dynamic colours are disabled or unavailable.
 */
private val LightColorScheme = lightColorScheme(
    primary = Purple40,
    secondary = PurpleGrey40,
    tertiary = Pink40
)

/**
 * Applies the app's Material colours and typography to the composable content slot.
 *
 * Uses dynamic colours on Android 12 and later when enabled, otherwise the fixed light/dark
 * fallback schemes. Explicit red/green signal colours, the photograph and orange controls keep
 * their own styling. The Activity and qualified window resources own system-bar appearance.
 *
 * @param darkTheme Whether to select the dark colour scheme.
 * @param dynamicColor Whether supported Android versions use the system-derived colour scheme.
 * @param content Composable content slot rendered with this theme's colours and typography.
 */
@Composable
fun LightSignalNewTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
