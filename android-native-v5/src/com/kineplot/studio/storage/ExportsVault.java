package com.kineplot.studio.storage;

import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Native Exports Vault scanner: lists, opens, shares, and deletes rendered MP4s in Downloads/KinePlot/.
 */
public class ExportsVault {

    public static class ExportItem {
        public final Uri uri;
        public final String name;
        public final long sizeBytes;
        public final long dateAddedMs;

        public ExportItem(Uri uri, String name, long sizeBytes, long dateAddedMs) {
            this.uri = uri;
            this.name = name;
            this.sizeBytes = sizeBytes;
            this.dateAddedMs = dateAddedMs;
        }
    }

    public static List<ExportItem> listExports(Context ctx) {
        List<ExportItem> out = new ArrayList<>();
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                ContentResolver cr = ctx.getContentResolver();
                String[] proj = {
                        MediaStore.MediaColumns._ID,
                        MediaStore.MediaColumns.DISPLAY_NAME,
                        MediaStore.MediaColumns.SIZE,
                        MediaStore.MediaColumns.DATE_ADDED,
                        MediaStore.MediaColumns.RELATIVE_PATH
                };
                String sel = MediaStore.MediaColumns.RELATIVE_PATH + " LIKE ?";
                String[] args = {"%KinePlot%"};
                try (Cursor c = cr.query(MediaStore.Downloads.EXTERNAL_CONTENT_URI, proj, sel, args,
                        MediaStore.MediaColumns.DATE_ADDED + " DESC")) {
                    if (c != null) {
                        int iId = c.getColumnIndexOrThrow(MediaStore.MediaColumns._ID);
                        int iName = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME);
                        int iSize = c.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE);
                        int iDate = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED);
                        while (c.moveToNext()) {
                            String name = c.getString(iName);
                            if (name == null || !name.toLowerCase().endsWith(".mp4")) continue;
                            Uri uri = ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, c.getLong(iId));
                            out.add(new ExportItem(uri, name, c.getLong(iSize), c.getLong(iDate) * 1000L));
                        }
                    }
                }
            } else {
                File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "KinePlot");
                File[] files = dir.listFiles((d, n) -> n.toLowerCase().endsWith(".mp4"));
                if (files != null) {
                    for (File f : files) {
                        out.add(new ExportItem(Uri.fromFile(f), f.getName(), f.length(), f.lastModified()));
                    }
                }
            }
        } catch (Exception ignored) {}
        return out;
    }

    public static boolean deleteExport(Context ctx, Uri uri) {
        try {
            if ("content".equals(uri.getScheme())) {
                return ctx.getContentResolver().delete(uri, null, null) > 0;
            } else if (uri.getPath() != null) {
                return new File(uri.getPath()).delete();
            }
        } catch (Exception ignored) {}
        return false;
    }
}
