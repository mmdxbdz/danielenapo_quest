package com.cubeassist.core;

import java.util.ArrayList;
import java.util.List;

/**
 * 一步转动（Singmaster 记法）：U R F D L B，可带 ' (逆时针) 或 2 (180°)。
 *
 * turns 的含义：
 *   1 = 顺时针 90°（从该面外侧看）
 *   2 = 180°
 *   3 = 逆时针 90°
 */
public final class Move {

    /** 面字母顺序，必须与 Kociemba facelet 顺序一致 */
    public static final String FACE_ORDER = "URFDLB";

    private static final String[] FACE_CN = {"上层", "右层", "前层", "下层", "左层", "后层"};
    private static final String[] VIEW_CN = {
            "从上方往下看", "从右侧看", "从正面看", "从下方往上看", "从左侧看", "从背面看"
    };

    public final char face;
    public final int turns;

    public Move(char face, int turns) {
        int f = FACE_ORDER.indexOf(Character.toUpperCase(face));
        if (f < 0) {
            throw new IllegalArgumentException("非法的面字母: " + face);
        }
        if (turns < 1 || turns > 3) {
            throw new IllegalArgumentException("turns 只能是 1/2/3: " + turns);
        }
        this.face = FACE_ORDER.charAt(f);
        this.turns = turns;
    }

    /** 解析单个记号，例如 "R" / "R'" / "R2"；无法识别返回 null */
    public static Move parse(String token) {
        if (token == null) {
            return null;
        }
        String s = token.trim();
        if (s.isEmpty()) {
            return null;
        }
        char f = Character.toUpperCase(s.charAt(0));
        if (FACE_ORDER.indexOf(f) < 0) {
            return null;
        }
        boolean prime = false;
        boolean half = false;
        for (int i = 1; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\'' || c == '\u2019' || c == '\u2032') {
                prime = true;
            } else if (c == '2') {
                half = true;
            }
        }
        int turns = half ? 2 : (prime ? 3 : 1);
        return new Move(f, turns);
    }

    /** 解析整串解法，例如 "U R2 F' B L" 或 "UR2F'BL" */
    public static List<Move> parseSequence(String text) {
        List<Move> out = new ArrayList<>();
        if (text == null) {
            return out;
        }
        int i = 0;
        int n = text.length();
        while (i < n) {
            char c = text.charAt(i);
            int f = FACE_ORDER.indexOf(Character.toUpperCase(c));
            if (f < 0) {
                i++; // 跳过空格、逗号、换行等
                continue;
            }
            i++;
            boolean prime = false;
            boolean half = false;
            while (i < n) {
                char d = text.charAt(i);
                if (d == '\'' || d == '\u2019' || d == '\u2032') {
                    prime = true;
                    i++;
                } else if (d == '2') {
                    half = true;
                    i++;
                } else {
                    break;
                }
            }
            int turns = half ? 2 : (prime ? 3 : 1);
            out.add(new Move(Character.toUpperCase(c), turns));
        }
        return out;
    }

    public int faceIndex() {
        return FACE_ORDER.indexOf(face);
    }

    /** 规范记号："R" / "R2" / "R'" */
    public String token() {
        if (turns == 2) {
            return face + "2";
        }
        if (turns == 3) {
            return face + "'";
        }
        return String.valueOf(face);
    }

    /** 例如 "右层(R)" */
    public String faceCn() {
        return FACE_CN[faceIndex()] + "(" + face + ")";
    }

    /** 例如 "顺时针 90°" */
    public String actionCn() {
        if (turns == 2) {
            return "转动 180°";
        }
        return turns == 1 ? "顺时针 90°" : "逆时针 90°";
    }

    /** 例如 "从右侧看" —— 说明"顺时针"是站在哪一侧看 */
    public String viewCn() {
        return VIEW_CN[faceIndex()];
    }

    /** 一行完整中文说明 */
    public String describeCn() {
        return faceCn() + " " + actionCn() + "（" + viewCn() + "）";
    }

    public boolean isClockwise() {
        return turns == 1;
    }

    @Override
    public String toString() {
        return token();
    }
}