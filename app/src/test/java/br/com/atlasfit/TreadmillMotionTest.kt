package br.com.atlasfit

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class TreadmillMotionTest {
    @Test fun supportAlternatesAndAtLeastOneFootIsOnBelt() {
        for (i in 0..1000) {
            val phase = i / 1000f
            val a = TreadmillMotion.foot(phase, 0)
            val b = TreadmillMotion.foot(phase, 1)
            assertTrue(a.planted || b.planted)
            assertTrue(a.clearance in 0f..TreadmillMotion.lift+.0001f)
            assertTrue(b.clearance in 0f..TreadmillMotion.lift+.0001f)
            assertEquals(a.z, TreadmillMotion.foot(phase+.5f,1).z, .0001f)
            assertEquals(-TreadmillMotion.armDegrees(phase,0),
                TreadmillMotion.armDegrees(phase,1), .0001f)
        }
    }

    @Test fun cycleIsContinuousAtHeelStrikeAndToeOff() {
        for (boundary in listOf(0f,TreadmillMotion.stance,1f)) {
            val before = TreadmillMotion.foot(boundary-.00001f,0)
            val after = TreadmillMotion.foot(boundary+.00001f,0)
            assertEquals(before.z, after.z, .0001f)
            assertEquals(before.clearance, after.clearance, .0001f)
            assertEquals(before.pitch, after.pitch, .01f)
        }
        val before = TreadmillMotion.foot(.2f,0)
        val after = TreadmillMotion.foot(.3f,0)
        assertEquals(-TreadmillMotion.travel*.1f/TreadmillMotion.stance,after.z-before.z,.0001f)
    }

    @Test fun soleHeightHonorsBeltAndSwingClearance() {
        val sole=listOf(TreadmillMotion.Sole(-.072f,-.065f),
            TreadmillMotion.Sole(-.072f,.145f), TreadmillMotion.Sole(-.06f,.18f))
        for (i in 0..400) {
            val foot=TreadmillMotion.foot(i/400f,0)
            val angle=foot.pitch*PI.toFloat()/180f
            val ankle=TreadmillMotion.ankleY(foot,sole)
            val min=sole.minOf { ankle+it.y*cos(angle)-it.z*sin(angle) }
            assertEquals(TreadmillMotion.deckY+foot.clearance,min,.00001f)
        }
    }
}
