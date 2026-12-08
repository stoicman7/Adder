package com.stoicman7.voxtone;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioRecord;
import android.media.AudioTrack;
import android.media.MediaRecorder;
import android.media.audiofx.AcousticEchoCanceler;
import android.media.audiofx.NoiseSuppressor;
import android.os.Process;

public final class VoiceEngine {
    private static final int RATE = 44100;
    private final AudioManager audioManager;

    private volatile boolean running;
    private volatile String profile = "DEEP";
    private volatile int strength = 82;

    private AudioRecord recorder;
    private AudioTrack player;
    private AcousticEchoCanceler echoCanceler;
    private NoiseSuppressor noiseSuppressor;
    private Thread worker;

    private int previousAudioMode = AudioManager.MODE_NORMAL;
    private boolean previousSpeakerphoneState;
    private boolean audioRouteChanged;
    private volatile boolean echoCancellationEnabled;
    private volatile boolean noiseSuppressionEnabled;

    public VoiceEngine(Context context) {
        audioManager = (AudioManager) context.getApplicationContext()
                .getSystemService(Context.AUDIO_SERVICE);
    }

    public synchronized boolean start(String selectedProfile, int amount) {
        if (running) return true;
        profile = selectedProfile;
        strength = clamp(amount, 0, 100);

        int minIn = AudioRecord.getMinBufferSize(
                RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
        int minOut = AudioTrack.getMinBufferSize(
                RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
        if (minIn <= 0 || minOut <= 0) return false;

        int buffer = Math.max(Math.max(minIn, minOut) * 2, 8192);
        try {
            beginVoiceRoute();

            // VOICE_COMMUNICATION lets Android select its communication capture path,
            // which may include device-specific echo cancellation and gain processing.
            recorder = new AudioRecord(
                    MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                    RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    buffer);

            if (recorder.getState() != AudioRecord.STATE_INITIALIZED) {
                releaseAudioObjects();
                restoreVoiceRoute();
                return false;
            }

            attachInputEffects();

            AudioAttributes attributes = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build();

            AudioFormat format = new AudioFormat.Builder()
                    .setSampleRate(RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .build();

            player = new AudioTrack(
                    attributes,
                    format,
                    buffer,
                    AudioTrack.MODE_STREAM,
                    AudioManager.AUDIO_SESSION_ID_GENERATE);

            if (player.getState() != AudioTrack.STATE_INITIALIZED) {
                releaseAudioObjects();
                restoreVoiceRoute();
                return false;
            }

            // Keep speaker preview moderate: lower acoustic feedback is easier for
            // the handset's AEC to cancel than a loud monitor signal.
            player.setVolume(0.58f);

            running = true;
            recorder.startRecording();
            player.play();

            worker = new Thread(this::audioLoop, "VoxTone-Audio");
            worker.start();
            return true;
        } catch (Exception error) {
            running = false;
            releaseAudioObjects();
            restoreVoiceRoute();
            return false;
        }
    }

    private void beginVoiceRoute() {
        if (audioManager == null) return;
        previousAudioMode = audioManager.getMode();
        previousSpeakerphoneState = audioManager.isSpeakerphoneOn();
        audioManager.setMode(AudioManager.MODE_IN_COMMUNICATION);
        audioManager.setSpeakerphoneOn(true);
        audioRouteChanged = true;
    }

    private void attachInputEffects() {
        echoCancellationEnabled = false;
        noiseSuppressionEnabled = false;

        try {
            if (AcousticEchoCanceler.isAvailable()) {
                echoCanceler = AcousticEchoCanceler.create(recorder.getAudioSessionId());
                if (echoCanceler != null) {
                    echoCanceler.setEnabled(true);
                    echoCancellationEnabled = echoCanceler.getEnabled();
                }
            }
        } catch (Exception ignored) {
            echoCancellationEnabled = false;
        }

        try {
            if (NoiseSuppressor.isAvailable()) {
                noiseSuppressor = NoiseSuppressor.create(recorder.getAudioSessionId());
                if (noiseSuppressor != null) {
                    noiseSuppressor.setEnabled(true);
                    noiseSuppressionEnabled = noiseSuppressor.getEnabled();
                }
            }
        } catch (Exception ignored) {
            noiseSuppressionEnabled = false;
        }
    }

    public String getAudioStatus() {
        if (echoCancellationEnabled && noiseSuppressionEnabled) {
            return "LIVE · echo cancellation and noise suppression active";
        }
        if (echoCancellationEnabled) {
            return "LIVE · acoustic echo cancellation active";
        }
        if (noiseSuppressionEnabled) {
            return "LIVE · noise suppression active; device AEC not exposed";
        }
        return "LIVE · Android voice path selected; hardware echo control not confirmed";
    }

    public void setProfile(String selectedProfile, int amount) {
        profile = selectedProfile;
        strength = clamp(amount, 0, 100);
    }

    public boolean isRunning() {
        return running;
    }

    public boolean isEchoCancellationEnabled() {
        return echoCancellationEnabled;
    }

    private void audioLoop() {
        Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO);
        short[] input = new short[1024];
        short[] output = new short[1024];
        Dsp dsp = new Dsp();

        while (running) {
            int count;
            try {
                count = recorder.read(input, 0, input.length, AudioRecord.READ_BLOCKING);
            } catch (Exception error) {
                break;
            }
            if (count <= 0) continue;

            String activeProfile = profile;
            int activeStrength = strength;
            for (int i = 0; i < count; i++) {
                output[i] = dsp.process(input[i], activeProfile, activeStrength);
            }

            int written = 0;
            while (running && written < count) {
                int result;
                try {
                    result = player.write(
                            output, written, count - written, AudioTrack.WRITE_BLOCKING);
                } catch (Exception error) {
                    running = false;
                    break;
                }
                if (result < 0) {
                    running = false;
                    break;
                }
                written += result;
            }
        }
        running = false;
    }

    public synchronized void stop() {
        running = false;

        // Stop blocking I/O first so the audio thread can exit promptly.
        try {
            if (recorder != null
                    && recorder.getRecordingState() == AudioRecord.RECORDSTATE_RECORDING) {
                recorder.stop();
            }
        } catch (Exception ignored) { }

        try {
            if (player != null && player.getPlayState() == AudioTrack.PLAYSTATE_PLAYING) {
                player.stop();
            }
        } catch (Exception ignored) { }

        if (worker != null) {
            try {
                worker.join(700);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
            worker = null;
        }

        releaseAudioObjects();
        restoreVoiceRoute();
    }

    private void releaseAudioObjects() {
        try { if (echoCanceler != null) echoCanceler.release(); } catch (Exception ignored) { }
        try { if (noiseSuppressor != null) noiseSuppressor.release(); } catch (Exception ignored) { }
        echoCanceler = null;
        noiseSuppressor = null;
        echoCancellationEnabled = false;
        noiseSuppressionEnabled = false;

        try { if (recorder != null) recorder.release(); } catch (Exception ignored) { }
        try { if (player != null) player.release(); } catch (Exception ignored) { }
        recorder = null;
        player = null;
    }

    private void restoreVoiceRoute() {
        if (!audioRouteChanged || audioManager == null) return;
        try {
            audioManager.setSpeakerphoneOn(previousSpeakerphoneState);
            audioManager.setMode(previousAudioMode);
        } catch (Exception ignored) { }
        audioRouteChanged = false;
    }

    private static int clamp(int value, int minimum, int maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }

    private static final class Dsp {
        private final PitchShifter shifter = new PitchShifter();
        private float low;
        private float dcX;
        private float dcY;
        private float radioMid;
        private float envelope;

        short process(short raw, String mode, int amount) {
            float x = raw / 32768.0f;

            // Remove microphone DC offset before either voice profile.
            float filtered = x - dcX + 0.995f * dcY;
            dcX = x;
            dcY = filtered;
            x = filtered;

            float strength = amount / 100.0f;
            if ("DEEP".equals(mode)) {
                // Stronger downward shift than the first prototype:
                // maximum target shift is six semitones.
                float semitones = -6.0f * strength;
                float ratio = (float) Math.pow(2.0, semitones / 12.0);
                x = shifter.process(x, ratio);

                // Add controlled chest/body energy without simply turning up bass rumble.
                low += 0.022f * (x - low);
                float bodyAmount = 0.22f + 0.28f * strength;
                x = 0.91f * x + bodyAmount * low;

                // Gentle saturation adds density while preserving speech peaks.
                x = softClip(x * (1.12f + 0.16f * strength));
            } else {
                // Radio chain: warm low body, intelligible upper-mid presence,
                // soft level control and broadcast-style saturation.
                low += 0.014f * (x - low);
                float body = low * (0.28f + 0.16f * strength);

                radioMid += 0.075f * (x - radioMid);
                float presence = x - radioMid;

                float voiced = 0.82f * x + body + presence * (0.25f + 0.18f * strength);
                float level = Math.abs(voiced);
                float coefficient = level > envelope ? 0.035f : 0.0025f;
                envelope += coefficient * (level - envelope);

                // Smooth compression evens out speech volume without hard pumping.
                float threshold = 0.24f;
                float gain = envelope > threshold
                        ? threshold / (threshold + (envelope - threshold) * 0.42f)
                        : 1.0f;
                voiced *= gain * (1.28f + 0.28f * strength);
                x = softClip(voiced);
            }

            x = Math.max(-0.97f, Math.min(0.97f, x));
            return (short) (x * 32767.0f);
        }

        private float softClip(float sample) {
            return (float) (sample / (1.0 + 0.24 * Math.abs(sample)));
        }
    }

    private static final class PitchShifter {
        private final float[] ring = new float[8192];
        private int write;
        private double phase;

        float process(float input, float ratio) {
            ring[write] = input;
            float output = input;

            if (ratio < 0.999f) {
                final float minimumDelay = 650.0f;
                final float delayRange = 2600.0f;
                double step = (1.0 - ratio) / delayRange;
                double firstPhase = phase;
                double secondPhase = (phase + 0.5) % 1.0;

                float first = read(minimumDelay + (float) (firstPhase * delayRange));
                float second = read(minimumDelay + (float) (secondPhase * delayRange));
                float firstWeight = (float) (0.5 - 0.5 * Math.cos(2.0 * Math.PI * firstPhase));

                output = first * firstWeight + second * (1.0f - firstWeight);
                phase += step;
                if (phase >= 1.0) phase -= 1.0;
            }

            write = (write + 1) & (ring.length - 1);
            return output;
        }

        private float read(float delay) {
            double position = write - delay;
            while (position < 0) position += ring.length;

            int first = (int) position;
            int second = (first + 1) & (ring.length - 1);
            float fraction = (float) (position - first);
            return ring[first] * (1.0f - fraction) + ring[second] * fraction;
        }
    }
}
