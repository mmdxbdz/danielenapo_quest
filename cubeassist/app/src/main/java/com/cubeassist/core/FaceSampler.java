package com.cubeassist.core;

import android.graphics.Bitmap;

/**
 * 从照片上取样 9 个格子的平均颜色。
 *
 * 做法（对应"扫描"里最容易被光照坑的一步）：在照片正中间取一个正方形，
 * 切成 3x3，每格只取内部 60% 区域的 5x5 个点求平均，
 * 这样能避开格子边缘的高光和黑缝。
 */
public final class FaceSampler {

    private FaceSampler() {
    }

    /**
     * @param bmp             已按旋转角度摆正的位图
     * @param roiSideFraction 正方形边长占图片短边的比例（建议 0.5~0.7）
     * @return 9 个 ARGB 颜色，行优先（下标 = row * 3 + col）
     */
    public static int[] sample9(Bitmap bmp, float roiSideFraction) {
        int w = bmp.getWidth();
        int h = bmp.getHeight();
        float fraction = clamp(roiSideFraction, 0.1f, 1.0f);
        float side = Math.min(w, h) * fraction;
        float left = (w - side) / 2f;
        float top = (h - side) / 2f;
        float cell = side / 3f;

        int[] out = new int[9];
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                float cx = left + cell * (col + 0.5f);
                float cy = top + cell * (row + 0.5f);
                float half = cell * 0.30f;
                long sumR = 0;
                long sumG = 0;
                long sumB = 0;
                int n = 0;
                for (int iy = 0; iy < 5; iy++) {
                    int py = clampInt(Math.round(cy - half + (2f * half) * iy / 4f), 0, h - 1);
                    for (int ix = 0; ix < 5; ix++) {
                        int px = clampInt(Math.round(cx - half + (2f * half) * ix / 4f), 0, w - 1);
                        int p = bmp.getPixel(px, py);
                        sumR += (p >> 16) & 0xFF;
                        sumG += (p >> 8) & 0xFF;
                        sumB += p & 0xFF;
                        n++;
                    }
                }
                int r = (int) (sumR / n);
                int g = (int) (sumG / n);
                int b = (int) (sumB / n);
                out[row * 3 + col] = 0xFF000000 | (r << 16) | (g << 8) | b;
            }
        }
        return out;
    }

    /** 把 9 个 ARGB 颜色分类成颜色字符 */
    public static char[] classify9(int[] colors) {
        char[] out = new char[9];
        for (int i = 0; i < 9 && i < colors.length; i++) {
            out[i] = ColorClassifier.classify(colors[i]);
        }
        return out;
    }

    private static int clampInt(int v, int min, int max) {
        if (v < min) {
            return min;
        }
        return Math.min(v, max);
    }

    private static float clamp(float v, float min, float max) {
        if (v < min) {
            return min;
        }
        return Math.min(v, max);
    }
}