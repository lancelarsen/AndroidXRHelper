package com.lancelarsen.xrhelper;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class AdbAddressTest {
    @Test public void formatsConnectAddresses() {
        assertEquals("192.0.2.1:42133", AdbAddress.format("192.0.2.1", 42133));
        assertEquals("[2001:db8::1]:65535", AdbAddress.format("2001:db8::1", 65535));
    }

    @Test public void rejectsUnavailableOrInvalidPorts() {
        for (int port : new int[]{-1, 0, 65536})
            assertEquals("", AdbAddress.format("192.0.2.1", port));
    }
}
