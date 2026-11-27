// 顶层构建文件。
// 这个组合（AGP 8.7.2 + Gradle 8.11.1 + compileSdk 35 + JDK 17）已经在真机上跑通
// assembleDebug / assembleRelease，产出的 APK 见 dist/。
//
// 如果你用的是更老或更新的 Android Studio，最省事的做法是：
//   用 Android Studio 自己新建一个 Empty Views Activity 工程，
//   然后执行 tools/install-into-as-project.ps1 把源码搬过去，
//   Gradle/AGP 版本就用 IDE 生成的那一份。
plugins {
    id("com.android.application") version "8.7.2" apply false
}