package com.cubeassist.ui;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.graphics.RectF;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.AspectRatio;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageCapture;
import androidx.camera.core.ImageCaptureException;
import androidx.camera.core.ImageProxy;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;

import com.cubeassist.R;
import com.cubeassist.core.ColorClassifier;
import com.cubeassist.core.CubeModel;
import com.cubeassist.core.FaceSampler;
import com.cubeassist.core.Solver;
import com.google.android.material.button.MaterialButton;
import com.google.common.util.concurrent.ListenableFuture;

import java.nio.ByteBuffer;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 摄像头扫描：一次拍一面，共 6 面。
 *
 * 和上游工程的做法一致 —— 不做复杂的轮廓/角点检测，而是在屏幕正中放一个固定的
 * 3x3 取景框，用户把魔方的一面套进框里，按下拍摄后取框内 9 个格子的平均色。
 * 区别在于：
 *   - 用 CameraX 取帧（上游用的是 OpenCV 的 JavaCameraView）；
 *   - 颜色用 HSV 判断（上游用固定 RGB 阈值，容易把橙/红/黄搞混）；
 *   - 识别结果可以点格子手动纠正，容错比上游好。
 */
public class ScanActivity extends AppCompatActivity {

    /** 扫描顺序：与 Kociemba facelet 顺序一致 U R F D L B */
    private static final String[] FACE_TITLE = {
            "上 U（白心朝上）", "右 R（红心朝右）", "前 F（绿心朝自己）",
            "下 D（黄心朝下）", "左 L（橙心朝左）", "后 B（蓝心朝自己）"
    };

    /** 每个面的朝向要求：正确朝向是"这个面的格子顺序 = Kociemba 规定"的前提 */
    private static final String[] FACE_HINT = {
            "镜头从正上方往下拍，白心在画面正中；你怀里的那一面（绿心 F）要落在画面「下方」。",
            "把红心正对镜头（从右侧看），白心(U) 朝上；此时绿心(F) 在你的左手边。",
            "把绿心正对自己、白心朝上，正对这个面拍。",
            "把黄心朝下对着镜头（从下方往上拍）；绿心(F) 要落在画面「上方」。",
            "把橙心正对镜头（从左侧看），白心朝上；此时绿心(F) 在你的右手边。",
            "把蓝心转到自己面前（白心仍然朝上）再拍。"
    };

    private PreviewView previewView;
    private ScanOverlayView overlay;
    private TextView tvGuide;
    private TextView tvDetected;
    private MaterialButton btnCapture;
    private MaterialButton btnSave;

    private final CubeModel model = new CubeModel();
    private final ExecutorService io = Executors.newSingleThreadExecutor();

    private ImageCapture imageCapture;
    private char[] pending;
    private int faceStep;

    /** 拍摄前在主线程记下取景框信息，避免在子线程读 View 尺寸 */
    private float guideSidePx;
    private int previewWidth;
    private int previewHeight;

    private final ActivityResultLauncher<String> permissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) {
                    startCamera();
                } else {
                    Toast.makeText(this, "没有相机权限，请改用「手动填色」", Toast.LENGTH_LONG).show();
                    openManual();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_scan);

        previewView = findViewById(R.id.previewView);
        overlay = findViewById(R.id.overlay);
        tvGuide = findViewById(R.id.tvGuide);
        tvDetected = findViewById(R.id.tvDetected);
        btnCapture = findViewById(R.id.btnCapture);
        btnSave = findViewById(R.id.btnSave);

        overlay.setOnCellTapListener(cellIndex -> {
            if (pending == null) {
                return;
            }
            pending[cellIndex] = ColorClassifier.next(pending[cellIndex]);
            overlay.setDetected(pending);
            updateDetectedText();
        });

        btnCapture.setOnClickListener(v -> capture());
        btnSave.setOnClickListener(v -> saveCurrentFace());
        findViewById(R.id.btnSkip).setOnClickListener(v -> openManual());

        clearModel();
        updateGuideText();

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            startCamera();
        } else {
            permissionLauncher.launch(Manifest.permission.CAMERA);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        io.shutdown();
    }

    // ------------------------------------------------------------------ 相机

    private void startCamera() {
        final ListenableFuture<ProcessCameraProvider> future = ProcessCameraProvider.getInstance(this);
        future.addListener(() -> {
            try {
                ProcessCameraProvider provider = future.get();

                Preview preview = new Preview.Builder()
                        .setTargetAspectRatio(AspectRatio.RATIO_4_3)
                        .build();
                preview.setSurfaceProvider(previewView.getSurfaceProvider());

                imageCapture = new ImageCapture.Builder()
                        .setTargetAspectRatio(AspectRatio.RATIO_4_3)
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .build();

                provider.unbindAll();
                provider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, preview, imageCapture);
            } catch (Exception e) {
                tvGuide.setText("相机启动失败：" + e + "\n可以直接改用手动填色。");
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void capture() {
        if (imageCapture == null) {
            Toast.makeText(this, "相机还没准备好", Toast.LENGTH_SHORT).show();
            return;
        }
        RectF guide = new RectF();
        overlay.getGuideRect(guide);
        guideSidePx = guide.width();
        previewWidth = overlay.getWidth();
        previewHeight = overlay.getHeight();

        btnCapture.setEnabled(false);
        tvGuide.setText("正在拍摄…");

        imageCapture.takePicture(io, new ImageCapture.OnImageCapturedCallback() {
            @Override
            public void onCaptureSuccess(ImageProxy image) {
                char[] colors = null;
                try {
                    colors = sampleFromImage(image);
                } catch (Throwable t) {
                    colors = null;
                } finally {
                    image.close();
                }
                final char[] result = colors;
                runOnUiThread(() -> {
                    if (result == null) {
                        onCaptureFailed("解码失败，请重试");
                    } else {
                        onCaptured(result);
                    }
                });
            }

            @Override
            public void onError(ImageCaptureException exception) {
                runOnUiThread(() -> onCaptureFailed("拍摄失败：" + exception.getMessage()));
            }
        });
    }

    /** 在后台线程执行：解码 JPEG → 摆正 → 取 9 格平均色 → 分类 */
    private char[] sampleFromImage(ImageProxy image) {
        ByteBuffer buffer = image.getPlanes()[0].getBuffer();
        byte[] bytes = new byte[buffer.remaining()];
        buffer.get(bytes);

        Bitmap raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
        if (raw == null) {
            return null;
        }

        int rotation = image.getImageInfo().getRotationDegrees();
        Bitmap upright = raw;
        if (rotation != 0) {
            Matrix matrix = new Matrix();
            matrix.postRotate(rotation);
            upright = Bitmap.createBitmap(raw, 0, 0, raw.getWidth(), raw.getHeight(), matrix, true);
        }

        float fraction = toImageFraction(upright.getWidth(), upright.getHeight());
        int[] colors = FaceSampler.sample9(upright, fraction);
        char[] classified = FaceSampler.classify9(colors);

        if (upright != raw) {
            upright.recycle();
        }
        raw.recycle();
        return classified;
    }

    /**
     * 把屏幕上的取景框换算成"占图片短边的比例"。
     * PreviewView 默认 FILL_CENTER：图片按统一比例铺满 view 后居中裁切，
     * 所以 view 像素 → 图片像素是一个统一的缩放系数 k。
     */
    private float toImageFraction(int imageWidth, int imageHeight) {
        if (previewWidth <= 0 || previewHeight <= 0 || guideSidePx <= 0f) {
            return 0.62f;
        }
        float k = Math.min(imageWidth / (float) previewWidth, imageHeight / (float) previewHeight);
        float sideInImage = guideSidePx * k;
        float shortSide = Math.min(imageWidth, imageHeight);
        float fraction = sideInImage / shortSide;
        if (fraction < 0.2f) {
            fraction = 0.2f;
        }
        if (fraction > 0.95f) {
            fraction = 0.95f;
        }
        return fraction;
    }

    private void onCaptured(char[] colors) {
        pending = colors;
        btnCapture.setEnabled(true);
        btnSave.setEnabled(true);
        overlay.setDetected(pending);
        updateDetectedText();
    }

    private void onCaptureFailed(String message) {
        btnCapture.setEnabled(true);
        tvDetected.setText(message);
    }

    private void updateDetectedText() {
        if (pending == null) {
            return;
        }
        int unknown = 0;
        StringBuilder sb = new StringBuilder();
        for (char c : pending) {
            sb.append(ColorClassifier.nameCn(c)).append(' ');
            if (CubeModel.COLORS.indexOf(c) < 0) {
                unknown++;
            }
        }
        if (unknown == 0) {
            tvDetected.setText("识别结果：" + sb.toString().trim() + "（不对就点格子改色）");
        } else {
            tvDetected.setText("有 " + unknown + " 格没认出来，点格子手动改色：" + sb.toString().trim());
        }
    }

    // ------------------------------------------------------------------ 流程

    private void updateGuideText() {
        if (faceStep >= 6) {
            return;
        }
        StringBuilder done = new StringBuilder();
        for (int i = 0; i < faceStep; i++) {
            done.append(' ').append(FACE_TITLE[i].charAt(0));
        }
        String prefix = faceStep == 0 ? "" : "（已完成：" + done.toString().trim() + "）\n";
        tvGuide.setText(prefix + "第 " + (faceStep + 1) + "/6 面 · " + FACE_TITLE[faceStep]
                + "\n" + FACE_HINT[faceStep]);
    }

    private void saveCurrentFace() {
        if (pending == null) {
            return;
        }
        for (int i = 0; i < 9; i++) {
            model.set(faceStep * 9 + i, pending[i]);
        }
        faceStep++;
        pending = null;
        btnSave.setEnabled(false);
        overlay.setDetected(null);

        if (faceStep >= 6) {
            solveAndShow();
        } else {
            updateGuideText();
        }
    }

    private void solveAndShow() {
        String problem = model.check();
        if (problem != null) {
            alert("扫描数据有问题", problem + "\n\n可以重扫，或改用手动填色核对。", true);
            return;
        }
        final String facelets;
        try {
            facelets = model.toFaceletString();
        } catch (IllegalStateException e) {
            alert("无法确定各个面的颜色", e.getMessage(), true);
            return;
        }
        if (!Solver.isAvailable()) {
            alert("求解器缺失", Solver.MISSING_MSG, false);
            return;
        }

        tvGuide.setText("正在求解…");
        final String stateString = model.toColorString();
        new Thread(() -> {
            final Solver.Result result = Solver.solve(facelets);
            runOnUiThread(() -> {
                if (!result.isOk()) {
                    alert("求解失败", result.error() + "\n\n建议改用手动填色核对一遍。", true);
                    return;
                }
                Intent intent = new Intent(ScanActivity.this, SolutionActivity.class);
                intent.putExtra(SolutionActivity.EXTRA_FACELETS, stateString);
                intent.putExtra(SolutionActivity.EXTRA_SOLUTION, result.solution());
                startActivity(intent);
            });
        }, "solve-thread").start();
    }

    private void alert(String title, String message, final boolean offerRetry) {
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton(offerRetry ? "重新扫描" : "去手动填色", (dialog, which) -> {
                    if (offerRetry) {
                        restartScan();
                    } else {
                        openManual();
                    }
                })
                .setNegativeButton(offerRetry ? "改用手动填色" : "返回", (dialog, which) -> {
                    if (offerRetry) {
                        openManual();
                    } else {
                        finish();
                    }
                })
                .show();
    }

    private void restartScan() {
        faceStep = 0;
        pending = null;
        clearModel();
        overlay.setDetected(null);
        btnSave.setEnabled(false);
        btnCapture.setEnabled(true);
        tvDetected.setText("");
        updateGuideText();
    }

    /**
     * 把模型清成"全部未填"。
     * 注意 CubeModel 的默认状态是"已复原"，扫描流程里必须显式清成 '?'，
     * 否则还没扫的面会带着"已复原"的颜色，check() 会误判、跳转手填时也会预填错色。
     */
    private void clearModel() {
        for (int i = 0; i < CubeModel.FACELETS; i++) {
            model.set(i, '?');
        }
    }

    private void openManual() {
        Intent intent = new Intent(this, ManualInputActivity.class);
        intent.putExtra(ManualInputActivity.EXTRA_FACELETS, model.toColorString());
        startActivity(intent);
        finish();
    }
}