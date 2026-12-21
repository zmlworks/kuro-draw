package com.zmlworks.kurodraw;

import static org.junit.Assert.*;

import org.junit.Before;
import org.junit.Test;

public class BoardTest {
    private static final float SWIPE = 90f;
    private int closes, clears, oldest;
    private Board b;

    @Before public void setUp() {
        closes = 0;
        clears = 0;
        b = new Board(24f, SWIPE, new Board.Listener() {
            @Override public void onClear() { clears++; }
            @Override public void onClose() { closes++; }
            @Override public void onEraseOldest() { oldest++; }
        });
    }

    // helpers -------------------------------------------------------------
    private static int[] ids(int... a) { return a; }
    private static float[] xy(float... a) { return a; }

    /** One-finger stroke of 4 points. */
    private void stroke(float x, float y, long t0) {
        b.down(0, x, y, t0);
        for (int i = 1; i <= 3; i++) b.move(ids(0), xy(x + 5 * i), xy(y), 1);
        b.up(t0 + 50);
    }

    private void addStrokes(int n) {
        for (int i = 0; i < n; i++) stroke(100 + i, 100, 1000 + i * 100);
    }

    /** Three fingers down (staggered), held still for hold ms, then all up. */
    private void threeFingerTap(long t0, long hold) {
        b.down(0, 100, 300, t0);
        b.pointerDown(1, 200, 300, t0 + 10);
        b.pointerDown(2, 300, 300, t0 + 20);
        b.longPressCheck(t0 + 20 + Math.min(hold, Board.LONG_PRESS_MS));
        b.pointerUp(2, t0 + 20 + hold);
        b.pointerUp(1, t0 + 20 + hold);
        b.up(t0 + 20 + hold);
    }

    /** Three fingers down, then all three move by (dx, dy), then all up. */
    private void threeFingerSwipe(long t0, float dx, float dy) {
        b.down(0, 300, 300, t0);
        b.pointerDown(1, 400, 300, t0 + 10);
        b.pointerDown(2, 500, 300, t0 + 20);
        for (int i = 1; i <= 4; i++) {
            b.move(ids(0, 1, 2), xy(300 + dx * i / 4, 400 + dx * i / 4, 500 + dx * i / 4),
                    xy(300 + dy * i / 4, 300 + dy * i / 4, 300 + dy * i / 4), 3);
        }
        b.pointerUp(2, t0 + 200);
        b.pointerUp(1, t0 + 200);
        b.up(t0 + 200);
    }

    /** Three fingers down, swipe up by 200, then all up. */
    private void swipeUp(long t0, long hold) {
        threeFingerSwipe(t0, 0, -200);
    }

    private float firstX() { return b.strokes().get(0).pts.get(0); }

    // drawing -------------------------------------------------------------
    @Test public void tapDrawsWhiteDot() {
        b.down(0, 50, 60, 0);
        b.up(80);
        assertEquals(1, b.strokes().size());
        assertEquals(2, b.strokes().get(0).pts.size());
        assertEquals(Board.WHITE, b.strokes().get(0).color);
    }

    @Test public void dragDrawsStrokeWithAllPoints() {
        b.down(0, 10, 10, 0);
        b.move(ids(0), xy(20), xy(15), 1);
        b.move(ids(0), xy(30), xy(25), 1);
        b.move(ids(0), xy(30), xy(25), 1); // duplicate ignored
        assertEquals(3, b.active().get(0).points());
        b.up(100);
        assertEquals(1, b.strokes().size());
        assertEquals(3, b.strokes().get(0).points());
        assertTrue(b.active().isEmpty());
    }

    @Test public void severalStrokesAreKeptInOrder() {
        addStrokes(4);
        assertEquals(4, b.strokes().size());
        assertEquals(100f, firstX(), 0f);
        assertEquals(103f, b.strokes().get(3).pts.get(0), 0f);
    }

    // second finger: pink-red ---------------------------------------------
    @Test public void holdFirstDrawSecondGivesWhiteThenPinkRed() {
        b.down(0, 100, 100, 0);
        b.move(ids(0), xy(120), xy(100), 1);
        b.pointerDown(1, 100, 300, 50);            // second finger lands, first stays
        b.move(ids(0, 1), xy(140, 150), xy(100, 320), 2);
        assertEquals(2, b.active().size());
        b.pointerUp(1, 100);                        // second finger lifts first
        assertEquals(1, b.strokes().size());
        assertEquals(Board.PINK_RED, b.strokes().get(0).color);
        b.move(ids(0), xy(160), xy(100), 1);        // first finger keeps drawing white
        b.up(150);
        assertEquals(2, b.strokes().size());
        assertEquals(Board.WHITE, b.strokes().get(1).color);
        assertEquals(4, b.strokes().get(1).points());
        assertEquals(2, b.strokes().get(0).points()); // start + one move
    }

    @Test public void twoFingersSimultaneouslyDrawWhiteAndPinkRed() {
        b.down(0, 100, 100, 0);
        b.pointerDown(1, 100, 200, 5);
        for (int i = 1; i <= 3; i++) b.move(ids(0, 1), xy(100 + 20 * i, 100 + 20 * i), xy(100, 200), 2);
        b.pointerUp(0, 100);
        b.up(110);
        assertEquals(2, b.strokes().size());
        assertEquals(Board.WHITE, b.strokes().get(0).color);
        assertEquals(Board.PINK_RED, b.strokes().get(1).color);
        assertEquals(4, b.strokes().get(0).points());
        assertEquals(4, b.strokes().get(1).points());
    }

    @Test public void secondFingerTapLeavesPinkRedDot() {
        b.down(0, 100, 100, 0);
        b.pointerDown(1, 300, 300, 10);
        b.pointerUp(1, 60);
        b.up(70);
        assertEquals(2, b.strokes().size());
        assertEquals(Board.PINK_RED, b.strokes().get(0).color); // lifted first, so stored first
        assertEquals(Board.WHITE, b.strokes().get(1).color);
        assertEquals(1, b.strokes().get(0).points());
    }

    @Test public void nextTouchStartsAgainWithWhite() {
        b.down(0, 100, 100, 0);
        b.pointerDown(1, 300, 300, 10);
        b.pointerUp(1, 60);
        b.up(70);
        stroke(50, 50, 500);
        assertEquals(Board.WHITE, b.strokes().get(2).color);
    }

    @Test public void pinkRedIsNotPureRed() {
        assertNotEquals(0xFFFF0000, Board.PINK_RED);
        int r = (Board.PINK_RED >> 16) & 0xFF, g = (Board.PINK_RED >> 8) & 0xFF, bl = Board.PINK_RED & 0xFF;
        assertEquals(0xFF, r);
        assertTrue(bl > g && g > 0); // pinkish: blue above green
    }

    // stray-mark prevention ----------------------------------------------
    @Test public void thirdFingerDiscardsStrokesOfFirstAndSecondFinger() {
        addStrokes(2);
        b.down(0, 10, 10, 5000);
        b.move(ids(0), xy(30), xy(10), 1);
        b.pointerDown(1, 10, 80, 5010);
        b.move(ids(0, 1), xy(50, 30), xy(10, 80), 2);
        assertEquals(4, b.strokeCount());
        b.pointerDown(2, 10, 150, 5020);
        assertTrue(b.active().isEmpty());
        assertEquals(2, b.strokes().size());
        b.move(ids(0, 1, 2), xy(70, 50, 30), xy(10, 80, 150), 3);
        b.pointerUp(2, 5100); b.pointerUp(1, 5100);
        b.move(ids(0), xy(90), xy(10), 1); // remaining finger does not draw
        b.up(5120);
        assertEquals(2, b.strokes().size()); // moved too far for a tap, so nothing erased
    }

    @Test public void threeFingerGesturesLeaveNoMarks() {
        addStrokes(10);
        threeFingerTap(5000, 120);
        assertEquals(9, b.strokes().size());       // undo removes the last stroke
        threeFingerSwipe(7000, 0, 200);
        assertEquals(9, b.strokes().size());       // swipe down keeps all strokes
        b.down(0, 100, 300, 9000);
        b.pointerDown(1, 200, 300, 9010);
        b.pointerDown(2, 300, 300, 9020);
        assertTrue(b.longPressCheck(9620));
        b.pointerUp(2, 9700); b.pointerUp(1, 9700);
        b.up(9700);
        assertEquals(0, b.strokes().size());
        assertTrue(b.active().isEmpty());
    }

    @Test public void cancelDropsStrokesInProgress() {
        b.down(0, 10, 10, 0);
        b.pointerDown(1, 10, 50, 5);
        b.cancel();
        assertEquals(0, b.strokes().size());
        assertEquals(0, b.strokeCount());
    }


    // second finger lifted and put down again (the reported bug) ----------
    private void redStroke(int id, float x, float y, long t0) {
        b.pointerDown(id, x, y, t0);
        for (int i = 1; i <= 3; i++) b.move(ids(0, id), xy(100, x + 10 * i), xy(100, y + 5 * i), 2);
        b.pointerUp(id, t0 + 100);
    }

    private void checkRedStrokes(int expectedTotal, int red) {
        assertEquals(expectedTotal, b.strokes().size());
        int n = 0;
        for (Board.Stroke s : b.strokes()) if (s.color == Board.PINK_RED) n++;
        assertEquals(red, n);
    }

    @Test public void holdingFirstFingerAndDrawingFourRedStrokes() {
        b.down(0, 100, 100, 1000);                  // finger 1 held down (white)
        for (int k = 0; k < 4; k++) {
            redStroke(1 + k, 300, 200 + 60 * k, 1500 + k * 700); // finger 2 draws, lifts, draws again
            checkRedStrokes(k + 1, k + 1);          // white stroke of finger 1 still in progress
            assertEquals(k + 2, b.strokeCount());
            assertEquals(1 + 4 * (k + 1), b.pointCount());
            assertEquals(1, b.active().size());
            assertEquals(Board.WHITE, b.active().get(0).color);
        }
        b.move(ids(0), xy(130), xy(100), 1);        // finger 1 can still draw white
        b.up(5000);
        assertEquals(5, b.strokes().size());
        assertEquals(Board.WHITE, b.strokes().get(4).color);
        assertEquals(2, b.strokes().get(4).points());
        assertEquals(5, b.strokeCount());
        assertEquals(18, b.pointCount());
        for (int i = 0; i < 4; i++) {
            assertEquals(Board.PINK_RED, b.strokes().get(i).color);
            assertEquals(4, b.strokes().get(i).points());
        }
    }

    @Test public void secondRedStrokeIsNotTreatedAsThreeFingers() {
        b.down(0, 100, 100, 1000);
        redStroke(1, 300, 200, 1500);
        b.pointerDown(2, 300, 400, 2500);           // second finger down again
        assertEquals(1, b.active().size() - 1);     // finger 1 + new red stroke
        assertEquals(Board.PINK_RED, b.active().get(1).color);
        b.move(ids(0, 2), xy(100, 340), xy(100, 420), 2);
        b.pointerUp(2, 2700);
        b.up(2800);
        assertEquals(3, b.strokes().size());       // white + 2 red, nothing erased
        assertEquals(Board.PINK_RED, b.strokes().get(0).color);
        assertEquals(Board.PINK_RED, b.strokes().get(1).color);
        assertEquals(2, b.strokes().get(1).points());
        assertEquals(Board.WHITE, b.strokes().get(2).color);
    }

    @Test public void repeatedSecondFingerTapsLeaveRedDots() {
        b.down(0, 100, 100, 1000);
        for (int k = 0; k < 3; k++) {
            b.pointerDown(1 + k, 300, 200 + 50 * k, 1500 + k * 500);
            b.pointerUp(1 + k, 1560 + k * 500);
        }
        b.up(4000);
        checkRedStrokes(4, 3);
    }

    @Test public void liftFirstFingerWhileSecondStaysThenNewStroke() {
        b.down(0, 100, 100, 1000);                  // finger 1 white
        b.pointerDown(1, 300, 300, 1100);           // finger 2 red
        b.move(ids(0, 1), xy(120, 320), xy(100, 300), 2);
        b.pointerUp(0, 1200);                      // finger 1 lifts, finger 2 stays
        assertEquals(1, b.strokes().size());
        assertEquals(Board.WHITE, b.strokes().get(0).color);
        b.move(ids(1), xy(340), xy(300), 1);        // finger 2 keeps drawing red
        b.pointerDown(2, 100, 500, 1300);           // a finger lands again: second finger on screen -> red
        assertEquals(2, b.active().size());
        assertEquals(Board.PINK_RED, b.active().get(1).color);
        b.pointerUp(2, 1400);
        b.up(1500);
        assertEquals(3, b.strokes().size());
        assertEquals(Board.PINK_RED, b.strokes().get(1).color); // the finger that landed again, lifted first
        assertEquals(1, b.strokes().get(1).points());
        assertEquals(Board.PINK_RED, b.strokes().get(2).color);
        assertEquals(3, b.strokes().get(2).points());
        stroke(50, 50, 3000);                      // all lifted: next touch starts white again
        assertEquals(Board.WHITE, b.strokes().get(3).color);
    }

    // three simultaneous fingers ------------------------------------------
    @Test public void staggeredThreeFingerLandingLeavesNoMarks() {
        addStrokes(3);
        b.down(0, 10, 10, 5000);                    // finger 1
        b.pointerDown(1, 10, 80, 5060);             // finger 2
        b.pointerUp(0, 5090);                      // finger 1 bounces off: its white dot is finished
        b.pointerDown(2, 10, 150, 5120);           // finger 3: fingers 2 and 3 down
        b.pointerDown(0, 10, 20, 5150);            // finger 1 again: three fingers down together
        assertTrue(b.active().isEmpty());
        assertEquals(3, b.strokes().size());       // the bounced dot and the other landing strokes are gone
        b.pointerUp(2, 5250); b.pointerUp(1, 5250);
        b.up(5260);
        assertEquals(2, b.strokes().size());       // three-finger tap undid the last stroke
        assertEquals(0, closes);
    }

    @Test public void threeFingerLandingDiscardsRecentButKeepsIntentionalStrokes() {
        addStrokes(3);
        b.down(0, 100, 100, 5000);                  // finger 1 held
        redStroke(1, 300, 200, 5300);
        redStroke(2, 300, 300, 5800);
        redStroke(3, 300, 400, 6300);               // finished at 6400
        assertEquals(6, b.strokes().size());
        b.pointerDown(4, 500, 500, 6900);           // second finger down again
        b.pointerDown(5, 600, 500, 6910);           // third finger lands 500 ms after the last red stroke
        assertEquals(6, b.strokes().size());       // intentional red strokes kept
        assertTrue(b.active().isEmpty());          // held finger 1's stroke discarded
        b.longPressCheck(7510);                    // held: clears all
        b.pointerUp(5, 7600); b.pointerUp(4, 7600);
        b.up(7600);
        assertEquals(0, b.strokes().size());
        assertEquals(1, clears);
        assertEquals(0, closes);
    }

    @Test public void intentionalRedStrokesKeptAfterThreeFingerTap() {
        addStrokes(2);
        b.down(0, 100, 100, 5000);
        redStroke(1, 300, 200, 5300);
        redStroke(2, 300, 300, 5800);
        redStroke(3, 300, 400, 6300);
        b.pointerDown(4, 500, 500, 7000);
        b.pointerDown(5, 600, 500, 7010);           // three fingers down together
        b.pointerUp(5, 7100); b.pointerUp(4, 7100);
        b.up(7110);                                // three-finger tap: undo removes the last red stroke
        assertEquals(4, b.strokes().size());
        int red = 0;
        for (Board.Stroke s : b.strokes()) if (s.color == Board.PINK_RED) red++;
        assertEquals(2, red);
        assertEquals(Board.WHITE, b.strokes().get(0).color); // oldest kept
    }

    @Test public void threeFingerSwipeDownAfterRedStrokesKeepsThemAndCloses() {
        addStrokes(2);
        b.down(0, 300, 300, 5000);
        redStroke(1, 600, 200, 5300);
        redStroke(2, 600, 300, 5800);
        b.pointerDown(3, 500, 300, 6500);
        b.pointerDown(4, 700, 300, 6510);           // fingers 0, 3, 4 down: three at once
        b.move(ids(0, 3, 4), xy(300, 500, 700), xy(450, 450, 450), 3);
        assertEquals(1, closes);
        b.pointerUp(4, 6700); b.pointerUp(3, 6700);
        b.up(6700);
        assertEquals(4, b.strokes().size());
        assertTrue(b.active().isEmpty());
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

    @Test public void repeatedSwipeUpsEraseOldestUntilEmptySmall() {
        addStrokes(3);
        swipeUp(5000, 100);
        assertEquals(2, b.strokes().size());
        assertEquals(101f, firstX(), 0f); // oldest (100) removed
        swipeUp(6000, 100);
        assertEquals(1, b.strokes().size());
        assertEquals(102f, firstX(), 0f);
        swipeUp(7000, 100);
        assertEquals(0, b.strokes().size());
        swipeUp(8000, 100); // empty: no crash
        assertEquals(0, b.strokes().size());
        assertEquals(0, closes);
        assertEquals(0, clears);
    }

    @Test public void repeatedSwipeUpsEraseOldestLarge() {
        addStrokes(40);
        int[] expectLeft = {35, 30, 25, 20, 16, 13, 11, 9, 8};
        for (int i = 0; i < expectLeft.length; i++) {
            swipeUp(10000 + i * 1000, 150);
            assertEquals("tap " + (i + 1), expectLeft[i], b.strokes().size());
            assertEquals(100f + (40 - expectLeft[i]), firstX(), 0f);
        }
    }

    @Test public void slowThreeFingerReleaseIsNotATap() {
        addStrokes(3);
        b.down(0, 100, 300, 5000);
        b.pointerDown(1, 200, 300, 5010);
        b.pointerDown(2, 300, 300, 5020);
        b.pointerUp(2, 5500);
        b.pointerUp(1, 5600);
        b.longPressCheck(5620);
        b.up(5020 + Board.LONG_PRESS_MS + 50);
        assertEquals(3, b.strokes().size());
    }

    @Test public void twoFingerTapDoesNotErase() {
        addStrokes(3);
        b.down(0, 100, 300, 5000);
        b.pointerDown(1, 200, 300, 5010);
        b.pointerUp(1, 5100);
        b.up(5100);
        assertEquals(5, b.strokes().size()); // the two fingers drew two dots
    }

    // three-finger long press: clear all ---------------------------------
    @Test public void longPressClearsAllOnceAndReleaseDoesNotEraseOrClose() {
        addStrokes(12);
        b.down(0, 100, 300, 5000);
        b.pointerDown(1, 200, 300, 5010);
        b.pointerDown(2, 300, 300, 5020);
        assertFalse(b.longPressCheck(5020 + Board.LONG_PRESS_MS - 1));
        assertEquals(12, b.strokes().size());
        assertTrue(b.longPressCheck(5020 + Board.LONG_PRESS_MS));
        assertFalse(b.longPressCheck(5020 + Board.LONG_PRESS_MS + 100));
        assertEquals(0, b.strokes().size());
        b.pointerUp(2, 6000); b.pointerUp(1, 6000);
        b.up(6000);
        assertEquals(1, clears);
        assertEquals(0, closes);
        assertEquals(0, b.strokes().size());
        stroke(10, 10, 9000); // drawing works again afterwards
        assertEquals(1, b.strokes().size());
    }

    @Test public void drawingBeforeThirdFingerThenLongPressClearsAll() {
        addStrokes(3);
        b.down(0, 100, 300, 5000);
        b.move(ids(0), xy(150), xy(300), 1); // drew with one finger
        b.pointerDown(1, 200, 400, 5040);
        b.pointerDown(2, 300, 500, 5080);
        assertTrue(b.longPressCheck(5680));
        b.pointerUp(2, 5700); b.pointerUp(1, 5700);
        b.up(5700);
        assertEquals(0, b.strokes().size());
        assertEquals(0, closes);
    }

    @Test public void earlyReleaseDoesNotClear() {
        addStrokes(5);
        threeFingerTap(5000, 300);
        assertFalse(b.longPressCheck(9000));
        assertEquals(0, clears);
        assertEquals(4, b.strokes().size()); // it was a tap
    }

    @Test public void oneFingerHoldDoesNotClear() {
        b.down(0, 100, 100, 5000);
        assertFalse(b.longPressCheck(7000));
        b.up(7000);
        assertEquals(0, clears);
        assertEquals(1, b.strokes().size());
    }

    // three-finger swipe down: close -------------------------------------
    @Test public void swipeDownClosesOnceAndDoesNotEraseOrClear() {
        addStrokes(6);
        b.down(0, 300, 300, 5000);
        b.pointerDown(1, 400, 300, 5010);
        b.pointerDown(2, 500, 300, 5020);
        b.move(ids(0, 1, 2), xy(300, 400, 500), xy(340, 345, 335), 3);
        assertEquals(0, closes);
        b.move(ids(0, 1, 2), xy(300, 400, 500), xy(395, 390, 400), 3); // average ~95 down
        assertEquals(1, closes);
        b.move(ids(0, 1, 2), xy(300, 400, 500), xy(500, 500, 500), 3);
        assertEquals(1, closes);
        assertFalse(b.longPressCheck(5700));
        b.pointerUp(2, 5300); b.pointerUp(1, 5300);
        b.up(5300);
        assertEquals(1, closes);
        assertEquals(0, clears);
        assertEquals(6, b.strokes().size());
    }

    @Test public void shortSwipeDownDoesNotClose() {
        addStrokes(6);
        threeFingerSwipe(5000, 0, SWIPE - 10);
        assertEquals(0, closes);
        assertEquals(6, b.strokes().size());
    }

    @Test public void swipeUpDoesNotCloseButErasesOldest() {
        addStrokes(6);
        threeFingerSwipe(5000, 0, -200);
        assertEquals(0, closes);
        assertEquals(5, b.strokes().size());
        assertEquals(101f, firstX(), 0f);
    }

    @Test public void sidewaysSwipeDoesNotClose() {
        addStrokes(6);
        threeFingerSwipe(5000, 250, 0);
        threeFingerSwipe(6000, -250, 0);
        threeFingerSwipe(7000, 200, 120); // diagonal, more sideways than down
        assertEquals(0, closes);
        assertEquals(6, b.strokes().size());
    }

    @Test public void twoFingerSwipeDownDoesNotClose() {
        addStrokes(3);
        b.down(0, 300, 300, 5000);
        b.pointerDown(1, 400, 300, 5010);
        b.move(ids(0, 1), xy(300, 400), xy(600, 600), 2);
        b.pointerUp(1, 5300);
        b.up(5300);
        assertEquals(0, closes);
        assertEquals(5, b.strokes().size());
    }

    @Test public void swipeDownAfterLongPressDoesNotClose() {
        addStrokes(3);
        b.down(0, 300, 300, 5000);
        b.pointerDown(1, 400, 300, 5010);
        b.pointerDown(2, 500, 300, 5020);
        assertTrue(b.longPressCheck(5620));
        b.move(ids(0, 1, 2), xy(300, 400, 500), xy(600, 600, 600), 3);
        b.pointerUp(2, 5800); b.pointerUp(1, 5800);
        b.up(5800);
        assertEquals(0, closes);
        assertEquals(1, clears);
    }

    // stats ----------------------------------------------------------------
    @Test public void statsCountStrokesAndPoints() {
        assertEquals(0, b.strokeCount());
        assertEquals(0, b.pointCount());
        b.down(0, 10, 10, 0);
        assertEquals(1, b.strokeCount()); // live while drawing
        assertEquals(1, b.pointCount());
        b.move(ids(0), xy(20), xy(10), 1);
        b.move(ids(0), xy(30), xy(10), 1);
        assertEquals(3, b.pointCount());
        b.up(50);
        stroke(50, 50, 100); // 4 points
        assertEquals(2, b.strokeCount());
        assertEquals(7, b.pointCount());
        b.down(0, 70, 70, 200); // tap dot
        b.up(220);
        assertEquals(3, b.strokeCount());
        assertEquals(8, b.pointCount());
    }

    @Test public void statsAfterEraseAndClearAll() {
        addStrokes(12); // 4 points each
        assertEquals(12, b.strokeCount());
        assertEquals(48, b.pointCount());
        threeFingerTap(5000, 100); // undo: removes the last stroke
        assertEquals(11, b.strokeCount());
        assertEquals(44, b.pointCount());
        threeFingerSwipe(6000, 0, -200); // oldest: 11 strokes -> removes 2
        assertEquals(9, b.strokeCount());
        assertEquals(36, b.pointCount());
        b.down(0, 100, 300, 7000);
        b.pointerDown(1, 200, 300, 7010);
        b.pointerDown(2, 300, 300, 7020);
        assertTrue(b.longPressCheck(7620));
        assertEquals(0, b.strokeCount());
        assertEquals(0, b.pointCount());
        b.pointerUp(2, 7700); b.pointerUp(1, 7700);
        b.up(7700);
        assertEquals(0, b.strokeCount());
    }


    // three-finger tap: undo ---------------------------------------------
    private float lastX() { return b.strokes().get(b.strokes().size() - 1).pts.get(0); }

    @Test public void repeatedTapsUndoLastStrokeUntilEmpty() {
        addStrokes(3);                              // x = 100, 101, 102
        threeFingerTap(5000, 100);
        assertEquals(2, b.strokes().size());
        assertEquals(101f, lastX(), 0f);
        assertEquals(100f, firstX(), 0f);
        threeFingerTap(6000, 100);
        assertEquals(1, b.strokes().size());
        assertEquals(100f, lastX(), 0f);
        threeFingerTap(7000, 100);
        assertEquals(0, b.strokes().size());
        threeFingerTap(8000, 100);                  // empty: no crash
        assertEquals(0, b.strokes().size());
        assertEquals(0, b.strokeCount());
        assertEquals(0, closes);
        assertEquals(0, clears);
        assertEquals(0, oldest);
    }

    @Test public void undoRemovesLastRedOrWhiteStroke() {
        b.down(0, 100, 100, 1000);                   // white
        b.up(1050);
        b.down(0, 200, 100, 1200);                   // held finger 1
        redStroke(1, 300, 200, 1300);                // red 1
        redStroke(2, 300, 300, 1600);                // red 2
        b.up(2000);                                 // finger 1 lifted: its white stroke finished last
        assertEquals(4, b.strokes().size());
        threeFingerTap(5000, 100);
        assertEquals(3, b.strokes().size());
        assertEquals(Board.PINK_RED, b.strokes().get(2).color); // the held white stroke was last
        threeFingerTap(6000, 100);
        assertEquals(2, b.strokes().size());
        assertEquals(Board.PINK_RED, b.strokes().get(1).color);
        assertEquals(300f, b.strokes().get(1).pts.get(0), 0f);   // red 1 remains
        stroke(400, 100, 7000);
        threeFingerTap(8000, 100);
        assertEquals(2, b.strokes().size());
        assertEquals(300f, b.strokes().get(1).pts.get(0), 0f);
    }

    @Test public void undoUpdatesStats() {
        addStrokes(3);                              // 4 points each
        b.down(0, 300, 100, 2000);                   // dot
        b.up(2050);
        assertEquals(4, b.strokeCount());
        assertEquals(13, b.pointCount());
        threeFingerTap(5000, 100);
        assertEquals(3, b.strokeCount());
        assertEquals(12, b.pointCount());
        threeFingerTap(6000, 100);
        assertEquals(2, b.strokeCount());
        assertEquals(8, b.pointCount());
    }

    // three-finger swipe up: erase oldest ---------------------------------
    @Test public void swipeUpEraseCountBoundaries() {
        int[][] cases = {{1, 0}, {9, 8}, {10, 8}, {14, 12}, {25, 20}, {40, 35}};
        long t = 5000;
        for (int[] c : cases) {
            b = new Board(24f, SWIPE, null);
            addStrokes(c[0]);
            threeFingerSwipe(t, 0, -200);
            assertEquals("n=" + c[0], c[1], b.strokes().size());
            if (c[1] > 0) assertEquals(100f + (c[0] - c[1]), firstX(), 0f);
            t += 1000;
        }
        b = new Board(24f, SWIPE, null);
        threeFingerSwipe(t, 0, -200);               // empty: no crash
        assertEquals(0, b.strokes().size());
    }

    @Test public void swipeUpThresholdAndDirection() {
        addStrokes(6);
        threeFingerSwipe(5000, 0, -(SWIPE - 10));   // too short
        assertEquals(6, b.strokes().size());
        threeFingerSwipe(6000, -200, -120);         // diagonal, more sideways than up
        assertEquals(6, b.strokes().size());
        threeFingerSwipe(7000, 0, -SWIPE);          // exactly 90
        assertEquals(5, b.strokes().size());
        assertEquals(1, oldest);
    }

    @Test public void swipeUpFiresOnceCancelsLongPressAndDoesNotUndoOrClose() {
        addStrokes(12);
        b.down(0, 300, 300, 5000);
        b.pointerDown(1, 400, 300, 5010);
        b.pointerDown(2, 500, 300, 5020);
        b.move(ids(0, 1, 2), xy(300, 400, 500), xy(200, 210, 195), 3); // ~98 up
        assertEquals(1, oldest);
        assertTrue(b.consumed());
        assertEquals(10, b.strokes().size());
        b.move(ids(0, 1, 2), xy(300, 400, 500), xy(100, 100, 100), 3); // further up: no second erase
        assertEquals(1, oldest);
        assertEquals(10, b.strokes().size());
        b.move(ids(0, 1, 2), xy(300, 400, 500), xy(500, 500, 500), 3); // then down: no close
        assertEquals(0, closes);
        assertFalse(b.longPressCheck(5700));                           // long press cancelled
        assertEquals(0, clears);
        b.pointerUp(2, 5800); b.pointerUp(1, 5800);
        b.up(5800);                                                    // quick release: no undo
        assertEquals(10, b.strokes().size());
    }

    @Test public void swipeUpAfterLongPressDoesNothing() {
        addStrokes(3);
        b.down(0, 300, 300, 5000);
        b.pointerDown(1, 400, 300, 5010);
        b.pointerDown(2, 500, 300, 5020);
        assertTrue(b.longPressCheck(5620));
        b.move(ids(0, 1, 2), xy(300, 400, 500), xy(50, 50, 50), 3);
        b.pointerUp(2, 5800); b.pointerUp(1, 5800);
        b.up(5800);
        assertEquals(0, oldest);
        assertEquals(1, clears);
    }

    @Test public void swipeDownDoesNotEraseOldest() {
        addStrokes(6);
        threeFingerSwipe(5000, 0, 200);
        assertEquals(1, closes);
        assertEquals(0, oldest);
        assertEquals(6, b.strokes().size());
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
