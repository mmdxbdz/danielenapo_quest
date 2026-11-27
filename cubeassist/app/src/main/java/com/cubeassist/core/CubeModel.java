package com.cubeassist.core;

import java.util.List;

/**
 * 用 54 个"颜色"字符表示的 3x3 魔方状态。
 *
 * facelet 编号与 Kociemba 官方约定完全一致：
 *   U: 0..8, R: 9..17, F: 18..26, D: 27..35, L: 36..44, B: 45..53
 * 每个面 9 格按行优先排列，方向是"从该面外侧看过去的正视图"。
 * 展开图：
 *              U
 *          L   F   R   B
 *              D
 * 这也是手动填色界面直接使用的布局，所以填完就是 Kociemba 需要的顺序，
 * 不需要任何额外的旋转/镜像换算。
 *
 * 颜色字符：W 白, R 红, G 绿, Y 黄, O 橙, B 蓝。
 * （注意：'B' 作为颜色表示"蓝色"，而面字母里的 'B' 表示"后面"，两者用途不同。）
 */
public final class CubeModel {

    public static final String FACE_ORDER = "URFDLB";
    public static final String COLORS = "WRGYOB";
    public static final int FACELETS = 54;

    /** 已复原时的 6 个面颜色（U 白 / R 红 / F 绿 / D 黄 / L 橙 / B 蓝） */
    private static final String SOLVED_COLORS = "WRGYOB";

    private final char[] facelets = new char[FACELETS];

    public CubeModel() {
        reset();
    }

    /** 已复原状态 */
    public static CubeModel solved() {
        return new CubeModel();
    }

    /** 从 54 个颜色字符构造 */
    public static CubeModel fromString(String s) {
        if (s == null || s.length() != FACELETS) {
            throw new IllegalArgumentException("状态串长度必须是 54，实际 " + (s == null ? 0 : s.length()));
        }
        CubeModel m = new CubeModel();
        for (int i = 0; i < FACELETS; i++) {
            m.facelets[i] = Character.toUpperCase(s.charAt(i));
        }
        return m;
    }

    public void reset() {
        for (int f = 0; f < 6; f++) {
            char c = SOLVED_COLORS.charAt(f);
            for (int i = 0; i < 9; i++) {
                facelets[f * 9 + i] = c;
            }
        }
    }

    public char get(int index) {
        return facelets[index];
    }

    public void set(int index, char color) {
        facelets[index] = color;
    }

    /** 直接暴露内部数组（供自定义 View 只读遍历，避免每帧拷贝） */
    public char[] raw() {
        return facelets;
    }

    public CubeModel copy() {
        CubeModel m = new CubeModel();
        System.arraycopy(facelets, 0, m.facelets, 0, FACELETS);
        return m;
    }

    /** 第 face 个面（0=U..5=B）的中心块颜色 */
    public char center(int face) {
        return facelets[face * 9 + 4];
    }

    public static int faceOf(int index) {
        return index / 9;
    }

    /** 施加一步转动 */
    public void apply(Move move) {
        int[] perm = CubeMoves.PERM[move.faceIndex()];
        for (int t = 0; t < move.turns; t++) {
            char[] out = new char[FACELETS];
            for (int i = 0; i < FACELETS; i++) {
                out[i] = facelets[perm[i]];
            }
            System.arraycopy(out, 0, facelets, 0, FACELETS);
        }
    }

    public void applyAll(List<Move> moves) {
        if (moves == null) {
            return;
        }
        for (Move m : moves) {
            apply(m);
        }
    }

    /** 返回施加这些转动之后的新状态（不改动自己） */
    public CubeModel after(List<Move> moves) {
        CubeModel m = copy();
        m.applyAll(moves);
        return m;
    }

    public boolean isSolved() {
        for (int f = 0; f < 6; f++) {
            char c = facelets[f * 9];
            for (int i = 1; i < 9; i++) {
                if (facelets[f * 9 + i] != c) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * 基本合法性检查（数量/中心块）。通过返回 null，否则返回中文原因。
     * 更深层的合法性（棱翻转、角扭曲、奇偶性）交给求解器判断。
     */
    public String check() {
        int[] count = new int[128];
        for (int i = 0; i < FACELETS; i++) {
            char c = facelets[i];
            if (COLORS.indexOf(c) < 0) {
                return "第 " + (i + 1) + " 格还没填色";
            }
            count[c]++;
        }
        for (int i = 0; i < COLORS.length(); i++) {
            char c = COLORS.charAt(i);
            if (count[c] != 9) {
                return "颜色「" + ColorClassifier.nameCn(c) + "」出现 " + count[c] + " 次，应该正好 9 次";
            }
        }
        int[] seen = new int[128];
        for (int f = 0; f < 6; f++) {
            char c = center(f);
            if (seen[c] > 0) {
                return "有两个面的中心块颜色相同（都是" + ColorClassifier.nameCn(c) + "），请检查填色";
            }
            seen[c]++;
        }
        return null;
    }

    /**
     * 转成 Kociemba 需要的 facelet 字符串（U R F D L B 顺序，共 54 个字母）。
     * 颜色 → 面字母的映射由每个面的中心块决定，所以无论用户拿的是
     * 白顶/红右/绿前的标准配色，还是别的合法配色，都能正确求解。
     */
    public String toFaceletString() {
        char[] colorToFace = new char[128];
        for (int f = 0; f < 6; f++) {
            char color = center(f);
            if (colorToFace[color] != 0) {
                throw new IllegalStateException("两个面的中心块颜色相同，无法确定面名");
            }
            colorToFace[color] = FACE_ORDER.charAt(f);
        }
        StringBuilder sb = new StringBuilder(FACELETS);
        for (int i = 0; i < FACELETS; i++) {
            char color = facelets[i];
            char face = colorToFace[color];
            if (face == 0) {
                throw new IllegalStateException("第 " + (i + 1) + " 格的颜色「"
                        + ColorClassifier.nameCn(color) + "」找不到对应的面");
            }
            sb.append(face);
        }
        return sb.toString();
    }

    /** 供调色板循环用：返回该状态串 */
    public String toColorString() {
        return new String(facelets);
    }
}