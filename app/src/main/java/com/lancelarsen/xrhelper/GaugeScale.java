package com.lancelarsen.xrhelper;

/** Display scales only. Android determines thermal severity and memory pressure. */
final class GaugeScale {
    static final int UNKNOWN = 0xffa4b3c5, GREEN = 0xff28ed99, RED = 0xffff5058;
    private static final int[] HEAT = {GREEN, 0xffb7ee58, 0xffffce45, 0xffff923e,
            0xffff603c, RED, 0xffed2446};

    static float fraction(long amount, long total) {
        return total <= 0 ? 0 : Math.max(0, Math.min(1, (float) amount / total));
    }

    static int thermalColor(int status) {
        return status >= 0 && status < HEAT.length ? HEAT[status] : UNKNOWN;
    }

    static int remainingColor(long amount, long total) {
        if (amount < 0 || total <= 0) return UNKNOWN;
        float level = fraction(amount, total);
        return level < .5f ? blend(RED, 0xffffcf40, level * 2)
                           : blend(0xffffcf40, GREEN, level * 2 - 1);
    }

    private static int blend(int from, int to, float ratio) {
        int color = 0xff000000;
        for (int shift = 0; shift <= 16; shift += 8) {
            int a = (from >> shift) & 255, b = (to >> shift) & 255;
            color |= Math.round(a + (b - a) * ratio) << shift;
        }
        return color;
    }
}
