package android.graphics;

/**
 * 只给"桌面 JVM 跑自检"用的极简替身类。
 * 覆盖 ColorClassifier 唯一用到的方法 RGBToHSV（与 Android 的实现一致）。
 * 它不参与 App 构建（不在 app/src 下），只是让 CubeModel / ColorClassifier / SelfTest
 * 能在没有 Android 运行时的情况下编译运行。
 */
public class Color {

    public static void RGBToHSV(int red, int green, int blue, float[] hsv) {
        float r = red / 255f;
        float g = green / 255f;
        float b = blue / 255f;

        float max = Math.max(r, Math.max(g, b));
        float min = Math.min(r, Math.min(g, b));
        float delta = max - min;

        float h;
        if (delta == 0f) {
            h = 0f;
        } else if (max == r) {
            h = 60f * (((g - b) / delta) % 6f);
        } else if (max == g) {
            h = 60f * (((b - r) / delta) + 2f);
        } else {
            h = 60f * (((r - g) / delta) + 4f);
        }
        if (h < 0f) {
            h += 360f;
        }

        float s = max == 0f ? 0f : delta / max;

        hsv[0] = h;
        hsv[1] = s;
        hsv[2] = max;
    }
}