package com.stoicman7.voxtone;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.AudioTrack;
import android.media.MediaRecorder;
import android.media.AudioManager;
import android.os.Process;

public final class VoiceEngine {
    private static final int RATE = 44100;
    private volatile boolean running;
    private volatile String profile = "DEEP";
    private volatile int strength = 65;
    private AudioRecord recorder;
    private AudioTrack player;
    private Thread worker;

    public synchronized boolean start(String p, int s) {
        if (running) return true;
        profile=p; strength=s;
        int minIn=AudioRecord.getMinBufferSize(RATE,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT);
        int minOut=AudioTrack.getMinBufferSize(RATE,AudioFormat.CHANNEL_OUT_MONO,AudioFormat.ENCODING_PCM_16BIT);
        if(minIn<=0 || minOut<=0) return false;
        int buffer=Math.max(Math.max(minIn,minOut)*2,4096);
        try {
            recorder=new AudioRecord(MediaRecorder.AudioSource.MIC,RATE,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,buffer);
            player=new AudioTrack(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build(),
                new AudioFormat.Builder().setSampleRate(RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build(),
                buffer,AudioTrack.MODE_STREAM,AudioManager.AUDIO_SESSION_ID_GENERATE);
            if(recorder.getState()!=AudioRecord.STATE_INITIALIZED || player.getState()!=AudioTrack.STATE_INITIALIZED) { release(); return false; }
            running=true;
            recorder.startRecording(); player.play();
            worker=new Thread(this::loop,"VoxTone-Audio");
            worker.start();
            return true;
        } catch(Exception e) { running=false; release(); return false; }
    }

    public void setProfile(String p,int s){profile=p;strength=s;}
    public boolean isRunning(){return running;}

    private void loop() {
        Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO);
        short[] input=new short[1024];
        short[] output=new short[1024];
        Dsp dsp=new Dsp();
        while(running) {
            int n=recorder.read(input,0,input.length,AudioRecord.READ_BLOCKING);
            if(n<=0) continue;
            String mode=profile; int amount=strength;
            for(int i=0;i<n;i++) output[i]=dsp.process(input[i],mode,amount);
            int written=0;
            while(running && written<n) {
                int count=player.write(output,written,n-written,AudioTrack.WRITE_BLOCKING);
                if(count<0) break;
                written+=count;
            }
        }
    }

    public synchronized void stop() {
        running=false;
        if(worker!=null) {
            try { worker.join(500); } catch(InterruptedException ignored) { Thread.currentThread().interrupt(); }
            worker=null;
        }
        release();
    }
    private void release() {
        try { if(recorder!=null){if(recorder.getRecordingState()==AudioRecord.RECORDSTATE_RECORDING)recorder.stop();recorder.release();} } catch(Exception ignored){}
        try { if(player!=null){if(player.getPlayState()==AudioTrack.PLAYSTATE_PLAYING)player.stop();player.release();} } catch(Exception ignored){}
        recorder=null; player=null;
    }

    private static final class Dsp {
        private final PitchShifter shifter=new PitchShifter();
        private float low=0, dcX=0, dcY=0, envelope=0;
        short process(short raw,String mode,int amount) {
            float x=raw/32768f;
            float hp=x-dcX+0.995f*dcY; dcX=x; dcY=hp;
            x=hp;
            if(mode.equals("DEEP")) {
                float semitones=-(amount/100f)*2.6f;
                x=shifter.process(x,(float)Math.pow(2.0,semitones/12.0));
                low += 0.035f*(x-low);
                x += low*(0.10f+0.12f*amount/100f);
                x=softClip(x*1.08f);
            } else {
                low += 0.018f*(x-low);
                x=0.88f*x + 0.22f*low;
                float presence=x-hpState;
                hpState += 0.18f*(x-hpState);
                x += presence*0.30f;
                float target=Math.abs(x);
                envelope += (target>envelope?0.025f:0.0025f)*(target-envelope);
                float gain= envelope>0.22f ? 0.22f/(envelope+0.0001f) : 1f;
                x=softClip(x*gain*1.7f);
            }
            x=Math.max(-0.98f,Math.min(0.98f,x));
            return (short)(x*32767f);
        }
        private float hpState=0;
        private float softClip(float x){return (float)(x/(1.0+0.22*Math.abs(x)));}
    }

    private static final class PitchShifter {
        private final float[] ring=new float[8192];
        private int write=0;
        private double phase=0;
        float process(float input,float ratio) {
            ring[write]=input;
            float out=input;
            if(ratio<0.999f) {
                final float minDelay=650f, range=2600f;
                double step=(1.0-ratio)/range;
                double p1=phase, p2=(phase+0.5)%1.0;
                float a=read(minDelay+(float)(p1*range));
                float b=read(minDelay+(float)(p2*range));
                float wa=(float)(0.5-0.5*Math.cos(2*Math.PI*p1));
                float wb=1f-wa;
                out=a*wa+b*wb;
                phase+=step;
                if(phase>=1.0) phase-=1.0;
            }
            write=(write+1)&(ring.length-1);
            return out;
        }
        private float read(float delay) {
            double pos=write-delay;
            while(pos<0) pos+=ring.length;
            int i=(int)pos; int j=(i+1)&(ring.length-1);
            float f=(float)(pos-i);
            return ring[i]*(1-f)+ring[j]*f;
        }
    }
}
