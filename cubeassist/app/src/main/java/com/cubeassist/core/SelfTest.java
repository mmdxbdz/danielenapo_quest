package com.cubeassist.core;

import java.util.List;

/**
 * 设备端自检：打乱 → 求解 → 把解回代。
 *
 * 这一步能一次性验证两件事：
 *   1) 54 格置换表（CubeMoves）与 Kociemba 的 facelet 约定是否一致；
 *   2) 求解器是否真的被正确加载、反射调用签名是否匹配。
 *
 * 如果自检第 5 步失败，说明"我给你的置换表"和"你放进去的求解器"约定的编号不一致，
 * 打开 docs/02-核心模块拆解.md 里的 facelet 编号图对照检查即可。
 */
public final class SelfTest {

    private SelfTest() {
    }

    /** 在后台线程调用，返回多行报告 */
    public static String run() {
        StringBuilder sb = new StringBuilder();

        CubeModel cube = new CubeModel();
        sb.append("1) 初始状态: ").append(cube.isSolved() ? "已复原 ✓" : "不是复原态 ✗").append('\n');

        String scramble = "R U R' U' F2 D L2 B' R2 U2 F'";
        List<Move> scrambleMoves = Move.parseSequence(scramble);
        sb.append("2) 打乱: ").append(scramble)
                .append("（解析出 ").append(scrambleMoves.size()).append(" 步）\n");
        cube.applyAll(scrambleMoves);
        sb.append("   打乱后: ").append(cube.isSolved() ? "仍是复原态 ✗（置换表有问题）" : "已打乱 ✓").append('\n');

        String facelets = cube.toFaceletString();
        sb.append("3) facelet 串: ").append(facelets).append('\n');

        if (!Solver.isAvailable()) {
            sb.append("4) 求解器不可用 ✗\n").append(Solver.MISSING_MSG).append('\n');
            return sb.toString();
        }

        long t0 = System.currentTimeMillis();
        Solver.Result result = Solver.solve(facelets);
        long cost = System.currentTimeMillis() - t0;

        if (!result.isOk()) {
            sb.append("4) 求解失败（").append(cost).append("ms）✗\n   ").append(result.error()).append('\n');
            return sb.toString();
        }

        List<Move> solution = Move.parseSequence(result.solution());
        sb.append("4) 求解成功（").append(cost).append("ms，").append(solution.size()).append(" 步）\n   ")
                .append(result.solution()).append('\n');

        cube.applyAll(solution);
        sb.append("5) 把解回代后: ")
                .append(cube.isSolved() ? "已复原 ✓ 全部通过" : "未复原 ✗ 置换表与求解器编号约定不一致");
        return sb.toString();
    }
}