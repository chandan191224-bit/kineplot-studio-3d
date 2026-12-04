package com.kineplot.studio.engine;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.graphics.Canvas;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMuxer;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.view.Surface;

import com.kineplot.studio.model.ProjectModel;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 100% Native Android Hardware H.264 + AAC Audio Exporter (v5.2):
 * - Deterministic exact constant-frame-rate PTS (writtenFrames * frameDurUs)
 * - Zero-copy MediaCodec Surface + lockHardwareCanvas() + MediaMuxer direct-to-disk
 * - Native zero-CPU AAC/M4A audio track muxing when an audio/voiceover clip is present!
 */
public class NativeVideoExporter {

    public interface Callback {
        void onProgress(int pct, String status);
        void onComplete(Uri savedUri, String filename, long fileBytes);
        void onError(String message);
    }

    private final AtomicBoolean cancelled = new AtomicBoolean(false);

    public void cancel() { cancelled.set(true); }

    public void exportAsync(Context ctx, ProjectModel.Project project, int resHeight, int fps,
                            int bitrate, String thermalMode, Callback cb) {
        cancelled.set(false);
        new Thread(() -> runExport(ctx.getApplicationContext(), project, resHeight, fps, bitrate, thermalMode, cb),
                "KinePlot-NativeExporter").start();
    }

    private void runExport(Context ctx, ProjectModel.Project project, int resHeight, int fps,
                           int bitrate, String thermalMode, Callback cb) {
        int[] dims = project.getExportDimensions(resHeight);
        int width = dims[0];
        int height = dims[1];
        int totalFrames = Math.max(1, Math.round(project.durationSec * fps));
        long frameDurUs = 1_000_000L / Math.max(1, fps);
        long maxDurUs = (long) (project.durationSec * 1_000_000L);

        String safeTitle = project.title.replaceAll("[^A-Za-z0-9._-]", "_");
        String outName = safeTitle + "-" + width + "x" + height + "-" + fps + "fps.mp4";
        File tempFile = new File(ctx.getCacheDir(), "kp_native_" + System.currentTimeMillis() + ".mp4");

        MediaCodec encoder = null;
        Surface inputSurface = null;
        MediaMuxer muxer = null;
        MediaExtractor audioExtractor = null;
        int audioMuxTrack = -1;
        long audioOffsetUs = 0L;

        BoardRenderer renderer = new BoardRenderer(ctx);
        boolean muxerStarted = false;
        int videoTrackIndex = -1;
        int writtenFrames = 0;

        try {
            cb.onProgress(0, "Starting Native HW H.264 (" + width + "×" + height + " @ " + fps + "fps)...");

            MediaFormat format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height);
            format.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface);
            format.setInteger(MediaFormat.KEY_BIT_RATE, bitrate);
            format.setInteger(MediaFormat.KEY_FRAME_RATE, fps);
            format.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2);

            encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC);
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
            inputSurface = encoder.createInputSurface();
            encoder.start();

            muxer = new MediaMuxer(tempFile.getAbsolutePath(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);

            // Optional native AAC/M4A audio track passthrough (zero CPU re-encode overhead!)
            MediaFormat audioFmt = null;
            for (ProjectModel.AudioClip ac : project.audioClips) {
                if (!ac.muted && ac.uri != null && !ac.uri.isEmpty()) {
                    try {
                        MediaExtractor ex = new MediaExtractor();
                        ex.setDataSource(ctx, Uri.parse(ac.uri), null);
                        for (int ti = 0; ti < ex.getTrackCount(); ti++) {
                            MediaFormat tf = ex.getTrackFormat(ti);
                            String m = tf.getString(MediaFormat.KEY_MIME);
                            if (m != null && (m.equals("audio/mp4a-latm") || m.startsWith("audio/mp4"))) {
                                ex.selectTrack(ti);
                                audioExtractor = ex;
                                audioFmt = tf;
                                audioOffsetUs = Math.max(0L, (long) (ac.startSec * 1_000_000L));
                                break;
                            }
                        }
                        if (audioExtractor == null) ex.release();
                    } catch (Exception ignored) {}
                    if (audioExtractor != null) break;
                }
            }

            MediaCodec.BufferInfo bufferInfo = new MediaCodec.BufferInfo();
            long startWall = System.currentTimeMillis();
            int baseSleepMs = "cool".equals(thermalMode) ? 8 : 0;

            for (int i = 0; i < totalFrames; i++) {
                if (cancelled.get()) {
                    cb.onError("Export cancelled.");
                    return;
                }

                long f0 = System.currentTimeMillis();
                float t = Math.min(project.durationSec, i / (float) fps);
                ProjectModel.CameraState cam = project.evaluateCamera(t);

                Canvas c = inputSurface.lockHardwareCanvas();
                try {
                    renderer.renderFrame(c, width, height, project, cam, t, null, false, true);
                } finally {
                    inputSurface.unlockCanvasAndPost(c);
                }

                int[] st = drainEncoder(encoder, muxer, bufferInfo, false, muxerStarted, videoTrackIndex, writtenFrames, frameDurUs, audioFmt);
                muxerStarted = st[0] == 1;
                videoTrackIndex = st[1];
                writtenFrames = st[2];
                if (st[3] >= 0) audioMuxTrack = st[3];

                if (i % 5 == 0 || i == totalFrames - 1) {
                    int pct = Math.min(97, Math.round(((i + 1) * 100f) / totalFrames));
                    float elapsed = Math.max(0.1f, (System.currentTimeMillis() - startWall) / 1000f);
                    float speedX = ((i + 1) / elapsed) / fps;
                    cb.onProgress(pct, String.format("⚡ Native HW H.264 • %d%% • %.1f× (%d/%d)", pct, speedX, i + 1, totalFrames));
                }

                long fMs = System.currentTimeMillis() - f0;
                if (baseSleepMs > 0) {
                    try { Thread.sleep(baseSleepMs); } catch (InterruptedException ignored) {}
                } else if ("balanced".equals(thermalMode) && fMs > 65) {
                    try { Thread.sleep(4); } catch (InterruptedException ignored) {}
                }
            }

            cb.onProgress(98, "Finalizing MP4 & audio track...");
            encoder.signalEndOfInputStream();
            int[] endSt = drainEncoder(encoder, muxer, bufferInfo, true, muxerStarted, videoTrackIndex, writtenFrames, frameDurUs, audioFmt);
            muxerStarted = endSt[0] == 1;
            if (endSt[3] >= 0) audioMuxTrack = endSt[3];

            // Mux AAC audio samples cleanly before stopping muxer
            if (muxerStarted && audioExtractor != null && audioMuxTrack >= 0) {
                ByteBuffer abuf = ByteBuffer.allocate(256 * 1024);
                MediaCodec.BufferInfo ainfo = new MediaCodec.BufferInfo();
                while (true) {
                    int sz = audioExtractor.readSampleData(abuf, 0);
                    if (sz < 0) break;
                    long pts = audioExtractor.getSampleTime() + audioOffsetUs;
                    if (pts > maxDurUs) break;
                    ainfo.offset = 0;
                    ainfo.size = sz;
                    ainfo.presentationTimeUs = pts;
                    ainfo.flags = (audioExtractor.getSampleFlags() & MediaExtractor.SAMPLE_FLAG_SYNC) != 0
                            ? MediaCodec.BUFFER_FLAG_KEY_FRAME : 0;
                    muxer.writeSampleData(audioMuxTrack, abuf, ainfo);
                    audioExtractor.advance();
                }
            }

            try { encoder.stop(); } catch (Exception ignored) {}
            try { encoder.release(); encoder = null; } catch (Exception ignored) {}
            try { if (inputSurface != null) { inputSurface.release(); inputSurface = null; } } catch (Exception ignored) {}
            if (muxerStarted) {
                try { muxer.stop(); } catch (Exception ignored) {}
            }
            try { muxer.release(); muxer = null; } catch (Exception ignored) {}

            long finalBytes = tempFile.length();
            Uri savedUri = publishToDownloads(ctx, tempFile, outName);
            tempFile.delete();

            if (savedUri != null) {
                cb.onProgress(100, String.format("✅ Saved MP4 (%.1f MB) • Downloads/KinePlot/%s", finalBytes / (1024f * 1024f), outName));
                cb.onComplete(savedUri, outName, finalBytes);
            } else {
                cb.onError("Could not save MP4 to Downloads/KinePlot.");
            }
        } catch (Exception e) {
            cb.onError("Native export error: " + e.getMessage());
        } finally {
            renderer.releaseMediaCaches();
            if (audioExtractor != null) { try { audioExtractor.release(); } catch (Exception ignored) {} }
            if (encoder != null) { try { encoder.stop(); } catch (Exception ignored) {} try { encoder.release(); } catch (Exception ignored) {} }
            if (inputSurface != null) { try { inputSurface.release(); } catch (Exception ignored) {} }
            if (muxer != null) { try { muxer.release(); } catch (Exception ignored) {} }
            if (tempFile.exists()) tempFile.delete();
        }
    }

    private int[] drainEncoder(MediaCodec encoder, MediaMuxer muxer, MediaCodec.BufferInfo info,
                               boolean endOfStream, boolean muxerStarted, int trackIndex,
                               int writtenFrames, long frameDurUs, MediaFormat audioFmt) {
        final long timeoutUs = endOfStream ? 15_000L : 0L;
        int eosSpins = 0;
        int audioTrack = -1;
        while (true) {
            int outIdx = encoder.dequeueOutputBuffer(info, timeoutUs);
            if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER) {
                if (!endOfStream || ++eosSpins > 120) break;
            } else if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                if (!muxerStarted) {
                    MediaFormat newFmt = encoder.getOutputFormat();
                    trackIndex = muxer.addTrack(newFmt);
                    if (audioFmt != null) {
                        try { audioTrack = muxer.addTrack(audioFmt); } catch (Exception ignored) { audioTrack = -1; }
                    }
                    muxer.start();
                    muxerStarted = true;
                }
            } else if (outIdx >= 0) {
                ByteBuffer buf = encoder.getOutputBuffer(outIdx);
                if (buf != null && (info.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && info.size > 0 && muxerStarted) {
                    buf.position(info.offset);
                    buf.limit(info.offset + info.size);
                    info.presentationTimeUs = writtenFrames * frameDurUs;
                    muxer.writeSampleData(trackIndex, buf, info);
                    writtenFrames++;
                }
                encoder.releaseOutputBuffer(outIdx, false);
                if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break;
            }
        }
        return new int[]{muxerStarted ? 1 : 0, trackIndex, writtenFrames, audioTrack};
    }

    private Uri publishToDownloads(Context ctx, File srcFile, String filename) {
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues cv = new ContentValues();
                cv.put(MediaStore.MediaColumns.DISPLAY_NAME, filename);
                cv.put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4");
                cv.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/KinePlot");
                cv.put(MediaStore.MediaColumns.IS_PENDING, 1);
                ContentResolver cr = ctx.getContentResolver();
                Uri uri = cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                if (uri == null) return null;
                try (InputStream in = new BufferedInputStream(new FileInputStream(srcFile), 65536);
                     OutputStream out = cr.openOutputStream(uri)) {
                    if (out == null) { cr.delete(uri, null, null); return null; }
                    byte[] buf = new byte[65536];
                    int n;
                    while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
                    out.flush();
                }
                ContentValues done = new ContentValues();
                done.put(MediaStore.MediaColumns.IS_PENDING, 0);
                cr.update(uri, done, null, null);
                return uri;
            } else {
                File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "KinePlot");
                if (!dir.exists()) dir.mkdirs();
                File dst = new File(dir, filename);
                try (InputStream in = new BufferedInputStream(new FileInputStream(srcFile), 65536);
                     OutputStream out = new FileOutputStream(dst)) {
                    byte[] buf = new byte[65536];
                    int n;
                    while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
                    out.flush();
                }
                return Uri.fromFile(dst);
            }
        } catch (Exception e) {
            return null;
        }
    }
}
