package br.com.atlasfit

import kotlin.math.*

/**
 * Continuous, deterministic gait for the treadmill preview. Coordinates are metres,
 * angles are degrees, and phase 0..1 is a complete two-step stride.
 * This is procedural illustration, not motion capture or clinical gait assessment.
 */
internal object TreadmillMotion {
    const val strideMs = 1180f
    const val stance = .60f
    const val travel = .46f
    const val deckY = .094f
    const val lift = .105f
    data class Foot(val z: Float, val clearance: Float, val pitch: Float, val planted: Boolean)
    data class Sole(val y: Float, val z: Float)

    fun phase(time: Float, side: Int): Float {
        val p = time + .5f * side
        return p - floor(p)
    }

    private fun smooth(x: Float): Float {
        val t = x.coerceIn(0f, 1f)
        return t*t*(3f-2f*t)
    }

    fun foot(time: Float, side: Int): Foot {
        val p = phase(time, side)
        val half = travel / 2f
        if (p < stance) {
            val u = p / stance
            val pitch = -11f*(1f-smooth(p/.12f)) + 18f*smooth((p-.44f)/.16f)
            // Constant rearward velocity while the sole is on the moving belt.
            return Foot(half-travel*u, 0f, pitch, true)
        }
        val u = (p-stance)/(1f-stance)
        val u2 = u*u
        val u3 = u2*u
        // Hermite interpolation matches belt velocity at toe-off and heel strike.
        val tangent = -travel/stance*(1f-stance)
        val z = (2f*u3-3f*u2+1f)*(-half) + (u3-2f*u2+u)*tangent +
                (-2f*u3+3f*u2)*half + (u3-u2)*tangent
        val height = lift*sin(PI.toFloat()*u).pow(2)
        val pitch = 18f-29f*smooth(u)
        return Foot(z, height, pitch, false)
    }

    /** Offset the ankle so that the lowest sampled sole point stays above the deck. */
    fun ankleY(foot: Foot, sole: List<Sole>): Float {
        require(sole.isNotEmpty())
        val angle = foot.pitch*PI.toFloat()/180f
        val c = cos(angle)
        val s = sin(angle)
        return deckY+foot.clearance-sole.minOf { it.y*c-it.z*s }
    }

    fun armDegrees(time: Float, side: Int): Float =
        -22f*cos(2f*PI.toFloat()*phase(time, side))

    fun elbowDegrees(time: Float, side: Int): Float =
        18f+10f*(1f+sin(2f*PI.toFloat()*phase(time, side)))*.5f

    fun pelvisY(time: Float): Float = deckY-.062f-.009f*cos(4f*PI.toFloat()*time)
    fun sway(time: Float): Float = .013f*sin(2f*PI.toFloat()*time)
    fun torsoTwist(time: Float): Float = 5f*cos(2f*PI.toFloat()*time)
    fun pelvisTwist(time: Float): Float = -3f*cos(2f*PI.toFloat()*time)
}
