# vendor/cs —— 上游 Kociemba 求解器源码（原样引入）

这 5 个文件来自 **`danielenapo/Rubik-s-cube-solver`** 仓库，
路径 `app/src/main/java/cs/min2phase/`，**内容未做任何修改**：

| 文件 | 大小 | 作用 |
|---|---|---|
| `Search.java` | 25979 B | 两阶段搜索主入口：`solution(String, int, long, long, int)` |
| `CoordCube.java` | 16853 B | 坐标表示 + 剪枝表 |
| `CubieCube.java` | 17793 B | 角块/棱块表示与变换 |
| `Tools.java` | 15764 B | 工具与表生成 |
| `Util.java` | 10857 B | 位运算/数组等辅助 |

- 上游地址：https://github.com/danielenapo/Rubik-s-cube-solver
- 取用版本：`master` @ commit **`197a0e78ab2d38d8d9d29141fbf26dd92b13ab1e`**（2023-03-22）
- 取用方式：经 jsDelivr CDN 拉取（`cdn.jsdelivr.net/gh/...`），因为本机到
  `raw.githubusercontent.com` 与 github.com:443 的连接不通（TCP 超时）。

## 为什么放进来

1. 这台机器上 `git clone github.com` 直接超时，不把源码放进仓库的话，"复制求解器"这一步必然失败。
2. 它属于 GPL 系代码（Kociemba 两阶段算法的实现），原样保留、保留出处，比改过再分发更清楚。

## 怎么用

```powershell
# 拷进 App 工程（第 3 步 docs/03 §5 就是这一步）
Copy-Item -Recurse -Force vendor\cs cubeassist\app\src\main\java\cs
```

`com.cubeassist.core.Solver` 是通过**反射**调用 `cs.min2phase.Search` 的，所以：

- 不放这份源码也能编译通过，只是运行时提示"找不到求解器"；
- 放了之后 `Search.solution` 的真实签名是
  `solution(String facelets, int maxDepth, long probeMax, long probeMin, int verbose)`，
  `Solver` 已经按这个签名（以及 Kociemba 官方 `twophase.jar` 的 4 参签名）做了兼容。

## 许可提醒

`Search/CoordCube/CubieCube/Tools/Util` 沿用 Kociemba 两阶段算法的 GPL 系许可；
上游仓库本身是 MIT。自己用、内部用没问题，**闭源上架前请自行评估**。
不想引入这份源码的话，可以把官方 `twophase.jar` 放进 `app/libs/`，
`Solver.java` 里已经写好了对应的反射分支，代码不用改。