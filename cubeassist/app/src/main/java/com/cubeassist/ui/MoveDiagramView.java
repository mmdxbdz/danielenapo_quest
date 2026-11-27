package com.cubeassist.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import com.cubeassist.core.ColorClassifier;
import com.cubeassist.core.CubeModel;
import com.cubeassist.core.Move;

/**
 * 用 2D 箭头图示表示"这一步是哪个面、往哪个方向转"。
 *
 * 画两样东西：
 *   1) 上方：整颗魔方的展开图（当前状态的真实颜色），要转的那一面用蓝框高亮；
 *   2) 下方：把要转的那一面放大，中间画一个带箭头的旋转弧线。
 *      顺时针 = 弧线按屏幕上"顺时针"方向扫过来；逆时针相反；180° 两端都有箭头。
 *
 * 方向说明：展开图里的每个面都是"从该面外侧看"的正视图（这是正确展开图的性质），
 * 所以在展开图/放大图里看到的顺时针，就等于站在那个面外面看到的顺时针。
 */
public class MoveDiagramView extends View {

    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arrowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint discPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint highlightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path head = new Path();
    private final RectF rect = new RectF();
    private final RectF arcRect = new RectF();
    private final RectF box = new RectF();

    private CubeModel state = new CubeModel();
    private Move move;
    private float sweep = 1f;
    private ValueAnimator animator;

    public MoveDiagramView(Context context) {
        this(context, null);
    }

    public MoveDiagramView(Context context, AttributeSet attrs) {
        super(context, attrs);
        textPaint.setTextAlign(Paint.Align.CENTER);
        discPaint.setColor(0x66000000);
    }

    /**
     * @param state   这一步之前的状态
     * @param move    这一步（null 表示没有步骤了）
     * @param animate 是否播放箭头扫过的动画
     */
    public void show(CubeModel state, Move move, boolean animate) {
        this.state = state == null ? new CubeModel() : state;
        this.move = move;
        if (animator != null) {
            animator.cancel();
        }
        if (animate && move != null) {
            sweep = 0f;
            animator = ValueAnimator.ofFloat(0f, 1f);
            animator.setDuration(420L);
            animator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator animation) {
                    Object v = animation.getAnimatedValue();
                    sweep = v instanceof Float ? (Float) v : 1f;
                    invalidate();
                }
            });
            animator.start();
        } else {
            sweep = 1f;
        }
        invalidate();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }

        float pad = dp(4f);
        float netCell = Math.min((w - 2f * pad) / 12f, (h * 0.54f - 2f * pad) / 9f);
        if (netCell <= 0f) {
            return;
        }
        float netW = netCell * 12f;
        float netH = netCell * 9f;
        float netLeft = (w - netW) / 2f;
        float netTop = pad;

        drawNet(canvas, netLeft, netTop, netCell);

        float detailTop = netTop + netH + dp(6f);
        float detailH = h - detailTop - pad;
        if (detailH > dp(48f)) {
            float side = Math.min(w * 0.62f, detailH);
            float left = (w - side) / 2f;
            box.set(left, detailTop, left + side, detailTop + side);
            drawFocusFace(canvas, box);
        }
    }

    // ------------------------------------------------------------------ 展开图

    private void drawNet(Canvas canvas, float netLeft, float netTop, float cell) {
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeWidth(Math.max(1f, cell * 0.05f));
        strokePaint.setColor(0xFF37474F);

        for (int f = 0; f < 6; f++) {
            float panelX = netLeft + NetGeometry.PANEL_COL[f] * 3f * cell;
            float panelY = netTop + NetGeometry.PANEL_ROW[f] * 3f * cell;

            for (int r = 0; r < 3; r++) {
                for (int c = 0; c < 3; c++) {
                    int index = f * 9 + r * 3 + c;
                    rect.set(panelX + c * cell, panelY + r * cell,
                            panelX + (c + 1) * cell, panelY + (r + 1) * cell);
                    char color = state.get(index);
                    fillPaint.setStyle(Paint.Style.FILL);
                    fillPaint.setColor(ColorClassifier.toArgb(color));
                    canvas.drawRect(rect, fillPaint);
                    canvas.drawRect(rect, strokePaint);
                }
            }

            textPaint.setTextSize(cell * 0.5f);
            char center = state.center(f);
            textPaint.setColor(ColorClassifier.useDarkInk(center) ? 0xCC1B1B1F : 0xCCFFFFFF);
            canvas.drawText(NetGeometry.LETTERS[f], panelX + cell * 0.26f, panelY + cell * 0.5f, textPaint);

            if (move != null && move.faceIndex() == f) {
                highlightPaint.setStyle(Paint.Style.STROKE);
                highlightPaint.setColor(0xFF3949AB);
                highlightPaint.setStrokeWidth(Math.max(3f, cell * 0.16f));
                float inset = Math.max(2f, cell * 0.08f);
                rect.set(panelX + inset, panelY + inset,
                        panelX + 3f * cell - inset, panelY + 3f * cell - inset);
                canvas.drawRect(rect, highlightPaint);

                drawRotationArrow(canvas, panelX + 1.5f * cell, panelY + 1.5f * cell,
                        cell * 0.95f, move, sweep, false);
            }
        }
    }

    // ------------------------------------------------------------------ 放大面

    private void drawFocusFace(Canvas canvas, RectF b) {
        rect.set(b);
        fillPaint.setStyle(Paint.Style.FILL);
        int face = move == null ? -1 : move.faceIndex();

        if (face >= 0) {
            // 用这一步之前该面的 9 格真实颜色画 3x3
            float cell = b.width() / 3f;
            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setStrokeWidth(Math.max(1f, cell * 0.04f));
            strokePaint.setColor(0xFF37474F);
            for (int r = 0; r < 3; r++) {
                for (int c = 0; c < 3; c++) {
                    rect.set(b.left + c * cell, b.top + r * cell,
                            b.left + (c + 1) * cell, b.top + (r + 1) * cell);
                    fillPaint.setColor(ColorClassifier.toArgb(state.get(face * 9 + r * 3 + c)));
                    canvas.drawRect(rect, fillPaint);
                    canvas.drawRect(rect, strokePaint);
                }
            }
            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setStrokeWidth(dp(1.5f));
            strokePaint.setColor(0xFF37474F);
            canvas.drawRect(b, strokePaint);

            drawRotationArrow(canvas, b.centerX(), b.centerY(), b.width() * 0.31f, move, sweep, true);

            // 左上角标出是哪一面
            char center = state.center(face);
            textPaint.setTextSize(b.width() * 0.16f);
            textPaint.setColor(ColorClassifier.useDarkInk(center) ? 0xDD1B1B1F : 0xDDFFFFFF);
            canvas.drawText(NetGeometry.LETTERS[face], b.left + b.width() * 0.10f,
                    b.top + b.height() * 0.18f, textPaint);
        } else {
            // 没有步骤：画个"已完成"
            textPaint.setTextSize(b.width() * 0.14f);
            textPaint.setColor(0xFF2E7D32);
            canvas.drawText("已完成", b.centerX(), b.centerY() - (textPaint.descent() + textPaint.ascent()) / 2f, textPaint);
        }
    }

    // ------------------------------------------------------------------ 旋转箭头

    /**
     * @param progress 0..1，用来做"箭头扫过"的动画
     * @param withDisc 是否在箭头下面垫一个半透明黑圆（保证在任何底色上都看得清）
     */
    private void drawRotationArrow(Canvas canvas, float cx, float cy, float radius,
                                   Move m, float progress, boolean withDisc) {
        if (m == null || radius <= 0f) {
            return;
        }
        boolean clockwise = m.isClockwise() || m.turns == 2;
        if (withDisc) {
            canvas.drawCircle(cx, cy, radius * 1.30f, discPaint);
        }
        float p = progress < 0f ? 0f : (progress > 1f ? 1f : progress);

        arrowPaint.setColor(0xFFFFFFFF);
        arrowPaint.setStyle(Paint.Style.STROKE);
        arrowPaint.setStrokeCap(Paint.Cap.ROUND);
        arrowPaint.setStrokeWidth(Math.max(2f, radius * 0.22f));

        arcRect.set(cx - radius, cy - radius, cx + radius, cy + radius);

        // Canvas 的角度体系：0° 在右侧，角度增大 = 屏幕上顺时针
        float startAngle = clockwise ? 150f : 30f;
        float totalSweep = clockwise ? 250f : -250f;
        float sweepNow = totalSweep * p;

        if (Math.abs(sweepNow) > 0.5f) {
            canvas.drawArc(arcRect, startAngle, sweepNow, false, arrowPaint);
            drawArrowHead(canvas, cx, cy, radius, startAngle + sweepNow,
                    clockwise ? 1 : -1, radius * 0.42f);
        }

        if (m.turns == 2 && p > 0.999f) {
            // 180°：起始端再加一个反向箭头
            drawArrowHead(canvas, cx, cy, radius, startAngle, clockwise ? -1 : 1, radius * 0.42f);
        }
    }

    /**
     * @param direction +1 表示沿着"Canvas 角度增大"（顺时针）方向的切线，-1 反之
     */
    private void drawArrowHead(Canvas canvas, float cx, float cy, float radius,
                               float angleDeg, int direction, float size) {
        double a = Math.toRadians(angleDeg);
        float hx = cx + (float) (Math.cos(a) * radius);
        float hy = cy + (float) (Math.sin(a) * radius);
        float tx = (float) (-Math.sin(a)) * direction;
        float ty = (float) (Math.cos(a)) * direction;
        float len = (float) Math.hypot(tx, ty);
        if (len < 1e-4f) {
            return;
        }
        tx /= len;
        ty /= len;
        float px = -ty;
        float py = tx;

        head.reset();
        head.moveTo(hx + tx * size, hy + ty * size);
        head.lineTo(hx - tx * size * 0.35f + px * size * 0.62f,
                hy - ty * size * 0.35f + py * size * 0.62f);
        head.lineTo(hx - tx * size * 0.35f - px * size * 0.62f,
                hy - ty * size * 0.35f - py * size * 0.62f);
        head.close();

        Paint.Style old = arrowPaint.getStyle();
        arrowPaint.setStyle(Paint.Style.FILL);
        canvas.drawPath(head, arrowPaint);
        arrowPaint.setStyle(old);
    }
}