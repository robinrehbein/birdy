package de.robinrehbein.birdy.ui

import androidx.compose.runtime.staticCompositionLocalOf

/** The "reduced motion" setting: overlays skip bounces, pulses, slides and coin pops. */
internal val LocalReducedMotion = staticCompositionLocalOf { false }
