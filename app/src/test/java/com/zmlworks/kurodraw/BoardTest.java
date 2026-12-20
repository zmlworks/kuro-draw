package com.zmlworks.kurodraw;

import static org.junit.Assert.*;

import org.junit.Before;
import org.junit.Test;

public class BoardTest {
    private int closes;
    private Board b;

    @Before public void setUp() {
        closes = 0;
        b = new Board(24f, () -> closes++);
    }

    // helpers -------------------------------------------------------------
    private void stroke(float x, float y, float dx, long t0) {
        b.down(0, x, y, t0);
        for (int i = 1; i <= 3; i++) b.move(new int[]{0}, new float[]{x + dx * i}, new float[]{y}, 1);
        b.up(t0 + 50);
    }

    private void addStrokes(int n) {
        for (int i = 0; i < n; i++) stroke(100 + i, 100, 5, 1000 + i * 100);
    }

    /** Three fingers down (slightly staggered), held for hold ms, then all up. */
    private void threeFinger(long t0, long hold, float moveBy) {
        b.down(0, 100, 100, t0);
        b.pointerDown(1, 200, 100, t0 + 10);
        b.pointerDown(2, 300, 100, t0 + 20);
        if (moveBy != 0) b.move(new int[]{0, 1, 2}, new float[]{100 + moveBy, 200, 300}, new float[]{100, 100, 100}, 3);
        b.longPressCheck(t0 + 20 + Math.min(hold, Board.LONG_PRESS_MS));
        b.pointerUp(2);
        b.pointerUp(1);
        b.up(t0 + 20 + hold);
    }

    private float firstX() { return b.strokes().get(0).pts.get(0); }

    // drawing -------------------------------------------------------------
    @Test public void tapDrawsDot() {
        b.down(0, 50, 60, 0);
        assertNotNull(b.current());
        b.up(80);
        assertEquals(1, b.strokes().size());
        assertEquals(2, b.strokes().get(0).pts.size());
        assertEquals(50f, b.strokes().get(0).pts.get(0), 0f);
        assertEquals(60f, b.strokes().get(0).pts.get(1), 0f);
        assertNull(b.current());
    }

    @Test public void dragDrawsStrokeWithAllPoints() {
        b.down(0, 10, 10, 0);
        b.move(new int[]{0}, new float[]{20}, new float[]{15}, 1);
        b.move(new int[]{0}, new float[]{30}, new float[]{25}, 1);
        b.move(new int[]{0}, new float[]{30}, new float[]{25}, 1); // duplicate ignored
        assertEquals(6, b.current().pts.size());
        b.up(100);
        assertEquals(1, b.strokes().size());
        assertEquals(6, b.strokes().get(0).pts.size());
        assertEquals(25f, b.strokes().get(0).pts.get(5), 0f);
    }

    @Test public void severalStrokesAreKeptInOrder() {
        addStrokes(4);
        assertEquals(4, b.strokes().size());
        assertEquals(100f, firstX(), 0f);
        assertEquals(103f, b.strokes().get(3).pts.get(0), 0f);
    }

    // stray-mark prevention ----------------------------------------------
    @Test public void secondFingerDiscardsStrokeInProgress() {
        b.down(0, 10, 10, 0);
        b.move(new int[]{0}, new float[]{12}, new float[]{10}, 1);
        b.pointerDown(1, 80, 10, 20);
        assertNull(b.current());
        b.move(new int[]{0, 1}, new float[]{15, 85}, new float[]{10, 10}, 2);
        b.pointerUp(1);
        b.move(new int[]{0}, new float[]{30}, new float[]{10}, 1); // remaining finger does not draw
        b.up(200);
        assertEquals(0, b.strokes().size());
    }

    @Test public void threeFingerTapLeavesNoMark() {
        addStrokes(3);
        threeFinger(5000, 120, 0);
        assertEquals(2, b.strokes().size());
        assertNull(b.current());
    }

    @Test public void threeFingerLongPressLeavesNoMark() {
        addStrokes(3);
        threeFinger(5000, 900, 0);
        assertEquals(1, closes);
        assertEquals(3, b.strokes().size());
        assertNull(b.current());
        // drawing works again afterwards
        stroke(10, 10, 3, 9000);
        assertEquals(4, b.strokes().size());
    }

    @Test public void cancelDropsStrokeInProgress() {
        b.down(0, 10, 10, 0);
        b.cancel();
        b.up(10);
        assertEquals(0, b.strokes().size());
    }

    // three-finger tap erase ---------------------------------------------
    @Test public void eraseCountRule() {
        assertEquals(0, Board.eraseCount(0));
        for (int n = 1; n <= 9; n++) assertEquals("n=" + n, 1, Board.eraseCount(n));
        for (int n = 10; n <= 14; n++) assertEquals("n=" + n, 2, Board.eraseCount(n));
        for (int n = 15; n <= 19; n++) assertEquals("n=" + n, 3, Board.eraseCount(n));
        for (int n = 20; n <= 24; n++) assertEquals("n=" + n, 4, Board.eraseCount(n));
        for (int n = 25; n <= 200; n++) assertEquals("n=" + n, 5, Board.eraseCount(n));
    }

    @Test public void repeatedTapsEraseOldestUntilEmptySmall() {
        addStrokes(3);
        threeFinger(5000, 100, 0);
        assertEquals(2, b.strokes().size());
        assertEquals(101f, firstX(), 0f); // oldest (100) removed
        threeFinger(6000, 100, 0);
        assertEquals(1, b.strokes().size());
        assertEquals(102f, firstX(), 0f);
        threeFinger(7000, 100, 0);
        assertEquals(0, b.strokes().size());
        threeFinger(8000, 100, 0); // empty: no crash
        assertEquals(0, b.strokes().size());
        assertEquals(0, closes);
    }

    @Test public void repeatedTapsEraseOldestLarge() {
        addStrokes(40);
        int[] expectLeft = {35, 30, 25, 20, 16, 13, 11, 9, 8};
        for (int i = 0; i < expectLeft.length; i++) {
            threeFinger(10000 + i * 1000, 150, 0);
            assertEquals("tap " + (i + 1), expectLeft[i], b.strokes().size());
            assertEquals(100f + (40 - expectLeft[i]), firstX(), 0f);
        }
        int taps = 0;
        while (!b.strokes().isEmpty() && taps < 50) { threeFinger(30000 + taps * 1000, 150, 0); taps++; }
        assertEquals(8, taps);
        assertEquals(0, closes);
    }

    @Test public void twoStrokesNeverClearedByOneTap() {
        addStrokes(2);
        threeFinger(5000, 100, 0);
        assertEquals(1, b.strokes().size());
    }

    @Test public void slowThreeFingerReleaseIsNotATap() {
        addStrokes(3);
        b.down(0, 100, 100, 5000);
        b.pointerDown(1, 200, 100, 5010);
        b.pointerDown(2, 300, 100, 5020);
        b.pointerUp(2); // lifted one finger, others stay a while
        b.pointerUp(1);
        b.longPressCheck(5620);
        b.up(5020 + Board.LONG_PRESS_MS + 50);
        assertEquals(3, b.strokes().size());
        assertEquals(0, closes);
    }

    @Test public void movingThreeFingersDoesNotErase() {
        addStrokes(3);
        threeFinger(5000, 100, 60);
        assertEquals(3, b.strokes().size());
    }

    @Test public void smallThreeFingerJitterStillErases() {
        addStrokes(3);
        threeFinger(5000, 100, 10);
        assertEquals(2, b.strokes().size());
    }

    @Test public void twoFingerTapDoesNothing() {
        addStrokes(3);
        b.down(0, 100, 100, 5000);
        b.pointerDown(1, 200, 100, 5010);
        b.pointerUp(1);
        b.up(5100);
        assertEquals(3, b.strokes().size());
        assertEquals(0, closes);
    }

    @Test public void fourFingersDoNothing() {
        addStrokes(3);
        b.down(0, 100, 100, 5000);
        b.pointerDown(1, 200, 100, 5005);
        b.pointerDown(2, 300, 100, 5010);
        b.pointerDown(3, 400, 100, 5015);
        assertFalse(b.longPressCheck(5700));
        b.pointerUp(3); b.pointerUp(2); b.pointerUp(1);
        b.up(5100);
        assertEquals(3, b.strokes().size());
        assertEquals(0, closes);
    }

    // three-finger long press --------------------------------------------
    @Test public void longPressClosesOnceAndReleaseDoesNotErase() {
        addStrokes(5);
        b.down(0, 100, 100, 5000);
        b.pointerDown(1, 200, 100, 5010);
        b.pointerDown(2, 300, 100, 5020);
        assertFalse(b.longPressCheck(5020 + Board.LONG_PRESS_MS - 1));
        assertTrue(b.longPressCheck(5020 + Board.LONG_PRESS_MS));
        assertFalse(b.longPressCheck(5020 + Board.LONG_PRESS_MS + 100));
        b.pointerUp(2); b.pointerUp(1);
        b.up(7000);
        assertEquals(1, closes);
        assertEquals(5, b.strokes().size());
    }

    @Test public void earlyReleaseDoesNotClose() {
        addStrokes(5);
        threeFinger(5000, 300, 0);
        assertFalse(b.longPressCheck(9000));
        assertEquals(0, closes);
        assertEquals(4, b.strokes().size()); // it was a tap
    }

    @Test public void movingFingersPreventsClose() {
        addStrokes(5);
        b.down(0, 100, 100, 5000);
        b.pointerDown(1, 200, 100, 5010);
        b.pointerDown(2, 300, 100, 5020);
        b.move(new int[]{1}, new float[]{200}, new float[]{160}, 1);
        assertFalse(b.longPressCheck(5700));
        b.pointerUp(2); b.pointerUp(1);
        b.up(5800);
        assertEquals(0, closes);
        assertEquals(5, b.strokes().size());
    }

    @Test public void liftingOneFingerBeforeThresholdPreventsClose() {
        addStrokes(5);
        b.down(0, 100, 100, 5000);
        b.pointerDown(1, 200, 100, 5010);
        b.pointerDown(2, 300, 100, 5020);
        b.pointerUp(2);
        assertFalse(b.longPressCheck(5700));
        b.pointerUp(1);
        b.up(5750);
        assertEquals(0, closes);
    }

    @Test public void oneFingerHoldDoesNotClose() {
        b.down(0, 100, 100, 5000);
        assertFalse(b.longPressCheck(7000));
        b.up(7000);
        assertEquals(0, closes);
        assertEquals(1, b.strokes().size());
    }

    // rotation ------------------------------------------------------------
    @Test public void rescaleKeepsRelativePositions() {
        addStrokes(2);
        b.rescale(2f, 0.5f);
        assertEquals(200f, firstX(), 0f);
        assertEquals(50f, b.strokes().get(0).pts.get(1), 0f);
        assertEquals(2, b.strokes().size());
    }
}
