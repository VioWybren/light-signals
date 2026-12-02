@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package nodomain.greensnowapps.lightsignals

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Slider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.then
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import nodomain.greensnowapps.lightsignals.ui.elements.PhoneColorButton
import nodomain.greensnowapps.lightsignals.ui.elements.LSToggleButton
import nodomain.greensnowapps.lightsignals.ui.elements.PhoneColorPickerSlider
import nodomain.greensnowapps.lightsignals.ui.screens.PhoneControlsLayout
import nodomain.greensnowapps.lightsignals.ui.theme.LightSignalNewTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

/**
 * Checks production control components in a local Compose window/font matrix.
 *
 * Overrides affect only the test composition. The fixtures use real layout, sliders and toggle
 * surfaces with local state, so these checks neither run hardware nor prove companion transport.
 * Whole-device insets, rotation and lifecycle behavior are covered by the Activity tests.
 */
@RunWith(AndroidJUnit4::class)
class PhoneControlsAdaptiveLayoutTest {
    /** Owns the test composition, semantic queries and synchronized input actions. */
    @get:Rule val compose = createComposeRule()

    /** Target app context used to match localized control labels. */
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    /** Checks equal selectors, 48 dp targets, slider access and no scrolling in every matrix case. */
    @Test fun selectorsAndControlsFitWindowAndFontMatrixWithoutScrolling() {
        var window by mutableStateOf(WindowCase(320, 480, 1f))
        var density: Density? = null
        compose.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(window.size) then
                    DeviceConfigurationOverride.FontScale(window.fontScale),
            ) {
                val currentDensity = LocalDensity.current
                SideEffect { density = currentDensity }
                TestControls()
            }
        }
        for ((width, height) in listOf(320 to 480, 393 to 700, 852 to 760, 800 to 320, 800 to 240, 320 to 308, 320 to 280, 320 to 240)) {
            for (fontScale in listOf(1f, 2f)) {
                val nextWindow = WindowCase(width, height, fontScale)
                compose.runOnIdle { window = nextWindow }
                compose.waitForIdle()
                assertControlsFit(nextWindow.toString(), checkNotNull(density))
            }
        }
    }

    /** Checks classic landscape retains top/bottom sliders, larger signals and separated actions. */
    @Test fun classicLandscapeKeepsSeparateSlidersAndUsesLargerSignals() {
        var fontScale by mutableStateOf(1f)
        var density: Density? = null
        compose.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(DpSize(800.dp, 320.dp)) then
                    DeviceConfigurationOverride.FontScale(fontScale),
            ) {
                val currentDensity = LocalDensity.current
                SideEffect { density = currentDensity }
                TestControls()
            }
        }
        for (scale in listOf(1f, 2f)) {
            compose.runOnIdle { fontScale = scale }
            compose.waitForIdle()
            val circles = listOf(R.string.red_signal, R.string.custom_color_signal, R.string.green_signal)
                .map { signalNode(it).fetchSemanticsNode().boundsInRoot }
            val topSlider = compose.onNodeWithTag("phone_controls_color_picker").fetchSemanticsNode().boundsInRoot
            val bottomSlider = compose.onNodeWithTag("phone_controls_interval_picker").fetchSemanticsNode().boundsInRoot
            assertTrue("Colour picker must stay above the landscape signals", topSlider.bottom < circles.minOf { it.top })
            assertTrue("Frequency picker must stay below the landscape signals", bottomSlider.top > circles.maxOf { it.bottom })
            val minimumDiameter = with(checkNotNull(density)) { 160.dp.toPx() }
            circles.forEach {
                assertTrue("Landscape signals should grow beyond the old 120dp cap", it.width >= minimumDiameter)
                assertEquals("Landscape signals must share a row", circles[0].center.y, it.center.y, 1.1f)
            }
            val minimumControlGap = with(checkNotNull(density)) { 32.dp.toPx() }
            for ((upper, lower) in listOf(0 to 1, 2 to 3)) {
                val topControl = actionNode(upper).fetchSemanticsNode().boundsInRoot
                val bottomControl = actionNode(lower).fetchSemanticsNode().boundsInRoot
                assertTrue("Landscape control rows need more vertical separation", bottomControl.top - topControl.bottom >= minimumControlGap)
                assertEquals("Landscape control pairs should be centred beside the signals", circles[0].center.y, (topControl.center.y + bottomControl.center.y) / 2f, 1.5f)
            }
            assertControlsFit("800x320dp classic landscape, fontScale=$scale", checkNotNull(density))
        }
    }

    /** Guards full-width portrait slider slots while retaining the side-action inset at both fonts. */
    @Test fun classicPortraitSlidersSpanViewportAndKeepSideControlsInset() {
        var window by mutableStateOf(WindowCase(320, 480, 1f))
        var density: Density? = null
        compose.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(window.size) then
                    DeviceConfigurationOverride.FontScale(window.fontScale),
            ) {
                val currentDensity = LocalDensity.current
                SideEffect { density = currentDensity }
                TestControls()
            }
        }
        for ((width, height) in listOf(320 to 480, 393 to 700)) {
            for (scale in listOf(1f, 2f)) {
                val next = WindowCase(width, height, scale)
                compose.runOnIdle { window = next }
                compose.waitForIdle()
                val viewport = compose.onNodeWithTag("phone_controls_viewport").fetchSemanticsNode().boundsInRoot
                for (tag in listOf("phone_controls_color_picker", "phone_controls_interval_picker")) {
                    val slider = compose.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
                    assertEquals("$tag must retain classic portrait width at $next", viewport.left, slider.left, 1.1f)
                    assertEquals("$tag must retain classic portrait width at $next", viewport.right, slider.right, 1.1f)
                }
                val controlInset = with(checkNotNull(density)) { 12.dp.toPx() }
                assertEquals("Wider sliders must not move the left controls", viewport.left + controlInset,
                    actionNode(0).fetchSemanticsNode().boundsInRoot.left, 1.1f)
                assertEquals("Wider sliders must not move the right controls", viewport.right - controlInset,
                    actionNode(2).fetchSemanticsNode().boundsInRoot.right, 1.1f)
                assertControlsFit(next.toString(), checkNotNull(density))
            }
        }
    }

    /** Taps the upper and lower edges of each 48 dp action target, outside the smaller painted pill. */
    @Test fun classicPortraitPillsKeepTheirFullHeightTouchTargets() {
        var density: Density? = null
        compose.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(DpSize(393.dp, 700.dp)) then
                    DeviceConfigurationOverride.FontScale(2f),
            ) {
                val currentDensity = LocalDensity.current
                SideEffect { density = currentDensity }
                TestControls()
            }
        }
        val oneDp = with(checkNotNull(density)) { 1.dp.toPx() }
        for (index in 0 until 4) {
            val button = actionNode(index)
            val bounds = button.fetchSemanticsNode().boundsInRoot
            button.assertIsOff()
            button.performTouchInput { click(Offset(bounds.width / 2f, oneDp)) }
            button.assertIsOn()
            button.performTouchInput { click(Offset(bounds.width / 2f, bounds.height - oneDp)) }
            button.assertIsOff()
        }
        assertControlsFit("393x700dp classic portrait touch edges, fontScale=2.0", checkNotNull(density))
    }

    /** Preserves green selection and a contained, single-line SOS label while resizing at 200% font. */
    @Test fun selectedSignalAndLargeSosLabelFitAfterResizing() {
        var window by mutableStateOf(WindowCase(393, 700, 2f))
        var density: Density? = null
        compose.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(window.size) then
                    DeviceConfigurationOverride.FontScale(window.fontScale),
            ) {
                val currentDensity = LocalDensity.current
                SideEffect { density = currentDensity }
                TestControls(sosOn = true)
            }
        }
        val green = signalNode(R.string.green_signal)
        green.performClick().assertIsSelected()
        for ((width, height) in listOf(320 to 240, 320 to 280, 320 to 308, 800 to 320, 852 to 760)) {
            val nextWindow = WindowCase(width, height, 2f)
            compose.runOnIdle { window = nextWindow }
            compose.waitForIdle()
            green.assertIsSelected()
            assertControlsFit(nextWindow.toString(), checkNotNull(density))
            val label = compose.onNodeWithText(context.getString(R.string.sos_label), useUnmergedTree = true)
            val layouts = mutableListOf<TextLayoutResult>()
            label.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            assertTrue("SOS text layout was not available for $nextWindow", layouts.isNotEmpty())
            layouts.forEach {
                assertFalse("SOS label overflowed at $nextWindow: size=${it.size}, width=${it.didOverflowWidth}, height=${it.didOverflowHeight}", it.hasVisualOverflow)
                assertEquals("SOS label wrapped at $nextWindow", 1, it.lineCount)
            }
            assertContained(
                "SOS label at $nextWindow", label.fetchSemanticsNode().boundsInRoot,
                green.fetchSemanticsNode().boundsInRoot,
            )
        }
    }

    /** Checks an absent torch leaves SOS in its lower-left slot, aligned with Blink. */
    @Test fun missingTorchKeepsSosOnTheLeftAlignedWithBlink() {
        compose.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(DpSize(320.dp, 480.dp)) then
                    DeviceConfigurationOverride.FontScale(2f),
            ) {
                TestControls(hasTorch = false)
            }
        }
        compose.onAllNodes(hasTestTag("adaptive_test_action_0")).assertCountEquals(0)
        val sos = compose.onNodeWithTag("adaptive_test_action_1").fetchSemanticsNode().boundsInRoot
        val sound = compose.onNodeWithTag("adaptive_test_action_2").fetchSemanticsNode().boundsInRoot
        val blink = compose.onNodeWithTag("adaptive_test_action_3").fetchSemanticsNode().boundsInRoot
        val green = signalNode(R.string.green_signal).fetchSemanticsNode().boundsInRoot
        assertTrue("SOS moved out of its left column", sos.right < green.left)
        assertTrue("Sound moved out of its right column", sound.left > green.right)
        assertTrue("Blink moved out of its right column", blink.left > green.right)
        assertEquals("Missing torch moved SOS away from the Blink row", blink.top, sos.top, 1.1f)
        assertTrue("Sound must remain above Blink", sound.bottom <= blink.top)
    }

    /** Verifies real edge touches change both slider values in paired and stacked arrangements. */
    @Test fun sliderTopAndBottomEdgesAcceptTouchesWithinReservedTargets() {
        var window by mutableStateOf(WindowCase(320, 240, 2f))
        var density: Density? = null
        val colorChanges = mutableListOf<Float>()
        val intervalChanges = mutableListOf<Float>()
        compose.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(window.size) then
                    DeviceConfigurationOverride.FontScale(window.fontScale),
            ) {
                val currentDensity = LocalDensity.current
                SideEffect { density = currentDensity }
                TestControls(
                    onColorChanged = { colorChanges += it },
                    onIntervalChanged = { intervalChanges += it },
                )
            }
        }
        // Exercise both paired and stacked sliders without changing global device settings.
        for (nextWindow in listOf(WindowCase(320, 240, 2f), WindowCase(393, 700, 1f))) {
            compose.runOnIdle { window = nextWindow }
            compose.waitForIdle()
            val oneDp = with(checkNotNull(density)) { 1.dp.toPx() }
            for ((tag, changes) in listOf(
                "phone_controls_color_picker" to colorChanges,
                "phone_controls_interval_picker" to intervalChanges,
            )) {
                val slot = compose.onNodeWithTag(tag)
                val bounds = slot.fetchSemanticsNode().boundsInRoot
                val range = sliderNode(tag).fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo]
                var before = range.current
                var callbackCount = changes.size
                slot.performTouchInput { click(Offset(bounds.width * 0.75f, oneDp)) }
                compose.waitForIdle()
                val afterTop = sliderNode(tag).fetchSemanticsNode()
                    .config[SemanticsProperties.ProgressBarRangeInfo].current
                assertTrue("Top edge did not reach $tag at $nextWindow", changes.size > callbackCount)
                assertTrue("Top edge did not change $tag at $nextWindow", abs(afterTop - before) > 0.01f)

                before = afterTop
                callbackCount = changes.size
                slot.performTouchInput { click(Offset(bounds.width * 0.25f, bounds.height - oneDp)) }
                compose.waitForIdle()
                val afterBottom = sliderNode(tag).fetchSemanticsNode()
                    .config[SemanticsProperties.ProgressBarRangeInfo].current
                assertTrue("Bottom edge did not reach $tag at $nextWindow", changes.size > callbackCount)
                assertTrue("Bottom edge did not change $tag at $nextWindow", abs(afterBottom - before) > 0.01f)
            }
        }
    }

    /**
     * Finds a selector by its localized label and selected-state semantics, excluding the slider.
     *
     * @param label String resource ID used by the selector's content description.
     * @return The matching selector interaction; assertions resolve its semantics node.
     */
    private fun signalNode(label: Int) = compose.onNode(
        hasContentDescription(context.getString(label)) and
            SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected),
    )

    /**
     * Finds the interactive toggle inside the tagged torch/SOS/sound/Blink fixture slot.
     *
     * @param index Fixture slot: 0 for torch, 1 for SOS, 2 for sound and 3 for Blink.
     * @return The toggle interaction inside that slot.
     */
    private fun actionNode(index: Int) = compose.onNode(
        hasAnyAncestor(hasTestTag("adaptive_test_action_$index")) and
            SemanticsMatcher.keyIsDefined(SemanticsProperties.ToggleableState),
    )

    /**
     * Finds the range-bearing slider inside a tagged reserved slot, rather than the slot itself.
     *
     * @param slotTag Test tag of the color or interval slider's parent slot.
     * @return The slider interaction used for range and touch assertions.
     */
    private fun sliderNode(slotTag: String) = compose.onNode(
        hasAnyAncestor(hasTestTag(slotTag)) and
            SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo),
    )

    /**
     * Checks shape, minimum targets, containment, classic placement and non-overlap for a case.
     *
     * Slider layout bounds and reserved targets are checked separately because Material can
     * expand semantic range bounds around a custom track. Edge-touch tests verify actual input.
     *
     * @param case Window/font description included in assertion failures.
     * @param density Actual composition density used to convert 48 dp to pixels.
     */
    private fun assertControlsFit(case: String, density: Density) {
        val viewport = compose.onNodeWithTag("phone_controls_viewport").fetchSemanticsNode().boundsInRoot
        val minimumTarget = with(density) { 48.dp.toPx() }
        val circles = listOf(R.string.red_signal, R.string.custom_color_signal, R.string.green_signal)
            .map { id ->
                val label = context.getString(id)
                val bounds = signalNode(id).fetchSemanticsNode().boundsInRoot
                assertTrue("$label is not square at $case: $bounds", abs(bounds.width - bounds.height) <= 1.1f)
                assertMinimumTarget("$label at $case", bounds, minimumTarget)
                assertContained("$label at $case", bounds, viewport)
                bounds
            }
        circles.drop(1).forEach {
            assertEquals("Signal sizes differ at $case", circles.first().width, it.width, 1.1f)
        }
        val sliders = compose.onAllNodes(
            SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo),
        ).fetchSemanticsNodes()
        assertEquals("Both sliders must be present at $case", 2, sliders.size)
        val sliderTargets = listOf(
            "phone_controls_color_picker" to R.string.custom_color_signal,
            "phone_controls_interval_picker" to R.string.signal_interval,
        ).map { (tag, label) ->
            val target = compose.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
            assertMinimumTarget("Slider target at $case", target, minimumTarget)
            assertContained("Slider target at $case", target, viewport)
            val slider = sliderNode(tag).fetchSemanticsNode()
            assertTrue("Slider cannot be adjusted accessibly at $case", slider.config.contains(SemanticsActions.SetProgress))
            assertTrue(
                "Slider label is missing at $case",
                context.getString(label) in slider.config[SemanticsProperties.ContentDescription],
            )
            val range = slider.config[SemanticsProperties.ProgressBarRangeInfo]
            assertTrue(
                "Non-finite slider range or value at $case",
                range.current.isFinite() && range.range.start.isFinite() && range.range.endInclusive.isFinite(),
            )
            assertTrue("Invalid slider range at $case", range.range.endInclusive > range.range.start)
            assertTrue("Slider value is outside its range at $case", range.current in range.range)
            // Material expands the range semantics horizontally beyond its painted layout.
            // Full-width classic sliders should fit by layout, with their reserved 48dp
            // targets and real edge touches checked separately.
            assertContained("Slider layout at $case", slider.layoutInfo.coordinates.boundsInRoot(), viewport)
            target
        }
        val expanded = minOf(viewport.width, viewport.height) >= with(density) { 600.dp.toPx() }
        val visualWidth = with(density) { (if (expanded) 100.dp else 80.dp).toPx() }
        val visualHeight = with(density) { (if (expanded) 48.dp else 40.dp).toPx() }
        val actions = (0 until 4).map { index ->
            val target = actionNode(index).fetchSemanticsNode().boundsInRoot
            assertMinimumTarget("Action $index at $case", target, minimumTarget)
            assertContained("Action $index at $case", target, viewport)
            val surface = compose.onNode(
                hasTestTag("phone_toggle_surface") and hasAnyAncestor(hasTestTag("adaptive_test_action_$index")),
                useUnmergedTree = true,
            ).fetchSemanticsNode().boundsInRoot
            assertEquals("Classic pill width changed at $case", visualWidth, surface.width, 1.1f)
            assertEquals("Classic pill height changed at $case", visualHeight, surface.height, 1.1f)
            assertContained("Pill surface at $case", surface, target)
            target
        }
        val selectorLeft = circles.minOf { it.left }
        val selectorRight = circles.maxOf { it.right }
        actions.take(2).forEach {
            assertTrue("Torch/SOS must stay left of the selectors at $case", it.right < selectorLeft)
        }
        actions.drop(2).forEach {
            assertTrue("Sound/Blink must stay right of the selectors at $case", it.left > selectorRight)
        }
        if (expanded) {
            val leftMidpoint = (viewport.left + selectorLeft) / 2f
            val rightMidpoint = (selectorRight + viewport.right) / 2f
            actions.take(2).forEach {
                assertEquals("Left controls must sit halfway between the edge and colour column at $case", leftMidpoint, it.center.x, 1.5f)
            }
            actions.drop(2).forEach {
                assertEquals("Right controls must sit halfway between the edge and colour column at $case", rightMidpoint, it.center.x, 1.5f)
            }
        }
        assertTrue("Torch must remain above SOS at $case", actions[0].bottom <= actions[1].top)
        assertTrue("Sound must remain above Blink at $case", actions[2].bottom <= actions[3].top)
        assertEquals("Torch/Sound rows differ at $case", actions[0].top, actions[2].top, 1.1f)
        assertEquals("SOS/Blink rows differ at $case", actions[1].top, actions[3].top, 1.1f)
        if (viewport.height > with(density) { 320.dp.toPx() }) {
            circles.drop(1).forEach {
                assertEquals("Tall windows must retain the central colour column at $case", circles[0].center.x, it.center.x, 1.1f)
            }
            assertTrue("Red/custom/green order changed at $case", circles[0].bottom <= circles[1].top && circles[1].bottom <= circles[2].top)
        }
        // Material sliders intentionally expose bounds around the custom thumb/track. Their
        // reserved targets are checked here; the edge-touch test proves those targets accept input.
        val interactiveBounds = circles + sliderTargets + actions
        interactiveBounds.forEachIndexed { index, bounds ->
            interactiveBounds.drop(index + 1).forEach { other ->
                assertFalse("Controls overlap at $case: $bounds and $other", bounds.overlaps(other))
            }
        }
        compose.onAllNodes(
            SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange),
        ).assertCountEquals(0)
    }

    /**
     * Checks both target dimensions against the pixel minimum, allowing 1.1 pixels for rounding.
     *
     * @param label Control/case description for failures.
     * @param bounds Semantic input bounds in root coordinates.
     * @param minimum Pixel equivalent of the required 48 dp target.
     */
    private fun assertMinimumTarget(label: String, bounds: Rect, minimum: Float) {
        assertTrue("$label is narrower than 48dp: $bounds", bounds.width + 1.1f >= minimum)
        assertTrue("$label is shorter than 48dp: $bounds", bounds.height + 1.1f >= minimum)
    }

    /**
     * Asserts all child edges are inside the parent, with a 1.1-pixel measurement tolerance.
     *
     * @param label Control/case description for failures.
     * @param child Bounds to check.
     * @param parent Container bounds in the same root coordinates.
     */
    private fun assertContained(label: String, child: Rect, parent: Rect) {
        assertTrue(
            "$label is clipped or outside its container: $child within $parent",
            child.left >= parent.left - 1.1f && child.top >= parent.top - 1.1f &&
                child.right <= parent.right + 1.1f && child.bottom <= parent.bottom + 1.1f,
        )
    }

    /**
     * Assembles real controls with local test state and a stable, non-dynamic Material theme.
     *
     * @param sosOn Whether selected colour controls display the SOS label.
     * @param hasTorch Whether the upper-left fixture action exists.
     * @param onColorChanged Records colour-slider input without persistence or communication.
     * @param onIntervalChanged Records interval-slider input without starting a signal.
     */
    @Composable private fun TestControls(
        sosOn: Boolean = false,
        hasTorch: Boolean = true,
        onColorChanged: (Float) -> Unit = {},
        onIntervalChanged: (Float) -> Unit = {},
    ) {
        var selected by remember { mutableStateOf(R.string.red_signal) }
        var colorProgress by remember { mutableStateOf(0f) }
        var intervalProgress by remember { mutableStateOf(500f) }
        val intervalDescription = stringResource(R.string.signal_interval)
        LightSignalNewTheme(dynamicColor = false) {
            PhoneControlsLayout(
                colorPicker = {
                    PhoneColorPickerSlider(
                        progress = colorProgress,
                        onProgressChanged = {
                            colorProgress = it
                            onColorChanged(it)
                        },
                        onValueChangeFinished = {},
                    )
                },
                intervalPicker = {
                    Slider(
                        value = intervalProgress,
                        onValueChange = {
                            intervalProgress = it
                            onIntervalChanged(it)
                        },
                        valueRange = 100f..1000f,
                        modifier = Modifier.semantics { contentDescription = intervalDescription },
                    )
                },
                flashButton = { width, height -> if (hasTorch) TestAction(0, width, height) },
                sosButton = { width, height -> TestAction(1, width, height) },
                soundButton = { width, height -> TestAction(2, width, height) },
                blinkButton = { width, height -> TestAction(3, width, height) },
                redSignal = { size ->
                    TestSignal(R.string.red_signal, Color.Red, size, selected, sosOn) { selected = R.string.red_signal }
                },
                middleSignal = { size ->
                    TestSignal(R.string.custom_color_signal, Color.Blue, size, selected, sosOn) { selected = R.string.custom_color_signal }
                },
                greenSignal = { size ->
                    TestSignal(R.string.green_signal, Color.Green, size, selected, sosOn) { selected = R.string.green_signal }
                },
            )
        }
    }

    /**
     * Draws a production pill toggle with a local checked state for touch-target assertions.
     *
     * @param index Stable fixture slot: torch 0, SOS 1, sound 2 or Blink 3.
     * @param width Visual pill width supplied by the adaptive layout.
     * @param height Visual pill height supplied by the adaptive layout.
     */
    @Composable private fun TestAction(index: Int, width: Dp, height: Dp) {
        var checked by remember { mutableStateOf(false) }
        val label = listOf(R.string.flashlight, R.string.sos_signal, R.string.sound_selection, R.string.blink_signal)[index]
        Box(Modifier.testTag("adaptive_test_action_$index")) {
            LSToggleButton(
                toggleBtnWidth = width,
                toggleBtnHeight = height,
                checkedBtn = checked,
                onCheckedChange = { checked = it },
                icon = ImageVector.vectorResource(R.drawable.ic_arrow_forward_24),
                contentDescriptionRes = label,
                modifier = Modifier.size(30.dp),
            )
        }
    }

    /**
     * Draws a production colour selector with fixture-owned selection and a steady lit phase.
     *
     * @param label Localized label resource, also used as this selector's fixture identity.
     * @param color Fixed fixture fill colour.
     * @param size Shared diameter calculated by the production layout.
     * @param selected Currently selected fixture identity.
     * @param sosOn Whether to render the selected SOS label.
     * @param onClick Changes fixture selection when clicked.
     */
    @Composable private fun TestSignal(
        label: Int, color: Color, size: Dp, selected: Int, sosOn: Boolean, onClick: () -> Unit,
    ) {
        PhoneColorButton(
            sosOn = sosOn, flashOn = false, color = color, isActive = selected == label,
            blinkOn = false, blinkActive = true, labelRes = label, onClick = onClick, size = size,
        )
    }

    /**
     * Configuration applied to the composition rather than to the emulator's global settings.
     *
     * @property width Forced width in dp.
     * @property height Forced height in dp.
     * @property fontScale Font multiplier; the matrix uses 1 for normal and 2 for 200%.
     */
    private data class WindowCase(val width: Int, val height: Int, val fontScale: Float) {
        /** Forced dimensions converted to Compose dp units for the test override. */
        val size get() = DpSize(width.dp, height.dp)
        /** Identifies the window and font setting in failed matrix assertions. */
        override fun toString() = "${width}x${height}dp, fontScale=$fontScale"
    }
}
