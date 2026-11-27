# 魔方助手（CubeAssist）—— 基于 danielenapo/Rubik-s-cube-solver 的简化改造

仓库地址：<https://github.com/mmdxbdz/danielenapo_quest>

这个仓库回答你的四步问题，并且**已经写好了一个能直接放进 Android Studio 的简化版 App**（dist/ 里还有编好的 APK）。

| 你的步骤 | 去哪儿看 |
|---|---|
| **第一步** 环境与导入、依赖、编译报错处理 | [`docs/01-工程导入与依赖.md`](docs/01-工程导入与依赖.md) |
| **第二步** 三个核心模块拆解（扫描/求解/3D） | [`docs/02-核心模块拆解.md`](docs/02-核心模块拆解.md) |
| **第三步** 最小可行改造（代码 + 集成步骤） | [`docs/03-最小可行改造.md`](docs/03-最小可行改造.md) |
| **第四步** 打包签名 APK 与安装 | [`docs/04-打包与安装.md`](docs/04-打包与安装.md) |
| 现成的简化版工程 | [`cubeassist/`](cubeassist)（16 个 Java 文件、约 2400 行 + 10 个资源 + 构建脚本） |

> 一句话结论：**上游原版今天编译不过**（AGP 4.2.2 + jcenter + 一个空的 `-SNAPSHOT` 依赖），
> 而且它的"3D 展示"正是卡在死依赖上的那部分。所以我把它拆成
> 「保留 Kociemba 求解 + 保留摄像头扫描 + 用手动填色兜底 + 结果改成 2D 箭头」。

---

## 最快的一条路：直接装我编好的 APK

```powershell
adb install -r dist\CubeAssist-1.0-release.apk
# 或者把 dist\CubeAssist-1.0-release.apk 传到手机上点安装
```

`dist/` 里的两个包是真的编译产物（JDK 17 + Gradle 8.11.1 + AGP 8.7.2 + Android SDK 35）：

| 文件 | 大小 | 说明 |
|---|---|---|
| `dist/CubeAssist-1.0-release.apk` | 5.19 MB | 已签名（`apksigner verify` 通过），包名 `com.cubeassist` |
| `dist/CubeAssist-1.0-debug.apk` | 6.36 MB | 调试包，包名 `com.cubeassist.debug`，可与上面的共存 |

装好后先点首页「③ 使用说明 / 自检」→「运行自检」，看到 `已复原 ✓ 全部通过` 就说明求解器正常。

---

## 自己要改代码/重新构建

```powershell
# 1) 拿到求解器（上游的 Kociemba 两阶段实现：cs.min2phase，5 个源文件）
git clone --depth 1 https://github.com/danielenapo/Rubik-s-cube-solver.git upstream
Copy-Item -Recurse -Force upstream\app\src\main\java\cs cubeassist\app\src\main\java\cs

# 2) 补齐 gradle wrapper 的二进制文件（我这边没法生成 exe/jar）
Copy-Item upstream\gradlew, upstream\gradlew.bat cubeassist\
Copy-Item upstream\gradle\wrapper\gradle-wrapper.jar cubeassist\gradle\wrapper\ -Force

# 3) 用 Android Studio 打开 cubeassist/ → Sync → Run
```

没有 Android Studio 也能编（我这边就是这么出的包），见 `docs/04` 第 2.6 节；
或者用脚本把你的 AS 工程装配起来：

```powershell
pwsh -File tools\install-into-as-project.ps1 -TargetProject C:\Users\你\AndroidStudioProjects\CubeAssist
```

**验收顺序**（很重要，别跳过）：

1. 首页 →「③ 使用说明 / 自检」→「运行自检」→ 必须看到 **`5) 把解回代后: 已复原 ✓ 全部通过`**
2. 首页 →「② 手动填色」→「填一个示例」→「求解」→ 用「下一步」走到 `全部完成 · 魔方已复原 🎉`
3. 首页 →「① 摄像头扫描魔方」→ 按 `docs/03` 第 6 节的 6 个朝向扫；每面识别结果可点格子改色

---

## App 长什么样（4 个界面）

```
首页                 手动填色                 2D 箭头逐步展示            扫描
┌────────────┐      ┌────────────┐          ┌────────────────┐      ┌────────────┐
│   ① 扫描   │      │  U         │          │ 第 3/18 步: R  │      │ ┌──┬──┬──┐ │
│   ② 手填   │      │ L  F  R  B │          │ 右层 顺时针90° │      │ ├──┼──┼──┤ │
│   ③ 说明   │      │    D       │          │  ┌──────────┐  │      │ ├──┼──┼──┤ │
│            │      │  [色块色块] │          │  │ 展开图+  │  │      │ └──┴──┴──┘ │
│ 求解器:就绪 │      │ 求解       │          │  │ 放大面+ ↻│  │      │ 第2/6面 提示│
└────────────┘      └────────────┘          │  └──────────┘  │      │ [拍摄][确认]│
                                             │ 上一步 播放 下一步│      └────────────┘
                                             └────────────────┘
```

- **手动填色**：整块展开图一次填完（布局 = Kociemba 官方 facelet 顺序，填完无需换算），
  点格子换色，底部 6 个色块选当前颜色，还有「填一个示例」用于快速验证。
- **2D 箭头展示**：上半屏是当前魔方真实颜色的展开图，要转的面用蓝框高亮；
  下半屏把该面放大 3×，中间画一条带箭头的旋转弧线（顺时针/逆时针/180° 双箭头），
  配文字「右层(R) 逆时针 90°（从右侧看）」，还有步骤序列高亮 + 自动播放。
- **扫描**：CameraX 后置相机 + 屏幕正中固定 3×3 取景框（和上游同思路），
  拍完把 9 格颜色画在原位，认错就点一下换色；6 面按引导依次扫描后直接求解。

---

## 目录

```
danielenapo_quest/
├── README.md                        ← 你正在看
├── docs/
│   ├── 01-工程导入与依赖.md          上游为什么编译不过 + 12 条报错对照表 + 修好的构建脚本
│   ├── 02-核心模块拆解.md            扫描/求解/3D 三个模块逐文件拆解（对着真实代码）
│   ├── 03-最小可行改造.md            设计决策、数据约定、关键代码、扫描协议、可选 OpenCV 增强
│   └── 04-打包与安装.md              debug/release、keytool、签名、adb 安装、常见报错
├── cubeassist/                     ← 简化版 Android 工程（可直接用 AS 打开）
│   ├── settings.gradle.kts  build.gradle.kts  gradle.properties
│   ├── gradle/wrapper/gradle-wrapper.properties
│   └── app/
│       ├── build.gradle.kts        AGP 8.7.2 / compileSdk 35 / minSdk 24 / CameraX / 自动签名
│       ├── proguard-rules.pro      -keep cs.min2phase.**
│       └── src/main/
│           ├── AndroidManifest.xml
│           ├── java/com/cubeassist/core/   CubeMoves CubeModel Move Solver
│           │                               ColorClassifier FaceSampler SelfTest
│           ├── java/com/cubeassist/ui/     Main/ManualInput/Scan/Solution/Help Activity
│           │                               CubeNetView MoveDiagramView ScanOverlayView NetGeometry
│           └── res/                        layout×5  drawable×2  values×3
├── vendor/cs/min2phase/            ← 上游 Kociemba 求解器原版（5 个文件，未做修改）
│                                     master @ 197a0e7；因为本机连不上 github.com 才随仓库提供
├── dist/                           ← 我编好的两个 APK（release 已签名）
│   ├── CubeAssist-1.0-release.apk    5.19 MB
│   └── CubeAssist-1.0-debug.apk      6.36 MB
└── tools/                          ← 验证与辅助脚本
    ├── cube-geometry.js            3x3 魔方几何内核（坐标、法线、Rodrigues 旋转）
    ├── cube-move-tables.js         推导 6 个面置换表 + 22 项数学自检 + 生成 CubeMoves.java
    ├── verify-model.js             34 项逻辑验证（展开图自洽/记号解析/颜色映射/命中映射）
    ├── check-project.js            静态结构检查（R.id 是否存在、类型是否匹配、清单/括号/import）
    ├── install-into-as-project.ps1 把 cubeassist/ 搬进 AS 新建工程（自动备份）
    ├── JavaFetch.java              JVM 下载器（本机 curl/node 的 TLS 被拦，JDK 能下）
    └── jvm-test/                   ← 用桌面 JDK 跑真求解器测试（不需要 Android SDK）
        ├── run.ps1                 一键编译+运行两套测试
        ├── RunSelfTest.java        打乱→求解→回代
        ├── StressTest2.java        100 组随机打乱 + 可逆性 + 非法状态 + 换配色
        └── stub/…                  给桌面 JVM 用的 android.graphics.Color 替身
```

---

## 我验证了什么 / 没验证什么

**已验证 —— 真的编译、真的打包、真的跑了求解器**：

| 验证 | 命令 / 方式 | 结果 |
|---|---|---|
| **编译 + 打包** | Gradle 8.11.1 + AGP 8.7.2 + JDK 17 + SDK 35，`assembleDebug assembleRelease` | **BUILD SUCCESSFUL**；debug 6.33MB / release 5.19MB |
| **签名** | `apksigner verify --print-certs` | 通过（证书 SHA-256 可打印） |
| **包信息** | `aapt2 dump badging` | `com.cubeassist` / minSdk 24 / targetSdk 34 / CAMERA / 启动 Activity 正确 |
| **求解器链路** | `pwsh -File tools\jvm-test\run.ps1`（真的 `cs.min2phase`） | 自检 PASS；**100 组随机打乱 0 失败**，平均 20.7 步、1ms |
| 置换表几何/群论 | `node tools/cube-move-tables.js` | **22 项全绿**（含 `(R U R' U')⁶ = I`） |
| 模型层逻辑 | `node tools/verify-model.js` | **34 项全绿** |
| 静态结构 | `node tools/check-project.js` | 通过（id/类型/清单/括号/import） |
| 搬运脚本 | 在伪造的 AS 工程上实测 | 通过（含备份与被覆盖文件的移除） |

**编译过程中实际发现并修掉的 3 个 bug**（只做静态检查根本发现不了，详见 `docs/03` 9.2）：

1. `ProcessCameraProvider` 的 import 包名写错（`core` → `lifecycle`）→ 编译失败；
2. `Solver` 猜的反射签名与真实 `solution(String,int,long,long,int)` 不符 → 运行必报 `NoSuchMethodException`；
3. `CubeModel` 默认是"已复原"，导致「手动填色」一进去就是填满的、扫描未覆盖的面带假颜色 → 已改为显式清空成 `'?'`。

**仍然没验证的**（只能你在真机上确认）：

- 界面的实际观感（Material 主题、暗色模式对比度）；
- CameraX 在你机型上"屏幕取景框 ↔ 照片取样区域"的对应精度、实际识别率；
- 6 面扫描的操作手感。

---

## 关于求解器与许可

- 求解算法来自 Kociemba 两阶段算法；上游用的是 `cs0x7f/min2phase`（包名 `cs.min2phase`），
  与 Kociemba 官方 `twophase.jar` 同算法不同实现。这部分代码是 GPL 系的，
  **自己用/内部用没问题，闭源上架前请自行评估**。
- 本仓库的 `cubeassist/` 与 `docs/`、`tools/` 是我新写的（MIT，随你处置）；
  上游仓库整体是 MIT，但它内嵌了上述 GPL 许可的求解器。
- 如果你不想引入 `cs.min2phase` 源码，也可以把官方 `twophase.jar` 放进 `app/libs/`，
  并在 `app/build.gradle.kts` 里取消那行注释 —— `core/Solver.java` 用反射同时兼容两种签名，
  **代码一行都不用改**。

---

## Top 5 常见问题

1. **Sync 报 `Could not resolve ... android-mgraphicslib:-SNAPSHOT`**
   → 那是上游的 3D 库，本工程根本不依赖它。说明你打开的是 `upstream/` 而不是 `cubeassist/`。

2. **运行后点「求解」提示找不到 `cs.min2phase.Search`**
   → 求解器没放进去。执行 `Copy-Item -Recurse -Force upstream\app\src\main\java\cs cubeassist\app\src\main\java\cs` 后重新构建。

3. **自检第 5 步显示"未复原 ✗"**
   → 你放进去的求解器版本与 facelet 编号约定不一致。先只保留上游那一份 `cs/`（不要混入别的版本），
   再不行就把 `MAX_DEPTH` 从 24 改成 21 重试。

4. **扫描时颜色老是认错**
   → 换到均匀光线下（避免顶灯直射和阴影），并且记住：**认错就点格子改色**。
   阈值在 `core/ColorClassifier.java`（`18/342`、`45/72`、`165/262` 三处）。

5. **APK 装不上（`INSTALL_FAILED_UPDATE_INCOMPATIBLE`）**
   → 手机上已有同包名但签名不同的版本，`adb uninstall com.cubeassist` 再装。
   注意 debug 包的包名是 `com.cubeassist.debug`，两者可以共存。