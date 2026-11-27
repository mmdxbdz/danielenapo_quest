import com.cubeassist.core.SelfTest;

/**
 * 在桌面 JVM 上跑设备端的那套自检逻辑：
 * 打乱 → CubeModel.toFaceletString() → Solver.solve()（真的 cs.min2phase）→ 回代 → 必须复原。
 * 这一步能证明「置换表 / 展开图约定」与「Kociemba 求解器」完全一致。
 */
public class RunSelfTest {

    public static void main(String[] args) {
        long t0 = System.currentTimeMillis();
        String report = SelfTest.run();
        System.out.println("=========== SelfTest 报告 ===========");
        System.out.println(report);
        System.out.println("=========== 用时 " + (System.currentTimeMillis() - t0) + " ms ===========");
        boolean passed = report.contains("全部通过");
        System.out.println(passed ? "RESULT: PASS" : "RESULT: FAIL");
        if (!passed) {
            System.exit(1);
        }
    }
}