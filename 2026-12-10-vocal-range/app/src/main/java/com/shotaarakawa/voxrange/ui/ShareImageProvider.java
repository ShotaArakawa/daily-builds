package com.shotaarakawa.voxrange.ui;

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
 * 結果カード画像 1 枚だけを読み取り専用で他アプリ(X・LINE・Instagram 等)に渡す。
 * AndroidX の FileProvider を入れずに済ませるための最小実装。
 */
public class ShareImageProvider extends ContentProvider {
    public static final String AUTHORITY = "com.shotaarakawa.voxrange.share";
    public static final String FILE_NAME = "range.png";
    public static final Uri URI = Uri.parse("content://" + AUTHORITY + "/" + FILE_NAME);

    @Override
    public boolean onCreate() {
        return true;
    }

    private File file() {
        return new File(new File(getContext().getCacheDir(), "share"), FILE_NAME);
    }

    private static boolean isOurFile(Uri uri) {
        return FILE_NAME.equals(uri.getLastPathSegment());
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        if (!isOurFile(uri) || !"r".equals(mode)) throw new FileNotFoundException(uri.toString());
        return ParcelFileDescriptor.open(file(), ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public String getType(Uri uri) {
        return isOurFile(uri) ? "image/png" : null;
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        if (!isOurFile(uri)) return null;
        MatrixCursor c = new MatrixCursor(new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE});
        c.addRow(new Object[]{FILE_NAME, file().length()});
        return c;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        throw new UnsupportedOperationException();
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        throw new UnsupportedOperationException();
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        throw new UnsupportedOperationException();
    }
}
