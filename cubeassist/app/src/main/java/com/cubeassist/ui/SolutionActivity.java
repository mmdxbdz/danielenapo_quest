package com.cubeassist.ui;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.cubeassist.R;
import com.cubeassist.core.CubeModel;
import com.cubeassist.core.Move;
import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.List;

/**
 * 逐步展示解法：每一步一个清晰的 2D 箭头图。
 *
 * index 的语义："已经做完 index 步"，所以当前要执行的步骤是 moves.get(index)。
 * index == moves.size() 表示全部完成。
 */
public class SolutionActivity extends AppCompatActivity {

    public static final String EXTRA_FACELETS = "extra_facelets";
    public static final String EXTRA_SOLUTION = "extra_solution";

    private CubeModel initial = new CubeModel();
    private List<Move> moves = new ArrayList<>();
    private int index;

    private MoveDiagramView diagram;
    private TextView tvStep;
    private TextView tvMoveDetail;
    private TextView tvSequence;
    private MaterialButton btnPrev;
    private MaterialButton btnPlay;
    private MaterialButton btnNext;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean playing;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_solution);

        diagram = findViewById(R.id.diagram);
        tvStep = findViewById(R.id.tvStep);
        tvMoveDetail = findViewById(R.id.tvMoveDetail);
        tvSequence = findViewById(R.id.tvSequence);
        btnPrev = findViewById(R.id.btnPrev);
        btnPlay = findViewById(R.id.btnPlay);
        btnNext = findViewById(R.id.btnNext);

        String stateString = getIntent().getStringExtra(EXTRA_FACELETS);
        String solution = getIntent().getStringExtra(EXTRA_SOLUTION);
        if (stateString != null) {
            initial = CubeModel.fromString(stateString);
        }
        moves = Move.parseSequence(solution);
        index = 0;

        btnPrev.setOnClickListener(v -> {
            stopPlay();
            if (index > 0) {
                index--;
                render(true);
            }
        });
        btnNext.setOnClickListener(v -> {
            stopPlay();
            if (index < moves.size()) {
                index++;
                render(true);
            }
        });
        btnPlay.setOnClickListener(v -> togglePlay());
        findViewById(R.id.btnDone).setOnClickListener(v -> finish());

        render(false);
    }

    @Override
    protected void onDestroy() {
        stopPlay();
        super.onDestroy();
    }

    // ------------------------------------------------------------------ 渲染

    private void render(boolean animate) {
        int total = moves.size();
        if (total == 0) {
            tvStep.setText("没有可执行的步骤");
            tvMoveDetail.setText("");
            tvSequence.setText("");
            diagram.show(initial, null, false);
            btnPrev.setEnabled(false);
            btnNext.setEnabled(false);
            btnPlay.setEnabled(false);
            return;
        }

        if (index >= total) {
            CubeModel done = initial.after(moves);
            tvStep.setText("全部完成 · 共 " + total + " 步");
            tvMoveDetail.setText(done.isSolved() ? "魔方已复原 🎉" : "步骤已走完");
            diagram.show(done, null, false);
        } else {
            Move move = moves.get(index);
            CubeModel before = initial.after(moves.subList(0, index));
            tvStep.setText("第 " + (index + 1) + " / " + total + " 步：" + move.token());
            tvMoveDetail.setText(move.describeCn());
            diagram.show(before, move, animate);
        }

        tvSequence.setText(sequenceText());
        btnPrev.setEnabled(index > 0);
        btnNext.setEnabled(index < total);
        btnPlay.setEnabled(true);
    }

    private String sequenceText() {
        StringBuilder sb = new StringBuilder("解法：");
        for (int i = 0; i < moves.size(); i++) {
            String token = moves.get(i).token();
            if (i == index) {
                sb.append("【").append(token).append("】");
            } else {
                sb.append(token);
            }
            if (i != moves.size() - 1) {
                sb.append(' ');
            }
        }
        return sb.toString();
    }

    // ------------------------------------------------------------------ 自动播放

    private void togglePlay() {
        if (playing) {
            stopPlay();
            return;
        }
        if (moves.isEmpty()) {
            return;
        }
        if (index >= moves.size()) {
            index = 0;
        }
        playing = true;
        btnPlay.setText("暂停");
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (!playing) {
                    return;
                }
                if (index < moves.size()) {
                    index++;
                    render(true);
                }
                if (index < moves.size() && playing) {
                    handler.postDelayed(this, 1100L);
                } else {
                    stopPlay();
                }
            }
        }, 300L);
    }

    private void stopPlay() {
        playing = false;
        handler.removeCallbacksAndMessages(null);
        btnPlay.setText("自动播放");
    }
}