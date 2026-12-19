package com.alice.toast;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.File;
import java.io.FileNotFoundException;

/** Exposes only explicitly granted feedback ZIPs from the private cache. */
public final class FeedbackProvider extends ContentProvider {
    static File directory(Context context) { return new File(context.getCacheDir(),"feedback"); }
    public boolean onCreate() { return true; }
    public String getType(Uri uri) { return "application/zip"; }
    private File file(Uri uri) throws FileNotFoundException {
        String path=uri.getPath();
        if(path==null || !path.matches("/feedback-[A-Za-z0-9]+\\.zip")) throw new FileNotFoundException();
        File target=new File(directory(getContext()),path.substring(1));
        if(!target.isFile()) throw new FileNotFoundException();
        return target;
    }
    public ParcelFileDescriptor openFile(Uri uri,String mode) throws FileNotFoundException {
        if(!"r".equals(mode)) throw new FileNotFoundException();
        return ParcelFileDescriptor.open(file(uri),ParcelFileDescriptor.MODE_READ_ONLY);
    }
    public Cursor query(Uri uri,String[] projection,String selection,String[] args,String order) {
        try {
            File f=file(uri);
            String[] cols=projection==null?new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE}:projection;
            MatrixCursor cursor=new MatrixCursor(cols);
            MatrixCursor.RowBuilder row=cursor.newRow();
            for(String col:cols) row.add(OpenableColumns.DISPLAY_NAME.equals(col)?"toast-feedback.zip":OpenableColumns.SIZE.equals(col)?f.length():null);
            return cursor;
        } catch(FileNotFoundException e) {return null;}
    }
    public Uri insert(Uri uri,ContentValues values) {throw new UnsupportedOperationException();}
    public int update(Uri uri,ContentValues values,String where,String[] args) {throw new UnsupportedOperationException();}
    public int delete(Uri uri,String where,String[] args) {throw new UnsupportedOperationException();}
}
