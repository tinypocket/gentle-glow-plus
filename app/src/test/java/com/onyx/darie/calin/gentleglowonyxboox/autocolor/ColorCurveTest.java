package com.onyx.darie.calin.gentleglowonyxboox.autocolor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.time.LocalTime;

public class ColorCurveTest {
    private static int at(int hour, int minute) {
        return ColorCurve.warmth(LocalTime.of(hour, minute), LocalTime.of(8, 0), LocalTime.of(16, 0));
    }

    @Test
    public void warmAtNightCoolByDay() {
        assertEquals(ColorCurve.NIGHT, at(0, 0));
        assertEquals(ColorCurve.NIGHT, at(6, 0));
        assertEquals(ColorCurve.DAY, at(9, 30));
        assertEquals(ColorCurve.DAY, at(12, 0));
        assertEquals(ColorCurve.NIGHT, at(17, 0));
        assertEquals(ColorCurve.NIGHT, at(23, 59));
    }

    @Test
    public void changesGraduallyAroundSunriseAndSunset() {
        assertTrue(at(8, 30) < at(8, 0));
        assertTrue(at(15, 0) > at(14, 0));
        assertTrue(at(15, 0) < at(16, 30));
    }
}
