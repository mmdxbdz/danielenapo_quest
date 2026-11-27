package com.cubeassist.ui;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.cubeassist.R;
import com.cubeassist.core.Solver;

public class MainActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        findViewById(R.id.btnScan).setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, ScanActivity.class)));

        findViewById(R.id.btnManual).setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, ManualInputActivity.class)));

        findViewById(R.id.btnHelp).setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, HelpActivity.class)));

        TextView status = findViewById(R.id.tvSolverStatus);
        if (Solver.isAvailable()) {
            status.setText("求解器：cs.min2phase 已就绪 ✓");
        } else {
            status.setText("⚠ 求解器未就绪\n" + Solver.MISSING_MSG);
        }
    }
}