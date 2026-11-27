package com.cubeassist.core;

import java.lang.reflect.Method;

/**
 * Kociemba 两阶段算法的封装。
 *
 * 为什么用反射？因为"求解器从哪来"有三种常见情况，反射能让本工程在
 * 三种情况下都能编译通过，并在缺少求解器时给出明确提示而不是编译失败：
 *
 *   A) 上游工程的 cs/min2phase 源码（cs0x7f/min2phase 的 Java 实现）★实测可用
 *      → Search.solution(String facelets, int maxDepth, long probeMax, long probeMin, int verbose)
 *        注意第 3、4 个参数是"第二阶段探测次数上限/下限"，不是超时时间
 *   B) 某些 fork 写成 (String, int, long, int, int) 或 (String, int, int, int, int)
 *   C) Kociemba 官方 twophase.jar
 *      → Search.solution(String facelets, int maxDepth, long timeOut, boolean useSeparator)
 *   D) 完全没放求解器
 *      → isAvailable() 返回 false，界面按钮禁用并提示
 *
 * 如果你以后确定只用其中一种，可以把这里改成直接静态调用，代码会更短。
 */
public final class Solver {

    private static final String SEARCH_CLASS = "cs.min2phase.Search";

    /** 最大步数：24 足够覆盖所有状态（两阶段算法上限 20 步左右，留余量） */
    private static final int MAX_DEPTH = 24;
    /** 第二阶段探测上限：给足余量，避免上游 100 次触发 "Error 8" */
    private static final long PROBE_MAX = 1000000L;
    /** 第二阶段探测下限：0 = 找到解就返回（>0 会继续找更短的解，但更慢） */
    private static final long PROBE_MIN = 0L;
    /** verbose = 0：输出用空格分隔的解法串 */
    private static final int VERBOSE = 0;
    /** 某些 fork 把第 3 个参数当超时（毫秒） */
    private static final long TIME_OUT_MS = 10000L;

    public static final String MISSING_MSG =
            "找不到求解器类 cs.min2phase.Search。\n"
                    + "把上游工程的 app/src/main/java/cs 整个目录复制到本工程的 "
                    + "app/src/main/java/cs 再重新构建（详见 docs/03-最小可行改造.md）；"
                    + "或者把 Kociemba 官方 twophase.jar 放进 app/libs/。";

    private Solver() {
    }

    /** 求解结果：成功时 solution 非空，失败时 error 非空 */
    public static final class Result {
        private final String solution;
        private final String error;

        private Result(String solution, String error) {
            this.solution = solution;
            this.error = error;
        }

        static Result ok(String solution) {
            return new Result(solution, null);
        }

        static Result fail(String error) {
            return new Result(null, error);
        }

        public boolean isOk() {
            return solution != null && !solution.isEmpty();
        }

        public String solution() {
            return solution;
        }

        public String error() {
            return error;
        }
    }

    /** 求解器类是否在 classpath 上 */
    public static boolean isAvailable() {
        try {
            Class.forName(SEARCH_CLASS);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /**
     * 求解。faceletString 必须是 54 个字符，顺序 U R F D L B，
     * 每个面 9 个字符行优先（Kociemba 官方约定）。
     */
    public static Result solve(String faceletString) {
        if (faceletString == null || faceletString.length() != CubeModel.FACELETS) {
            return Result.fail("facelet 串长度必须是 54");
        }
        Class<?> cls;
        try {
            cls = Class.forName(SEARCH_CLASS);
        } catch (Throwable t) {
            return Result.fail(MISSING_MSG);
        }

        Object search;
        try {
            search = cls.getDeclaredConstructor().newInstance();
        } catch (Throwable t) {
            return Result.fail("无法创建求解器实例：" + describe(t));
        }

        try {
            initTables(cls);
        } catch (Throwable ignored) {
            // 部分版本没有 isInited()/init()，构造时已自建表，忽略即可
        }

        String raw;
        try {
            raw = callSolution(cls, search, faceletString);
        } catch (Throwable t) {
            return Result.fail("调用求解器失败：" + describe(t));
        }
        return interpret(raw);
    }

    // ---------------------------------------------------------------- 内部实现

    private static Method findSolution(Class<?> cls, Class<?>... paramTypes) {
        try {
            Method m = cls.getMethod("solution", paramTypes);
            m.setAccessible(true);
            return m;
        } catch (Throwable t) {
            return null;
        }
    }

    private static String callSolution(Class<?> cls, Object search, String facelets) throws Exception {
        // A) 上游 cs0x7f/min2phase：solution(String, int, long, long, int)
        //    (facelets, maxDepth, probeMax, probeMin, verbose)
        Method m = findSolution(cls, String.class, int.class, long.class, long.class, int.class);
        if (m != null) {
            return (String) m.invoke(search, facelets, Integer.valueOf(MAX_DEPTH),
                    Long.valueOf(PROBE_MAX), Long.valueOf(PROBE_MIN), Integer.valueOf(VERBOSE));
        }
        // B1) 某些 fork：(String, int, long, int, int)，第 3 个参数当超时
        m = findSolution(cls, String.class, int.class, long.class, int.class, int.class);
        if (m != null) {
            return (String) m.invoke(search, facelets, Integer.valueOf(MAX_DEPTH),
                    Long.valueOf(TIME_OUT_MS), Integer.valueOf(0), Integer.valueOf(0));
        }
        // B2) 某些 fork：(String, int, int, int, int)
        m = findSolution(cls, String.class, int.class, int.class, int.class, int.class);
        if (m != null) {
            return (String) m.invoke(search, facelets, Integer.valueOf(MAX_DEPTH),
                    Integer.valueOf((int) TIME_OUT_MS), Integer.valueOf(0), Integer.valueOf(0));
        }
        // C) Kociemba 官方 twophase.jar：solution(String, int, long, boolean)
        m = findSolution(cls, String.class, int.class, long.class, boolean.class);
        if (m != null) {
            return (String) m.invoke(search, facelets, Integer.valueOf(MAX_DEPTH),
                    Long.valueOf(TIME_OUT_MS), Boolean.TRUE);
        }
        // D) 官方变体：solution(String, int, int, boolean)
        m = findSolution(cls, String.class, int.class, int.class, boolean.class);
        if (m != null) {
            return (String) m.invoke(search, facelets, Integer.valueOf(MAX_DEPTH),
                    Integer.valueOf((int) TIME_OUT_MS), Boolean.TRUE);
        }
        throw new NoSuchMethodException("不认识的 Search.solution 签名，请检查求解器版本");
    }

    private static void initTables(Class<?> cls) throws Exception {
        boolean inited = false;
        try {
            Method isInited = cls.getMethod("isInited");
            Object v = isInited.invoke(null);
            inited = v instanceof Boolean && ((Boolean) v).booleanValue();
        } catch (NoSuchMethodException ignored) {
            // 没有就算了
        }
        if (inited) {
            return;
        }
        try {
            Method init = cls.getMethod("init");
            init.invoke(null);
        } catch (NoSuchMethodException ignored) {
            // 同上
        }
    }

    private static Result interpret(String raw) {
        if (raw == null) {
            return Result.fail("求解器没有返回结果");
        }
        String s = raw.trim();
        if (s.isEmpty()) {
            return Result.fail("这个魔方已经是复原状态，不需要转动");
        }
        if (s.startsWith("Error") || s.toLowerCase().contains("error")) {
            return Result.fail(errorText(s));
        }
        s = s.replaceAll("\\s+", " ").trim();
        return Result.ok(s);
    }

    private static String errorText(String raw) {
        char code = 0;
        for (int i = raw.length() - 1; i >= 0; i--) {
            char c = raw.charAt(i);
            if (c >= '1' && c <= '8') {
                code = c;
                break;
            }
        }
        switch (code) {
            case '1':
                return "每种颜色不是正好 9 个（颜色数量不对）";
            case '2':
                return "12 条棱块没有恰好各出现一次（有棱块重复或缺失，通常是扫描/填色有错）";
            case '3':
                return "棱翻转错误：有一个棱块需要翻转，这是非法状态，请重新扫描/填色";
            case '4':
                return "8 个角块没有恰好各出现一次（有角块重复或缺失）";
            case '5':
                return "角块扭转错误：有一个角块需要扭转，这是非法状态";
            case '6':
                return "奇偶性错误：有两个角块或两个棱块需要互换，这是非法状态";
            case '7':
                return "在最大步数内没有找到解，请重试（或把 MAX_DEPTH 调大）";
            case '8':
                return "第二阶段探测次数超过上限仍未找到解（把 Solver.PROBE_MAX 调大后重试）";
            default:
                return "求解器报错：" + raw;
        }
    }

    private static String describe(Throwable t) {
        Throwable cause = t;
        while (cause.getCause() != null && cause.getCause() != cause) {
            cause = cause.getCause();
        }
        String msg = cause.getMessage();
        return cause.getClass().getSimpleName() + (msg == null ? "" : "：" + msg);
    }
}