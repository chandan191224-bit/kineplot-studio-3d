package com.kineplot.studio.engine;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.graphics.Bitmap;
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
        exportAsync(ctx, project, resHeight, fps, bitrate, thermalMode, 0f, project.durationSec, true, project.is3D, cb);
    }

    public void exportAsync(Context ctx, ProjectModel.Project project, int resHeight, int fps,
                            int bitrate, String thermalMode, float rangeStartSec, float rangeEndSec,
                            boolean includeAudio, boolean render3D, Callback cb) {
        cancelled.set(false);
        new Thread(() -> runExport(ctx.getApplicationContext(), project, resHeight, fps, bitrate, thermalMode,
                rangeStartSec, rangeEndSec, includeAudio, render3D, cb),
                "KinePlot-NativeExporter").start();
    }

    /** 1-tap full-resolution PNG frame snapshot export (parity with web app #exportPngBtn!) */
    public void exportPngAsync(Context ctx, ProjectModel.Project project, float timeSec, int resHeight, Callback cb) {
        new Thread(() -> {
            BoardRenderer renderer = new BoardRenderer(ctx.getApplicationContext());
            try {
                int[] dims = project.getExportDimensions(resHeight);
                int w = dims[0], h = dims[1];
                cb.onProgress(20, "Rendering " + w + "×" + h + " PNG snapshot...");
                Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                Canvas c = new Canvas(bmp);
                ProjectModel.CameraState cam = project.evaluateCamera(timeSec);
                renderer.renderFrame(c, w, h, project, cam, timeSec, null, false, true);
                String safeTitle = project.title.replaceAll("[^A-Za-z0-9._-]", "_");
                String outName = safeTitle + "-" + w + "x" + h + ".png";
                File tmp = new File(ctx.getCacheDir(), "kp_png_" + System.currentTimeMillis() + ".png");
                try (FileOutputStream fos = new FileOutputStream(tmp)) {
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, fos);
                }
                bmp.recycle();
                long sz = tmp.length();
                Uri uri = publishToDownloads(ctx.getApplicationContext(), tmp, outName, "image/png");
                tmp.delete();
                if (uri != null) {
                    cb.onProgress(100, "Saved PNG (" + Math.max(1, sz / 1024) + " KB) • Downloads/KinePlot/" + outName);
                    cb.onComplete(uri, outName, sz);
                } else cb.onError("Could not save PNG snapshot.");
            } catch (Exception e) {
                cb.onError("PNG export error: " + e.getMessage());
            } finally {
                renderer.releaseMediaCaches();
            }
        }, "KinePlot-PngExporter").start();
    }

    private void runExport(Context ctx, ProjectModel.Project srcProject, int resHeight, int fps,
                           int bitrate, String thermalMode, float rangeStartSec, float rangeEndSec,
                           boolean includeAudio, boolean render3D, Callback cb) {
        ProjectModel.Project project;
        try {
            project = ProjectModel.Project.fromJson(srcProject.toJson());
        } catch (Exception e) {
            project = srcProject;
        }
        project.is3D = render3D;

        int[] dims = project.getExportDimensions(resHeight);
        int width = dims[0];
        int height = dims[1];
        float projDur = Math.max(0.25f, project.durationSec);
        float startS = Math.max(0f, Math.min(projDur - 0.2f, rangeStartSec));
        float endS = Math.max(startS + 0.2f, Math.min(projDur, rangeEndSec));
        float spanS = endS - startS;
        int totalFrames = Math.max(1, Math.round(spanS * fps));
        long frameDurUs = 1_000_000L / Math.max(1, fps);
        long maxDurUs = (long) (spanS * 1_000_000L);

        String safeTitle = project.title.replaceAll("[^A-Za-z0-9._-]", "_");
        String outName = safeTitle + "-" + width + "x" + height + "-" + fps + "fps.mp4";
        File tempFile = new File(ctx.getCacheDir(), "kp_native_" + System.currentTimeMillis() + ".mp4");

        MediaCodec encoder = null;
        Surface inputSurface = null;
        MediaMuxer muxer = null;
        MediaExtractor audioExtractor = null;
        int audioMuxTrack = -1;
        long audioOutStartUs = 0L;
        long audioOutEndUs = maxDurUs;
        long audioSeekUs = 0L;
        long audioLoopResetUs = 0L;
        boolean audioLoop = false;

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

            // Optional native AAC/M4A audio track passthrough with exact Section Range, trim, solo, volume & loop!
            MediaFormat audioFmt = null;
            if (includeAudio) {
                boolean anySolo = false;
                for (ProjectModel.AudioClip ac : project.audioClips) {
                    if (ac.solo && !ac.muted && ac.volume > 0.001f) { anySolo = true; break; }
                }
                // Pass 1: prioritize audible VO clips, Pass 2: audible Music clips overlapping [startS, endS]
                for (int pass = 0; pass < 2 && audioExtractor == null; pass++) {
                    for (ProjectModel.AudioClip ac : project.audioClips) {
                        boolean isMus = "music".equals(ac.trackType);
                        if ((pass == 0 && isMus) || (pass == 1 && !isMus)) continue;
                        if (ac.muted || ac.volume <= 0.001f || (anySolo && !ac.solo)) continue;
                        if (ac.uri == null || ac.uri.isEmpty()) continue;
                        if (ac.endSec <= startS + 0.05f || ac.startSec >= endS - 0.05f) continue;
                        MediaExtractor ex = openAacExtractor(ctx, ac.uri);
                        if (ex != null) {
                            audioExtractor = ex;
                            audioFmt = ex.getTrackFormat(findAacTrackIndex(ex));
                            float clipStartOut = Math.max(0f, ac.startSec - startS);
                            float clipEndOut = Math.min(spanS, ac.endSec - startS);
                            float skipIntoClip = Math.max(0f, startS - ac.startSec);
                            float spd = Math.max(0.25f, ac.speed > 0.05f ? ac.speed : 1f);
                            audioLoopResetUs = Math.max(0L, (long) (ac.sourceOffset * 1_000_000L));
                            audioSeekUs = Math.max(0L, (long) ((ac.sourceOffset + skipIntoClip * spd) * 1_000_000L));
                            audioOutStartUs = Math.max(0L, (long) (clipStartOut * 1_000_000L));
                            audioOutEndUs = Math.min(maxDurUs, Math.max(audioOutStartUs, (long) (clipEndOut * 1_000_000L)));
                            audioLoop = ac.loop;
                            break;
                        }
                    }
                }
                // Pass 3: Fallback to unmuted video element AAC audio overlapping [startS, endS]
                if (audioExtractor == null) {
                    for (ProjectModel.BoardElement el : project.elements) {
                        if (!el.visible || !(el.mediaIsVideo || "video".equals(el.type))) continue;
                        if (el.videoMuted || el.videoVolume <= 0.001f) continue;
                        if (el.mediaUri == null || el.mediaUri.isEmpty()) continue;
                        if (el.endSec <= startS + 0.05f || el.startSec >= endS - 0.05f) continue;
                        MediaExtractor ex = openAacExtractor(ctx, el.mediaUri);
                        if (ex != null) {
                            audioExtractor = ex;
                            audioFmt = ex.getTrackFormat(findAacTrackIndex(ex));
                            float clipStartOut = Math.max(0f, el.startSec - startS);
                            float clipEndOut = Math.min(spanS, el.endSec - startS);
                            float skipIntoClip = Math.max(0f, startS - el.startSec);
                            audioLoopResetUs = Math.max(0L, (long) (el.mediaTrimStart * 1_000_000L));
                            audioSeekUs = Math.max(0L, (long) ((el.mediaTrimStart + skipIntoClip) * 1_000_000L));
                            audioOutStartUs = Math.max(0L, (long) (clipStartOut * 1_000_000L));
                            audioOutEndUs = Math.min(maxDurUs, Math.max(audioOutStartUs, (long) (clipEndOut * 1_000_000L)));
                            audioLoop = el.videoLoop;
                            break;
                        }
                    }
                }
                if (audioExtractor != null && audioSeekUs > 0L) {
                    audioExtractor.seekTo(audioSeekUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC);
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
                float t = Math.min(endS, startS + i / (float) fps);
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
                    cb.onProgress(pct, String.format(java.util.Locale.US, "Native HW H.264 • %d%% • %.1f× (%d/%d)", pct, speedX, i + 1, totalFrames));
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

            // Mux AAC audio samples cleanly aligned to Section Range [startS..endS] & clip window
            if (muxerStarted && audioExtractor != null && audioMuxTrack >= 0) {
                ByteBuffer abuf = ByteBuffer.allocate(256 * 1024);
                MediaCodec.BufferInfo ainfo = new MediaCodec.BufferInfo();
                long baseSrcUs = -1L;
                long loopOffsetUs = 0L;
                long lastOutPtsUs = -1L;
                int loopGuard = 0;
                while (loopGuard < 64) {
                    int sz = audioExtractor.readSampleData(abuf, 0);
                    if (sz < 0) {
                        if (audioLoop && lastOutPtsUs >= 0L && lastOutPtsUs + 23_000L < audioOutEndUs) {
                            loopOffsetUs = (lastOutPtsUs - audioOutStartUs) + 23_220L;
                            baseSrcUs = -1L;
                            audioExtractor.seekTo(audioLoopResetUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC);
                            loopGuard++;
                            continue;
                        }
                        break;
                    }
                    long sampleUs = audioExtractor.getSampleTime();
                    if (sampleUs < 0L) { audioExtractor.advance(); continue; }
                    if (baseSrcUs < 0L) baseSrcUs = sampleUs;
                    long outPtsUs = audioOutStartUs + loopOffsetUs + Math.max(0L, sampleUs - baseSrcUs);
                    if (outPtsUs > audioOutEndUs) break;
                    if (outPtsUs <= lastOutPtsUs) outPtsUs = lastOutPtsUs + 1_000L;
                    ainfo.offset = 0;
                    ainfo.size = sz;
                    ainfo.presentationTimeUs = outPtsUs;
                    ainfo.flags = (audioExtractor.getSampleFlags() & MediaExtractor.SAMPLE_FLAG_SYNC) != 0
                            ? MediaCodec.BUFFER_FLAG_KEY_FRAME : 0;
                    muxer.writeSampleData(audioMuxTrack, abuf, ainfo);
                    lastOutPtsUs = outPtsUs;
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
            Uri savedUri = publishToDownloads(ctx, tempFile, outName, "video/mp4");
            tempFile.delete();

            if (savedUri != null) {
                cb.onProgress(100, String.format(java.util.Locale.US, "Saved MP4 (%.1f MB) • Downloads/KinePlot/%s", finalBytes / (1024f * 1024f), outName));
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

    private int findAacTrackIndex(MediaExtractor ex) {
        for (int ti = 0; ti < ex.getTrackCount(); ti++) {
            MediaFormat tf = ex.getTrackFormat(ti);
            String m = tf.getString(MediaFormat.KEY_MIME);
            if (m != null && (m.equals("audio/mp4a-latm") || m.startsWith("audio/mp4"))) return ti;
        }
        return -1;
    }

    private MediaExtractor openAacExtractor(Context ctx, String uriStr) {
        MediaExtractor ex = null;
        try {
            ex = new MediaExtractor();
            ex.setDataSource(ctx, Uri.parse(uriStr), null);
            int ti = findAacTrackIndex(ex);
            if (ti >= 0) {
                ex.selectTrack(ti);
                return ex;
            }
            ex.release();
        } catch (Exception ignored) {
            if (ex != null) try { ex.release(); } catch (Exception ignored2) {}
        }
        return null;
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

    private Uri publishToDownloads(Context ctx, File srcFile, String filename, String mimeType) {
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues cv = new ContentValues();
                cv.put(MediaStore.MediaColumns.DISPLAY_NAME, filename);
                cv.put(MediaStore.MediaColumns.MIME_TYPE, mimeType);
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
