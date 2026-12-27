package net.kdt.pojavlaunch;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class ExitActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        int code = getIntent().getIntExtra("code", -1);
        boolean isSignal = getIntent().getBooleanExtra("isSignal", false);

        LinearLayout ll = new LinearLayout(this);
        ll.setOrientation(LinearLayout.VERTICAL);
        ll.setGravity(Gravity.CENTER);
        int pad = (int) (getResources().getDisplayMetrics().density * 24);
        ll.setPadding(pad, pad, pad, pad);

        TextView tv = new TextView(this);
        tv.setText(isSignal ? ("游戏被信号终止（代码 " + code + "）") : ("游戏已退出（代码 " + code + "）"));
        tv.setTextSize(18);
        tv.setGravity(Gravity.CENTER);
        ll.addView(tv);

        Button b = new Button(this);
        b.setText("确定");
        b.setOnClickListener(new android.view.View.OnClickListener() {
            public void onClick(android.view.View v) {
                finish();
            }
        });
        ll.addView(b);

        setContentView(ll);
    }

    public static void showExitMessage(Context ctx, int code, boolean isSignal) {
        Intent i = new Intent(ctx, ExitActivity.class);
        i.putExtra("code", code);
        i.putExtra("isSignal", isSignal);
        i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        ctx.startActivity(i);
    }
}
