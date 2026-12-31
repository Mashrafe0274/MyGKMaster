package com.mashrafe.mygkmaster;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.os.Handler;
import android.os.Looper;

import com.k2fsa.sherpa.onnx.GeneratedAudio;
import com.k2fsa.sherpa.onnx.OfflineTts;
import com.k2fsa.sherpa.onnx.OfflineTtsConfig;
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig;
import com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * On-device neural voice (sherpa-onnx + Piper VITS). No phone TTS is used.
 *
 * Voice packs are downloaded on first use from this app's GitHub release
 * "voice-packs-v1", SHA-256 verified, and unpacked under
 * filesDir/voice-packs/&lt;packId&gt;/. Bangla male/female share one pack
 * (bn_BD-google-medium, speaker ids 0 and 12); English male/female are
 * separate packs (en_US-john-medium / en_US-kristin-medium).
 *
 * All synthesis and playback run on a background thread; listener and
 * progress callbacks are delivered on the main thread.
 *
 * Speed is clamped to 0.75x..1.5x. Pause/resume/stop act on playback;
 * a synthesis chunk already being generated cannot be interrupted, so
 * stop takes effect at the next chunk/write boundary (usually &lt;1s).
 *
 * Licences: see assets/licenses/ (sherpa-onnx Apache-2.0, eSpeak NG
 * GPL-3.0-or-later, ONNX Runtime MIT, Kotlin stdlib Apache-2.0, Piper
 * voice licences per pack). Voices are synthetic, not human recordings.
 */
public final class VoiceEngine {

    // ------------------------------------------------------------------ API

    public enum Voice {
        BN_MALE("bn", 0),
        BN_FEMALE("bn", 12),
        EN_MALE("en-male", 0),
        EN_FEMALE("en-female", 0);

        final String packId;
        final int speakerId;

        Voice(String packId, int speakerId) {
            this.packId = packId;
            this.speakerId = speakerId;
        }

        public String packId() { return packId; }
        public int speakerId() { return speakerId; }
        public boolean isBangla() { return this == BN_MALE || this == BN_FEMALE; }
    }

    public interface ProgressCallback {
        /** percent 0..100 (download phase; stays 99 while unpacking). */
        void onProgress(Voice voice, long downloadedBytes, long totalBytes, int percent);
        void onComplete(Voice voice);
        /** errorCode: network / http_&lt;code&gt; / sha256_mismatch / unzip / cancelled / io */
        void onError(Voice voice, String errorCode);
    }

    public interface Listener {
        void onStart();
        /** Called before each spoken chunk (question/option/answer/sentence). */
        void onChunk(int index, int total, String text);
        void onComplete();
        /** errorCode: pack_not_downloaded:&lt;packId&gt; / empty_text / synthesis / audio */
        void onError(String errorCode);
        void onStopped();
    }

    public static final float MIN_SPEED = 0.75f;
    public static final float MAX_SPEED = 1.5f;

    private static final String RELEASE_BASE =
            "https://github.com/Mashrafe0274/MyGKMaster/releases/download/voice-packs-v1/";

    private static final class Pack {
        final String id, fileName, sha256;
        final long sizeBytes;
        final float noiseScale, noiseScaleW;

        Pack(String id, String fileName, long sizeBytes, String sha256,
             float noiseScale, float noiseScaleW) {
            this.id = id;
            this.fileName = fileName;
            this.sizeBytes = sizeBytes;
            this.sha256 = sha256;
            this.noiseScale = noiseScale;
            this.noiseScaleW = noiseScaleW;
        }
    }

    // SHA-256/size of the exact zips in voice-packs/ (voice-packs-manifest.json).
    private static final Pack[] PACKS = {
            new Pack("bn", "voice-bn-bd-google-medium.zip", 80059610L,
                    "bc720facaed1a4f0903b5605ed24245f9ac3f28af2945ab3eb00b4ce8f0d366e",
                    0.5f, 0.333f),
            new Pack("en-male", "voice-en-us-john-medium.zip", 67468663L,
                    "495281c724a23535183a6a5d204887bab2082fed04835f9f3007a51a67465513",
                    0.667f, 0.8f),
            new Pack("en-female", "voice-en-us-kristin-medium.zip", 67483677L,
                    "b0a785f76229472e3d14a841e2bd5e590cf9cf4bb66231bd501f02f0381ce764",
                    0.667f, 0.8f),
    };

    private static VoiceEngine instance;

    public static synchronized VoiceEngine init(Context context) {
        if (instance == null) {
            instance = new VoiceEngine(context.getApplicationContext());
        }
        return instance;
    }

    public static synchronized VoiceEngine get() {
        return instance;
    }

    // ------------------------------------------------------------- state

    private final Context appContext;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService speechExecutor = Executors.newSingleThreadExecutor();
    private final ExecutorService downloadExecutor = Executors.newSingleThreadExecutor();

    private OfflineTts tts;
    private String ttsPackId;

    private volatile int speechGeneration = 0;
    private volatile boolean speaking = false;
    private volatile boolean paused = false;
    private volatile AudioTrack currentTrack;

    private volatile String downloadingPackId;
    private volatile boolean downloadCancelled = false;

    private VoiceEngine(Context appContext) {
        this.appContext = appContext;
    }

    // ------------------------------------------------------------- packs

    private static Pack packFor(Voice voice) {
        for (Pack p : PACKS) {
            if (p.id.equals(voice.packId)) return p;
        }
        throw new IllegalArgumentException("unknown pack " + voice.packId);
    }

    public long packSizeBytes(Voice voice) {
        return packFor(voice).sizeBytes;
    }

    public String packFileName(Voice voice) {
        return packFor(voice).fileName;
    }

    public String downloadUrl(Voice voice) {
        return RELEASE_BASE + packFor(voice).fileName;
    }

    private File packDir(String packId) {
        return new File(new File(appContext.getFilesDir(), "voice-packs"), packId);
    }

    public boolean isPackDownloaded(Voice voice) {
        File dir = packDir(voice.packId);
        return new File(dir, ".complete").isFile()
                && new File(dir, "model.onnx").isFile()
                && new File(dir, "tokens.txt").isFile()
                && new File(dir, "espeak-ng-data").isDirectory();
    }

    public boolean isDownloading(Voice voice) {
        return voice.packId.equals(downloadingPackId);
    }

    /** Async. Safe to call when already downloaded (immediate onComplete). */
    public void downloadPack(final Voice voice, final ProgressCallback callback) {
        final Pack pack = packFor(voice);
        if (isPackDownloaded(voice)) {
            postProgressComplete(voice, callback);
            return;
        }
        downloadExecutor.execute(() -> {
            downloadingPackId = pack.id;
            downloadCancelled = false;
            File baseDir = new File(appContext.getFilesDir(), "voice-packs");
            //noinspection ResultOfMethodCallIgnored
            baseDir.mkdirs();
            File zipFile = new File(baseDir, pack.fileName + ".part");
            File tmpDir = new File(baseDir, pack.id + ".tmp");
            try {
                downloadFile(pack, zipFile, voice, callback);
                if (downloadCancelled) throw new DownloadException("cancelled");
                String actual = sha256(zipFile);
                if (!pack.sha256.equalsIgnoreCase(actual)) {
                    //noinspection ResultOfMethodCallIgnored
                    zipFile.delete();
                    throw new DownloadException("sha256_mismatch");
                }
                deleteRecursively(tmpDir);
                //noinspection ResultOfMethodCallIgnored
                tmpDir.mkdirs();
                unzip(zipFile, tmpDir);
                if (!new File(tmpDir, "model.onnx").isFile()
                        || !new File(tmpDir, "tokens.txt").isFile()
                        || !new File(tmpDir, "espeak-ng-data").isDirectory()) {
                    throw new DownloadException("unzip");
                }
                writeText(new File(tmpDir, ".complete"), pack.sha256);
                File dest = packDir(pack.id);
                deleteRecursively(dest);
                if (!tmpDir.renameTo(dest)) throw new DownloadException("io");
                //noinspection ResultOfMethodCallIgnored
                zipFile.delete();
                postProgressComplete(voice, callback);
            } catch (DownloadException e) {
                deleteRecursively(tmpDir);
                postProgressError(voice, callback, e.code);
            } catch (Exception e) {
                deleteRecursively(tmpDir);
                postProgressError(voice, callback, "io");
            } finally {
                downloadingPackId = null;
            }
        });
    }

    public void cancelDownload(Voice voice) {
        if (voice.packId.equals(downloadingPackId)) {
            downloadCancelled = true;
        }
    }

    /** Deletes the pack for this voice (Bangla male/female share one pack). */
    public boolean deletePack(Voice voice) {
        if (isDownloading(voice)) return false;
        stop();
        synchronized (this) {
            if (voice.packId.equals(ttsPackId)) releaseTtsLocked();
        }
        File dir = packDir(voice.packId);
        deleteRecursively(dir);
        return !dir.exists();
    }

    private static final class DownloadException extends Exception {
        final String code;
        DownloadException(String code) { super(code); this.code = code; }
    }

    private void downloadFile(Pack pack, File dest, Voice voice,
                              ProgressCallback callback) throws Exception {
        HttpURLConnection conn = (HttpURLConnection)
                new URL(RELEASE_BASE + pack.fileName).openConnection();
        conn.setConnectTimeout(20000);
        conn.setReadTimeout(30000);
        conn.setInstanceFollowRedirects(true);
        int code = conn.getResponseCode();
        if (code < 200 || code >= 300) {
            conn.disconnect();
            throw new DownloadException("http_" + code);
        }
        long total = conn.getContentLengthLong();
        if (total <= 0) total = pack.sizeBytes;
        long done = 0;
        int lastPercent = -1;
        try (InputStream in = new BufferedInputStream(conn.getInputStream());
             OutputStream out = new BufferedOutputStream(new FileOutputStream(dest))) {
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) != -1) {
                if (downloadCancelled) throw new DownloadException("cancelled");
                out.write(buf, 0, n);
                done += n;
                int percent = (int) Math.min(99, done * 100 / Math.max(1, total));
                if (percent != lastPercent) {
                    lastPercent = percent;
                    final long d = done, t = total;
                    final int p = percent;
                    if (callback != null) {
                        mainHandler.post(() -> callback.onProgress(voice, d, t, p));
                    }
                }
            }
        } catch (DownloadException e) {
            throw e;
        } catch (IOException e) {
            throw new DownloadException("network");
        } finally {
            conn.disconnect();
        }
    }

    private void unzip(File zipFile, File destDir) throws Exception {
        String destPath = destDir.getCanonicalPath();
        try (ZipInputStream zis = new ZipInputStream(
                new BufferedInputStream(new FileInputStream(zipFile)))) {
            ZipEntry entry;
            byte[] buf = new byte[64 * 1024];
            while ((entry = zis.getNextEntry()) != null) {
                File out = new File(destDir, entry.getName());
                if (!out.getCanonicalPath().startsWith(destPath + File.separator)) {
                    throw new DownloadException("unzip");
                }
                if (entry.isDirectory()) {
                    //noinspection ResultOfMethodCallIgnored
                    out.mkdirs();
                    continue;
                }
                File parent = out.getParentFile();
                if (parent != null) {
                    //noinspection ResultOfMethodCallIgnored
                    parent.mkdirs();
                }
                try (OutputStream os = new BufferedOutputStream(new FileOutputStream(out))) {
                    int n;
                    while ((n = zis.read(buf)) != -1) {
                        if (downloadCancelled) throw new DownloadException("cancelled");
                        os.write(buf, 0, n);
                    }
                }
                zis.closeEntry();
            }
        } catch (DownloadException e) {
            throw e;
        } catch (IOException e) {
            throw new DownloadException("unzip");
        }
    }

    private static String sha256(File file) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        try (InputStream in = new BufferedInputStream(new FileInputStream(file))) {
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) != -1) md.update(buf, 0, n);
        }
        StringBuilder sb = new StringBuilder();
        for (byte b : md.digest()) sb.append(String.format("%02x", b));
        return sb.toString();
    }

    private void postProgressComplete(Voice voice, ProgressCallback cb) {
        if (cb != null) mainHandler.post(() -> cb.onComplete(voice));
    }

    private void postProgressError(Voice voice, ProgressCallback cb, String code) {
        if (cb != null) mainHandler.post(() -> cb.onError(voice, code));
    }

    // ------------------------------------------------------------- speech

    public static float clampSpeed(float speed) {
        if (Float.isNaN(speed) || speed <= 0f) return 1.0f;
        return Math.max(MIN_SPEED, Math.min(MAX_SPEED, speed));
    }

    public void speak(String text, Voice voice, float speed) {
        speak(text, voice, speed, null);
    }

    public void speak(final String text, final Voice voice, float speed,
                      final Listener listener) {
        List<Chunk> chunks = new ArrayList<>();
        for (String sentence : splitSentences(text == null ? "" : text)) {
            chunks.add(new Chunk(sentence, 250));
        }
        enqueue(chunks, voice, clampSpeed(speed), listener);
    }

    /**
     * Question, then options (auto-labelled ক/খ/গ/ঘ or A/B/C/D unless the
     * option already starts with its label), then the answer, with pauses
     * of 700ms / 450ms / 900ms between them. Pass the answer ready to read,
     * e.g. "সঠিক উত্তর: ঢাকা।" / "The correct answer is Dhaka."
     */
    public void speakSequence(String question, String[] options, String answer,
                              Voice voice, float speed) {
        speakSequence(question, options, answer, voice, speed, null);
    }

    public void speakSequence(String question, String[] options, String answer,
                              Voice voice, float speed, Listener listener) {
        List<Chunk> chunks = new ArrayList<>();
        if (question != null && !question.trim().isEmpty()) {
            List<String> parts = splitSentences(question);
            for (int i = 0; i < parts.size(); i++) {
                chunks.add(new Chunk(parts.get(i), i == parts.size() - 1 ? 700 : 250));
            }
        }
        String[] labels = voice.isBangla()
                ? new String[]{"ক", "খ", "গ", "ঘ", "ঙ", "চ"}
                : new String[]{"A", "B", "C", "D", "E", "F"};
        if (options != null) {
            for (int i = 0; i < options.length; i++) {
                if (options[i] == null || options[i].trim().isEmpty()) continue;
                String opt = options[i].trim();
                String label = i < labels.length ? labels[i] : String.valueOf(i + 1);
                if (!opt.startsWith(label)) {
                    opt = label + ". " + opt;
                }
                chunks.add(new Chunk(opt, 450));
            }
        }
        if (answer != null && !answer.trim().isEmpty()) {
            if (!chunks.isEmpty()) {
                chunks.get(chunks.size() - 1).pauseAfterMs = 900;
            }
            List<String> parts = splitSentences(answer);
            for (int i = 0; i < parts.size(); i++) {
                chunks.add(new Chunk(parts.get(i), i == parts.size() - 1 ? 0 : 250));
            }
        }
        enqueue(chunks, voice, clampSpeed(speed), listener);
    }

    public void preview(Voice voice, float speed) {
        preview(voice, speed, null);
    }

    public void preview(Voice voice, float speed, Listener listener) {
        String text = voice.isBangla()
                ? "আসসালামু আলাইকুম। আমি মাই জিকে মাস্টারের কণ্ঠ। প্রশ্ন ও উত্তর আমি পড়ে শোনাব।"
                : "Hello. I am the voice of My GK Master. I will read the question and the answer for you.";
        speak(text, voice, speed, listener);
    }

    public boolean isSpeaking() { return speaking; }
    public boolean isPaused() { return paused; }

    public void pause() {
        if (!speaking) return;
        paused = true;
        AudioTrack track = currentTrack;
        if (track != null) {
            try { track.pause(); } catch (Exception ignored) { }
        }
    }

    public void resume() {
        paused = false;
        AudioTrack track = currentTrack;
        if (track != null && speaking) {
            try { track.play(); } catch (Exception ignored) { }
        }
    }

    public void stop() {
        speechGeneration++;
        paused = false;
        AudioTrack track = currentTrack;
        if (track != null) {
            try {
                track.pause();
                track.flush();
            } catch (Exception ignored) { }
        }
    }

    /** Stops speech and frees the native model (next speak reloads it). */
    public void release() {
        stop();
        speechExecutor.execute(() -> {
            synchronized (VoiceEngine.this) {
                releaseTtsLocked();
            }
        });
    }

    // ------------------------------------------------------------- internals

    private static final class Chunk {
        final String text;
        int pauseAfterMs;
        Chunk(String text, int pauseAfterMs) {
            this.text = text;
            this.pauseAfterMs = pauseAfterMs;
        }
    }

    private void enqueue(final List<Chunk> chunks, final Voice voice,
                         final float speed, final Listener listener) {
        final int generation = ++speechGeneration;
        paused = false;
        speechExecutor.execute(() -> runSpeech(chunks, voice, speed, listener, generation));
    }

    private void runSpeech(List<Chunk> chunks, Voice voice, float speed,
                           Listener listener, int generation) {
        if (generation != speechGeneration) return;
        if (chunks.isEmpty()) {
            postError(listener, "empty_text");
            return;
        }
        if (!isPackDownloaded(voice)) {
            postError(listener, "pack_not_downloaded:" + voice.packId);
            return;
        }
        speaking = true;
        if (listener != null) mainHandler.post(listener::onStart);
        AudioTrack track = null;
        long framesWritten = 0;
        try {
            OfflineTts engine = ttsFor(voice);
            for (int i = 0; i < chunks.size(); i++) {
                if (generation != speechGeneration) {
                    postStopped(listener);
                    return;
                }
                Chunk chunk = chunks.get(i);
                final int index = i;
                if (listener != null) {
                    mainHandler.post(() -> listener.onChunk(index, chunks.size(), chunk.text));
                }
                GeneratedAudio audio = engine.generate(chunk.text, voice.speakerId, speed);
                float[] samples = audio.getSamples();
                int sampleRate = audio.getSampleRate();
                if (samples == null || samples.length == 0 || sampleRate <= 0) {
                    continue;
                }
                if (generation != speechGeneration) {
                    postStopped(listener);
                    return;
                }
                if (track == null) {
                    track = createTrack(sampleRate);
                    currentTrack = track;
                    if (!paused) track.play();
                }
                framesWritten = writePcm(track, samples, generation, framesWritten);
                if (generation != speechGeneration) {
                    postStopped(listener);
                    return;
                }
                sleepInterruptibly(chunk.pauseAfterMs, generation);
            }
            if (generation == speechGeneration && listener != null) {
                mainHandler.post(listener::onComplete);
            }
        } catch (Exception e) {
            if (generation == speechGeneration) {
                postError(listener, "synthesis");
            }
        } finally {
            speaking = false;
            paused = false;
            if (track != null) {
                try {
                    track.stop();
                } catch (Exception ignored) { }
                track.release();
                if (currentTrack == track) currentTrack = null;
            }
        }
    }

    private synchronized OfflineTts ttsFor(Voice voice) {
        if (tts != null && voice.packId.equals(ttsPackId)) return tts;
        releaseTtsLocked();
        Pack pack = packFor(voice);
        File dir = packDir(pack.id);
        OfflineTtsVitsModelConfig vits = new OfflineTtsVitsModelConfig();
        vits.setModel(new File(dir, "model.onnx").getAbsolutePath());
        vits.setTokens(new File(dir, "tokens.txt").getAbsolutePath());
        vits.setDataDir(new File(dir, "espeak-ng-data").getAbsolutePath());
        vits.setNoiseScale(pack.noiseScale);
        vits.setNoiseScaleW(pack.noiseScaleW);
        vits.setLengthScale(1.0f);

        OfflineTtsModelConfig model = new OfflineTtsModelConfig();
        model.setVits(vits);
        int threads = Math.max(1, Math.min(4, Runtime.getRuntime().availableProcessors()));
        model.setNumThreads(threads);
        model.setDebug(false);
        model.setProvider("cpu");

        OfflineTtsConfig config = new OfflineTtsConfig();
        config.setModel(model);
        config.setMaxNumSentences(1);
        config.setSilenceScale(0.2f);

        // null AssetManager = load model files from disk paths.
        tts = new OfflineTts(null, config);
        ttsPackId = pack.id;
        return tts;
    }

    private void releaseTtsLocked() {
        if (tts != null) {
            try { tts.release(); } catch (Exception ignored) { }
            tts = null;
            ttsPackId = null;
        }
    }

    private AudioTrack createTrack(int sampleRate) {
        int minBuffer = AudioTrack.getMinBufferSize(sampleRate,
                AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
        int bufferSize = Math.max(minBuffer, sampleRate); // ~0.5s of PCM16
        return new AudioTrack.Builder()
                .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build())
                .setAudioFormat(new AudioFormat.Builder()
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .build())
                .setBufferSizeInBytes(bufferSize)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build();
    }

    /** Peak-normalises gently (voices differ in level) and streams PCM16. */
    private long writePcm(AudioTrack track, float[] samples, int generation,
                          long framesWrittenBefore) {
        float peak = 0f;
        for (float s : samples) peak = Math.max(peak, Math.abs(s));
        float gain = peak > 0f ? Math.max(0.7f, Math.min(2.5f, 0.92f / peak)) : 1f;

        short[] pcm = new short[samples.length];
        for (int i = 0; i < samples.length; i++) {
            float v = samples[i] * gain;
            if (v > 1f) v = 1f;
            if (v < -1f) v = -1f;
            pcm[i] = (short) (v * 32767f);
        }
        int offset = 0;
        while (offset < pcm.length) {
            if (generation != speechGeneration) return framesWrittenBefore;
            while (paused && generation == speechGeneration) {
                sleepQuietly(50);
            }
            if (generation != speechGeneration) return framesWrittenBefore;
            int count = Math.min(4096, pcm.length - offset);
            int written = track.write(pcm, offset, count);
            if (written < 0) return framesWrittenBefore;
            offset += written;
        }
        // Wait until the buffered tail has actually played before the pause,
        // so pauses and onComplete line up with what the user hears.
        long totalFrames = framesWrittenBefore + pcm.length;
        while (generation == speechGeneration
                && track.getPlaybackHeadPosition() < totalFrames) {
            sleepQuietly(30);
        }
        return totalFrames;
    }

    private void sleepInterruptibly(int ms, int generation) {
        long end = System.currentTimeMillis() + ms;
        while (generation == speechGeneration) {
            long left = end - System.currentTimeMillis();
            if (left <= 0) return;
            if (paused) {
                end += 50;
                sleepQuietly(50);
            } else {
                sleepQuietly(Math.min(50, left));
            }
        }
    }

    private static void sleepQuietly(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void postError(Listener listener, String code) {
        if (listener != null) mainHandler.post(() -> listener.onError(code));
    }

    private void postStopped(Listener listener) {
        if (listener != null) mainHandler.post(listener::onStopped);
    }

    /** Splits on sentence enders (incl. Bangla danda ।); caps chunk length. */
    static List<String> splitSentences(String text) {
        List<String> out = new ArrayList<>();
        String cleaned = text.replaceAll("\\s+", " ").trim();
        if (cleaned.isEmpty()) return out;
        StringBuilder cur = new StringBuilder();
        for (int i = 0; i < cleaned.length(); i++) {
            char c = cleaned.charAt(i);
            cur.append(c);
            boolean ender = c == '।' || c == '.' || c == '?' || c == '!' || c == ';';
            if ((ender && cur.length() > 1) || cur.length() >= 180) {
                String s = cur.toString().trim();
                if (!s.isEmpty()) out.add(s);
                cur.setLength(0);
            }
        }
        String s = cur.toString().trim();
        if (!s.isEmpty()) out.add(s);
        return out;
    }

    private static void writeText(File file, String text) throws IOException {
        try (OutputStream out = new FileOutputStream(file)) {
            out.write(text.getBytes("UTF-8"));
        }
    }

    private static void deleteRecursively(File file) {
        if (file == null || !file.exists()) return;
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) {
                for (File child : children) deleteRecursively(child);
            }
        }
        //noinspection ResultOfMethodCallIgnored
        file.delete();
    }
}
