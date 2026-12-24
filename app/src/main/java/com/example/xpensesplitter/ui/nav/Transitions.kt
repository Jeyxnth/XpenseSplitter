package com.example.xpensesplitter.ui.nav

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp

/**
 * Material shared axis X: the new screen comes in from 30dp to the side while the old one fades
 * out first, so the two never cross-fade into a blur. Going back runs it mirrored. With
 * animations turned off it is a 100ms cross-fade.
 */
internal class ScreenTransitions(private val density: Density, private val reduced: Boolean) {
    private val emphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    private val emphasizedAccelerate = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)
    private val shift = with(density) { 30.dp.roundToPx() }

    private fun axis(forward: Boolean): ContentTransform {
        if (reduced) return fadeIn(tween(100)) togetherWith fadeOut(tween(100))
        val sign = if (forward) 1 else -1
        val enter = slideInHorizontally(tween(300, easing = emphasizedDecelerate)) { sign * shift } +
            fadeIn(tween(210, delayMillis = 90))
        val exit = slideOutHorizontally(tween(250, easing = emphasizedAccelerate)) { -sign * shift } +
            fadeOut(tween(90))
        return enter togetherWith exit
    }

    fun <T> push(): AnimatedContentTransitionScope<T>.() -> ContentTransform = { axis(forward = true) }
    fun <T> pop(): AnimatedContentTransitionScope<T>.() -> ContentTransform = { axis(forward = false) }
    fun <T> predictivePop(): AnimatedContentTransitionScope<T>.(Int) -> ContentTransform = { axis(forward = false) }
}
