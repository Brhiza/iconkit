package com.alice.toast;

import java.io.*;
import java.net.*;
import java.security.*;
import java.util.Locale;

/** Receives only the exact version URL validated by UpdatePolicy. */
final class UpdateFile {
    interface Progress { void report(int percent); }

    static boolean metadata(long size,String hash) {
        return size>0 && size<=Integer.MAX_VALUE && hash.matches("[0-9a-f]{64}");
    }

    static boolean append(int status,String range,long offset,long size) throws IOException {
        if(status==200) return false;
        if(status==206 && ("bytes "+offset+"-"+(size-1)+"/"+size).equals(range)) return true;
        throw new IOException("下载响应异常，请稍后重试");
    }

    static void verify(File file,long size,String hash) throws IOException {
        MessageDigest digest;
        try {digest=MessageDigest.getInstance("SHA-256");}
        catch(NoSuchAlgorithmException e) {throw new AssertionError(e);}
        byte[] buffer=new byte[131072];
        try(InputStream in=new FileInputStream(file)) {
            for(int n;(n=in.read(buffer))!=-1;) {
                if(Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
                digest.update(buffer,0,n);
            }
        }
        StringBuilder hex=new StringBuilder();
        for(byte b:digest.digest()) hex.append(String.format(Locale.ROOT,"%02x",b&255));
        if(file.length()!=size || !hash.contentEquals(hex)) {
            file.delete();
            throw new SecurityException("安装包校验失败，请重新下载");
        }
    }

    private volatile HttpURLConnection connection;

    void disconnect() {
        HttpURLConnection active=connection;
        if(active!=null) active.disconnect();
    }

    void receive(String url,File partial,long size,Progress progress) throws IOException {
        for(int attempt=0;attempt<2;attempt++) {
            long offset=partial.length();
            if(offset==size) return;
            if(offset>size) {partial.delete(); offset=0;}
            HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
            connection=c;
            boolean restartFromZero=false;
            try {
                c.setInstanceFollowRedirects(false);
                c.setUseCaches(false);
                c.setConnectTimeout(12000);
                c.setReadTimeout(90000);
                c.setRequestProperty("Accept","application/vnd.android.package-archive");
                c.setRequestProperty("Accept-Encoding","identity");
                if(offset>0) {
                    progress.report((int)(offset*100/size));
                    c.setRequestProperty("Range","bytes="+offset+"-"+(size-1));
                }
                if(Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
                int code=c.getResponseCode();
                boolean resume;
                try {
                    resume=append(code,c.getHeaderField("Content-Range"),offset,size);
                } catch(IOException badRange) {
                    if(offset>0 && attempt==0 && (code==416 || code==206)) {
                        partial.delete();
                        restartFromZero=true;
                        resume=false;
                    } else {
                        throw badRange;
                    }
                }
                if(!restartFromZero) {
                    if(!resume) offset=0;
                    long length=c.getContentLengthLong();
                    if(length>=0 && length!=size-offset) throw new IOException("安装包大小不符");
                    if(partial.getParentFile().getUsableSpace()<size-offset)
                        throw new IOException("空间不足");
                    int displayed=-1;
                    byte[] block=new byte[131072];
                    try(InputStream in=c.getInputStream(); OutputStream out=new FileOutputStream(partial,resume)) {
                        for(int n;(n=in.read(block))!=-1;) {
                            if(Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
                            if(offset+n>size) throw new SecurityException("安装包大小异常，请重新下载");
                            out.write(block,0,n);
                            offset+=n;
                            int percent=(int)(offset*100/size);
                            if(percent!=displayed) {displayed=percent; progress.report(percent);}
                        }
                    }
                    if(offset!=size) throw new EOFException();
                    return;
                }
            } finally {
                connection=null;
                c.disconnect();
            }
        }
    }
}
