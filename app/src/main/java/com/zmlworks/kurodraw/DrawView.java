package com.zmlworks.kurodraw;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.os.Build;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowInsets;

/** Black canvas that draws the board's strokes, the small stats readout, and forwards touches. */
public final class DrawView extends View {
    private static final float STROKE_DP = 4f;
    private static final float SWIPE_DP = 90f;
    private final Board board;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint statsPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final Runnable longPress;
    private final float density;
    private int insetLeft, insetTop;

    public DrawView(Context c, Runnable onClose) {
        super(c);
        density = getResources().getDisplayMetrics().density;
        board = new Board(ViewConfiguration.get(c).getScaledTouchSlop() * 3f, SWIPE_DP * density,
                new Board.Listener() {
                    @Override public void onClear() {
                        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                    }
                    @Override public void onEraseOldest() {
                        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                    }
                    @Override public void onClose() {
                        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                        onClose.run();
                    }
                });
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(STROKE_DP * density);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        statsPaint.setColor(0xFF666666);
        statsPaint.setTextSize(12 * getResources().getDisplayMetrics().scaledDensity);
        statsPaint.setTypeface(Typeface.MONOSPACE);
        longPress = () -> {
            board.longPressCheck(android.os.SystemClock.uptimeMillis());
            invalidate();
        };
        setBackgroundColor(Color.BLACK);
    }

    @Override public WindowInsets onApplyWindowInsets(WindowInsets in) {
        if (Build.VERSION.SDK_INT >= 30) {
            android.graphics.Insets i = in.getInsets(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            insetLeft = i.left;
            insetTop = i.top;
        } else {
            insetLeft = in.getSystemWindowInsetLeft();
            insetTop = in.getSystemWindowInsetTop();
            if (Build.VERSION.SDK_INT >= 28 && in.getDisplayCutout() != null) {
                insetLeft = Math.max(insetLeft, in.getDisplayCutout().getSafeInsetLeft());
                insetTop = Math.max(insetTop, in.getDisplayCutout().getSafeInsetTop());
            }
        }
        invalidate();
        return in;
    }

    @Override protected void onSizeChanged(int nw, int nh, int ow, int oh) {
        if (ow > 0 && oh > 0 && (nw != ow || nh != oh)) board.rescale((float) nw / ow, (float) nh / oh);
    }

    @Override protected void onDraw(Canvas canvas) {
        for (Board.Stroke s : board.strokes()) draw(canvas, s);
        for (Board.Stroke s : board.active()) draw(canvas, s);
        String stats = "線 " + board.strokeCount() + "  点 " + board.pointCount();
        float pad = 10 * density;
        canvas.drawText(stats, insetLeft + pad, insetTop + pad - statsPaint.ascent(), statsPaint);
    }

    private void draw(Canvas canvas, Board.Stroke s) {
        int n = s.pts.size();
        if (n < 2) return;
        paint.setColor(s.color);
        float x0 = s.pts.get(0), y0 = s.pts.get(1);
        if (n == 2) { // dot
            canvas.drawPoint(x0, y0, paint);
            return;
        }
        path.rewind();
        path.moveTo(x0, y0);
        for (int i = 2; i + 3 < n; i += 2) { // smooth curve through midpoints
            float x = s.pts.get(i), y = s.pts.get(i + 1);
            path.quadTo(x, y, (x + s.pts.get(i + 2)) / 2, (y + s.pts.get(i + 3)) / 2);
        }
        path.lineTo(s.pts.get(n - 2), s.pts.get(n - 1));
        canvas.drawPath(path, paint);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        int idx = e.getActionIndex();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                board.down(e.getPointerId(0), e.getX(0), e.getY(0), e.getEventTime());
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
                board.pointerDown(e.getPointerId(idx), e.getX(idx), e.getY(idx), e.getEventTime());
                if (e.getPointerCount() == 3) postDelayed(longPress, Board.LONG_PRESS_MS);
                break;
            case MotionEvent.ACTION_MOVE: {
                int n = e.getPointerCount();
                int[] ids = new int[n];
                float[] xs = new float[n], ys = new float[n];
                for (int i = 0; i < n; i++) { ids[i] = e.getPointerId(i); xs[i] = e.getX(i); ys[i] = e.getY(i); }
                board.move(ids, xs, ys, n);
                if (board.consumed()) removeCallbacks(longPress);
                break;
            }
            case MotionEvent.ACTION_POINTER_UP:
                board.pointerUp(e.getPointerId(idx), e.getEventTime());
                break;
            case MotionEvent.ACTION_UP:
                board.up(e.getEventTime());
                removeCallbacks(longPress);
                break;
            case MotionEvent.ACTION_CANCEL:
                board.cancel();
                removeCallbacks(longPress);
                break;
            default:
                return super.onTouchEvent(e);
        }
        invalidate();
        return true;
    }
}
