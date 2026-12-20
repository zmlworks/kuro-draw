package com.zmlworks.kurodraw;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure drawing + gesture logic (no Android classes, so it runs in JVM unit tests).
 *
 * <ul>
 *   <li>One finger draws a stroke (a tap leaves a dot).</li>
 *   <li>As soon as a second finger touches, the stroke in progress is discarded and nothing is
 *       drawn until every finger has lifted, so multi-finger gestures never leave stray marks.</li>
 *   <li>Three-finger tap (all three up within {@link #LONG_PRESS_MS}, little movement) erases the
 *       oldest strokes: 1 stroke when fewer than 10 are on screen, otherwise strokes/5, at most 5.</li>
 *   <li>Three-finger long press (three fingers held {@link #LONG_PRESS_MS}) closes the app.</li>
 * </ul>
 */
public final class Board {
    public static final long LONG_PRESS_MS = 600;
    public static final int MAX_ERASE = 5;

    public interface Listener {
        void onClose();
    }

    /** One stroke: x0, y0, x1, y1, ... */
    public static final class Stroke {
        public final List<Float> pts = new ArrayList<>();
    }

    private final List<Stroke> strokes = new ArrayList<>();
    private final List<Integer> ids = new ArrayList<>();
    private final List<float[]> down = new ArrayList<>(); // start position of each finger in this touch
    private final Listener listener;
    private final float slop;

    private boolean moved;        // some finger moved beyond slop
    private boolean multi;        // two or more fingers took part in this touch
    private boolean three;        // three fingers were down together in this touch
    private boolean closed;       // the long press already fired
    private long threeAt;         // time when the third finger went down
    private Stroke current;       // stroke being drawn by one finger

    public Board(float slopPx, Listener listener) {
        this.slop = slopPx;
        this.listener = listener;
    }

    public List<Stroke> strokes() { return strokes; }
    public Stroke current() { return current; }

    public void down(int id, float x, float y, long t) {
        if (!ids.isEmpty()) { cancel(); } // missed the previous end; start clean
        ids.clear(); down.clear();
        moved = false; multi = false; three = false; closed = false;
        add(id, x, y);
        current = new Stroke();
        addPoint(current, x, y);
    }

    public void pointerDown(int id, float x, float y, long t) {
        if (ids.isEmpty() || closed) return;
        add(id, x, y);
        multi = true;
        current = null; // discard the stroke started by the first finger
        if (ids.size() == 3) { three = true; threeAt = t; }
        if (ids.size() > 3) three = false; // four or more fingers: ignore
    }

    public void move(int[] pids, float[] xs, float[] ys, int n) {
        for (int i = 0; i < n; i++) {
            int k = ids.indexOf(pids[i]);
            if (k >= 0) {
                float[] d = down.get(k);
                if (Math.hypot(xs[i] - d[0], ys[i] - d[1]) > slop) moved = true;
            }
        }
        if (current != null && ids.size() == 1) {
            for (int i = 0; i < n; i++) if (pids[i] == ids.get(0)) addPoint(current, xs[i], ys[i]);
        }
    }

    /** A non-last finger lifted. */
    public void pointerUp(int id) {
        int k = ids.indexOf(id);
        if (k >= 0) { ids.remove(k); down.remove(k); }
    }

    /** The last finger lifted. */
    public void up(long t) {
        if (current != null) strokes.add(current);
        current = null;
        if (three && !closed && !moved && t - threeAt < LONG_PRESS_MS) eraseOldest();
        ids.clear(); down.clear();
        three = false;
    }

    public void cancel() {
        current = null;
        ids.clear(); down.clear();
        three = false;
    }

    /**
     * Called {@link #LONG_PRESS_MS} after the third finger went down.
     * @return true if the long press fired (the app should close).
     */
    public boolean longPressCheck(long t) {
        if (three && !closed && !moved && ids.size() == 3 && t - threeAt >= LONG_PRESS_MS) {
            closed = true;
            if (listener != null) listener.onClose();
            return true;
        }
        return false;
    }

    /** Number of oldest strokes one three-finger tap removes. */
    public static int eraseCount(int n) {
        if (n <= 0) return 0;
        return Math.min(MAX_ERASE, Math.max(1, n / 5));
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
        current = null;
    }

    private void add(int id, float x, float y) {
        ids.add(id);
        down.add(new float[]{x, y});
    }

    private static void addPoint(Stroke s, float x, float y) {
        int n = s.pts.size();
        if (n >= 2 && s.pts.get(n - 2) == x && s.pts.get(n - 1) == y) return;
        s.pts.add(x);
        s.pts.add(y);
    }
}
