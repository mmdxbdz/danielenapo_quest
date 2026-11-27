import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * 极简下载器：用 JVM 自带的 TLS 栈（JSSE）下载文件。
 * 本机的 PowerShell(curl/schannel)、node 都无法建立 TLS 连接，但 JDK 可以。
 *
 * 用法: java JavaFetch <url> <输出文件>
 */
public class JavaFetch {

    public static void main(String[] args) throws Exception {
        if (args.length < 2) {
            System.out.println("用法: JavaFetch <url> <输出文件>");
            return;
        }
        String url = args[0];
        String out = args[1];

        long start = System.currentTimeMillis();
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(60000);
        c.setInstanceFollowRedirects(true);
        c.setRequestProperty("User-Agent", "CubeAssist-Fetch/1.0");
        int code = c.getResponseCode();
        if (code != 200) {
            System.out.println("HTTP " + code + " for " + url);
            return;
        }
        long total = c.getContentLengthLong();
        System.out.println("下载中: " + url);
        System.out.println("大小: " + (total > 0 ? String.format("%.1f MB", total / 1048576.0) : "未知"));

        long done = 0;
        long lastReport = 0;
        try (InputStream in = new BufferedInputStream(c.getInputStream(), 1 << 16);
             OutputStream os = new BufferedOutputStream(new FileOutputStream(out), 1 << 16)) {
            byte[] buf = new byte[1 << 16];
            int n;
            while ((n = in.read(buf)) > 0) {
                os.write(buf, 0, n);
                done += n;
                if (done - lastReport > (8L << 20)) {
                    lastReport = done;
                    System.out.printf("  %6.1f MB / %.0f%%%n",
                            done / 1048576.0, total > 0 ? done * 100.0 / total : 0.0);
                }
            }
        }
        long ms = System.currentTimeMillis() - start;
        System.out.printf("完成: %.1f MB 用时 %.1fs → %s%n", done / 1048576.0, ms / 1000.0, out);
    }
}