package com.zmlworks.kurodraw;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure drawing + gesture logic (no Android classes, so it runs in JVM unit tests).
 *
 * <ul>
 *   <li>The first finger of a touch draws white, the second finger draws pink-red (a tap leaves a dot).</li>
 *   <li>When three fingers are on the screen at once, strokes still being drawn and strokes finished
 *       within the last {@link #LANDING_MS} (stray marks from the fingers landing one after another)
 *       are discarded, and nothing is drawn until every finger has lifted. Strokes finished earlier
 *       stay.</li>
 *   <li>Three-finger tap (all up within {@link #LONG_PRESS_MS}, little movement) undoes the last
 *       stroke.</li>
 *   <li>Three-finger swipe up (three fingers move up together by {@code swipePx}, more up than
 *       sideways) erases the oldest strokes: 1 stroke when fewer than 10 are on screen, otherwise
 *       strokes/5, at most 5.</li>
 *   <li>Three-finger long press (three fingers held {@link #LONG_PRESS_MS}) clears everything.</li>
 *   <li>Three-finger swipe down (three fingers move down together by {@code swipePx}, more down
 *       than sideways) closes the app.</li>
 * </ul>
 */
public final class Board {
    public static final long LONG_PRESS_MS = 600;
    public static final int MAX_ERASE = 5;
    public static final int WHITE = 0xFFFFFFFF;
    public static final int PINK_RED = 0xFFFF5577;
    public static final long LANDING_MS = 200;

    public interface Listener {
        void onClear();
        void onClose();
        void onEraseOldest();
    }

    /** One stroke: x0, y0, x1, y1, ... plus its color. */
    public static final class Stroke {
        public final List<Float> pts = new ArrayList<>();
        public final int color;
        long finished;
        Stroke(int color) { this.color = color; }
        public int points() { return pts.size() / 2; }
    }

    /** A finger on the screen. down[] is where the finger landed; mark[] where it was when the third finger landed. */
    private static final class Finger {
        final int id;
        final float[] down = new float[2], mark = new float[2], pos = new float[2];
        Stroke stroke;
        Finger(int id, float x, float y) {
            this.id = id;
            down[0] = pos[0] = x;
            down[1] = pos[1] = y;
        }
    }

    private final List<Stroke> strokes = new ArrayList<>();
    private final List<Finger> fingers = new ArrayList<>();
    private final Listener listener;
    private final float slop, swipe;

    private boolean blocked;      // three fingers were on the screen at once: no more drawing in this touch
    private boolean three;        // exactly three fingers took part in this touch
    private boolean moved;        // after the third finger landed, some finger moved beyond slop
    private boolean consumed;     // long press or swipe down already acted
    private long threeAt;

    public Board(float slopPx, float swipePx, Listener listener) {
        this.slop = slopPx;
        this.swipe = swipePx;
        this.listener = listener;
    }

    public List<Stroke> strokes() { return strokes; }

    /** True once the long press, swipe down or swipe up of this three-finger gesture has acted. */
    public boolean consumed() { return consumed; }

    /** Strokes being drawn right now, in the order they started. */
    public List<Stroke> active() {
        List<Stroke> a = new ArrayList<>();
        for (Finger f : fingers) if (f.stroke != null) a.add(f.stroke);
        return a;
    }

    public int strokeCount() { return strokes.size() + active().size(); }

    public int pointCount() {
        int n = 0;
        for (Stroke s : strokes) n += s.points();
        for (Stroke s : active()) n += s.points();
        return n;
    }

    public void down(int id, float x, float y, long t) {
        if (!fingers.isEmpty()) cancel(); // missed the previous end; start clean
        fingers.clear();
        blocked = false; three = false; moved = false; consumed = false;
        pointerDown(id, x, y, t);
    }

    public void pointerDown(int id, float x, float y, long t) {
        Finger f = new Finger(id, x, y);
        fingers.add(f);
        // Only fingers on the screen at the same time count: a second finger lifted and put down
        // again is still the second finger.
        if (fingers.size() <= 2 && !blocked) {
            f.stroke = new Stroke(fingers.size() == 1 ? WHITE : PINK_RED);
            addPoint(f.stroke, x, y);
        }
        if (fingers.size() == 3) {
            blocked = true;
            three = true;
            threeAt = t;
            strokes.removeIf(s -> t - s.finished <= LANDING_MS);
            for (Finger g : fingers) {
                g.stroke = null;
                g.mark[0] = g.pos[0];
                g.mark[1] = g.pos[1];
            }
        }
        if (fingers.size() > 3) three = false; // four or more fingers: ignore
    }

    public void move(int[] pids, float[] xs, float[] ys, int n) {
        for (int i = 0; i < n; i++) {
            Finger f = find(pids[i]);
            if (f == null) continue;
            f.pos[0] = xs[i];
            f.pos[1] = ys[i];
            if (f.stroke != null) addPoint(f.stroke, xs[i], ys[i]);
            if (three && Math.hypot(xs[i] - f.mark[0], ys[i] - f.mark[1]) > slop) moved = true;
        }
        if (three && !consumed && fingers.size() == 3) {
            if (swipeDown()) {
                consumed = true;
                if (listener != null) listener.onClose();
            } else if (swipeUp()) {
                consumed = true;
                eraseOldest();
                if (listener != null) listener.onEraseOldest();
            }
        }
    }

    /** A non-last finger lifted: its stroke is finished. */
    public void pointerUp(int id, long t) {
        Finger f = find(id);
        if (f == null) return;
        finish(f, t);
        fingers.remove(f);
    }

    /** The last finger lifted. */
    public void up(long t) {
        for (Finger f : fingers) finish(f, t);
        fingers.clear();
        if (three && !consumed && !moved && t - threeAt < LONG_PRESS_MS) undo();
        three = false;
    }

    public void cancel() {
        fingers.clear();
        three = false;
    }

    /**
     * Called {@link #LONG_PRESS_MS} after the third finger went down.
     * @return true if the long press fired (everything was cleared).
     */
    public boolean longPressCheck(long t) {
        if (three && !consumed && !moved && fingers.size() == 3 && t - threeAt >= LONG_PRESS_MS) {
            consumed = true;
            strokes.clear();
            if (listener != null) listener.onClear();
            return true;
        }
        return false;
    }

    /** Number of oldest strokes one three-finger tap removes. */
    public static int eraseCount(int n) {
        if (n <= 0) return 0;
        return Math.min(MAX_ERASE, Math.max(1, n / 5));
    }

    /** Removes the most recently finished stroke. */
    public void undo() {
        if (!strokes.isEmpty()) strokes.remove(strokes.size() - 1);
    }

    public void eraseOldest() {
        int k = eraseCount(strokes.size());
        if (k > 0) strokes.subList(0, k).clear();
    }

    /** Keeps strokes in place relative to the screen after a size change (e.g. rotation). */
    public void rescale(float sx, float sy) {
        for (Stroke s : strokes) {
            for (int i = 0; i < s.pts.size(); i += 2) {
                s.pts.set(i, s.pts.get(i) * sx);
                s.pts.set(i + 1, s.pts.get(i + 1) * sy);
            }
        }
        cancel();
    }

    private boolean swipeUp() {
        float[] d = averageMove();
        return -d[1] >= swipe && -d[1] > Math.abs(d[0]);
    }

    private boolean swipeDown() {
        float[] d = averageMove();
        return d[1] >= swipe && d[1] > Math.abs(d[0]);
    }

    /** Average movement of the fingers on the screen since the third finger landed. */
    private float[] averageMove() {
        float dx = 0, dy = 0;
        for (Finger f : fingers) {
            dx += f.pos[0] - f.mark[0];
            dy += f.pos[1] - f.mark[1];
        }
        return new float[]{dx / fingers.size(), dy / fingers.size()};
    }

    private void finish(Finger f, long t) {
        if (f.stroke == null) return;
        f.stroke.finished = t;
        strokes.add(f.stroke);
    }

    private Finger find(int id) {
        for (Finger f : fingers) if (f.id == id) return f;
        return null;
    }

    private static void addPoint(Stroke s, float x, float y) {
        int n = s.pts.size();
        if (n >= 2 && s.pts.get(n - 2) == x && s.pts.get(n - 1) == y) return;
        s.pts.add(x);
        s.pts.add(y);
    }
}
