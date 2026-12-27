package io.github.rampakmayesha95.jarvis;

import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtException;
import ai.onnxruntime.OrtSession;
import java.nio.FloatBuffer;
import java.util.Arrays;
import java.util.Collections;

/** Listens for "Hey Jarvis". It keeps only about two seconds of sound in memory and never saves or sends any. */
final class WakeWord implements AutoCloseable {
    static final int STEP = 1280, RATE = 16000; // 80 ms of sound at a time
    private static final int LOOK = STEP + 480, MELS = 32, FRAMES = 76, PARTS = 16, SIZE = 96;
    private final OrtEnvironment env = OrtEnvironment.getEnvironment();
    private final OrtSession mel, embed, word;
    private final float[] sound = new float[LOOK], mels = new float[FRAMES * MELS], parts = new float[PARTS * SIZE];
    private int heard;

    WakeWord(byte[] melModel, byte[] embedModel, byte[] wordModel) throws OrtException {
        OrtSession.SessionOptions o = new OrtSession.SessionOptions();
        o.setIntraOpNumThreads(1);
        o.setInterOpNumThreads(1);
        mel = env.createSession(melModel, o);
        embed = env.createSession(embedModel, o);
        word = env.createSession(wordModel, o);
        reset();
    }

    void reset() { Arrays.fill(sound, 0); Arrays.fill(mels, 1); Arrays.fill(parts, 0); heard = 0; }

    /** Takes the next 80 ms and returns how sure it is, from 0 to 1. */
    float hear(short[] step) throws OrtException {
        System.arraycopy(sound, STEP, sound, 0, LOOK - STEP);
        for (int i = 0; i < STEP; i++) sound[LOOK - STEP + i] = step[i];
        float[] m = run(mel, sound, 1, LOOK);
        for (int i = 0; i < m.length; i++) m[i] = m[i] / 10 + 2;
        push(mels, m);
        push(parts, run(embed, mels, 1, FRAMES, MELS, 1));
        float p = run(word, parts, 1, PARTS, SIZE)[0];
        return ++heard < 20 ? 0 : p; // the first moments are only filling the buffers
    }

    private static void push(float[] all, float[] add) {
        System.arraycopy(all, add.length, all, 0, all.length - add.length);
        System.arraycopy(add, 0, all, all.length - add.length, add.length);
    }

    private float[] run(OrtSession s, float[] in, long... shape) throws OrtException {
        try (OnnxTensor t = OnnxTensor.createTensor(env, FloatBuffer.wrap(in), shape); OrtSession.Result r = s.run(Collections.singletonMap(s.getInputNames().iterator().next(), t))) {
            FloatBuffer b = ((OnnxTensor) r.get(0)).getFloatBuffer();
            float[] out = new float[b.remaining()];
            b.get(out);
            return out;
        }
    }

    @Override public void close() { try { mel.close(); embed.close(); word.close(); } catch (OrtException ignored) { } }
}
