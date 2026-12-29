package com.gathin.tvhome;

/** Only completed presses that started on the same eligible tile count. */
final class DownGesture {
    private static final long WINDOW_MS = 650;
    private long started = -1, previous = -1;
    private int tile;

    void reset() { started = previous = -1; }

    void press(long downTime, int position, int repeats) {
        if (repeats != 0) { reset(); return; }
        if (tile != position || started >= 0) reset();
        tile = position;
        started = downTime;
    }

    boolean release(long downTime, long now, int position, boolean canceled, boolean twice) {
        if (canceled || started < 0 || started != downTime || tile != position ||
                (twice && now - started > WINDOW_MS)) {
            reset();
            return false;
        }
        started = -1;
        if (!twice || (previous >= 0 && downTime >= previous && now - previous <= WINDOW_MS)) {
            reset();
            return true;
        }
        previous = now;
        return false;
    }
}
