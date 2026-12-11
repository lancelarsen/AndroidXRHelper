package com.lancelarsen.xrhelper;

final class AdbAddress {
    static String format(String ip, int port) {
        if (port < 1 || port > 65535) return "";
        return (ip.contains(":") ? "[" + ip + "]" : ip) + ":" + port;
    }
}
