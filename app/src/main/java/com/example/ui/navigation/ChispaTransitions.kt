package com.example.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute

/**
 * Transiciones cinematográficas de Jetpack Compose para navegación entre pestañas,
 * apertura de fichas de series, buscador y reproductor vertical.
 */
object ChispaTransitions {

    private const val TAB_DURATION_MS = 280
    private const val TAB_FADE_MS = 240
    private const val DETAIL_ENTER_MS = 360
    private const val DETAIL_EXIT_MS = 280

    fun tabIndexFor(destination: NavDestination?): Int = when {
        destination == null -> -1
        destination.hasRoute<RouteParaTi>() -> 0
        destination.hasRoute<RoutePopular>() -> 1
        destination.hasRoute<RouteNovedades>() -> 2
        destination.hasRoute<RouteMiEspacio>() -> 3
        else -> -1
    }

    fun enterTransition(scope: AnimatedContentTransitionScope<NavBackStackEntry>): EnterTransition {
        val initial = scope.initialState.destination
        val target = scope.targetState.destination

        if (target.hasRoute<RouteSeriesDetail>()) {
            return fadeIn(animationSpec = tween(DETAIL_ENTER_MS, easing = FastOutSlowInEasing)) +
                scaleIn(
                    initialScale = 0.94f,
                    animationSpec = tween(DETAIL_ENTER_MS, easing = FastOutSlowInEasing)
                ) +
                slideInVertically(
                    animationSpec = tween(DETAIL_ENTER_MS, easing = FastOutSlowInEasing),
                    initialOffsetY = { it / 14 }
                )
        }

        if (target.hasRoute<RoutePlayer>()) {
            return fadeIn(animationSpec = tween(280, easing = FastOutSlowInEasing)) +
                slideInVertically(
                    animationSpec = tween(340, easing = FastOutSlowInEasing),
                    initialOffsetY = { it / 8 }
                )
        }

        if (target.hasRoute<RouteSearch>()) {
            return fadeIn(animationSpec = tween(250, easing = FastOutSlowInEasing)) +
                slideInVertically(
                    animationSpec = tween(280, easing = FastOutSlowInEasing),
                    initialOffsetY = { -it / 16 }
                )
        }

        if (target.hasRoute<RouteAuth>() || target.hasRoute<RouteAdmin>()) {
            return fadeIn(animationSpec = tween(280, easing = FastOutSlowInEasing)) +
                slideInVertically(
                    animationSpec = tween(320, easing = FastOutSlowInEasing),
                    initialOffsetY = { it / 10 }
                )
        }

        val initialTab = tabIndexFor(initial)
        val targetTab = tabIndexFor(target)
        if (initialTab >= 0 && targetTab >= 0 && initialTab != targetTab) {
            val forward = targetTab > initialTab
            return fadeIn(animationSpec = tween(TAB_FADE_MS, easing = FastOutSlowInEasing)) +
                slideInHorizontally(
                    animationSpec = tween(TAB_DURATION_MS, easing = FastOutSlowInEasing),
                    initialOffsetX = { width -> if (forward) width / 8 else -width / 8 }
                )
        }

        return fadeIn(animationSpec = tween(240, easing = FastOutSlowInEasing))
    }

    fun exitTransition(scope: AnimatedContentTransitionScope<NavBackStackEntry>): ExitTransition {
        val initial = scope.initialState.destination
        val target = scope.targetState.destination

        if (target.hasRoute<RouteSeriesDetail>() || target.hasRoute<RoutePlayer>()) {
            return fadeOut(animationSpec = tween(280, easing = FastOutSlowInEasing)) +
                scaleOut(
                    targetScale = 0.96f,
                    animationSpec = tween(320, easing = FastOutSlowInEasing)
                )
        }

        val initialTab = tabIndexFor(initial)
        val targetTab = tabIndexFor(target)
        if (initialTab >= 0 && targetTab >= 0 && initialTab != targetTab) {
            val forward = targetTab > initialTab
            return fadeOut(animationSpec = tween(200, easing = FastOutSlowInEasing)) +
                slideOutHorizontally(
                    animationSpec = tween(TAB_DURATION_MS, easing = FastOutSlowInEasing),
                    targetOffsetX = { width -> if (forward) -width / 10 else width / 10 }
                )
        }

        return fadeOut(animationSpec = tween(220, easing = FastOutSlowInEasing))
    }

    fun popEnterTransition(scope: AnimatedContentTransitionScope<NavBackStackEntry>): EnterTransition {
        val initial = scope.initialState.destination
        val target = scope.targetState.destination

        if (initial.hasRoute<RouteSeriesDetail>() || initial.hasRoute<RoutePlayer>()) {
            return fadeIn(animationSpec = tween(280, easing = FastOutSlowInEasing)) +
                scaleIn(
                    initialScale = 0.96f,
                    animationSpec = tween(300, easing = FastOutSlowInEasing)
                )
        }

        val initialTab = tabIndexFor(initial)
        val targetTab = tabIndexFor(target)
        if (initialTab >= 0 && targetTab >= 0 && initialTab != targetTab) {
            val forward = targetTab > initialTab
            return fadeIn(animationSpec = tween(TAB_FADE_MS, easing = FastOutSlowInEasing)) +
                slideInHorizontally(
                    animationSpec = tween(TAB_DURATION_MS, easing = FastOutSlowInEasing),
                    initialOffsetX = { width -> if (forward) width / 8 else -width / 8 }
                )
        }

        return fadeIn(animationSpec = tween(240, easing = FastOutSlowInEasing))
    }

    fun popExitTransition(scope: AnimatedContentTransitionScope<NavBackStackEntry>): ExitTransition {
        val initial = scope.initialState.destination

        if (initial.hasRoute<RouteSeriesDetail>()) {
            return fadeOut(animationSpec = tween(DETAIL_EXIT_MS, easing = FastOutSlowInEasing)) +
                scaleOut(
                    targetScale = 0.94f,
                    animationSpec = tween(DETAIL_EXIT_MS, easing = FastOutSlowInEasing)
                ) +
                slideOutVertically(
                    animationSpec = tween(DETAIL_EXIT_MS, easing = FastOutSlowInEasing),
                    targetOffsetY = { it / 16 }
                )
        }

        if (initial.hasRoute<RoutePlayer>()) {
            return fadeOut(animationSpec = tween(240, easing = FastOutSlowInEasing)) +
                slideOutVertically(
                    animationSpec = tween(280, easing = FastOutSlowInEasing),
                    targetOffsetY = { it / 8 }
                )
        }

        if (initial.hasRoute<RouteSearch>()) {
            return fadeOut(animationSpec = tween(220, easing = FastOutSlowInEasing)) +
                slideOutVertically(
                    animationSpec = tween(240, easing = FastOutSlowInEasing),
                    targetOffsetY = { -it / 16 }
                )
        }

        if (initial.hasRoute<RouteAuth>() || initial.hasRoute<RouteAdmin>()) {
            return fadeOut(animationSpec = tween(240, easing = FastOutSlowInEasing)) +
                slideOutVertically(
                    animationSpec = tween(260, easing = FastOutSlowInEasing),
                    targetOffsetY = { it / 10 }
                )
        }

        return fadeOut(animationSpec = tween(220, easing = FastOutSlowInEasing))
    }
}
