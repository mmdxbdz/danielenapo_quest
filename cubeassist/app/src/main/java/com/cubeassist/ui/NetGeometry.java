package com.cubeassist.ui;

/**
 * 展开图（net）几何布局：4 列 x 3 行，每格是一个面。
 *
 *      panelCol:  0    1    2    3
 *   panelRow 0:          U
 *            1:    L    F    R    B
 *            2:          D
 *
 * 这个布局与 Kociemba 官方文档里的 facelet 图完全一致，
 * 所以"照这个图填色"就等于"按 Kociemba 顺序填色"。
 */
public final class NetGeometry {

    /** 面索引 0..5 = U R F D L B → 面网格中的列 */
    public static final int[] PANEL_COL = {1, 2, 1, 1, 0, 3};
    /** 面索引 0..5 = U R F D L B → 面网格中的行 */
    public static final int[] PANEL_ROW = {0, 1, 1, 2, 1, 1};

    public static final int PANEL_COLS = 4;
    public static final int PANEL_ROWS = 3;

    public static final String[] LETTERS = {"U", "R", "F", "D", "L", "B"};
    public static final String[] NAMES_CN = {"上", "右", "前", "下", "左", "后"};

    private NetGeometry() {
    }

    /** 由面网格坐标反查面索引，返回 -1 表示该格没有面 */
    public static int faceAt(int panelCol, int panelRow) {
        for (int f = 0; f < 6; f++) {
            if (PANEL_COL[f] == panelCol && PANEL_ROW[f] == panelRow) {
                return f;
            }
        }
        return -1;
    }
}