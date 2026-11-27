package com.cubeassist.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import com.cubeassist.core.ColorClassifier;
import com.cubeassist.core.CubeModel;

/**
 * 可点击的魔方展开图（手动填色用）。
 * 布局见 {@link NetGeometry}：U 在上，L F R B 一行，D 在下。
 */
public class CubeNetView extends View {

    public interface OnCellTapListener {
        void onCellTap(int faceletIndex);
    }

    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint highlightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    private CubeModel model = new CubeModel();
    private OnCellTapListener listener;
    private int highlightFace = -1;
    private boolean showLetters = true;

    private float cellSize;
    private float netLeft;
    private float netTop;

    public CubeNetView(Context context) {
        this(context, null);
    }

    public CubeNetView(Context context, AttributeSet attrs) {
        super(context, attrs);
        textPaint.setTextAlign(Paint.Align.CENTER);
    }

    public void setModel(CubeModel model) {
        this.model = model == null ? new CubeModel() : model;
        invalidate();
    }

    public CubeModel getModel() {
        return model;
    }

    public void setOnCellTapListener(OnCellTapListener listener) {
        this.listener = listener;
    }

    /** 高亮某一个面（-1 = 不高亮） */
    public void setHighlightFace(int face) {
        this.highlightFace = face;
        invalidate();
    }

    public void setShowLetters(boolean show) {
        this.showLetters = show;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0 || model == null) {
            return;
        }

        float cell = Math.min(w / (float) (NetGeometry.PANEL_COLS * 3),
                h / (float) (NetGeometry.PANEL_ROWS * 3));
        cell *= 0.96f;
        cellSize = cell;
        float netW = cell * 3f * NetGeometry.PANEL_COLS;
        float netH = cell * 3f * NetGeometry.PANEL_ROWS;
        netLeft = (w - netW) / 2f;
        netTop = (h - netH) / 2f;

        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeWidth(Math.max(1f, cell * 0.05f));
        strokePaint.setColor(0xFF37474F);

        for (int f = 0; f < 6; f++) {
            float panelX = netLeft + NetGeometry.PANEL_COL[f] * 3f * cell;
            float panelY = netTop + NetGeometry.PANEL_ROW[f] * 3f * cell;

            for (int r = 0; r < 3; r++) {
                for (int c = 0; c < 3; c++) {
                    int index = f * 9 + r * 3 + c;
                    float x = panelX + c * cell;
                    float y = panelY + r * cell;
                    rect.set(x, y, x + cell, y + cell);

                    char color = model.get(index);
                    fillPaint.setStyle(Paint.Style.FILL);
                    fillPaint.setColor(ColorClassifier.toArgb(color));
                    canvas.drawRect(rect, fillPaint);
                    canvas.drawRect(rect, strokePaint);

                    if (CubeModel.COLORS.indexOf(color) < 0) {
                        textPaint.setTextSize(cell * 0.55f);
                        textPaint.setColor(0xFF5F6368);
                        drawCenteredText(canvas, "?", rect);
                    } else if (r == 1 && c == 1) {
                        // 中心块：画个小圈，提示它决定了这个面的颜色
                        float ring = cell * 0.16f;
                        strokePaint.setColor(ColorClassifier.useDarkInk(color) ? 0x66000000 : 0x88FFFFFF);
                        canvas.drawCircle(rect.centerX(), rect.centerY(), ring, strokePaint);
                        strokePaint.setColor(0xFF37474F);
                    }
                }
            }

            if (showLetters) {
                textPaint.setTextSize(cell * 0.42f);
                char center = model.center(f);
                textPaint.setColor(ColorClassifier.useDarkInk(center) ? 0xCC1B1B1F : 0xCCFFFFFF);
                canvas.drawText(NetGeometry.LETTERS[f], panelX + cell * 0.22f, panelY + cell * 0.42f, textPaint);
            }

            if (highlightFace == f) {
                highlightPaint.setStyle(Paint.Style.STROKE);
                highlightPaint.setColor(0xFF3949AB);
                highlightPaint.setStrokeWidth(Math.max(3f, cell * 0.14f));
                float inset = Math.max(2f, cell * 0.07f);
                rect.set(panelX + inset, panelY + inset, panelX + 3f * cell - inset, panelY + 3f * cell - inset);
                canvas.drawRect(rect, highlightPaint);
            }
        }
    }

    private void drawCenteredText(Canvas canvas, String text, RectF box) {
        float cy = box.centerY() - (textPaint.descent() + textPaint.ascent()) / 2f;
        canvas.drawText(text, box.centerX(), cy, textPaint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_UP) {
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
        if (cellSize <= 0f) {
            return -1;
        }
        float relX = x - netLeft;
        float relY = y - netTop;
        if (relX < 0f || relY < 0f) {
            return -1;
        }
        int col = (int) Math.floor(relX / cellSize);
        int row = (int) Math.floor(relY / cellSize);
        if (col < 0 || row < 0 || col >= NetGeometry.PANEL_COLS * 3 || row >= NetGeometry.PANEL_ROWS * 3) {
            return -1;
        }
        int face = NetGeometry.faceAt(col / 3, row / 3);
        if (face < 0) {
            return -1;
        }
        return face * 9 + (row % 3) * 3 + (col % 3);
    }
}