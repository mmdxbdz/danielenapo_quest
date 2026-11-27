package com.cubeassist.ui;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.cubeassist.R;
import com.cubeassist.core.ColorClassifier;
import com.cubeassist.core.CubeModel;
import com.cubeassist.core.Move;
import com.cubeassist.core.Solver;
import com.google.android.material.button.MaterialButton;

/**
 * 手动填色入口：照着 Kociemba 的展开图，把 54 个格子的颜色点出来。
 * 这是"不依赖摄像头也能跑通整条链路"的备用路径。
 */
public class ManualInputActivity extends AppCompatActivity {

    public static final String EXTRA_FACELETS = "extra_facelets";

    private final CubeModel model = new CubeModel();
    private CubeNetView netView;
    private TextView tvStatus;
    private LinearLayout paletteContainer;
    private char paintColor = 'W';

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_manual);

        netView = findViewById(R.id.netView);
        tvStatus = findViewById(R.id.tvStatus);
        paletteContainer = findViewById(R.id.paletteContainer);

        // 从扫描界面"改用手填"跳过来时，把已经扫到的面带过来；
        // 否则从空白开始（CubeModel 的默认状态是"已复原"，必须显式清空成 '?'）
        String prefill = getIntent().getStringExtra(EXTRA_FACELETS);
        if (prefill != null && prefill.length() == CubeModel.FACELETS) {
            for (int i = 0; i < CubeModel.FACELETS; i++) {
                model.set(i, prefill.charAt(i));
            }
        } else {
            for (int i = 0; i < CubeModel.FACELETS; i++) {
                model.set(i, '?');
            }
        }

        netView.setModel(model);
        netView.setOnCellTapListener(index -> {
            model.set(index, paintColor);
            netView.invalidate();
            updateStatus();
        });

        buildPalette();

        findViewById(R.id.btnClear).setOnClickListener(v -> clearAll());
        findViewById(R.id.btnDemo).setOnClickListener(v -> fillDemo());
        findViewById(R.id.btnSolve).setOnClickListener(v -> solve());

        findViewById(R.id.tvHint).setVisibility(View.VISIBLE);
        updateStatus();
    }

    /** 用 6 个色块做调色板（在代码里建，省得写一堆重复 XML） */
    private void buildPalette() {
        paletteContainer.removeAllViews();
        int margin = dp(3);
        for (final char color : ColorClassifier.PALETTE) {
            MaterialButton button = new MaterialButton(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(margin, 0, margin, 0);
            button.setLayoutParams(lp);
            button.setAllCaps(false);
            button.setTextSize(12f);
            button.setText(ColorClassifier.nameCn(color));
            button.setTextColor(ColorClassifier.useDarkInk(color) ? 0xFF1B1B1F : 0xFFFFFFFF);
            button.setBackgroundTintList(ColorStateList.valueOf(ColorClassifier.toArgb(color)));
            button.setInsetTop(0);
            button.setInsetBottom(0);
            button.setMinHeight(0);
            button.setMinimumHeight(dp(40));
            button.setOnClickListener(v -> {
                paintColor = color;
                updatePaletteHighlight();
            });
            paletteContainer.addView(button);
        }
        updatePaletteHighlight();
    }

    private void updatePaletteHighlight() {
        for (int i = 0; i < paletteContainer.getChildCount(); i++) {
            View child = paletteContainer.getChildAt(i);
            if (child instanceof MaterialButton) {
                MaterialButton b = (MaterialButton) child;
                boolean selected = ColorClassifier.PALETTE[i] == paintColor;
                b.setStrokeWidth(selected ? dp(3) : 0);
                b.setStrokeColor(ColorStateList.valueOf(0xFF1B1B1F));
            }
        }
    }

    private void clearAll() {
        for (int i = 0; i < CubeModel.FACELETS; i++) {
            model.set(i, '?');
        }
        refresh();
    }

    /** 填一个合法但已打乱的状态，方便快速验证求解链路 */
    private void fillDemo() {
        CubeModel demo = new CubeModel();
        demo.applyAll(Move.parseSequence("R U R' U' F2 D L2 B' R2 U2 F'"));
        System.arraycopy(demo.raw(), 0, model.raw(), 0, CubeModel.FACELETS);
        refresh();
    }

    private void refresh() {
        netView.invalidate();
        updateStatus();
    }

    private void updateStatus() {
        int filled = 0;
        for (int i = 0; i < CubeModel.FACELETS; i++) {
            if (CubeModel.COLORS.indexOf(model.get(i)) >= 0) {
                filled++;
            }
        }
        String problem = model.check();
        if (problem == null) {
            tvStatus.setText("已填 " + filled + "/54　✓ 数据完整，可以求解");
        } else {
            tvStatus.setText("已填 " + filled + "/54　" + problem);
        }
    }

    private void solve() {
        String problem = model.check();
        if (problem != null) {
            tvStatus.setText("✗ " + problem);
            return;
        }
        final String facelets;
        try {
            facelets = model.toFaceletString();
        } catch (IllegalStateException e) {
            tvStatus.setText("✗ " + e.getMessage());
            return;
        }
        if (!Solver.isAvailable()) {
            tvStatus.setText("✗ " + Solver.MISSING_MSG);
            return;
        }

        tvStatus.setText("求解中…");
        final String stateString = model.toColorString();
        new Thread(new Runnable() {
            @Override
            public void run() {
                final Solver.Result result = Solver.solve(facelets);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (!result.isOk()) {
                            tvStatus.setText("✗ " + result.error());
                            return;
                        }
                        tvStatus.setText("✓ 已求出解");
                        Intent intent = new Intent(ManualInputActivity.this, SolutionActivity.class);
                        intent.putExtra(SolutionActivity.EXTRA_FACELETS, stateString);
                        intent.putExtra(SolutionActivity.EXTRA_SOLUTION, result.solution());
                        startActivity(intent);
                    }
                });
            }
        }, "solve-thread").start();
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}