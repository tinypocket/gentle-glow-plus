package com.onyx.darie.calin.gentleglowonyxboox.shortcut;

import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertNull;

public class PlaceInputTest {
    @Test
    public void tellsCoordinatesFromAddresses() {
        assertArrayEquals(new double[]{47.61, -122.33}, PlaceInput.coordinates(" 47.61, -122.33 "), 0.0001);
        assertNull(PlaceInput.coordinates("400 Broad St, Seattle"));
        assertNull(PlaceInput.coordinates("95, 10"));
    }
}
