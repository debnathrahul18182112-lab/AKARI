package com.example.ui.theme

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import kotlin.math.PI

/**
 * Physical spring presets tuned by perceptual response (seconds) and damping ratio.
 * stiffness = (2 * pi / response)^2
 */
object AurisMotion {
    private fun <T> fluid(response: Float, damping: Float): SpringSpec<T> {
        val omega = (2.0 * PI / response).toFloat()
        return spring(
            dampingRatio = damping,
            stiffness = omega * omega,
        )
    }

    fun <T> snappy(): SpringSpec<T> = fluid(response = 0.30f, damping = 0.86f)
    fun <T> smooth(): SpringSpec<T> = fluid(response = 0.44f, damping = 0.90f)
    fun <T> sheet(): SpringSpec<T> = fluid(response = 0.48f, damping = 0.88f)
    fun <T> dial(): SpringSpec<T> = fluid(response = 0.24f, damping = 0.82f)
    fun <T> lyric(): SpringSpec<T> = fluid(response = 0.52f, damping = 0.92f)
    fun <T> alyaSpring(): SpringSpec<T> = spring(dampingRatio = 0.72f, stiffness = 380f)
}
