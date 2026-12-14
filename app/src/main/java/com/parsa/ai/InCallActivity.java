package com.parsa.ai;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class InCallActivity extends Activity {
 @Override public void onCreate(Bundle b) {
  super.onCreate(b);
  getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON | android.view.WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | android.view.WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
  LinearLayout root=new LinearLayout(this); root.setOrientation(1); root.setGravity(Gravity.CENTER); root.setPadding(32,32,32,32); root.setBackgroundColor(0xFF101B2D);
  TextView title=new TextView(this); title.setText("پارسا AI"); title.setTextColor(0xFFFFFFFF); title.setTextSize(30); root.addView(title);
  TextView caller=new TextView(this); String n=getIntent().getStringExtra("caller"); caller.setText(n==null||n.isEmpty()?"تماس ورودی":n); caller.setTextColor(0xFFFFFFFF); caller.setTextSize(22); caller.setPadding(0,32,0,24); root.addView(caller);
  TextView info=new TextView(this); info.setText("مدیریت تماس توسط پارسا"); info.setTextColor(0xFFFFFFFF); info.setTextSize(17); root.addView(info);
  Button answer=new Button(this); answer.setText("پاسخ به تماس"); answer.setOnClickListener(v->{ParsaInCallService.answerCurrentCall(); info.setText("تماس برقرار شد");}); root.addView(answer);
  Button end=new Button(this); end.setText("رد / پایان تماس"); end.setOnClickListener(v->ParsaInCallService.disconnectCurrentCall()); root.addView(end);
  setContentView(root);
 }
}