package nodomain.greensnowapps.lightsignals.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Guards selector fit at the unfolded-phone regression and short-window boundaries. */
class PhoneControlsGeometryTest {
    @Test fun unfoldedFoldableKeepsAllThreeCirclesInsideTheReservedArea() {
        val geometry = calculatePhoneControlsGeometry(612, 640, 8, 200)

        assertFalse(geometry.horizontal)
        assertEquals(200, geometry.diameterPx)
        assertFits(612, 640, 8, geometry)
    }

    @Test fun shortWindowUsesAHorizontalSignalRow() {
        val geometry = calculatePhoneControlsGeometry(616, 128, 8, 200)

        assertTrue(geometry.horizontal)
        assertEquals(128, geometry.diameterPx)
        assertFits(616, 128, 8, geometry)
    }

    @Test fun tallCompactWindowRetainsTheTrafficLightArrangement() {
        val geometry = calculatePhoneControlsGeometry(296, 480, 8, 200)

        assertFalse(geometry.horizontal)
        assertFits(296, 480, 8, geometry)
    }

    @Test fun fractionalDensityRoundingNeverCompressesTheThirdCircle() {
        // Pixel dimensions corresponding to a non-integral density and an awkward remainder.
        val geometry = calculatePhoneControlsGeometry(729, 1131, 19, 488)

        assertFits(729, 1131, 19, geometry)
    }

    @Test fun supportedNarrowAndShortAreasRetainAccessibleSignalTargets() {
        for ((width, height) in listOf(120 to 176, 120 to 360, 193 to 580, 600 to 256, 612 to 640)) {
            val geometry = calculatePhoneControlsGeometry(width, height, 8, 200)

            assertTrue("Signal target in ${width}x$height", geometry.diameterPx >= 48)
            assertFits(width, height, 8, geometry)
        }
    }

    private fun assertFits(width: Int, height: Int, gap: Int, geometry: PhoneControlsGeometry) {
        val groupWidth = if (geometry.horizontal) 3 * geometry.diameterPx + 2 * gap else geometry.diameterPx
        val groupHeight = if (geometry.horizontal) geometry.diameterPx else 3 * geometry.diameterPx + 2 * gap
        assertTrue("Signal group width $groupWidth exceeds $width", groupWidth <= width)
        assertTrue("Signal group height $groupHeight exceeds $height", groupHeight <= height)
    }
}
