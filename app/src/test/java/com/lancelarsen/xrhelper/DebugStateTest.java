package com.lancelarsen.xrhelper;
import org.junit.Test;
import static org.junit.Assert.*;
public class DebugStateTest {
    @Test public void enabledAndDisabledAreDistinct() {
        assertEquals(DebugState.ON, DebugState.fromSetting("1"));
        assertEquals(DebugState.OFF, DebugState.fromSetting("0"));
    }
    @Test public void unreadableIsNotDisabled() {
        assertEquals(DebugState.UNKNOWN, DebugState.fromSetting(null));
        assertEquals(DebugState.UNKNOWN, DebugState.fromSetting(""));
        assertEquals(DebugState.UNKNOWN, DebugState.fromSetting("2"));
    }
}
