package com.cubeassist.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import com.cubeassist.core.ColorClassifier;
import com.cubeassist.core.CubeModel;

/**
 * 扫描界面上的取景框：
 *   - 屏幕正中画一个 3x3 方格（正方形，居中），把魔方的一面套进去；
 *   - 拍完照后把识别到的 9 个颜色显示在格子里，点格子可以手动纠正颜色。
 *
 * 取景框严格居中，是为了让"屏幕上的方格"和"照片正中间的正方形"一一对应，
 * 这样 FaceSampler 才能按固定比例直接采样。
 */
public class ScanOverlayView extends View {

    public interface OnCellTapListener {
        void onCellTap(int cellIndex);
    }

    private final Paint dimPaint = new Paint();
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF guide = new RectF();

    private char[] detected;
    private OnCellTapListener listener;

    public ScanOverlayView(Context context) {
        this(context, null);
    }

    public ScanOverlayView(Context context, AttributeSet attrs) {
        super(context, attrs);
        textPaint.setTextAlign(Paint.Align.CENTER);
        dimPaint.setColor(0x66000000);
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setColor(0xCCFFFFFF);
    }

    /** 取景框在 view 坐标里的位置（居中） */
    public RectF getGuideRect(RectF out) {
        out.set(guide);
        return out;
    }

    public void setDetected(char[] colors) {
        this.detected = colors;
        invalidate();
    }

    public void setOnCellTapListener(OnCellTapListener l) {
        this.listener = l;
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        updateGuide(w, h);
    }

    private void updateGuide(int w, int h) {
        float side = Math.min(w * 0.82f, h * 0.50f);
        float cx = w / 2f;
        float cy = h / 2f;
        guide.set(cx - side / 2f, cy - side / 2f, cx + side / 2f, cy + side / 2f);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        if (guide.isEmpty()) {
            updateGuide(w, h);
        }

        // 取景框外压暗
        canvas.drawRect(0f, 0f, w, guide.top, dimPaint);
        canvas.drawRect(0f, guide.bottom, w, h, dimPaint);
        canvas.drawRect(0f, guide.top, guide.left, guide.bottom, dimPaint);
        canvas.drawRect(guide.right, guide.top, w, guide.bottom, dimPaint);

        float cell = guide.width() / 3f;

        if (detected != null && detected.length == 9) {
            for (int i = 0; i < 9; i++) {
                int r = i / 3;
                int c = i % 3;
                float x = guide.left + c * cell;
                float y = guide.top + r * cell;
                char color = detected[i];
                fillPaint.setStyle(Paint.Style.FILL);
                fillPaint.setColor(ColorClassifier.toArgb(color));
                fillPaint.setAlpha(210);
                canvas.drawRect(x + dp(2f), y + dp(2f), x + cell - dp(2f), y + cell - dp(2f), fillPaint);

                textPaint.setTextSize(cell * 0.40f);
                textPaint.setColor(ColorClassifier.useDarkInk(color) ? 0xFF1B1B1F : 0xFFFFFFFF);
                String label = CubeModel.COLORS.indexOf(color) < 0 ? "?" : ColorClassifier.nameCn(color);
                float baseline = y + cell / 2f - (textPaint.descent() + textPaint.ascent()) / 2f;
                canvas.drawText(label, x + cell / 2f, baseline, textPaint);
            }
        }

        linePaint.setStrokeWidth(Math.max(2f, cell * 0.035f));
        canvas.drawRect(guide, linePaint);
        for (int i = 1; i <= 2; i++) {
            float x = guide.left + i * cell;
            float y = guide.top + i * cell;
            canvas.drawLine(x, guide.top, x, guide.bottom, linePaint);
            canvas.drawLine(guide.left, y, guide.right, y, linePaint);
        }
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_UP && detected != null) {
            int index = hitTest(event.getX(), event.getY());
            if (index >= 0) {
                performClick();
                if (listener != null) {
                    listener.onCellTap(index);
                }
                return true;
            }
        }
        return true;
    }

    @Override
    public boolean performClick() {
        super.performClick();
        return true;
    }

    private int hitTest(float x, float y) {
        if (guide.isEmpty() || !guide.contains(x, y)) {
            return -1;
        }
        float cell = guide.width() / 3f;
        int col = (int) ((x - guide.left) / cell);
        int row = (int) ((y - guide.top) / cell);
        if (col < 0 || col > 2 || row < 0 || row > 2) {
            return -1;
        }
        return row * 3 + col;
    }
}