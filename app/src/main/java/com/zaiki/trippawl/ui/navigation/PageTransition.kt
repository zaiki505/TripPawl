package com.zaiki.trippawl.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.navigation.NavBackStackEntry
import com.zaiki.trippawl.ui.glass.glassSpring

private val PageTravel = 30.dp

private const val FadeOutMillis = 100
private const val FadeInMillis = 200

/**
 * Side the new page comes from, counted along the navigation bar: 1 for a tab further along, -1 for
 * one further back, and 0 when either page is not on the bar, which then only fades.
 */
internal fun pageDirection(fromRoute: String?, toRoute: String?, tabRoutes: List<String>): Int {
    val from = tabRoutes.indexOf(fromRoute)
    val to = tabRoutes.indexOf(toRoute)
    return if (from < 0 || to < 0) 0 else to.compareTo(from)
}

/**
 * Moves pages the way the navigation bar's capsule moves, over the same time but without its overshoot.
 *
 * Pages are see-through over the aurora, so the old one is gone before the new one shows. Fading both
 * at once would lay two pages of text on top of each other.
 */
internal class PageTransition(private val travelPx: Int, private val tabRoutes: List<String>) {
    // Without a threshold in whole pixels the spring would creep on long after the page looks still.
    private val slide = glassSpring(0.4f, visibilityThreshold = IntOffset.VisibilityThreshold)

    fun enter(scope: AnimatedContentTransitionScope<NavBackStackEntry>): EnterTransition {
        val offset = scope.direction() * travelPx
        return slideInHorizontally(slide) { offset } +
            fadeIn(tween(FadeInMillis, delayMillis = FadeOutMillis, easing = LinearOutSlowInEasing))
    }

    fun exit(scope: AnimatedContentTransitionScope<NavBackStackEntry>): ExitTransition {
        val offset = -scope.direction() * travelPx
        return slideOutHorizontally(slide) { offset } +
            fadeOut(tween(FadeOutMillis, easing = FastOutLinearInEasing))
    }

    private fun AnimatedContentTransitionScope<NavBackStackEntry>.direction(): Int =
        pageDirection(initialState.destination.route, targetState.destination.route, tabRoutes)
}

@Composable
internal fun rememberPageTransition(): PageTransition {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val travelPx = with(LocalDensity.current) { PageTravel.roundToPx() }
    return remember(isRtl, travelPx) {
        PageTransition(
            travelPx = if (isRtl) -travelPx else travelPx,
            tabRoutes = Screen.bottomNavItems.map { it.route }
        )
    }
}
