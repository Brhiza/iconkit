import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import java.util.zip.ZipFile;
import java.util.stream.Collectors;

/** Grade originals once at build time. Also checks the compiled pixels against the sources. */
public class Grade {
    static final Path SOURCE=Path.of("res/drawable-nodpi");
    static final int[] lift=new int[256];
    static {
        for(int i=0;i<256;i++) {
            double x=i/255.0;
            // Preserve black, lift midtones and compress gently into the highlights.
            lift[i]=i+(int)Math.round(92*x*(1-x)*Math.sqrt(x));
        }
    }
    static int grade(int pixel) {
        if((pixel>>>24)==0) return pixel;
        int r=pixel>>16&255,g=pixel>>8&255,b=pixel&255;
        int high=Math.max(r,Math.max(g,b)), low=Math.min(r,Math.min(g,b));
        // Reduce the warm cast most on light, near-neutral surfaces, not on golds or reds.
        int warm=Math.max(0,Math.min(22,((r+g)/2-b)));
        int neutral=warm*Math.max(0,88-high+low)*low/(88*255);
        int red=lift[r]-neutral/4;
        int green=Math.min(255,lift[g]+(255-lift[g])*g/5400);
        int blue=Math.min(255,lift[b]+(255-lift[b])*b/1900+neutral*3/4);
        return (pixel&0xff000000)|(red<<16)|(green<<8)|blue;
    }
    static BufferedImage apply(BufferedImage source) {
        int w=source.getWidth(),h=source.getHeight();
        int[] pixels=source.getRGB(0,0,w,h,null,0,w);
        for(int i=0;i<pixels.length;i++) pixels[i]=grade(pixels[i]);
        BufferedImage result=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);
        result.setRGB(0,0,w,h,pixels,0,w);
        return result;
    }
    static void preview(Path dir) throws Exception {
        int w=1200,h=648;
        BufferedImage sheet=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=sheet.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        List<String> rows=Files.readAllLines(Path.of("assets/catalog.tsv"));
        int[] sample={0,1,2,3,4,5,6,8,9,12,13,16,17,24,42,50};
        for(int half=0;half<2;half++) {
            int top=half*h/2;
            g.setColor(new Color(half==0?0xedeff2:0x25272c));
            g.fillRect(0,top,w,h/2);
            g.setColor(half==0?new Color(0x26282c):Color.WHITE);
            g.setFont(new Font("PingFang SC",Font.BOLD,24));
            g.drawString((half==0?"浅色":"深色")+"桌面    /    同一列对比",36,top+44);
            for(int j=0;j<2;j++) {
                int y=top+74+j*124;
                g.setFont(new Font("PingFang SC",Font.PLAIN,21));
                g.drawString(j==0?"原图":"校色后",36,y+47);
                for(int i=0;i<8;i++) {
                    String[] row=rows.get(sample[i+half*8]).split("\t");
                    BufferedImage img=ImageIO.read(SOURCE.resolve(row[0]+".png").toFile());
                    int x=186+i*128;
                    g.drawImage(j==0?img:apply(img),x-40,y,80,80,null);
                    g.setFont(new Font("PingFang SC",Font.PLAIN,16));
                    g.drawString(row[1],x-g.getFontMetrics().stringWidth(row[1])/2,y+103);
                }
            }
        }
        g.dispose();
        ImageIO.write(sheet,"png",dir.resolve("toast-color.png").toFile());
    }
    public static void main(String[] args) throws Exception {
        ImageIO.setUseCache(false);
        if(args[0].equals("preview")) {preview(Path.of("dist"));return;}
        boolean verify=args[0].equals("verify");
        Path path=Path.of(args[1]);
        if(!verify && Files.isSameFile(path,SOURCE)) throw new IOException("不能覆盖原图");
        try(ZipFile apk=verify?new ZipFile(path.toFile()):null; var files=Files.list(SOURCE)) {
            List<Path> inputs=files.filter(p->p.toString().endsWith(".png")).collect(Collectors.toList());
            inputs.parallelStream().forEach(p->{
                try {
                    BufferedImage source=ImageIO.read(p.toFile());
                    BufferedImage image=apply(source);
                    if(!verify) {
                        if(!ImageIO.write(image,"png",path.resolve(p.getFileName()).toFile())) throw new IOException("写入失败");
                        return;
                    }
                    try(InputStream in=apk.getInputStream(apk.getEntry("res/drawable-nodpi-v4/"+p.getFileName()))) {
                        BufferedImage actual=ImageIO.read(in);
                        int w=image.getWidth(),h=image.getHeight();
                        if(w!=actual.getWidth() || h!=actual.getHeight() ||
                           !Arrays.equals(image.getRGB(0,0,w,h,null,0,w),actual.getRGB(0,0,w,h,null,0,w)))
                            throw new IOException("校色结果不一致 "+p);
                    }
                } catch(IOException e) {throw new UncheckedIOException(e);}
            });
            System.out.println((verify?"校色检查通过 ":"已校色 ")+inputs.size()+" 枚资源");
        }
    }
}
