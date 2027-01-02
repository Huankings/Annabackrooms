package annina.test;

import annina.mood.MoodRules;
import org.junit.Test;

import static annina.mood.MoodConstants.*;
import static annina.mood.MoodRules.*;
import static org.junit.Assert.*;

public class MoodRulesTest {
    @Test public void exactTimeAndCap() {
        double current = FULL;
        int drain = (int) Math.round(DRAIN_MINUTES * TICKS_PER_MINUTE);
        for (int tick = 1; tick <= drain; tick++) {
            current = bound(current + naturalChange(current, false, true));
            if (tick != drain) assertTrue(current > MIN);
        }
        assertEquals(MIN, current, 0);
        int recover = (int) Math.round(RECOVERY_MINUTES * TICKS_PER_MINUTE);
        for (int tick = 0; tick < recover; tick++) current = bound(current + naturalChange(current, true, false));
        assertEquals(FULL, current, 0);
        assertEquals(0, naturalChange(MAX, true, false), 0);
        assertEquals(0, naturalChange(0.7, false, false), 0);
        assertEquals(MAX, bound(FULL + drinkGain(true)), 0);
        assertEquals(GREY_WATER_GAIN, drinkGain(false), 0);
        assertEquals(GREEN_WATER_GAIN, drinkGain(true), 0);
        assertEquals(MIN, bound(-1), 0);
    }

    @Test public void smilerOnlyChargesTheGreaterTotal() {
        var exposure = new MoodRules.SmilerExposure();
        double total = 0;
        for (int i = 0; i < TICKS_PER_SECOND; i++) {
            total += exposure.add(i, SMILER_LOSS_PER_SECOND / TICKS_PER_SECOND, 0);
            if (i == 2) total += exposure.add(i, 0, damageCost(1));
        }
        assertEquals(Math.max(SMILER_LOSS_PER_SECOND, damageCost(1)), total, EPSILON);
        assertEquals(damageCost(3), exposure.add(SMILER_WINDOW_TICKS, 0, damageCost(3)), EPSILON);
        assertEquals(0, exposure.add(SMILER_WINDOW_TICKS, 0.001, 0), EPSILON);
        exposure.reset();
        assertEquals(0.001, exposure.add(SMILER_WINDOW_TICKS, 0.001, 0), EPSILON);
        assertEquals(0, damageCost(0), 0);
        assertEquals(MAX_LOSS_PER_HIT, damageCost(100), 0);
    }

    @Test public void boundarySync() {
        for (double limit : new double[]{FULL, MID_THRESHOLD, LOW_THRESHOLD, WARNING_THRESHOLD}) {
            assertTrue(crossedBoundary(limit, limit - 0.001));
            assertTrue(crossedBoundary(limit - 0.001, limit));
        }
        assertTrue(crossedBoundary(FULL + 0.001, FULL));
        assertTrue(crossedBoundary(FULL, MAX));
        assertFalse(crossedBoundary(0.88, 0.87));
        assertTrue(crossedBoundary(0.001, MIN));
    }
}
