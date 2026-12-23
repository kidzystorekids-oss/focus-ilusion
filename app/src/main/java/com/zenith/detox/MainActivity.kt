package com.zenith.detox

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.zenith.detox.data.prefs.FlipTransitionStyle
import com.zenith.detox.ui.ZenithViewModel
import com.zenith.detox.ui.components.ZenWallpaperBackground
import com.zenith.detox.ui.screens.AllAppsFlipScreen
import com.zenith.detox.ui.screens.LeftFlipScreen
import com.zenith.detox.ui.screens.PaywallScreen
import com.zenith.detox.ui.screens.ZenDetoxHomeScreen
import com.zenith.detox.ui.theme.ZenithTheme
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

private enum class FlipPageType { LEFT_TOOLS, ZEN_HOME, RIGHT_ALL_APPS }

class MainActivity : ComponentActivity() {

    private val vm: ZenithViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val settings by vm.settings.collectAsState()
            val trialStatus by vm.trialStatus.collectAsState()
            var showUpgradeSheet by remember { mutableStateOf(false) }
            var requestedLeftSection by remember { mutableStateOf<com.zenith.detox.data.prefs.FlipPanelId?>(null) }

            // Apply Hide Status Bar (#57)
            LaunchedEffect(settings.hideStatusBar) {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                if (settings.hideStatusBar) {
                    controller.hide(WindowInsetsCompat.Type.statusBars())
                } else {
                    controller.show(WindowInsetsCompat.Type.statusBars())
                }
            }

            val activePages = remember(settings.leftFlipEnabled, settings.rightFlipEnabled) {
                buildList {
                    if (settings.leftFlipEnabled) add(FlipPageType.LEFT_TOOLS)
                    add(FlipPageType.ZEN_HOME)
                    if (settings.rightFlipEnabled) add(FlipPageType.RIGHT_ALL_APPS)
                }
            }
            val homePageIndex = activePages.indexOf(FlipPageType.ZEN_HOME).coerceAtLeast(0)
            val pagerState = rememberPagerState(
                initialPage = homePageIndex,
                pageCount = { activePages.size }
            )
            val scope = rememberCoroutineScope()

            // Press Back from Left/Right Flip smoothly returns to Zen Detox Home
            BackHandler(enabled = pagerState.currentPage != homePageIndex && !showUpgradeSheet) {
                scope.launch { pagerState.animateScrollToPage(homePageIndex) }
            }

            ZenithTheme(settings = settings) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        ZenWallpaperBackground(settings = settings)
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .systemBarsPadding()
                        ) {
                            if (trialStatus.isPaywallRequired) {
                                PaywallScreen(vm = vm, isDismissible = false)
                            } else if (showUpgradeSheet) {
                                PaywallScreen(
                                    vm = vm,
                                    isDismissible = true,
                                    onDismiss = { showUpgradeSheet = false }
                                )
                            } else {
                                HorizontalPager(
                                    state = pagerState,
                                    modifier = Modifier.fillMaxSize()
                                ) { pageIdx ->
                                    val pageType = activePages[pageIdx]
                                    val pageOffset = ((pagerState.currentPage - pageIdx) + pagerState.currentPageOffsetFraction)

                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .graphicsLayer {
                                                when (settings.flipTransitionStyle) {
                                                    FlipTransitionStyle.BOOK_3D_FLIP -> {
                                                        cameraDistance = 16f * density
                                                        rotationY = (pageOffset * -28f).coerceIn(-35f, 35f)
                                                        alpha = (1f - pageOffset.absoluteValue * 0.25f).coerceIn(0.4f, 1f)
                                                    }
                                                    FlipTransitionStyle.DEPTH_FADE -> {
                                                        val scale = (1f - pageOffset.absoluteValue * 0.08f).coerceIn(0.88f, 1f)
                                                        scaleX = scale
                                                        scaleY = scale
                                                        alpha = (1f - pageOffset.absoluteValue * 0.45f).coerceIn(0.25f, 1f)
                                                    }
                                                    FlipTransitionStyle.SMOOTH_SLIDE -> Unit
                                                }
                                            }
                                    ) {
                                        when (pageType) {
                                            FlipPageType.LEFT_TOOLS -> LeftFlipScreen(
                                                vm = vm,
                                                requestedSection = requestedLeftSection,
                                                onClearRequestedSection = { requestedLeftSection = null },
                                                onFlipHome = { scope.launch { pagerState.animateScrollToPage(homePageIndex) } },
                                                onOpenPaywall = { showUpgradeSheet = true }
                                            )
                                            FlipPageType.ZEN_HOME -> ZenDetoxHomeScreen(
                                                vm = vm,
                                                onFlipToLeft = {
                                                    val leftIdx = activePages.indexOf(FlipPageType.LEFT_TOOLS)
                                                    if (leftIdx >= 0) scope.launch { pagerState.animateScrollToPage(leftIdx) }
                                                },
                                                onFlipToRight = {
                                                    val rightIdx = activePages.indexOf(FlipPageType.RIGHT_ALL_APPS)
                                                    if (rightIdx >= 0) scope.launch { pagerState.animateScrollToPage(rightIdx) }
                                                },
                                                onOpenPaywall = { showUpgradeSheet = true }
                                            )
                                            FlipPageType.RIGHT_ALL_APPS -> AllAppsFlipScreen(
                                                vm = vm,
                                                onFlipHome = { scope.launch { pagerState.animateScrollToPage(homePageIndex) } },
                                                onOpenNotifications = {
                                                    val leftIdx = activePages.indexOf(FlipPageType.LEFT_TOOLS)
                                                    requestedLeftSection = com.zenith.detox.data.prefs.FlipPanelId.NOTIFICATION_DIGEST
                                                    if (leftIdx >= 0) scope.launch { pagerState.animateScrollToPage(leftIdx) }
                                                },
                                                onOpenSettings = {
                                                    val leftIdx = activePages.indexOf(FlipPageType.LEFT_TOOLS)
                                                    requestedLeftSection = com.zenith.detox.data.prefs.FlipPanelId.SETUP_AND_THEMES
                                                    if (leftIdx >= 0) scope.launch { pagerState.animateScrollToPage(leftIdx) }
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
