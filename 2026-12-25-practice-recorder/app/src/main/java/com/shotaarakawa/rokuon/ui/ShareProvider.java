package com.shotaarakawa.rokuon.ui;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;

/**
 * テイクを LINE・Google ドライブ・メールなどへ共有するための読み取り専用プロバイダ(AndroidX の FileProvider を使わず依存なし)。
 * URI: content://com.shotaarakawa.rokuon.share/takes/<ファイル名>?name=<表示名>
 */
public final class ShareProvider extends ContentProvider {
    static final String AUTHORITY = "com.shotaarakawa.rokuon.share";

    static Uri uriFor(String file, String displayName) {
        return new Uri.Builder().scheme("content").authority(AUTHORITY).appendPath("takes").appendPath(file)
                .appendQueryParameter("name", displayName).build();
    }

    private File resolve(Uri uri) throws FileNotFoundException {
        if (getContext() == null || uri.getPathSegments().size() != 2 || !"takes".equals(uri.getPathSegments().get(0)))
            throw new FileNotFoundException(uri.toString());
        String name = uri.getPathSegments().get(1);
        // ファイル名以外(../ など)は受け付けない
        if (!name.matches("take_[0-9_]+\\.wav")) throw new FileNotFoundException(name);
        File f = new File(new File(getContext().getFilesDir(), "takes"), name);
        if (!f.exists()) throw new FileNotFoundException(name);
        return f;
    }

    @Override public boolean onCreate() { return true; }

    @Override public String getType(Uri uri) { return "audio/wav"; }

    @Override public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        if (!"r".equals(mode)) throw new FileNotFoundException("読み取り専用");
        return ParcelFileDescriptor.open(resolve(uri), ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override public Cursor query(Uri uri, String[] projection, String selection, String[] args, String sort) {
        File f;
        try { f = resolve(uri); } catch (FileNotFoundException e) { return null; }
        String name = uri.getQueryParameter("name");
        if (name == null || name.isEmpty()) name = f.getName();
        String[] cols = projection != null ? projection : new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE};
        MatrixCursor c = new MatrixCursor(cols, 1);
        Object[] row = new Object[cols.length];
        for (int i = 0; i < cols.length; i++) {
            if (OpenableColumns.DISPLAY_NAME.equals(cols[i])) row[i] = name;
            else if (OpenableColumns.SIZE.equals(cols[i])) row[i] = f.length();
        }
        c.addRow(row);
        return c;
    }

    @Override public Uri insert(Uri uri, ContentValues values) { throw new UnsupportedOperationException(); }
    @Override public int delete(Uri uri, String s, String[] a) { throw new UnsupportedOperationException(); }
    @Override public int update(Uri uri, ContentValues v, String s, String[] a) { throw new UnsupportedOperationException(); }
}
