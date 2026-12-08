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
    private int intensity = 82;
    private TextView status, presetDescription, intensityValue;
    private Button deepButton, radioButton, startButton;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.rgb(16, 16, 16));
        getWindow().setNavigationBarColor(Color.rgb(16, 16, 16));
        engine = new VoiceEngine(this);
        buildUi();
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }

    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private void buildUi() {
        LinearLayout root = column();
        root.setPadding(dp(22), dp(26), dp(22), dp(18));
        root.setBackgroundColor(Color.rgb(16, 16, 16));
        setContentView(root);

        TextView brand = text("VOXTONE", 13, Color.rgb(210, 65, 65), true);
        brand.setLetterSpacing(0.22f);
        root.addView(brand);

        TextView title = text("Voice Studio", 30, Color.WHITE, true);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(-1, -2);
        titleLp.topMargin = dp(9);
        root.addView(title, titleLp);

        TextView sub = text("REAL-TIME VOICE PROCESSING", 11, 0xFF929292, true);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(-1, -2);
        subLp.topMargin = dp(5);
        root.addView(sub, subLp);

        TextView choose = text("VOICE PROFILE", 11, 0xFFB0B0B0, true);
        LinearLayout.LayoutParams chooseLp = new LinearLayout.LayoutParams(-1, -2);
        chooseLp.topMargin = dp(30);
        root.addView(choose, chooseLp);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        deepButton = profileButton("DEEP MALE");
        radioButton = profileButton("RADIO");
        row.addView(deepButton, new LinearLayout.LayoutParams(0, dp(76), 1));
        LinearLayout.LayoutParams radioLp = new LinearLayout.LayoutParams(0, dp(76), 1);
        radioLp.leftMargin = dp(10);
        row.addView(radioButton, radioLp);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(-1, -2);
        rowLp.topMargin = dp(12);
        root.addView(row, rowLp);
        deepButton.setOnClickListener(view -> select("DEEP"));
        radioButton.setOnClickListener(view -> select("RADIO"));

        presetDescription = text("", 14, 0xFFD0D0D0, false);
        LinearLayout.LayoutParams descriptionLp = new LinearLayout.LayoutParams(-1, -2);
        descriptionLp.topMargin = dp(13);
        root.addView(presetDescription, descriptionLp);

        TextView intensityLabel = text("EFFECT STRENGTH", 11, 0xFFB0B0B0, true);
        LinearLayout.LayoutParams intensityLp = new LinearLayout.LayoutParams(-1, -2);
        intensityLp.topMargin = dp(27);
        root.addView(intensityLabel, intensityLp);

        intensityValue = text("", 15, Color.WHITE, true);
        LinearLayout.LayoutParams valueLp = new LinearLayout.LayoutParams(-1, -2);
        valueLp.topMargin = dp(6);
        root.addView(intensityValue, valueLp);

        SeekBar strength = new SeekBar(this);
        strength.setMax(100);
        strength.setProgress(intensity);
        strength.setProgressTintList(android.content.res.ColorStateList.valueOf(0xFFC62828));
        strength.setThumbTintList(android.content.res.ColorStateList.valueOf(0xFFE05A5A));
        LinearLayout.LayoutParams seekLp = new LinearLayout.LayoutParams(-1, -2);
        seekLp.topMargin = dp(3);
        root.addView(strength, seekLp);
        strength.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                intensity = progress;
                updateIntensityLabel();
                if (engine.isRunning()) engine.setProfile(preset, intensity);
            }
            public void onStartTrackingTouch(SeekBar bar) { }
            public void onStopTrackingTouch(SeekBar bar) { }
        });

        View divider = new View(this);
        divider.setBackgroundColor(0xFF303030);
        LinearLayout.LayoutParams dividerLp = new LinearLayout.LayoutParams(-1, dp(1));
        dividerLp.topMargin = dp(23);
        root.addView(divider, dividerLp);

        startButton = new Button(this);
        startButton.setText("START SPEAKER PREVIEW");
        startButton.setTextColor(Color.WHITE);
        startButton.setAllCaps(false);
        startButton.setBackgroundTintList(
                android.content.res.ColorStateList.valueOf(0xFFC62828));
        LinearLayout.LayoutParams buttonLp = new LinearLayout.LayoutParams(-1, dp(56));
        buttonLp.topMargin = dp(22);
        root.addView(startButton, buttonLp);
        startButton.setOnClickListener(view -> toggleEngine());

        status = text("Microphone is off", 13, 0xFFAAAAAA, false);
        status.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams statusLp = new LinearLayout.LayoutParams(-1, -2);
        statusLp.topMargin = dp(13);
        root.addView(status, statusLp);

        TextView note = text(
                "Speaker preview now uses Android's voice-communication audio path and enables acoustic echo cancellation when the handset provides it. Keep speaker volume moderate. If feedback remains, the handset's AEC may not be effective. This preview does not replace HelloTalk's microphone input.",
                12, 0xFF8F8F8F, false);
        note.setLineSpacing(dp(3), 1.0f);
        LinearLayout.LayoutParams noteLp = new LinearLayout.LayoutParams(-1, -2);
        noteLp.topMargin = dp(24);
        root.addView(note, noteLp);

        select("DEEP");
    }

    private Button profileButton(String label) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextSize(12);
        button.setAllCaps(false);
        button.setTextColor(Color.WHITE);
        button.setBackgroundTintList(
                android.content.res.ColorStateList.valueOf(0xFF292929));
        return button;
    }

    private void select(String value) {
        preset = value;
        deepButton.setBackgroundTintList(
                android.content.res.ColorStateList.valueOf(
                        value.equals("DEEP") ? 0xFF7D1717 : 0xFF292929));
        radioButton.setBackgroundTintList(
                android.content.res.ColorStateList.valueOf(
                        value.equals("RADIO") ? 0xFF7D1717 : 0xFF292929));

        presetDescription.setText(value.equals("DEEP")
                ? "A noticeably deeper voice: up to six semitones lower, with stronger chest resonance and controlled warmth."
                : "A fuller broadcast sound with more warmth, upper-mid clarity and smoother speech dynamics.");

        updateIntensityLabel();
        if (engine.isRunning()) engine.setProfile(preset, intensity);
    }

    private void updateIntensityLabel() {
        if ("DEEP".equals(preset)) {
            float shift = 6.0f * intensity / 100.0f;
            intensityValue.setText(intensity + "%  ·  up to " + String.format(java.util.Locale.US, "%.1f", shift) + " semitones lower");
        } else {
            intensityValue.setText(intensity + "%  ·  radio warmth and compression");
        }
    }

    private void toggleEngine() {
        if (engine.isRunning()) {
            engine.stop();
            startButton.setText("START SPEAKER PREVIEW");
            status.setText("Microphone is off");
            return;
        }

        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_MIC);
            return;
        }
        startEngine();
    }

    private void startEngine() {
        boolean started = engine.start(preset, intensity);
        if (started) {
            startButton.setText("STOP SPEAKER PREVIEW");
            status.setText(engine.getAudioStatus());
            if (!engine.getAudioStatus().contains("echo cancellation active")) {
                Toast.makeText(this,
                        "Hardware echo cancellation was not confirmed on this phone.",
                        Toast.LENGTH_LONG).show();
            }
        } else {
            status.setText("Could not start audio. Check microphone permission.");
            Toast.makeText(this, "Audio engine could not start", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public void onRequestPermissionsResult(
            int request, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(request, permissions, results);
        if (request == REQ_MIC && results.length > 0
                && results[0] == PackageManager.PERMISSION_GRANTED) {
            startEngine();
        } else {
            status.setText("Microphone permission is required.");
        }
    }

    @Override
    protected void onDestroy() {
        if (engine != null) engine.stop();
        super.onDestroy();
    }
}
