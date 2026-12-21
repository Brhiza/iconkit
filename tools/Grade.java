import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import java.util.stream.Collectors;

/** Grade originals once at build time. */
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
        BufferedImage result=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);
        int[] dst=((DataBufferInt)result.getRaster().getDataBuffer()).getData();
        if(source.getType()==BufferedImage.TYPE_INT_ARGB) {
            int[] src=((DataBufferInt)source.getRaster().getDataBuffer()).getData();
            for(int i=0;i<src.length;i++) dst[i]=grade(src[i]);
        } else {
            source.getRGB(0,0,w,h,dst,0,w);
            for(int i=0;i<dst.length;i++) dst[i]=grade(dst[i]);
        }
        return result;
    }
    private static String pickFont() {
        Set<String> available=new HashSet<>(Arrays.asList(
                GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
        return available.contains("PingFang SC")?"PingFang SC":Font.SANS_SERIF;
    }
    static void preview(Path dir) throws Exception {
        int w=1200,h=648;
        BufferedImage sheet=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=sheet.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        String font=pickFont();
        List<String> rows=Files.readAllLines(Path.of("assets/catalog.tsv"),StandardCharsets.UTF_8);
        int[] preferred={0,1,2,3,4,5,6,8,9,12,13,16,17,24,42,50};
        List<String[]> picks=new ArrayList<>();
        Set<String> seen=new HashSet<>();
        for(int idx:preferred) {
            if(idx<rows.size()) {
                String[] r=rows.get(idx).split("\t");
                if(Files.isRegularFile(SOURCE.resolve(r[0]+".png")) && seen.add(r[0])) picks.add(r);
            }
        }
        if(picks.size()<16) {
            for(String line:rows) {
                if(picks.size()>=16) break;
                String[] r=line.split("\t");
                if(Files.isRegularFile(SOURCE.resolve(r[0]+".png")) && seen.add(r[0])) picks.add(r);
            }
        }
        if(picks.size()<2) {g.dispose();return;}
        for(int half=0;half<2;half++) {
            int top=half*h/2;
            g.setColor(new Color(half==0?0xedeff2:0x25272c));
            g.fillRect(0,top,w,h/2);
            g.setColor(half==0?new Color(0x26282c):Color.WHITE);
            g.setFont(new Font(font,Font.BOLD,24));
            g.drawString((half==0?"浅色":"深色")+"桌面    /    同一列对比",36,top+44);
            for(int j=0;j<2;j++) {
                int y=top+74+j*124;
                g.setFont(new Font(font,Font.PLAIN,21));
                g.drawString(j==0?"原图":"校色后",36,y+47);
                for(int i=0;i<8;i++) {
                    int pos=i+half*8;
                    if(pos>=picks.size()) break;
                    String[] row=picks.get(pos);
                    BufferedImage img=ImageIO.read(SOURCE.resolve(row[0]+".png").toFile());
                    int x=186+i*128;
                    g.drawImage(j==0?img:apply(img),x-40,y,80,80,null);
                    g.setFont(new Font(font,Font.PLAIN,16));
                    g.drawString(row[1],x-g.getFontMetrics().stringWidth(row[1])/2,y+103);
                }
            }
        }
        g.dispose();
        ImageIO.write(sheet,"png",dir.resolve("toast-color.png").toFile());
    }
    public static void main(String[] args) throws Exception {
        ImageIO.setUseCache(false);
        if(args.length<1) throw new IllegalArgumentException("用法: Grade build <输出目录> [@清单|文件...] | preview");
        if(args[0].equals("preview")) {preview(Path.of("dist"));return;}
        if(!args[0].equals("build")) throw new IllegalArgumentException("请使用 tests/verify.py 校验 APK");
        Path path=Path.of(args[1]);
        if(Files.isSameFile(path,SOURCE)) throw new IOException("不能覆盖原图");
        List<Path> inputs;
        if(args.length>2) {
            inputs=new ArrayList<>();
            for(int i=2;i<args.length;i++) {
                if(args[i].startsWith("@")) {
                    for(String name:Files.readAllLines(Path.of(args[i].substring(1)),StandardCharsets.UTF_8)) {
                        if(!name.isEmpty()) inputs.add(SOURCE.resolve(name));
                    }
                } else {
                    inputs.add(SOURCE.resolve(args[i]));
                }
            }
        } else {
            try(var files=Files.list(SOURCE)) {
                inputs=files.filter(p->p.toString().endsWith(".png")).collect(Collectors.toList());
            }
        }
        inputs.parallelStream().forEach(p->{
            try {
                BufferedImage image=apply(ImageIO.read(p.toFile()));
                if(!ImageIO.write(image,"png",path.resolve(p.getFileName()).toFile())) throw new IOException("写入失败");
            } catch(IOException e) {throw new UncheckedIOException(e);}
        });
        System.out.println("已校色 "+inputs.size()+" 枚资源");
    }
}
