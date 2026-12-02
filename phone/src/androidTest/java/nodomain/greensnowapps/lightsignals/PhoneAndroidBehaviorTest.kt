@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package nodomain.greensnowapps.lightsignals

import android.Manifest
import android.app.UiAutomation
import android.provider.Settings
import android.view.Surface
import androidx.test.platform.app.InstrumentationRegistry
import android.content.res.Configuration
import android.view.WindowManager
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import android.app.Notification
import android.app.NotificationManager
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.filters.SdkSuppress
import androidx.test.core.app.takeScreenshot
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import java.util.regex.Pattern
import javax.inject.Inject
import nodomain.greensnowapps.lightsignals.model.FlashLightService
import nodomain.greensnowapps.lightsignals.model.PhoneControlRepository
import nodomain.greensnowapps.lightsignals.model.PhoneTorchAvailability
import nodomain.greensnowapps.lightsignals.model.PhoneTorchDriver
import nodomain.greensnowapps.lightsignals.ui.viewmodels.PhoneMainViewModel.Companion.Active
import nodomain.greensnowapps.lightsignals.testing.DeviceTestSupport
import nodomain.greensnowapps.lightsignals.testing.DeviceTestSupport.assertPermissionDenied
import nodomain.greensnowapps.lightsignals.testing.DeviceTestSupport.context
import nodomain.greensnowapps.lightsignals.testing.DeviceTestSupport.device
import nodomain.greensnowapps.lightsignals.testing.DeviceTestSupport.eventually
import nodomain.greensnowapps.lightsignals.testing.DeviceTestSupport.grantPermission
import nodomain.greensnowapps.lightsignals.testing.DeviceTestSupport.focusTask
import nodomain.greensnowapps.lightsignals.testing.DeviceTestSupport.onMain
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Verifies phone Activity, notification, foreground-service and recording-torch behavior.
 *
 * Runs Android lifecycle, permission and window code in the isolated test app. Hilt replaces
 * only torch discovery/writes with a recording backend, so LED phase assertions check requested
 * writes rather than emitted light. Activity cleanup waits for service, notification and CPU-lock
 * release. Separate hardware tests exercise the real camera service.
 */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
@LargeTest
class PhoneAndroidBehaviorTest {
    /**
     * JUnit rule that initializes and injects the Hilt test component.
     */
    @get:Rule(order = 0) val hilt = HiltAndroidRule(this)
    /**
     * JUnit rule used to query and operate the target app's Compose UI.
     */
    @get:Rule(order = 1) val compose = createEmptyComposeRule()

    /**
     * Thread-safe ordered recording of fake torch writes made by the isolated service tests.
     */
    private val writes = CopyOnWriteArrayList<Boolean>()
    /**
     * Atomic fake hardware state updated by the test torch driver.
     */
    private val torchEnabled = AtomicBoolean(false)
    /**
     * Atomic switch that makes the fake torch driver reject an on-write.
     */
    private val failEnable = AtomicBoolean(false)

    /**
     * Hilt test binding that makes torch controls available without requiring real hardware.
     */
    // An emulator need not advertise a physical flash to test the recording LED UI.
    @BindValue @JvmField val torchAvailability = PhoneTorchAvailability { true }

    /**
     * Test binding that records serialized writes and can reject enables without touching an LED.
     */
    // Android starts the real service and checks real permissions. Only the LED is replaced.
    @BindValue @JvmField val torchDriver = PhoneTorchDriver { enabled ->
        writes += enabled
        if (enabled && failEnable.get()) false else {
            torchEnabled.set(enabled)
            true
        }
    }

    /**
     * Real phone state owner used to request modes and inspect service-failure recovery.
     */
    @Inject lateinit var controls: PhoneControlRepository
    /**
     * Test-owned ActivityScenario, closed and cleared during cleanup.
     */
    private var scenario: ActivityScenario<PhoneMainActivity>? = null
    /**
     * Fully qualified torch-service class name used by service-state assertions.
     */
    private val serviceName get() = FlashLightService::class.java.name
    /**
     * Target application notification manager used to verify foreground notification cleanup.
     */
    private val notifications get() = context.getSystemService(NotificationManager::class.java)

    /**
     * Prepares the isolated test application, bindings and device state before each case.
     */
    @Before fun inject() {
        device.wakeUp()
        hilt.inject()
        assertCameraPermissionAbsent()
    }

    /**
     * Stops test-owned signals and restores test-owned Activity, service or device resources
     * after each case.
     */
    @After fun cleanup() {
        device.wakeUp()
        scenario?.close()
        if (!this::controls.isInitialized) return
        onMain { controls.clearAll() }
        eventually("Torch service survived test cleanup") {
            !DeviceTestSupport.serviceRunning(serviceName) && !torchEnabled.get() && !signalCpuLockHeld()
        }
    }

    /**
     * Verifies that merged manifest does not request camera permission.
     */
    @Test fun mergedManifestDoesNotRequestCameraPermission() {
        assertCameraPermissionAbsent()
    }

    /**
     * Verifies that torch starts without camera permission or camera explanation.
     */
    @Test fun torchStartsWithoutCameraPermissionOrCameraExplanation() {
        grantNotifications()
        launchPhone()
        clickTorch()
        awaitTorchRunning()
        assertCameraPermissionAbsent()
        clickTorch()
        awaitTorchStopped()
    }

    /**
     * Verifies that foreground notification works without camera permission.
     */
    @Test fun foregroundNotificationWorksWithoutCameraPermission() {
        grantNotifications()
        launchPhone()
        clickTorch()
        awaitTorchRunning()
        eventually("Foreground notification was not posted") {
            notifications.activeNotifications.any { it.id == NOTIF_ID }
        }
        val notification = notifications.activeNotifications.single { it.id == NOTIF_ID }.notification
        assertEquals(text(R.string.notification_title), notification.extras.getString(Notification.EXTRA_TITLE))
        assertTrue(notification.flags and Notification.FLAG_ONGOING_EVENT != 0)
        assertTrue(notification.flags and Notification.FLAG_FOREGROUND_SERVICE != 0)
        val pendingIntent = checkNotNull(notification.contentIntent) { "Notification has no launch intent" }
        if (Build.VERSION.SDK_INT >= 26) assertEquals("light_signals_channel_id", notification.channelId)
        if (Build.VERSION.SDK_INT >= 31) assertTrue(pendingIntent.isImmutable)
        assertCameraPermissionAbsent()
    }

    /**
     * Verifies that denying notifications does not stop torch or repeat the prompt on
     * relaunch.
     */
    @Test @SdkSuppress(minSdkVersion = 33)
    fun denyingNotificationsDoesNotStopTorchOrRepeatThePromptOnRelaunch() {
        assertPermissionDenied(Manifest.permission.POST_NOTIFICATIONS)
        launchPhone()
        clickTorch()
        permissionButton("permission_deny_button").click()
        awaitTorchRunning()
        assertPermissionDenied(Manifest.permission.POST_NOTIFICATIONS)
        assertCameraPermissionAbsent()
        scenario!!.close()
        scenario = null
        awaitTorchStopped()
        launchPhone()
        clickTorch()
        awaitTorchRunning()
        DeviceTestSupport.instrumentation.waitForIdleSync()
        assertFalse("Notification permission was automatically requested again",
            device.hasObject(By.res(Pattern.compile(".*:id/permission_deny_button"))))
        clickTorch()
        awaitTorchStopped()
    }

    /**
     * Verifies that granting notifications posts the notification for the running torch.
     */
    @Test @SdkSuppress(minSdkVersion = 33)
    fun grantingNotificationsPostsTheNotificationForTheRunningTorch() {
        assertPermissionDenied(Manifest.permission.POST_NOTIFICATIONS)
        launchPhone()
        clickTorch()
        awaitTorchRunning()
        permissionButton("permission_allow_button").click()
        eventually("The running torch did not post its notification after permission was granted") {
            notifications.activeNotifications.any {
                it.id == NOTIF_ID && it.notification.flags and Notification.FLAG_FOREGROUND_SERVICE != 0
            }
        }
        assertEquals(PackageManager.PERMISSION_GRANTED,
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS))
        awaitTorchRunning()
        assertCameraPermissionAbsent()
        clickTorch()
        awaitTorchStopped()
    }

    /**
     * Verifies that leaving the activity keeps an explicit torch request running.
     */
    @Test fun leavingTheActivityKeepsAnExplicitTorchRequestRunning() {
        grantNotifications()
        launchPhone()
        clickTorch()
        awaitTorchRunning()
        var taskId = -1
        lateinit var activityLifecycle: Lifecycle
        scenario!!.onActivity {
            taskId = it.taskId
            activityLifecycle = it.lifecycle
        }
        device.pressHome()
        eventually("Phone Activity did not stop after Home") { onMain { activityLifecycle.currentState == Lifecycle.State.CREATED } }
        assertTrue(controls.flashOn.value)
        assertTrue(torchEnabled.get())
        assertTrue(DeviceTestSupport.serviceRunning(serviceName, foregroundOnly = true))
        focusTask(taskId)
        eventually("Phone Activity did not resume") { onMain { activityLifecycle.currentState == Lifecycle.State.RESUMED } }
        clickTorch()
        awaitTorchStopped()
    }

    /**
     * Verifies that finishing the activity stops torch service and removes notification.
     */
    @Test fun finishingTheActivityStopsTorchServiceAndRemovesNotification() {
        grantNotifications()
        launchPhone()
        onMain { controls.setBlinking(true, 200) }
        clickTorch()
        awaitTorchRunning()
        eventually("Blinking did not acquire its CPU lock") { signalCpuLockHeld() }
        scenario!!.close()
        scenario = null
        awaitTorchStopped()
        assertTrue(writes.contains(false))
    }

    /**
     * Verifies that blinking continues with screen off and steady mode releases the CPU lock.
     */
    @Test fun blinkingContinuesWithScreenOffAndSteadyModeReleasesTheCpuLock() {
        grantNotifications()
        launchPhone()
        clickTorch()
        awaitTorchRunning()
        assertFalse("Steady torch unnecessarily holds a CPU lock", signalCpuLockHeld())
        onMain { controls.setBlinking(true, 200) }
        eventually("Blinking did not acquire its CPU lock") { signalCpuLockHeld() }
        try {
            device.sleep()
            awaitScreenOffPhases()
            onMain { controls.setBlinking(false, 200) }
            eventually("Changing to steady torch did not release its CPU lock") {
                !signalCpuLockHeld() && torchEnabled.get() && controls.flashOn.value
            }
            assertTrue(DeviceTestSupport.serviceRunning(serviceName, foregroundOnly = true))
            onMain { controls.setFlash(false) }
            awaitTorchStopped()
        } finally {
            device.wakeUp()
        }
    }

    /**
     * Verifies that SOS continues with screen off and stopping releases the CPU lock.
     */
    @Test fun sosContinuesWithScreenOffAndStoppingReleasesTheCpuLock() {
        grantNotifications()
        launchPhone()
        clickTorch()
        awaitTorchRunning()
        onMain { controls.switchSOS(true) }
        eventually("SOS did not acquire its CPU lock") { signalCpuLockHeld() }
        try {
            device.sleep()
            awaitScreenOffPhases()
            onMain { controls.setFlash(false) }
            awaitTorchStopped()
        } finally {
            device.wakeUp()
        }
    }

    /**
     * Verifies that failed blinking torch releases the CPU lock and stops the service.
     */
    @Test fun failedBlinkingTorchReleasesTheCpuLockAndStopsTheService() {
        grantNotifications()
        launchPhone()
        onMain { controls.setBlinking(true, 200) }
        failEnable.set(true)
        clickTorch()
        eventually("Blinking service never attempted to enable the torch") { writes.contains(true) }
        awaitTorchStopped()
    }

    /** Exercises real window insets, icon appearance and the full-window signal page. */
    @Test
    @Suppress("DEPRECATION")
    fun edgeToEdgeKeepsControlsSafeAndSignalPageFullWindow() {
        launchPhone()
        compose.onNodeWithTag("phone_controls_viewport").assertIsDisplayed()
        awaitSystemBarsVisible(true)
        var safeBounds = Rect.Zero
        var windowWidth = 0
        var windowHeight = 0
        val windowOrigin = IntArray(2)
        scenario!!.onActivity { activity ->
            val decor = activity.window.decorView
            val windowInsets = checkNotNull(ViewCompat.getRootWindowInsets(decor))
            val insets = windowInsets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout(),
            )
            windowWidth = decor.width
            windowHeight = decor.height
            decor.getLocationOnScreen(windowOrigin)
            safeBounds = Rect(
                insets.left.toFloat(), insets.top.toFloat(),
                (windowWidth - insets.right).toFloat(), (windowHeight - insets.bottom).toFloat(),
            )
            if (Build.VERSION.SDK_INT >= 28) {
                val expectedCutoutMode = if (Build.VERSION.SDK_INT >= 30) {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                } else {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
                assertEquals(expectedCutoutMode, activity.window.attributes.layoutInDisplayCutoutMode)
            }
            val darkIcons = activity.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK !=
                Configuration.UI_MODE_NIGHT_YES
            val controller = WindowCompat.getInsetsController(activity.window, decor)
            assertEquals("Status icon appearance does not match the system theme", darkIcons, controller.isAppearanceLightStatusBars)
            // Controls pairs theme-based icons with its navigation contrast protection.
            val tappable = windowInsets.getInsets(WindowInsetsCompat.Type.tappableElement())
            val hasNavigationButtons = tappable.left > 0 || tappable.right > 0 || tappable.bottom > 0
            val darkNavigationIcons = Build.VERSION.SDK_INT >= 26 && darkIcons
            assertEquals("Navigation icon appearance does not match the navigation mode/theme", darkNavigationIcons, controller.isAppearanceLightNavigationBars)
            if (Build.VERSION.SDK_INT >= 29) {
                assertEquals("Navigation contrast protection does not match the theme/mode",
                    !darkIcons || !hasNavigationButtons, activity.window.isNavigationBarContrastEnforced)
            }
        }
        /**
         * Checks root-coordinate bounds against the latest visible bars/cutout inset rectangle.
         *
         * @param label Element description included in a failure.
         * @param bounds Measured element bounds, allowing two pixels of rounding tolerance.
         */
        fun assertSafe(label: String, bounds: Rect) {
            assertTrue("$label overlaps system bars/cutout: $bounds in $safeBounds",
                bounds.left >= safeBounds.left - 2 && bounds.top >= safeBounds.top - 2 &&
                    bounds.right <= safeBounds.right + 2 && bounds.bottom <= safeBounds.bottom + 2)
        }
        val controls = compose.onAllNodes(
            hasAnyAncestor(hasTestTag("phone_controls_viewport")) and
                SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick),
        ).fetchSemanticsNodes()
        assertTrue("The primary controls were not composed", controls.size >= 6)
        controls.forEach { assertSafe("Control", it.boundsInRoot) }
        for (tag in listOf("phone_controls_color_picker", "phone_controls_interval_picker")) {
            assertSafe(tag, compose.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot)
        }
        val indicator = compose.onNodeWithTag("phone_controls_page_indicator")
            .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val colourPicker = compose.onNodeWithTag("phone_controls_color_picker").fetchSemanticsNode().boundsInRoot
        assertTrue("Page dots overlap the colour slider", indicator.bottom <= colourPicker.top + 2)
        /**
         * Finds a clickable navigation/menu node even when the label belongs to a child icon.
         *
         * @param label Target application's localized description resource ID.
         */
        fun navigationButton(label: Int) = compose.onNode(
            hasClickAction() and (hasContentDescription(text(label)) or
                hasAnyDescendant(hasContentDescription(text(label)))),
        )
        assertSafe("Show signal", navigationButton(R.string.show_signal_page).fetchSemanticsNode().boundsInRoot)
        assertSafe("Menu", navigationButton(R.string.menu).fetchSemanticsNode().boundsInRoot)
        compose.onNodeWithContentDescription(text(R.string.green_signal)).performClick()
        navigationButton(R.string.show_signal_page).performClick()
        val signal = compose.onNodeWithTag("phone_signal_viewport").assertIsDisplayed()
        compose.onNodeWithTag("phone_signal_page_indicator").assertIsDisplayed()
        awaitSystemBarsVisible(false)
        scenario!!.onActivity { activity ->
            assertEquals(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE,
                WindowCompat.getInsetsController(activity.window, activity.window.decorView).systemBarsBehavior)
        }
        val bounds = signal.fetchSemanticsNode().boundsInRoot
        assertEquals("Signal left edge", 0f, bounds.left, 2f)
        assertEquals("Signal top edge", 0f, bounds.top, 2f)
        assertEquals("Signal window width", windowWidth.toFloat(), bounds.width, 2f)
        assertEquals("Signal window height", windowHeight.toFloat(), bounds.height, 2f)
        // PixelCopy can time out after emulator rotation. Capture the Android display
        // with AndroidX frame/drawing synchronization, then sample this window's centre.
        compose.waitUntil(timeoutMillis = 5_000) {
            val screenshot = takeScreenshot()
            try {
                val centre = screenshot.getPixel(windowOrigin[0] + windowWidth / 2, windowOrigin[1] + windowHeight / 2)
                android.graphics.Color.green(centre) > 242 && android.graphics.Color.red(centre) < 13 &&
                    android.graphics.Color.blue(centre) < 13
            } finally {
                screenshot.recycle()
            }
        }
        // Signal has hidden the bars; Controls' earlier visible-bar insets no longer
        // describe its usable area, especially on legacy Android inset implementations.
        scenario!!.onActivity { activity ->
            val decor = activity.window.decorView
            val visibility = decor.systemUiVisibility
            var visibleTypes = WindowInsetsCompat.Type.displayCutout()
            // Legacy LAYOUT_STABLE insets can still include bars hidden by these flags.
            if (Build.VERSION.SDK_INT >= 30 || visibility and android.view.View.SYSTEM_UI_FLAG_FULLSCREEN == 0) {
                visibleTypes = visibleTypes or WindowInsetsCompat.Type.statusBars()
            }
            if (Build.VERSION.SDK_INT >= 30 || visibility and android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION == 0) {
                visibleTypes = visibleTypes or WindowInsetsCompat.Type.navigationBars()
            }
            val insets = checkNotNull(ViewCompat.getRootWindowInsets(decor)).getInsets(visibleTypes)
            safeBounds = Rect(insets.left.toFloat(), insets.top.toFloat(),
                (decor.width - insets.right).toFloat(), (decor.height - insets.bottom).toFloat())
        }
        assertSafe("Back to controls", navigationButton(R.string.back_to_controls).fetchSemanticsNode().boundsInRoot)
        navigationButton(R.string.back_to_controls).performClick()
        compose.onNodeWithTag("phone_controls_viewport").assertIsDisplayed()
        awaitSystemBarsVisible(true)
    }

    /** Keeps the sound popup anchored without redistributing the adaptive action row. */
    @Test fun soundMenuStaysAnchoredToItsControl() {
        launchPhone()
        val sound = compose.onNodeWithContentDescription(text(R.string.sound_selection))
        val before = sound.fetchSemanticsNode().boundsInRoot
        sound.performClick()
        compose.onNodeWithText(text(R.string.no_sound)).assertIsDisplayed()
        assertEquals("Opening the sound menu moved its control", before, sound.fetchSemanticsNode().boundsInRoot)
        compose.onNodeWithText(text(R.string.no_sound)).performClick()
        compose.onNodeWithText(text(R.string.no_sound)).assertDoesNotExist()
    }

    /**
     * Exercises focused Enter/Escape navigation, Signal recreation and system Back.
     * Explicitly establishes keyboard focus before key input; it does not assert that Escape
     * reaches an unfocused page immediately after a touch-only navigation.
     */
    @Test fun keyboardPageNavigationAndSystemBackPreserveTheCurrentPage() {
        launchPhone()
        val next = compose.onNodeWithContentDescription(text(R.string.show_signal_page))
        assertTrue(device.pressKeyCode(android.view.KeyEvent.KEYCODE_TAB))
        next.performSemanticsAction(SemanticsActions.RequestFocus) { assertTrue(it()) }
        next.assertIsFocused()
        assertTrue(device.pressKeyCode(android.view.KeyEvent.KEYCODE_ENTER))
        val back = compose.onNodeWithContentDescription(text(R.string.back_to_controls))
        back.assertIsDisplayed()

        awaitSystemBarsVisible(false)
        scenario!!.recreate()
        back.assertIsDisplayed()
        awaitSystemBarsVisible(false)
        assertTrue(device.pressKeyCode(android.view.KeyEvent.KEYCODE_TAB))
        back.performSemanticsAction(SemanticsActions.RequestFocus) { assertTrue(it()) }
        back.assertIsFocused()
        assertTrue(device.pressKeyCode(android.view.KeyEvent.KEYCODE_ESCAPE))
        next.assertIsDisplayed()
        awaitSystemBarsVisible(true)

        next.performClick()
        back.assertIsDisplayed()
        back.performSemanticsAction(SemanticsActions.RequestFocus) { assertTrue(it()) }
        back.assertIsFocused()
        assertTrue(device.pressKeyCode(android.view.KeyEvent.KEYCODE_ENTER))
        next.assertIsDisplayed()

        next.performClick()
        back.assertIsDisplayed()
        scenario!!.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        next.assertIsDisplayed()
        awaitSystemBarsVisible(true)
    }

    /**
     * Rotates the real test display in both directions while retaining Signal, green and hidden
     * bars. Restores the prior rotation and automatic-rotation mode in finally, including failure.
     */
    @Test fun signalPageAndColourSurviveRotationInBothDirections() {
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        val originalRotation = device.displayRotation
        val automaticRotation = Settings.System.getInt(
            context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 1,
        ) == 1
        try {
            assertTrue(automation.setRotation(UiAutomation.ROTATION_FREEZE_0))
            eventually("Display did not become portrait") { device.displayRotation == Surface.ROTATION_0 }
            launchPhone()
            compose.onNodeWithContentDescription(text(R.string.green_signal)).performClick()
            compose.onNodeWithContentDescription(text(R.string.show_signal_page)).performClick()
            val back = compose.onNodeWithContentDescription(text(R.string.back_to_controls))
            back.assertIsDisplayed()
            awaitSystemBarsVisible(false)
            for (rotation in listOf(Surface.ROTATION_90, Surface.ROTATION_0)) {
                assertTrue(automation.setRotation(rotation))
                eventually("Display did not reach rotation $rotation") { device.displayRotation == rotation }
                compose.waitForIdle()
                device.waitForIdle()
                back.assertIsDisplayed()
                assertEquals("Rotation changed the selected page", 1, controls.screenIndex.value)
                assertEquals("Rotation changed the selected colour", Active.GREEN, controls.activeButton.value)
                awaitSystemBarsVisible(false)
            }
            back.performClick()
            compose.onNodeWithContentDescription(text(R.string.green_signal)).assertIsSelected()
            awaitSystemBarsVisible(true)
        } finally {
            automation.setRotation(originalRotation)
            if (automaticRotation) automation.setRotation(UiAutomation.ROTATION_UNFREEZE)
        }
    }

    /**
     * Verifies that recreation preserves screen selection and blink mode.
     */
    @Test fun recreationPreservesScreenSelectionAndBlinkMode() {
        launchPhone()
        compose.onNodeWithContentDescription(text(R.string.green_signal)).performClick()
        compose.onNodeWithContentDescription(text(R.string.blink_signal)).performClick()
        assertTrue(controls.blinkOn.value)
        scenario!!.recreate()
        awaitMainControls()
        compose.onNodeWithContentDescription(text(R.string.green_signal)).assertIsSelected()
        compose.onNodeWithContentDescription(text(R.string.blink_signal)).assertIsOn()
        assertTrue(controls.blinkOn.value)
        assertFalse(controls.flashOn.value)
    }

    /**
     * Verifies that unavailable torch stops the real service and recovers UI state.
     */
    @Test fun unavailableTorchStopsTheRealServiceAndRecoversUiState() {
        grantNotifications()
        failEnable.set(true)
        launchPhone()
        clickTorch()
        eventually("Service never attempted to enable the torch") { writes.contains(true) }
        awaitTorchStopped()
        assertFalse(controls.flashOn.value)
    }

    /**
     * Launches the isolated phone Activity, retains its scenario and waits for control
     * semantics.
     *
     * Call on the instrumentation test thread with the device available for UI interaction.
     */
    private fun launchPhone() {
        scenario = ActivityScenario.launch(PhoneMainActivity::class.java)
        awaitMainControls()
    }

    /**
     * Waits up to 15 seconds on the test thread for the localized flashlight control to appear.
     */
    private fun awaitMainControls() {
        compose.waitUntil(timeoutMillis = 15_000) {
            compose.onAllNodesWithContentDescription(text(R.string.flashlight))
                .fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
        }
    }

    /**
     * Clicks the localized flashlight control through the Compose test rule.
     *
     * @return The clicked semantics interaction for optional chained assertions.
     */
    private fun clickTorch() = compose.onNodeWithContentDescription(text(R.string.flashlight)).performClick()
    /**
     * Resolves a string from the isolated target application.
     *
     * @param id Target application string resource ID.
     * @return The localized resource text.
     */
    private fun text(id: Int) = context.getString(id)

    /**
     * Grants notification permission to the isolated target on Android 13 or later.
     *
     * Call on the instrumentation thread; earlier releases require no runtime grant.
     */
    private fun grantNotifications() {
        if (Build.VERSION.SDK_INT >= 33) grantPermission(Manifest.permission.POST_NOTIFICATIONS)
    }

    /**
     * Polls on the test thread until torch selection, recording hardware and foreground service
     * agree.
     */
    private fun awaitTorchRunning() = eventually("Torch did not enter the foreground") {
        controls.flashOn.value && torchEnabled.get() && DeviceTestSupport.serviceRunning(serviceName, true)
    }

    /**
     * Polls on the test thread until selection, recording hardware, service, notification and
     * CPU lock are off.
     */
    private fun awaitTorchStopped() = eventually("Torch service or notification survived shutdown") {
        !controls.flashOn.value && !torchEnabled.get() && !DeviceTestSupport.serviceRunning(serviceName) &&
            notifications.activeNotifications.none { it.id == NOTIF_ID } && !signalCpuLockHeld()
    }

    /**
     * Inspects dumpsys power for the isolated service's partial wake-lock tag on the test
     * thread.
     *
     * @return True when the service's tagged partial wake lock is reported held.
     */
    private fun signalCpuLockHeld(): Boolean {
        val tag = "${context.packageName}:FlashLightService"
        return device.executeShellCommand("dumpsys power").lineSequence().any {
            it.contains("PARTIAL_WAKE_LOCK") && it.contains(tag)
        }
    }

    /**
     * Waits for display-off state and verifies repeated fake torch phases with the CPU lock
     * held.
     *
     * Call on the instrumentation thread after requesting screen-off. Requires at least three
     * new on and off writes within the deadline and asserts that the display stays off.
     */
    private fun awaitScreenOffPhases() {
        val power = context.getSystemService(PowerManager::class.java)
        eventually("Display did not turn off") { !power.isInteractive }
        assertTrue("Service lost its CPU lock with the display off", signalCpuLockHeld())
        val before = writes.size
        eventually("LED phases stopped while the display was off", timeoutMillis = 10_000) {
            val phases = writes.drop(before)
            phases.count { it } >= 3 && phases.count { !it } >= 3
        }
        assertFalse("Display woke while checking LED phases", power.isInteractive)
        assertTrue("Service released its CPU lock during an active signal", signalCpuLockHeld())
    }

    /**
     * Waits on the test thread for a system permission button matching one of the resource
     * names.
     *
     * @param ids Alternative permission-controller resource entry names to match.
     * @return The matching system UI button.
     * @throws IllegalStateException If no matching button appears within ten seconds.
     */
    private fun permissionButton(vararg ids: String): androidx.test.uiautomator.UiObject2 {
        val pattern = Pattern.compile(".*:id/(" + ids.joinToString("|") + ")")
        return checkNotNull(device.wait(Until.findObject(By.res(pattern)), 10_000)) {
            "System permission button missing: ${ids.toList()}"
        }
    }

    /**
     * Waits for both system bars to reach the expected visibility, failing on timeout.
     *
     * Uses legacy visibility flags before API 30, where inset visibility is approximate;
     * newer runtimes report actual visibility through root window insets.
     *
     * @param visible True to await visible bars, or false to await immersive hiding.
     */
    @Suppress("DEPRECATION")
    private fun awaitSystemBarsVisible(visible: Boolean) {
        eventually("System bars did not become ${if (visible) "visible" else "hidden"}") {
            var matches = false
            scenario!!.onActivity { activity ->
                val decor = activity.window.decorView
                if (Build.VERSION.SDK_INT < 30) {
                    val flags = decor.systemUiVisibility
                    val statusHidden = flags and android.view.View.SYSTEM_UI_FLAG_FULLSCREEN != 0
                    val navigationHidden = flags and android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION != 0
                    matches = statusHidden != visible && navigationHidden != visible
                } else {
                    val insets = ViewCompat.getRootWindowInsets(decor)
                    matches = insets != null &&
                        insets.isVisible(WindowInsetsCompat.Type.statusBars()) == visible &&
                        insets.isVisible(WindowInsetsCompat.Type.navigationBars()) == visible
                }
            }
            matches
        }
    }
}
