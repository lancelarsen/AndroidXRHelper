package com.lancelarsen.xrhelper;

/** Missing, inaccessible, and unexpected values must never be presented as Off. */
public enum DebugState {
    ON, OFF, UNKNOWN;
    // Some Android releases mask the developer flag with zero. Active ADB wins.
    static boolean offerSetup(DebugState developer, DebugState wireless, boolean usbAdb, boolean endpoint) {
        return developer == OFF && wireless != ON && !usbAdb && !endpoint;
    }

    public static DebugState fromSetting(String value) {
        if ("1".equals(value)) return ON;
        if ("0".equals(value)) return OFF;
        return UNKNOWN;
    }
}
