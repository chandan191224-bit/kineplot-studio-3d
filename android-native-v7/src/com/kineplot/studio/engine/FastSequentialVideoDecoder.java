package com.kineplot.studio.engine;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.media.Image;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMetadataRetriever;
import android.net.Uri;

import java.nio.ByteBuffer;

/**
 * Fast sequential hardware MediaExtractor + MediaCodec video frame decoder.
 * Decodes forward in order (zero per-frame GOP re-seeking!) and converts YUV_420_888
 * directly into a reused ARGB_8888 Bitmap with automatic MediaMetadataRetriever fallback.
 */
public class FastSequentialVideoDecoder {
    private final Context ctx;
    private final Uri uri;

    private MediaExtractor extractor;
    private MediaCodec decoder;
    private MediaMetadataRetriever fallbackMmr;
    private boolean useFallback = false;
    private boolean inputEos = false;
    private int rotationDeg = 0;
    private long durationUs = 0L;

    private long lastFrameUs = -1_000_000L;
    private Bitmap reusedRawBitmap;
    private Bitmap reusedRotatedBitmap;
    private int[] rgbBuf;

    public FastSequentialVideoDecoder(Context ctx, String uriStr) {
        this.ctx = ctx.getApplicationContext();
        this.uri = Uri.parse(uriStr);
        initCodec();
    }

    private void initCodec() {
        try {
            extractor = new MediaExtractor();
            extractor.setDataSource(ctx, uri, null);
            int vidTrack = -1;
            MediaFormat fmt = null;
            for (int i = 0; i < extractor.getTrackCount(); i++) {
                MediaFormat f = extractor.getTrackFormat(i);
                String mime = f.getString(MediaFormat.KEY_MIME);
                if (mime != null && mime.startsWith("video/")) {
                    vidTrack = i;
                    fmt = f;
                    break;
                }
            }
            if (vidTrack < 0 || fmt == null) {
                enableFallback();
                return;
            }
            extractor.selectTrack(vidTrack);
            if (fmt.containsKey(MediaFormat.KEY_ROTATION)) {
                rotationDeg = fmt.getInteger(MediaFormat.KEY_ROTATION);
            }
            if (fmt.containsKey(MediaFormat.KEY_DURATION)) {
                durationUs = Math.max(0L, fmt.getLong(MediaFormat.KEY_DURATION));
            }
            fmt.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible);
            String mime = fmt.getString(MediaFormat.KEY_MIME);
            decoder = MediaCodec.createDecoderByType(mime);
            decoder.configure(fmt, null, null, 0);
            decoder.start();
            useFallback = false;
        } catch (Exception e) {
            enableFallback();
        }
    }

    private void enableFallback() {
        releaseCodecOnly();
        useFallback = true;
        try {
            fallbackMmr = new MediaMetadataRetriever();
            fallbackMmr.setDataSource(ctx, uri);
            if (durationUs <= 0L) {
                String ds = fallbackMmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
                if (ds != null) durationUs = Math.max(0L, Long.parseLong(ds) * 1000L);
            }
        } catch (Exception ignored) {}
    }

    public float getDurationSec() {
        return durationUs > 0L ? (durationUs / 1_000_000f) : 0f;
    }

    public synchronized Bitmap getFrameAtUs(long targetUs, boolean isExport) {
        if (targetUs < 0) targetUs = 0;
        long tolUs = isExport ? 18_000L : 55_000L;
        if (reusedRotatedBitmap != null && !reusedRotatedBitmap.isRecycled()
                && Math.abs(targetUs - lastFrameUs) < tolUs) {
            return reusedRotatedBitmap;
        }
        if (useFallback) {
            return decodeFallback(targetUs);
        }
        try {
            // If seeking backward or jumping far forward (> 2.5s), seek extractor cleanly
            if (lastFrameUs < 0 || targetUs < lastFrameUs - 40_000L || targetUs > lastFrameUs + 2_500_000L) {
                decoder.flush();
                extractor.seekTo(targetUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC);
                inputEos = false;
            }

            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            int loops = 0;
            while (loops++ < 240) {
                if (!inputEos) {
                    int inIdx = decoder.dequeueInputBuffer(2_000);
                    if (inIdx >= 0) {
                        ByteBuffer inBuf = decoder.getInputBuffer(inIdx);
                        int sampleSize = (inBuf != null) ? extractor.readSampleData(inBuf, 0) : -1;
                        if (sampleSize < 0) {
                            decoder.queueInputBuffer(inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                            inputEos = true;
                        } else {
                            long pts = extractor.getSampleTime();
                            decoder.queueInputBuffer(inIdx, 0, sampleSize, pts, 0);
                            extractor.advance();
                        }
                    }
                }

                int outIdx = decoder.dequeueOutputBuffer(info, 4_000);
                if (outIdx >= 0) {
                    boolean reached = info.presentationTimeUs >= targetUs - 16_000L
                            || (info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0;
                    if (reached) {
                        Image img = decoder.getOutputImage(outIdx);
                        if (img != null) {
                            Bitmap bmp = yuvImageToBitmap(img);
                            img.close();
                            decoder.releaseOutputBuffer(outIdx, false);
                            if (bmp != null) {
                                lastFrameUs = info.presentationTimeUs;
                                return bmp;
                            }
                        } else {
                            decoder.releaseOutputBuffer(outIdx, false);
                            enableFallback();
                            return decodeFallback(targetUs);
                        }
                    } else {
                        // Fast skip without YUV->RGB conversion
                        decoder.releaseOutputBuffer(outIdx, false);
                    }
                    if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        break;
                    }
                } else if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER && inputEos) {
                    break;
                }
            }
        } catch (Exception e) {
            enableFallback();
            return decodeFallback(targetUs);
        }
        return reusedRotatedBitmap;
    }

    private Bitmap decodeFallback(long targetUs) {
        if (fallbackMmr == null) return reusedRotatedBitmap;
        try {
            Bitmap b = fallbackMmr.getScaledFrameAtTime(targetUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 720, 405);
            if (b != null) {
                reusedRotatedBitmap = b;
                lastFrameUs = targetUs;
            }
        } catch (Exception ignored) {}
        return reusedRotatedBitmap;
    }

    private Bitmap yuvImageToBitmap(Image img) {
        int srcW = img.getWidth();
        int srcH = img.getHeight();
        if (srcW <= 0 || srcH <= 0) return null;

        int step = (srcW > 960 || srcH > 960) ? 2 : 1;
        int outW = Math.max(2, srcW / step);
        int outH = Math.max(2, srcH / step);

        if (rgbBuf == null || rgbBuf.length != outW * outH) {
            rgbBuf = new int[outW * outH];
        }
        if (reusedRawBitmap == null || reusedRawBitmap.getWidth() != outW || reusedRawBitmap.getHeight() != outH) {
            reusedRawBitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888);
        }

        Image.Plane[] planes = img.getPlanes();
        if (planes.length < 3) return null;
        ByteBuffer yBuf = planes[0].getBuffer();
        ByteBuffer uBuf = planes[1].getBuffer();
        ByteBuffer vBuf = planes[2].getBuffer();
        int yRowStride = planes[0].getRowStride();
        int yPixStride = planes[0].getPixelStride();
        int uRowStride = planes[1].getRowStride();
        int uPixStride = planes[1].getPixelStride();
        int vRowStride = planes[2].getRowStride();
        int vPixStride = planes[2].getPixelStride();

        int idx = 0;
        for (int oy = 0; oy < outH; oy++) {
            int sy = oy * step;
            int yRow = sy * yRowStride;
            int uvY = sy >> 1;
            int uRow = uvY * uRowStride;
            int vRow = uvY * vRowStride;
            for (int ox = 0; ox < outW; ox++) {
                int sx = ox * step;
                int yVal = (yBuf.get(yRow + sx * yPixStride) & 0xFF) - 16;
                int uvX = sx >> 1;
                int uVal = (uBuf.get(uRow + uvX * uPixStride) & 0xFF) - 128;
                int vVal = (vBuf.get(vRow + uvX * vPixStride) & 0xFF) - 128;
                if (yVal < 0) yVal = 0;

                int y1192 = 1192 * yVal;
                int r = (y1192 + 1634 * vVal) >> 10;
                int g = (y1192 - 833 * vVal - 400 * uVal) >> 10;
                int b = (y1192 + 2066 * uVal) >> 10;
                if (r < 0) r = 0; else if (r > 255) r = 255;
                if (g < 0) g = 0; else if (g > 255) g = 255;
                if (b < 0) b = 0; else if (b > 255) b = 255;
                rgbBuf[idx++] = 0xFF000000 | (r << 16) | (g << 8) | b;
            }
        }
        reusedRawBitmap.setPixels(rgbBuf, 0, outW, 0, 0, outW, outH);

        if (rotationDeg == 0) {
            reusedRotatedBitmap = reusedRawBitmap;
            return reusedRotatedBitmap;
        }
        Matrix m = new Matrix();
        m.postRotate(rotationDeg);
        reusedRotatedBitmap = Bitmap.createBitmap(reusedRawBitmap, 0, 0, outW, outH, m, false);
        return reusedRotatedBitmap;
    }

    private void releaseCodecOnly() {
        if (decoder != null) {
            try { decoder.stop(); } catch (Exception ignored) {}
            try { decoder.release(); } catch (Exception ignored) {}
            decoder = null;
        }
        if (extractor != null) {
            try { extractor.release(); } catch (Exception ignored) {}
            extractor = null;
        }
    }

    public synchronized void release() {
        releaseCodecOnly();
        if (fallbackMmr != null) {
            try { fallbackMmr.release(); } catch (Exception ignored) {}
            fallbackMmr = null;
        }
    }
}
