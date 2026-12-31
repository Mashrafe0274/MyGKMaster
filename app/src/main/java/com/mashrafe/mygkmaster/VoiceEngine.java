package com.mashrafe.mygkmaster;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.LinkedHashMap;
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

    /** Download lifecycle of one pack (Settings download manager). */
    public enum PackState {
        NOT_DOWNLOADED, QUEUED, DOWNLOADING, PAUSED,
        VERIFYING, UNPACKING, INSTALLED, ERROR, CANCELLED
    }

    public static final class PackStatus {
        public final PackState state;
        public final long downloadedBytes;
        public final long totalBytes;
        public final int percent; // 0..100 (99 while verifying/unpacking)
        public final String errorCode; // null unless ERROR/CANCELLED
        public final long installedBytes; // -1 until known

        PackStatus(PackState state, long downloadedBytes, long totalBytes,
                   int percent, String errorCode, long installedBytes) {
            this.state = state;
            this.downloadedBytes = downloadedBytes;
            this.totalBytes = totalBytes;
            this.percent = percent;
            this.errorCode = errorCode;
            this.installedBytes = installedBytes;
        }
    }

    /** Live status observer; survives leaving/returning to Settings. */
    public interface PackObserver {
        void onPackStatus(Voice voice, PackStatus status);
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
    private final ExecutorService synthExecutor = Executors.newSingleThreadExecutor();
    // Synthesised-audio cache: repeat Listen taps start instantly.
    private final LinkedHashMap<String, float[]> audioCache =
            new LinkedHashMap<String, float[]>(64, 0.75f, true) {
                @Override protected boolean removeEldestEntry(Map.Entry<String, float[]> e) {
                    return size() > 48;
                }
            };
    private volatile int cachedSampleRate = 22050;
    private final ExecutorService downloadExecutor = Executors.newSingleThreadExecutor();

    private OfflineTts tts;
    private String ttsPackId;

    private volatile int speechGeneration = 0;
    private volatile float liveSpeed = 1.0f;
    /** Change speed live: applies from the next sentence onward. */
    public void setLiveSpeed(float speed) { liveSpeed = clampSpeed(speed); }
    private volatile boolean speaking = false;
    private volatile boolean paused = false;
    private volatile AudioTrack currentTrack;

    private volatile String downloadingPackId;
    private volatile boolean downloadCancelled = false;
    private volatile boolean downloadPaused = false;

    // Per-pack download-manager state. The engine is a process-wide
    // singleton, so a download keeps running when the user leaves the
    // Settings screen; observers re-attach and read the live status.
    private static final class PackJob {
        volatile PackState state = PackState.NOT_DOWNLOADED;
        int generation = 0;
        boolean measuringSize = false;
        long downloaded = 0;
        String errorCode = null;
        long installedBytes = -1;
        final List<ProgressCallback> callbacks = new ArrayList<>();
    }

    private final Map<String, PackJob> jobs = new HashMap<>();
    private final List<PackObserver> observers = new ArrayList<>();

    private PackJob job(String packId) {
        synchronized (jobs) {
            PackJob j = jobs.get(packId);
            if (j == null) {
                j = new PackJob();
                jobs.put(packId, j);
            }
            return j;
        }
    }

    public void addPackObserver(PackObserver observer) {
        if (observer == null) return;
        synchronized (observers) {
            if (!observers.contains(observer)) observers.add(observer);
        }
    }

    public void removePackObserver(PackObserver observer) {
        synchronized (observers) {
            observers.remove(observer);
        }
    }

    private PackStatus statusOf(Voice voice) {
        Pack pack = packFor(voice);
        PackJob j = job(pack.id);
        PackState state;
        long downloaded;
        String error;
        long installed;
        synchronized (j) {
            state = j.state;
            downloaded = j.downloaded;
            error = j.errorCode;
            installed = j.installedBytes;
        }
        if (isPackDownloaded(voice)
                && state != PackState.DOWNLOADING
                && state != PackState.QUEUED
                && state != PackState.PAUSED
                && state != PackState.VERIFYING
                && state != PackState.UNPACKING) {
            state = PackState.INSTALLED;
            downloaded = pack.sizeBytes;
            if (installed < 0) installed = readInstalledSize(voice);
        } else if (state == PackState.NOT_DOWNLOADED
                || state == PackState.ERROR
                || state == PackState.CANCELLED) {
            downloaded = partialBytes(voice);
        }
        int percent = state == PackState.INSTALLED ? 100
                : (int) Math.min(99, downloaded * 100 / Math.max(1, pack.sizeBytes));
        return new PackStatus(state, downloaded, pack.sizeBytes,
                percent, error, installed);
    }

    public PackStatus getPackStatus(Voice voice) {
        return statusOf(voice);
    }

    private void notifyStatus(Voice voice) {
        final PackStatus status = statusOf(voice);
        final List<PackObserver> copy;
        synchronized (observers) {
            copy = new ArrayList<>(observers);
        }
        if (copy.isEmpty()) return;
        mainHandler.post(() -> {
            for (PackObserver o : copy) {
                try { o.onPackStatus(voice, status); } catch (Exception ignored) { }
            }
        });
    }

    private void setState(Voice voice, PackState state, String errorCode) {
        PackJob j = job(voice.packId);
        synchronized (j) {
            j.state = state;
            j.errorCode = errorCode;
        }
        notifyStatus(voice);
    }

    /** Bytes of the kept partial download (resume point), 0 if none. */
    public long partialBytes(Voice voice) {
        File part = new File(new File(appContext.getFilesDir(), "voice-packs"),
                packFor(voice).fileName + ".part");
        return part.isFile() ? part.length() : 0;
    }

    private long readInstalledSize(Voice voice) {
        PackJob j = job(voice.packId);
        synchronized (j) {
            if (j.installedBytes >= 0) return j.installedBytes;
        }
        try {
            File marker = new File(packDir(voice.packId), ".complete");
            byte[] raw = new byte[(int) Math.min(512, marker.length())];
            try (InputStream in = new FileInputStream(marker)) {
                int n = in.read(raw);
                if (n > 0) {
                    String[] lines = new String(raw, 0, n, "UTF-8").split("\n");
                    if (lines.length > 1) {
                        long size = Long.parseLong(lines[1].trim());
                        synchronized (j) { j.installedBytes = size; }
                        return size;
                    }
                }
            }
        } catch (Exception ignored) { }
        // Older installs have no recorded size: measure once in the
        // background (never on the UI thread) and then notify.
        synchronized (j) {
            if (j.measuringSize) return -1;
            j.measuringSize = true;
        }
        new Thread(() -> {
            long size = dirSize(packDir(voice.packId));
            synchronized (j) {
                j.installedBytes = size;
                j.measuringSize = false;
            }
            notifyStatus(voice);
        }, "voice-pack-size").start();
        return -1;
    }

    private static long dirSize(File file) {
        if (file == null || !file.exists()) return 0;
        if (file.isFile()) return file.length();
        long total = 0;
        File[] children = file.listFiles();
        if (children != null) for (File c : children) total += dirSize(c);
        return total;
    }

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

    /**
     * Async download with pause / cancel / resume. Safe to call when
     * already downloaded (immediate onComplete), while queued or
     * downloading (attaches the callback), or while paused (resumes).
     * A kept ".part" file resumes with an HTTP Range request, so a
     * retry after an error or cancel continues where it stopped.
     * Downloads run one at a time; extra packs wait as QUEUED.
     */
    public void downloadPack(final Voice voice, final ProgressCallback callback) {
        final Pack pack = packFor(voice);
        if (isPackDownloaded(voice)) {
            setState(voice, PackState.INSTALLED, null);
            postProgressComplete(voice, callback);
            return;
        }
        PackJob j = job(pack.id);
        synchronized (j) {
            if (callback != null) j.callbacks.add(callback);
            if (j.state == PackState.DOWNLOADING
                    || j.state == PackState.QUEUED
                    || j.state == PackState.VERIFYING
                    || j.state == PackState.UNPACKING) {
                return; // already running; callback attached
            }
            if (j.state == PackState.PAUSED
                    && pack.id.equals(downloadingPackId)) {
                downloadPaused = false;
                j.state = PackState.DOWNLOADING;
                notifyStatus(voice);
                return;
            }
            j.state = PackState.QUEUED;
            j.errorCode = null;
            j.downloaded = partialBytes(voice);
        }
        final int generation;
        synchronized (j) { generation = ++j.generation; }
        notifyStatus(voice);
        downloadExecutor.execute(() -> {
            synchronized (j) {
                // Cancelled while queued (or superseded by a retry):
                // this queued task must not start.
                if (j.generation != generation
                        || j.state == PackState.CANCELLED) return;
            }
            runDownload(voice, pack);
        });
    }

    private void runDownload(final Voice voice, final Pack pack) {
        PackJob j = job(pack.id);
        downloadingPackId = pack.id;
        downloadCancelled = false;
        downloadPaused = false;
        File baseDir = new File(appContext.getFilesDir(), "voice-packs");
        //noinspection ResultOfMethodCallIgnored
        baseDir.mkdirs();
        File zipFile = new File(baseDir, pack.fileName + ".part");
        File tmpDir = new File(baseDir, pack.id + ".tmp");
        try {
            long existing = zipFile.isFile() ? zipFile.length() : 0;
            if (existing > pack.sizeBytes) {
                //noinspection ResultOfMethodCallIgnored
                zipFile.delete();
                existing = 0;
            }
            long usable = baseDir.getUsableSpace();
            long need = (pack.sizeBytes - existing) + pack.sizeBytes;
            if (usable > 0 && usable < need) {
                throw new DownloadException("storage");
            }
            setState(voice, PackState.DOWNLOADING, null);
            if (existing < pack.sizeBytes) {
                downloadFile(pack, zipFile, voice);
            }
            if (downloadCancelled) throw new DownloadException("cancelled");
            setState(voice, PackState.VERIFYING, null);
            String actual = sha256(zipFile);
            if (!pack.sha256.equalsIgnoreCase(actual)) {
                //noinspection ResultOfMethodCallIgnored
                zipFile.delete();
                throw new DownloadException("sha256_mismatch");
            }
            if (downloadCancelled) throw new DownloadException("cancelled");
            setState(voice, PackState.UNPACKING, null);
            deleteRecursively(tmpDir);
            //noinspection ResultOfMethodCallIgnored
            tmpDir.mkdirs();
            unzip(zipFile, tmpDir);
            if (!new File(tmpDir, "model.onnx").isFile()
                    || !new File(tmpDir, "tokens.txt").isFile()
                    || !new File(tmpDir, "espeak-ng-data").isDirectory()) {
                throw new DownloadException("unzip");
            }
            long installedSize = dirSize(tmpDir);
            writeText(new File(tmpDir, ".complete"),
                    pack.sha256 + "\n" + installedSize);
            File dest = packDir(pack.id);
            deleteRecursively(dest);
            if (!tmpDir.renameTo(dest)) throw new DownloadException("io");
            //noinspection ResultOfMethodCallIgnored
            zipFile.delete();
            synchronized (j) {
                j.downloaded = pack.sizeBytes;
                j.installedBytes = installedSize;
            }
            setState(voice, PackState.INSTALLED, null);
            finishCallbacks(voice, null);
        } catch (DownloadException e) {
            deleteRecursively(tmpDir);
            // The .part file is kept (except a corrupt sha256 one,
            // deleted above) so Retry/Resume continues from there.
            synchronized (j) { j.downloaded = partialBytes(voice); }
            setState(voice, "cancelled".equals(e.code)
                    ? PackState.CANCELLED : PackState.ERROR, e.code);
            finishCallbacks(voice, e.code);
        } catch (Exception e) {
            deleteRecursively(tmpDir);
            synchronized (j) { j.downloaded = partialBytes(voice); }
            setState(voice, PackState.ERROR, "io");
            finishCallbacks(voice, "io");
        } finally {
            downloadingPackId = null;
            downloadPaused = false;
        }
    }

    private void finishCallbacks(Voice voice, String errorCode) {
        PackJob j = job(voice.packId);
        List<ProgressCallback> copy;
        synchronized (j) {
            copy = new ArrayList<>(j.callbacks);
            j.callbacks.clear();
        }
        for (ProgressCallback cb : copy) {
            if (errorCode == null) postProgressComplete(voice, cb);
            else postProgressError(voice, cb, errorCode);
        }
    }

    /** Pauses the running download of this pack (keeps the connection). */
    public void pauseDownload(Voice voice) {
        if (voice.packId.equals(downloadingPackId)
                && job(voice.packId).state == PackState.DOWNLOADING) {
            downloadPaused = true;
            setState(voice, PackState.PAUSED, null);
        }
    }

    public boolean isPausedDownload(Voice voice) {
        return voice.packId.equals(downloadingPackId) && downloadPaused;
    }

    public void cancelDownload(Voice voice) {
        PackJob j = job(voice.packId);
        synchronized (j) {
            if (j.state == PackState.QUEUED) {
                j.generation++;
                j.state = PackState.CANCELLED;
                j.errorCode = "cancelled";
                notifyStatus(voice);
                finishCallbacks(voice, "cancelled");
                return;
            }
        }
        if (voice.packId.equals(downloadingPackId)) {
            downloadCancelled = true;
            downloadPaused = false; // wake the pause loop to cancel
        }
    }

    /**
     * Deletes the installed pack and any partial download for this
     * voice (Bangla male/female share one pack).
     */
    public boolean deletePack(Voice voice) {
        PackState state = job(voice.packId).state;
        if (state == PackState.DOWNLOADING || state == PackState.QUEUED
                || state == PackState.PAUSED || state == PackState.VERIFYING
                || state == PackState.UNPACKING) {
            return false;
        }
        stop();
        synchronized (this) {
            if (voice.packId.equals(ttsPackId)) releaseTtsLocked();
        }
        File dir = packDir(voice.packId);
        deleteRecursively(dir);
        File part = new File(new File(appContext.getFilesDir(), "voice-packs"),
                packFor(voice).fileName + ".part");
        //noinspection ResultOfMethodCallIgnored
        part.delete();
        PackJob j = job(voice.packId);
        synchronized (j) {
            j.downloaded = 0;
            j.installedBytes = -1;
            j.errorCode = null;
        }
        setState(voice, PackState.NOT_DOWNLOADED, null);
        return !dir.exists() && !part.exists();
    }

    private static final class DownloadException extends Exception {
        final String code;
        DownloadException(String code) { super(code); this.code = code; }
    }

    private void downloadFile(Pack pack, File dest, Voice voice) throws Exception {
        long existing = dest.isFile() ? dest.length() : 0;
        HttpURLConnection conn = (HttpURLConnection)
                new URL(RELEASE_BASE + pack.fileName).openConnection();
        conn.setConnectTimeout(20000);
        conn.setReadTimeout(30000);
        conn.setInstanceFollowRedirects(true);
        if (existing > 0) {
            conn.setRequestProperty("Range", "bytes=" + existing + "-");
        }
        int code = conn.getResponseCode();
        boolean append = false;
        if (code == 206 && existing > 0) {
            append = true; // server honoured the resume point
        } else if (code >= 200 && code < 300) {
            existing = 0; // server sent the whole file: start over
        } else {
            conn.disconnect();
            throw new DownloadException("http_" + code);
        }
        PackJob j = job(pack.id);
        long done = existing;
        int lastPercent = -1;
        long lastNotify = 0;
        try (InputStream in = new BufferedInputStream(conn.getInputStream());
             OutputStream out = new BufferedOutputStream(
                     new FileOutputStream(dest, append))) {
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) != -1) {
                if (downloadCancelled) throw new DownloadException("cancelled");
                while (downloadPaused && !downloadCancelled) {
                    sleepQuietly(150);
                }
                if (downloadCancelled) throw new DownloadException("cancelled");
                out.write(buf, 0, n);
                done += n;
                synchronized (j) { j.downloaded = done; }
                int percent = (int) Math.min(99,
                        done * 100 / Math.max(1, pack.sizeBytes));
                long now = System.currentTimeMillis();
                if (percent != lastPercent || now - lastNotify >= 400) {
                    lastPercent = percent;
                    lastNotify = now;
                    notifyStatus(voice);
                    List<ProgressCallback> copy;
                    synchronized (j) { copy = new ArrayList<>(j.callbacks); }
                    final long d = done;
                    final int p = percent;
                    for (ProgressCallback cb : copy) {
                        mainHandler.post(() -> cb.onProgress(
                                voice, d, pack.sizeBytes, p));
                    }
                }
            }
            out.flush();
        } catch (DownloadException e) {
            throw e;
        } catch (IOException e) {
            throw new DownloadException("network");
        } finally {
            conn.disconnect();
        }
        if (done < pack.sizeBytes) {
            // Connection dropped early: keep .part for resume.
            throw new DownloadException("network");
        }
        synchronized (j) { j.downloaded = done; }
        notifyStatus(voice);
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
        for (String sentence : splitSentences(cleanText(text == null ? "" : text))) {
            chunks.add(new Chunk(sentence, 250));
        }
        liveSpeed = clampSpeed(speed);
        enqueue(chunks, voice, liveSpeed, listener);
    }

    /** One spoken segment with a natural pause after it. */
    public static final class Segment {
        public final String text;
        public final int pauseAfterMs;
        public Segment(String text, int pauseAfterMs) {
            this.text = text; this.pauseAfterMs = pauseAfterMs;
        }
    }

    /** Speak pre-segmented text, preserving each segment's pause. */
    public void speakSegments(List<Segment> segments, Voice voice, float speed,
                              Listener listener) {
        List<Chunk> chunks = new ArrayList<>();
        if (segments != null) {
            for (Segment seg : segments) {
                if (seg == null || seg.text == null) continue;
                List<String> parts = splitSentences(cleanText(seg.text));
                for (int i = 0; i < parts.size(); i++) {
                    chunks.add(new Chunk(parts.get(i),
                            i == parts.size() - 1 ? seg.pauseAfterMs : 260));
                }
            }
        }
        liveSpeed = clampSpeed(speed);
        enqueue(chunks, voice, liveSpeed, listener);
    }

    /** Pre-load the model in the background so the first Listen is fast. */
    public void warmUp(final Voice voice) {
        if (voice == null || !isPackDownloaded(voice)) return;
        synthExecutor.execute(() -> {
            try { ttsFor(voice); } catch (Exception ignored) { }
        });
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
        liveSpeed = clampSpeed(speed);
        enqueue(chunks, voice, liveSpeed, listener);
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
        speaking = true;
        if (listener != null) mainHandler.post(listener::onStart);
        speechExecutor.execute(() -> runSpeech(chunks, voice, speed, listener, generation));
    }

    private static final class SynthResult {
        final int index; final float[] samples; final int sampleRate;
        SynthResult(int i, float[] s, int r) { index = i; samples = s; sampleRate = r; }
    }

    private void runSpeech(List<Chunk> chunks, Voice voice, float speed,
                           Listener listener, int generation) {
        if (generation != speechGeneration) { speaking = false; return; }
        if (chunks.isEmpty()) {
            speaking = false;
            postError(listener, "empty_text");
            return;
        }
        if (!isPackDownloaded(voice)) {
            speaking = false;
            postError(listener, "pack_not_downloaded:" + voice.packId);
            return;
        }
        speaking = true;
        AudioManager am = (AudioManager) appContext
                .getSystemService(Context.AUDIO_SERVICE);
        AudioFocusRequest focusReq = null;
        try {
            if (am != null) {
                focusReq = new AudioFocusRequest.Builder(
                        AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                        .setAudioAttributes(new AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                .build())
                        .setOnAudioFocusChangeListener(change -> {
                            if (change <= 0) pause();
                        })
                        .build();
                am.requestAudioFocus(focusReq);
            }
        } catch (Exception ignored) { }
        AudioTrack track = null;
        long framesWritten = 0;
        boolean anyAudio = false;
        // Pipeline: synthesis of the next chunk runs while the current
        // chunk plays, so there is no silent gap between sentences.
        BlockingQueue<SynthResult> queue = new ArrayBlockingQueue<>(2);
        synthExecutor.execute(() -> {
            try {
                OfflineTts engine = null;
                for (int i = 0; i < chunks.size(); i++) {
                    if (generation != speechGeneration) break;
                    String text = chunks.get(i).text;
                    float spd = liveSpeed;
                    String key = voice.name() + "|" + spd + "|" + text;
                    float[] samples;
                    int rate;
                    synchronized (audioCache) { samples = audioCache.get(key); }
                    if (samples != null) {
                        rate = cachedSampleRate;
                    } else {
                        if (engine == null) engine = ttsFor(voice);
                        GeneratedAudio audio = engine.generate(text, voice.speakerId, spd);
                        samples = audio.getSamples();
                        rate = audio.getSampleRate();
                        if (samples != null && samples.length > 0 && rate > 0) {
                            cachedSampleRate = rate;
                            synchronized (audioCache) { audioCache.put(key, samples); }
                        }
                    }
                    queue.put(new SynthResult(i,
                            samples == null ? new float[0] : samples, rate));
                }
            } catch (Exception ignored) {
            } finally {
                try { queue.put(new SynthResult(-1, new float[0], 0)); }
                catch (InterruptedException ignored) { }
            }
        });
        try {
            while (true) {
                if (generation != speechGeneration) {
                    postStopped(listener);
                    return;
                }
                SynthResult r = queue.take();
                if (r.index < 0) break;
                Chunk chunk = chunks.get(r.index);
                if (listener != null) {
                    final int idx = r.index;
                    mainHandler.post(() -> listener.onChunk(idx, chunks.size(), chunk.text));
                }
                if (r.samples.length == 0 || r.sampleRate <= 0) continue;
                anyAudio = true;
                if (track == null) {
                    track = createTrack(r.sampleRate);
                    currentTrack = track;
                    if (!paused) track.play();
                }
                framesWritten = writePcm(track, r.samples, generation, framesWritten);
                if (generation != speechGeneration) {
                    postStopped(listener);
                    return;
                }
                sleepInterruptibly(chunk.pauseAfterMs, generation);
            }
            if (generation == speechGeneration) {
                if (anyAudio) {
                    if (listener != null) mainHandler.post(listener::onComplete);
                } else {
                    postError(listener, "synthesis");
                }
            }
        } catch (Exception e) {
            if (generation == speechGeneration) postError(listener, "synthesis");
        } finally {
            if (generation == speechGeneration) speaking = false;
            paused = false;
            try {
                if (am != null && focusReq != null) am.abandonAudioFocusRequest(focusReq);
            } catch (Exception ignored) { }
            if (track != null) {
                try { track.stop(); } catch (Exception ignored) { }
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
            // Keep option labels ("ক. ঢাকা" / "A. Dhaka") with their text.
            if (c == '.' && cur.length() <= 3) ender = false;
            if ((ender && cur.length() > 1) || cur.length() >= 140) {
                String s = cur.toString().trim();
                if (!s.isEmpty()) out.add(s);
                cur.setLength(0);
            }
        }
        String s = cur.toString().trim();
        if (!s.isEmpty()) out.add(s);
        return out;
    }

    /** Strip emoji/symbols/URLs that make synthesis return silence. */
    static String cleanText(String text) {
        if (text == null) return "";
        String t = text.replaceAll("https?://\\S+", " ");
        StringBuilder sb = new StringBuilder(t.length());
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if (Character.isHighSurrogate(c) || Character.isLowSurrogate(c)) continue;
            int type = Character.getType(c);
            if (type == Character.OTHER_SYMBOL || type == Character.MODIFIER_SYMBOL
                    || type == Character.CONTROL || type == Character.FORMAT) continue;
            if ("#*_~^|\\<>{}[]".indexOf(c) >= 0) { sb.append(' '); continue; }
            if (c == '/' || c == '\u00b7' || c == '•') { sb.append(' '); continue; }
            sb.append(c);
        }
        return sb.toString().replaceAll("\\s+", " ").trim();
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
