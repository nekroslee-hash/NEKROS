package com.nekros.privateapp;

import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.provider.MediaStore;
import android.webkit.MimeTypeMap;
import java.io.File;
import java.io.FileInputStream;
import java.io.OutputStream;

public final class ReceivedFileStore {
    private ReceivedFileStore() {}
    public static boolean saveToDownloads(Context context, File source) {
        if (source == null || !source.isFile()) return false;
        Uri target = null;
        try {
            String ext = MimeTypeMap.getFileExtensionFromUrl(source.getName());
            String mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext == null ? "" : ext.toLowerCase(java.util.Locale.ROOT));
            if (mime == null) mime = "application/octet-stream";
            ContentValues values = new ContentValues();
            values.put(MediaStore.MediaColumns.DISPLAY_NAME, source.getName());
            values.put(MediaStore.MediaColumns.MIME_TYPE, mime);
            values.put(MediaStore.MediaColumns.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOWNLOADS + "/ALL SHARE");
            values.put(MediaStore.MediaColumns.IS_PENDING, 1);
            target = context.getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
            if (target == null) return false;
            try (FileInputStream in = new FileInputStream(source);
                 OutputStream out = context.getContentResolver().openOutputStream(target, "w")) {
                if (out == null) throw new java.io.IOException("Downloads output unavailable");
                byte[] buffer = new byte[32768];
                int count;
                while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
                out.flush();
            }
            ContentValues ready = new ContentValues();
            ready.put(MediaStore.MediaColumns.IS_PENDING, 0);
            context.getContentResolver().update(target, ready, null, null);
            return true;
        } catch (Exception error) {
            if (target != null) try { context.getContentResolver().delete(target, null, null); } catch (Exception ignored) {}
            android.util.Log.e("ALL_SHARE", "Could not save received file to Downloads", error);
            return false;
        }
    }
}
