package com.lancelarsen.xrhelper;

/** Missing, inaccessible, and unexpected values must never be presented as Off. */
public enum DebugState {
    ON, OFF, UNKNOWN;
    public static DebugState fromSetting(String value) {
        if ("1".equals(value)) return ON;
        if ("0".equals(value)) return OFF;
        return UNKNOWN;
    }
}
