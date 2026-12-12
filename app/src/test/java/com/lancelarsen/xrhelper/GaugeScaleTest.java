package com.lancelarsen.xrhelper;

import org.junit.Test;
import static org.junit.Assert.*;

public class GaugeScaleTest {
    @Test public void temperatureGrowsWithReadingAndClampsAtBounds() {
        assertEquals(0f,GaugeScale.fraction(-10,600),0f);
        assertEquals(.55f,GaugeScale.fraction(330,600),.001f);
        assertEquals(1f,GaugeScale.fraction(700,600),0f);
        assertEquals(0f,GaugeScale.fraction(3,0),0f);
    }

    @Test public void lowCapacityAndHighSeverityAreRed() {
        assertEquals(GaugeScale.RED,GaugeScale.remainingColor(0,100));
        assertEquals(GaugeScale.GREEN,GaugeScale.remainingColor(100,100));
        assertEquals(GaugeScale.UNKNOWN,GaugeScale.remainingColor(-1,100));
        assertEquals(GaugeScale.UNKNOWN,GaugeScale.thermalColor(-1));
        assertEquals(GaugeScale.GREEN,GaugeScale.thermalColor(0));
        assertEquals(GaugeScale.RED,GaugeScale.thermalColor(5));
        assertNotEquals(GaugeScale.thermalColor(1),GaugeScale.thermalColor(3));
    }
}
