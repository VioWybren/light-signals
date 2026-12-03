package nodomain.greensnowapps.lightsignals.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch
import nodomain.greensnowapps.lightsignals.R
import nodomain.greensnowapps.lightsignals.ui.viewmodels.PhoneMainViewModel

/**
 * Hosts the phone controls/signal pager and its navigation, lifecycle-aware state and snackbar
 * feedback. Reports the selected page to the Activity's system-bar owner.
 *
 * Waits for preference restoration, then keeps pager selection and repository state aligned.
 * Both pages remain precomposed, but only the selected page participates in keyboard focus.
 * This prevents Android 7 from moving back to an offscreen Controls slider after rotation;
 * focus eligibility within the visible page is left unchanged.
 *
 * System Back returns Signal to Controls. Escape does the same when keyboard focus is inside
 * this Compose tree; touch navigation alone need not establish that focus. Arrow clicks and
 * Quick Settings requests use the same pager. Window mode follows selection rather than whether
 * a preloaded page happens to be composed.
 *
 * @param onSignalPageChanged Receives whether the signal page is selected.
 */
@Composable
fun PhoneScreenHost(onSignalPageChanged: (Boolean) -> Unit) {
    val mainVm: PhoneMainViewModel = hiltViewModel()
    val isReady by mainVm.isReady.collectAsStateWithLifecycle()
    // The Activity retains the splash screen while settings are loading.
    if (!isReady) return
    val screenIndex by mainVm.screenIndex.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current
    val watchConnectedMessage = stringResource(R.string.snackbar_watch_control_available)

    LaunchedEffect(mainVm, lifecycleOwner, watchConnectedMessage) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            mainVm.watchConnectedEvents.collect {
                snackbarHostState.showSnackbar(watchConnectedMessage, duration = SnackbarDuration.Short)
            }
        }
    }

    val pagerState = rememberPagerState(
        initialPage = screenIndex,
        pageCount = { 2 }
    )

    // Both pages are precomposed. Fullscreen follows selection, not child composition.
    LaunchedEffect(pagerState.currentPage) {
        onSignalPageChanged(pagerState.currentPage == 1)
    }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }
            .collect { page ->
                mainVm.updateScreenIndex(page)
            }
    }

    LaunchedEffect(screenIndex) {
        if (pagerState.currentPage != screenIndex) {
            pagerState.animateScrollToPage(screenIndex)
        }
    }


    LaunchedEffect(pagerState, mainVm) {
        mainVm.openControlsRequests.collect {
            pagerState.scrollToPage(0)
        }
    }

    val scrollScope = rememberCoroutineScope()

    BackHandler(enabled = pagerState.currentPage == 1) {
        scrollScope.launch { pagerState.animateScrollToPage(0) }
    }

    Box(
        Modifier
            .fillMaxSize()
            .onPreviewKeyEvent { event ->
                if (pagerState.currentPage == 1 && event.key == Key.Escape &&
                    event.type == KeyEventType.KeyDown
                ) {
                    scrollScope.launch { pagerState.animateScrollToPage(0) }
                    true
                } else {
                    false
                }
            }
    ) {
        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 1,
            modifier = Modifier.fillMaxWidth(),
        ) { page ->
            // Preloaded pages must not receive focus. On Android 7, restoring focus to
            // an offscreen slider can bring Controls into view after Signal rotates.
            Box(
                Modifier.focusProperties {
                    if (pagerState.currentPage != page) canFocus = false
                },
            ) {
                when (page) {
                    0 -> PhoneMainScreen(
                        viewModel = mainVm,
                        onNext = { scrollScope.launch { pagerState.animateScrollToPage(1) } },
                        snackbarHostState = snackbarHostState,
                        pageIndicator = {
                            PhonePageIndicator(
                                selectedPage = pagerState.currentPage,
                                pageCount = pagerState.pageCount,
                                modifier = Modifier.testTag("phone_controls_page_indicator"),
                            )
                        },
                    )
                    1 -> PhoneSignalScreen(
                        viewModel = mainVm,
                        onBack = { scrollScope.launch { pagerState.animateScrollToPage(0) } },
                    )
                }
            }
        }

        // Signal dots keep their classic overlay position; Controls reserves a header row.
        if (pagerState.currentPage == 1) {
            val statusBarHeightDp = WindowInsets.safeDrawing
                .union(WindowInsets.systemBarsIgnoringVisibility)
                .asPaddingValues().calculateTopPadding()

            Column(
                Modifier
                    .padding(top = statusBarHeightDp + 30.dp)
                    .fillMaxSize(),
                verticalArrangement = Arrangement.Top,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                PhonePageIndicator(
                    selectedPage = pagerState.currentPage,
                    pageCount = pagerState.pageCount,
                    modifier = Modifier.padding(vertical = 3.dp)
                        .testTag("phone_signal_page_indicator"),
                )
            }
        }

        if (pagerState.currentPage == 0) {
            PhoneNavigationBarProtection()
        }

        SnackbarHost(
            hostState = snackbarHostState,
            snackbar = { snackbarData ->
                Snackbar(
                    snackbarData = snackbarData,
                    shape = RoundedCornerShape(12.dp),
                    containerColor = Color.Black,
                    contentColor = Color.White,
                )
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 16.dp, start = 10.dp, end = 10.dp),
        )
    }
}
