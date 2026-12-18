package com.alice.toast;

import android.content.*;
import android.database.*;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.*;

public final class UpdateProvider extends ContentProvider {
    static final String TYPE="application/vnd.android.package-archive";
    static File directory(Context c) {return new File(c.getCacheDir(),"updates");}
    static Uri uri(Context c,File apk) {
        return new Uri.Builder().scheme("content").authority(c.getPackageName()+".updates")
            .appendPath(apk.getName()).build();
    }

    private File resolve(Uri uri) throws FileNotFoundException {
        String name=uri.getLastPathSegment();
        if(name==null || !name.matches("[a-f0-9]{64}\\.apk")) throw new FileNotFoundException();
        File apk=new File(directory(getContext()),name);
        if(!uri.equals(uri(getContext(),apk)) || !apk.isFile()) throw new FileNotFoundException();
        return apk;
    }

    @Override public boolean onCreate() {return true;}
    @Override public String getType(Uri uri) {return TYPE;}
    @Override public ParcelFileDescriptor openFile(Uri uri,String mode) throws FileNotFoundException {
        if(!"r".equals(mode)) throw new FileNotFoundException();
        return ParcelFileDescriptor.open(resolve(uri),ParcelFileDescriptor.MODE_READ_ONLY);
    }
    @Override public Cursor query(Uri uri,String[] projection,String where,String[] args,String order) {
        try {
            File apk=resolve(uri);
            String[] cols=projection==null?new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE}:projection;
            MatrixCursor cursor=new MatrixCursor(cols);
            MatrixCursor.RowBuilder row=cursor.newRow();
            for(String col:cols) row.add(OpenableColumns.DISPLAY_NAME.equals(col)?"update.apk":
                OpenableColumns.SIZE.equals(col)?apk.length():null);
            return cursor;
        } catch(FileNotFoundException e) {return null;}
    }
    @Override public Uri insert(Uri uri,ContentValues values) {throw new UnsupportedOperationException();}
    @Override public int delete(Uri uri,String where,String[] args) {throw new UnsupportedOperationException();}
    @Override public int update(Uri uri,ContentValues v,String where,String[] args) {throw new UnsupportedOperationException();}
}
