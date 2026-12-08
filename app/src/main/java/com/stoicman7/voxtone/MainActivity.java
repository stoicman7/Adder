package com.stoicman7.voxtone;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private static final int REQ_MIC = 41;
    private VoiceEngine engine;
    private String preset = "DEEP";
    private int intensity = 65;
    private TextView status, presetDescription, intensityValue;
    private Button deepButton, radioButton, startButton;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.rgb(16,16,16));
        getWindow().setNavigationBarColor(Color.rgb(16,16,16));
        engine = new VoiceEngine();
        buildUi();
    }

    private int dp(float v) { return (int)(v * getResources().getDisplayMetrics().density + 0.5f); }
    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }
    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l;
    }
    private void buildUi() {
        LinearLayout root = column(); root.setPadding(dp(22), dp(26), dp(22), dp(18));
        root.setBackgroundColor(Color.rgb(16,16,16));
        setContentView(root);

        TextView brand = text("VOXTONE", 13, Color.rgb(210,65,65), true);
        brand.setLetterSpacing(0.22f); root.addView(brand);
        TextView title = text("Voice Studio", 30, Color.WHITE, true);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(-1,-2); titleLp.topMargin=dp(9); root.addView(title,titleLp);
        TextView sub = text("REAL-TIME VOICE PROCESSING", 11, 0xFF929292, true);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(-1,-2); subLp.topMargin=dp(5); root.addView(sub,subLp);

        TextView choose = text("VOICE PROFILE", 11, 0xFFB0B0B0, true);
        LinearLayout.LayoutParams chooseLp = new LinearLayout.LayoutParams(-1,-2); chooseLp.topMargin=dp(30); root.addView(choose,chooseLp);
        LinearLayout row = new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL);
        deepButton = profileButton("DEEP MALE"); radioButton = profileButton("RADIO");
        row.addView(deepButton,new LinearLayout.LayoutParams(0,dp(76),1));
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(0,dp(76),1); rlp.leftMargin=dp(10); row.addView(radioButton,rlp);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(-1,-2); rowLp.topMargin=dp(12); root.addView(row,rowLp);
        deepButton.setOnClickListener(v -> select("DEEP")); radioButton.setOnClickListener(v -> select("RADIO"));

        presetDescription = text("",14,0xFFD0D0D0,false);
        LinearLayout.LayoutParams descLp = new LinearLayout.LayoutParams(-1,-2); descLp.topMargin=dp(13); root.addView(presetDescription,descLp);
        TextView intensityLabel = text("EFFECT STRENGTH",11,0xFFB0B0B0,true);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(-1,-2); ilp.topMargin=dp(27); root.addView(intensityLabel,ilp);
        intensityValue = text("65%",15,Color.WHITE,true);
        LinearLayout.LayoutParams ivp = new LinearLayout.LayoutParams(-1,-2); ivp.topMargin=dp(6); root.addView(intensityValue,ivp);
        SeekBar strength = new SeekBar(this); strength.setMax(100); strength.setProgress(intensity);
        strength.setProgressTintList(android.content.res.ColorStateList.valueOf(0xFFC62828));
        strength.setThumbTintList(android.content.res.ColorStateList.valueOf(0xFFE05A5A));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1,-2); slp.topMargin=dp(3); root.addView(strength,slp);
        strength.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar b,int p,boolean u){intensity=p;intensityValue.setText(p+"%");}
            public void onStartTrackingTouch(SeekBar b){}
            public void onStopTrackingTouch(SeekBar b){}
        });

        View divider = new View(this); divider.setBackgroundColor(0xFF303030);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-1,dp(1)); dlp.topMargin=dp(23); root.addView(divider,dlp);
        startButton = new Button(this); startButton.setText("START LIVE MONITOR");
        startButton.setTextColor(Color.WHITE); startButton.setAllCaps(false);
        startButton.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFFC62828));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-1,dp(56)); blp.topMargin=dp(22); root.addView(startButton,blp);
        startButton.setOnClickListener(v -> toggleEngine());

        status = text("Microphone is off",13,0xFFAAAAAA,false);
        status.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams stp = new LinearLayout.LayoutParams(-1,-2); stp.topMargin=dp(13); root.addView(status,stp);

        TextView note = text("Live monitor plays the processed sound through your phone output. Use headphones to avoid feedback. Android does not let a normal app replace HelloTalk's microphone input, so this monitor alone does not transmit the effect into a voice room.",12,0xFF8F8F8F,false);
        note.setLineSpacing(dp(3),1f);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(-1,-2); nlp.topMargin=dp(24); root.addView(note,nlp);
        select("DEEP");
    }

    private Button profileButton(String label) {
        Button b = new Button(this); b.setText(label); b.setTextSize(12); b.setAllCaps(false);
        b.setTextColor(Color.WHITE); b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF292929));
        return b;
    }
    private void select(String value) {
        preset=value;
        deepButton.setBackgroundTintList(android.content.res.ColorStateList.valueOf(value.equals("DEEP")?0xFF7D1717:0xFF292929));
        radioButton.setBackgroundTintList(android.content.res.ColorStateList.valueOf(value.equals("RADIO")?0xFF7D1717:0xFF292929));
        presetDescription.setText(value.equals("DEEP")
            ? "A restrained lower-pitch shift with added vocal body. Designed to stay close to your natural speech."
            : "A warm broadcast profile with controlled bass, clear presence and smooth dynamics.");
        if(engine.isRunning()) engine.setProfile(preset,intensity);
    }
    private void toggleEngine() {
        if(engine.isRunning()) {
            engine.stop(); startButton.setText("START LIVE MONITOR"); status.setText("Microphone is off");
            return;
        }
        if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},REQ_MIC); return;
        }
        startEngine();
    }
    private void startEngine() {
        boolean ok=engine.start(preset,intensity);
        if(ok) {
            startButton.setText("STOP LIVE MONITOR");
            status.setText("LIVE  ·  Processed audio monitoring");
        } else {
            status.setText("Could not start audio. Check microphone permission.");
            Toast.makeText(this,"Audio engine could not start",Toast.LENGTH_LONG).show();
        }
    }
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results) {
        super.onRequestPermissionsResult(request,permissions,results);
        if(request==REQ_MIC && results.length>0 && results[0]==PackageManager.PERMISSION_GRANTED) startEngine();
        else status.setText("Microphone permission is required.");
    }
    @Override protected void onDestroy(){ if(engine!=null) engine.stop(); super.onDestroy(); }
}
