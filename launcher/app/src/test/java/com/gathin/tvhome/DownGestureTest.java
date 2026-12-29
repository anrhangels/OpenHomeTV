package com.gathin.tvhome;

import org.junit.Test;
import static org.junit.Assert.*;

public class DownGestureTest {
    private final DownGesture gesture = new DownGesture();
    private boolean tap(long time, int tile) {
        gesture.press(time, tile, 0);
        return gesture.release(time, time+20, tile, false, true);
    }
    @Test public void headerReleaseDoesNotCount() {
        assertFalse(gesture.release(10,30,1,false,true));
        assertFalse(tap(100,1));
        assertTrue(tap(300,1));
        assertFalse(tap(400,1));
    }
    @Test public void holdingIsNotTwoTaps() {
        gesture.press(10,0,0);
        gesture.press(10,0,1);
        assertFalse(gesture.release(10,450,0,false,true));
        assertFalse(tap(500,0));
    }
    @Test public void lateOrDifferentTileStartsOver() {
        assertFalse(tap(10,0));
        assertFalse(tap(900,0));
        assertFalse(tap(1000,1));
        gesture.reset();
        assertFalse(tap(1100,1));
    }
    @Test public void canceledPressDoesNotCount() {
        gesture.press(10,0,0);
        assertFalse(gesture.release(10,30,0,true,true));
        assertFalse(tap(50,0));
    }
    @Test public void customActionStillTakesOnePress() {
        gesture.press(10,2,0);
        assertTrue(gesture.release(10,30,2,false,false));
    }
}
