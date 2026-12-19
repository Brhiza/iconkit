package iconkit;

import java.io.*;
import java.util.zip.*;

/** Some HONOR readers require FAT origin and DOS archive/directory attributes.
 * Keep only the central directory in memory. PNG and nested ZIP data stream through. */
final class ThemeZip extends ZipOutputStream {
    private final Directory directory;
    private boolean finished;

    static ZipOutputStream open(OutputStream out,ThemeArchive.Format format) {
        ZipOutputStream zip=format==ThemeArchive.Format.HNT
                ?new ThemeZip(new Directory(out)):new ZipOutputStream(out);
        zip.setLevel(0);
        return zip;
    }

    private ThemeZip(Directory stream) {
        super(stream);
        directory=stream;
    }

    @Override public void finish() throws IOException {
        if(finished) return;
        finished=true;
        directory.buffer=new ByteArrayOutputStream();
        try {
            super.finish();
            directory.publish();
        } finally {
            directory.buffer=null;
        }
    }

    @Override public void close() throws IOException {
        // Avoid calling super.finish()/publish() on abnormal exit so the original exception is preserved.
        if(!finished) {
            directory.buffer=null;
            directory.close();
            return;
        }
        super.close();
    }

    private static final class Directory extends OutputStream {
        final OutputStream target;
        ByteArrayOutputStream buffer;
        Directory(OutputStream target) { this.target=target; }
        @Override public void write(int b) throws IOException { (buffer==null?target:buffer).write(b); }
        @Override public void write(byte[] b,int off,int len) throws IOException {
            (buffer==null?target:buffer).write(b,off,len);
        }
        @Override public void flush() throws IOException { target.flush(); }
        @Override public void close() throws IOException { target.close(); }
        private static int word(byte[] b,int i) { return (b[i]&255) | ((b[i+1]&255)<<8); }

        void publish() throws IOException {
            byte[] bytes=buffer.toByteArray();
            int p=0;
            while(p+46<=bytes.length && word(bytes,p)==0x4b50 && word(bytes,p+2)==0x0201) {
                int length=word(bytes,p+28);
                int next=p+46+length+word(bytes,p+30)+word(bytes,p+32);
                if(length==0 || next>bytes.length) throw new IOException("荣耀主题目录不完整");
                bytes[p+5]=0;
                bytes[p+38]=(byte)(bytes[p+45+length]=='/'?16:32);
                bytes[p+39]=bytes[p+40]=bytes[p+41]=0;
                p=next;
            }
            if(p+22>bytes.length || word(bytes,p)!=0x4b50 || word(bytes,p+2)!=0x0605)
                throw new IOException("荣耀主题目录格式不支持");
            int comment=word(bytes,p+20);
            if(p+22+comment!=bytes.length)
                throw new IOException("荣耀主题目录格式不支持");
            target.write(bytes);
        }
    }
}
