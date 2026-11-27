package com.cubeassist.ui;

import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.cubeassist.R;
import com.cubeassist.core.SelfTest;
import com.cubeassist.core.Solver;

public class HelpActivity extends AppCompatActivity {

    private static final String HELP =
            "【一、扫描协议（很重要）】\n"
                    + "Kociemba 要求每个面的 9 个格子有固定朝向。按下面顺序扫 6 面，顺序和朝向都别乱：\n"
                    + "1) U 白心朝上，镜头从正上方往下拍，绿心(F) 落在画面「下方」；\n"
                    + "2) R 红心对镜头（从右侧看），白心朝上，绿心在左手边；\n"
                    + "3) F 绿心朝自己，白心朝上，正面拍；\n"
                    + "4) D 黄心朝下对镜头（从下面往上拍），绿心落在画面「上方」；\n"
                    + "5) L 橙心对镜头（从左侧看），白心朝上，绿心在右手边；\n"
                    + "6) B 蓝心转到面前（白心仍朝上）。\n\n"
                    + "拍完一面后，屏幕上的 9 格会显示识别到的颜色；哪一格认错了，"
                    + "点它就能循环切换颜色。确认无误再点「确认这一面」。\n\n"
                    + "【二、手动填色】\n"
                    + "照展开图的布局点格子：U 在上，L F R B 一行，D 在下。"
                    + "这个布局就是 Kociemba 官方的 facelet 编号顺序，所以不需要任何换算。\n\n"
                    + "【三、求解与展示】\n"
                    + "求解由 Kociemba 两阶段算法完成（通常 20 步以内）。"
                    + "结果用 2D 箭头图逐步展示：蓝框标出要转的面，箭头表示方向，"
                    + "「顺时针」指站在该面外面看过去的顺时针。\n\n"
                    + "【四、自检】\n"
                    + "点下面的按钮，会做一次「打乱 → 求解 → 把解回代」的闭环测试。"
                    + "全部通过说明求解器和你放的置换表一致；如果第 5 步显示未复原，"
                    + "说明 cs/min2phase 的版本与 facelet 约定不匹配。";

    private TextView tvResult;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_help);

        TextView tvHelp = findViewById(R.id.tvHelp);
        tvHelp.setText(HELP + (Solver.isAvailable() ? "" : "\n\n⚠ " + Solver.MISSING_MSG));

        tvResult = findViewById(R.id.tvSelfTestResult);
        findViewById(R.id.btnSelfTest).setOnClickListener(v -> runSelfTest());
    }

    private void runSelfTest() {
        tvResult.setText("自检中…");
        new Thread(new Runnable() {
            @Override
            public void run() {
                final String report = SelfTest.run();
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        tvResult.setText(report);
                    }
                });
            }
        }, "selftest-thread").start();
    }
}