# 求解器是通过反射调用的（见 core/Solver.java），防止未来开启混淆时被裁掉。
-keep class cs.min2phase.** { *; }
-dontwarn cs.min2phase.**

# CameraX / AppCompat 常规规则，通常由各自的 consumer rules 提供，这里保守保留。
-keep class androidx.camera.** { *; }