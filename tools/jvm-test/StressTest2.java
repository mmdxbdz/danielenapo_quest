import com.cubeassist.core.CubeModel;
import com.cubeassist.core.Move;
import com.cubeassist.core.Solver;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * 桌面 JVM 压力测试（用真的 cs.min2phase 求解器）：
 *   1. N 个随机打乱 → 求解 → 回代 → 必须复原
 *   2. 打乱 + 逆序取反 → 必须复原（不经过求解器，纯置换表可逆性）
 *   3. 非法状态必须被 check() 拦住（未填色 / 中心块重复 / 颜色数量不对）
 *   4. 换一套配色（非标准）仍能得到合法 facelet 串
 *   5. 已复原状态交给求解器 → 走"已经复原"分支
 *
 * 用法: java StressTest2 [轮数，默认 100]
 */
public class StressTest2 {

    private static final String[] FACES = {"U", "R", "F", "D", "L", "B"};
    private static final String[] SUFFIX = {"", "'", "2"};

    public static void main(String[] args) {
        int rounds = args.length > 0 ? Integer.parseInt(args[0]) : 100;
        int failures = 0;

        // ---------------- 1) 随机打乱 → 求解 → 回代
        System.out.println("[1] " + rounds + " 组随机打乱 → 求解 → 回代");
        Random random = new Random(20240607L);
        int maxLen = 0;
        int totalLen = 0;
        int solvedCount = 0;
        long totalCost = 0;
        for (int i = 0; i < rounds; i++) {
            List<String> scramble = randomScramble(random, 20 + random.nextInt(6));
            String scrambleStr = String.join(" ", scramble);

            CubeModel cube = new CubeModel();
            cube.applyAll(Move.parseSequence(scrambleStr));
            if (cube.isSolved()) {
                System.out.println("  第 " + (i + 1) + " 组打乱无效（仍复原），跳过");
                continue;
            }
            String facelets = cube.toFaceletString();

            long t0 = System.currentTimeMillis();
            Solver.Result result = Solver.solve(facelets);
            totalCost += System.currentTimeMillis() - t0;

            if (!result.isOk()) {
                failures++;
                System.out.println("  x 第 " + (i + 1) + " 组求解失败: " + result.error() + "  打乱=" + scrambleStr);
                continue;
            }
            List<Move> solution = Move.parseSequence(result.solution());
            cube.applyAll(solution);
            if (!cube.isSolved()) {
                failures++;
                System.out.println("  x 第 " + (i + 1) + " 组回代后未复原！打乱=" + scrambleStr
                        + "  解=" + result.solution());
            } else {
                solvedCount++;
            }
            int len = solution.size();
            maxLen = Math.max(maxLen, len);
            totalLen += len;
        }
        System.out.println("  完成 " + rounds + " 组：失败 " + failures + "，成功复原 " + solvedCount
                + "，平均解法长度 " + String.format("%.2f", totalLen / (double) rounds)
                + " 步，最长 " + maxLen + " 步，平均求解 " + (totalCost / rounds) + " ms");

        // ---------------- 2) 打乱 + 逆序取反 = 复原（不经过求解器）
        System.out.println("[2] 置换表自身的可逆性（打乱 + 逆序取反）");
        int invertFail = 0;
        for (int i = 0; i < rounds; i++) {
            List<Move> scramble = Move.parseSequence(String.join(" ", randomScramble(random, 25)));
            CubeModel cube = new CubeModel();
            cube.applyAll(scramble);
            List<Move> inverse = new ArrayList<>();
            for (int k = scramble.size() - 1; k >= 0; k--) {
                Move m = scramble.get(k);
                inverse.add(new Move(m.face, 4 - m.turns));
            }
            cube.applyAll(inverse);
            if (!cube.isSolved()) {
                invertFail++;
            }
        }
        System.out.println("  失败 " + invertFail + " / " + rounds);
        failures += invertFail;

        // ---------------- 3) 非法状态拦截
        System.out.println("[3] 非法状态必须被 check() 拦住");
        String SOLVED_STR = repeat('W', 9) + repeat('R', 9) + repeat('G', 9)
                + repeat('Y', 9) + repeat('O', 9) + repeat('B', 9);
        int leak = 0;

        CubeModel unfilled = CubeModel.fromString(repeat('?', 54));
        if (unfilled.check() == null) {
            System.out.println("  x 未填色的魔方没有被拦住");
            leak++;
        }
        // 中心块重复，但每种颜色仍是 9 个（U 中心改红、R 面首格改白）
        char[] dup = SOLVED_STR.toCharArray();
        dup[4] = 'R';
        dup[9] = 'W';
        String dupMsg = CubeModel.fromString(new String(dup)).check();
        if (dupMsg == null || !dupMsg.contains("中心块")) {
            System.out.println("  x 中心块重复没有被拦住（返回: " + dupMsg + "）");
            leak++;
        }
        // 颜色数量不对（把一格 W 改成 R → W 8 个、R 10 个）
        char[] bad = SOLVED_STR.toCharArray();
        bad[0] = 'R';
        if (CubeModel.fromString(new String(bad)).check() == null) {
            System.out.println("  x 颜色数量不对没有被拦住");
            leak++;
        }
        // 合法状态必须放过
        if (CubeModel.fromString(SOLVED_STR).check() != null) {
            System.out.println("  x 已复原状态被误拦");
            leak++;
        }
        System.out.println("  漏检 " + leak + " 项");
        failures += leak;

        // ---------------- 4) 非标准配色
        System.out.println("[4] 换一套配色的合法魔方");
        CubeModel colorized = CubeModel.fromString(repeat('B', 9) + repeat('R', 9) + repeat('O', 9)
                + repeat('Y', 9) + repeat('G', 9) + repeat('W', 9));
        String mapped = colorized.toFaceletString();
        String expect = repeat('U', 9) + repeat('R', 9) + repeat('F', 9)
                + repeat('D', 9) + repeat('L', 9) + repeat('B', 9);
        boolean paletteOk = mapped.equals(expect);
        System.out.println("  facelet 串 = " + mapped + "  (" + (paletteOk ? "正确" : "错误") + ")");
        if (!paletteOk) {
            failures++;
        }

        // ---------------- 5) 已复原状态
        System.out.println("[5] 已复原状态交给求解器");
        Solver.Result r = Solver.solve(new CubeModel().toFaceletString());
        boolean handled = !r.isOk() && r.error() != null && r.error().contains("已经");
        System.out.println("  返回: " + (r.isOk() ? r.solution() : r.error()) + "  (" + (handled ? "正确" : "错误") + ")");
        if (!handled) {
            failures++;
        }

        System.out.println();
        System.out.println(failures == 0 ? "RESULT: ALL PASS" : "RESULT: FAILURES=" + failures);
        if (failures != 0) {
            System.exit(1);
        }
    }

    private static String repeat(char c, int n) {
        StringBuilder sb = new StringBuilder(n);
        for (int i = 0; i < n; i++) {
            sb.append(c);
        }
        return sb.toString();
    }

    private static List<String> randomScramble(Random random, int length) {
        List<String> moves = new ArrayList<>();
        int last = -1;
        for (int i = 0; i < length; i++) {
            int face;
            do {
                face = random.nextInt(6);
            } while (face == last);
            last = face;
            moves.add(FACES[face] + SUFFIX[random.nextInt(3)]);
        }
        return moves;
    }
}