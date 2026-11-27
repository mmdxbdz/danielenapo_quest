package com.cubeassist.core;

import android.graphics.Color;

/**
 * 把一个 RGB 像素判断成 6 种标准魔方颜色之一。
 *
 * 上游工程用的是"固定 RGB 阈值"（如 R>=100 && G<100 && B<100 判红），
 * 在强光/阴影下很容易把橙、红、黄搞混。这里改成 HSV 判断：
 *   - V（亮度）太低 → 认为没看清，返回 '?'
 *   - S（饱和度）很低 → 白色
 *   - 其余按 Hue（色相）分段，明度只用来兜底
 * 这样对整体偏亮/偏暗的容忍度高得多。
 */
public final class ColorClassifier {

    /** 无法识别 */
    public static final char UNKNOWN = '?';

    /** 调色板顺序（手动填色时循环用） */
    public static final char[] PALETTE = {'W', 'R', 'G', 'Y', 'O', 'B'};

    private ColorClassifier() {
    }

    /** @param argb 0xAARRGGBB */
    public static char classify(int argb) {
        int r = (argb >> 16) & 0xFF;
        int g = (argb >> 8) & 0xFF;
        int b = argb & 0xFF;
        return classify(r, g, b);
    }

    public static char classify(int r, int g, int b) {
        float[] hsv = new float[3];
        Color.RGBToHSV(r, g, b, hsv);
        float h = hsv[0];
        float s = hsv[1];
        float v = hsv[2];

        if (v < 0.12f) {
            return UNKNOWN;              // 太暗
        }
        if (s < 0.22f) {
            return v >= 0.45f ? 'W' : UNKNOWN; // 低饱和 + 够亮 = 白
        }
        if (h < 18f || h >= 342f) {
            return 'R';                  // 红
        }
        if (h < 45f) {
            return 'O';                  // 橙
        }
        if (h < 72f) {
            return 'Y';                  // 黄
        }
        if (h < 165f) {
            return 'G';                  // 绿
        }
        if (h < 262f) {
            return 'B';                  // 蓝
        }
        // 262°~342° 是品红/紫，正常魔方里没有，多半是光照异常的红色，交给用户手动改
        return UNKNOWN;
    }

    /** 颜色字符 → 显示用 ARGB */
    public static int toArgb(char color) {
        switch (color) {
            case 'W':
                return 0xFFFFFFFF;
            case 'R':
                return 0xFFE53935;
            case 'G':
                return 0xFF43A047;
            case 'Y':
                return 0xFFFDD835;
            case 'O':
                return 0xFFFB8C00;
            case 'B':
                return 0xFF1E88E5;
            default:
                return 0xFF9E9E9E;
        }
    }

    public static String nameCn(char color) {
        switch (color) {
            case 'W':
                return "白";
            case 'R':
                return "红";
            case 'G':
                return "绿";
            case 'Y':
                return "黄";
            case 'O':
                return "橙";
            case 'B':
                return "蓝";
            default:
                return "未识别";
        }
    }

    /** 手动填色时点一下循环到下一个颜色 */
    public static char next(char color) {
        for (int i = 0; i < PALETTE.length; i++) {
            if (PALETTE[i] == color) {
                return PALETTE[(i + 1) % PALETTE.length];
            }
        }
        return PALETTE[0];
    }

    /** 该颜色上面应该用深色还是浅色字 */
    public static boolean useDarkInk(char color) {
        return color == 'W' || color == 'Y';
    }
}