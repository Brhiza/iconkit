import java.io.*;
import java.util.zip.*;
import javax.imageio.ImageIO;
/** Compare a black-and-white custom export with its matching main APK. */
class CheckTone {
 public static void main(String[] args) throws Exception {
  ImageIO.setUseCache(false);
  int filtered=0,unchanged=0;
  boolean all=args.length>2 && args[2].equals("--all");
  try(var apk=new ZipFile(args[0]);var custom=new ZipFile(args[1])) {
   for(var e:java.util.Collections.list(apk.entries())){
    String n=e.getName();
    if(!n.endsWith(".png")||!(n.startsWith("res/drawable-nodpi-v4/")||n.startsWith("assets/smartisan/")))continue;
    try(var in=apk.getInputStream(e);var out=custom.getInputStream(custom.getEntry(n.replace("assets/smartisan/","res/drawable-nodpi-v4/")))){
     if(!all && n.startsWith("assets/")){
      if(!java.util.Arrays.equals(in.readAllBytes(),out.readAllBytes()))throw new IOException(n);
      unchanged++;continue;
     }
     var orig=ImageIO.read(in);var result=ImageIO.read(out);
     int w=orig.getWidth(),h=orig.getHeight();
     if(w!=result.getWidth()||h!=result.getHeight())throw new IOException(n);
     int[] a=orig.getRGB(0,0,w,h,null,0,w),b=result.getRGB(0,0,w,h,null,0,w);
     for(int i=0;i<a.length;i++){
      if((a[i]>>>24)!=(b[i]>>>24))throw new IOException(n+" alpha");
      int r=b[i]>>16&255,g=b[i]>>8&255,bl=b[i]&255;
      if(r!=g||g!=bl)throw new IOException(n+" rgb "+r+"/"+g+"/"+bl);
     }
     filtered++;
    }
   }
  }
  if(filtered==0||(!all && unchanged==0))throw new IOException("请提供主包和对应的黑白自选包");
  System.out.println(filtered+" black and white, same alpha, "+unchanged+" originals intact");
 }
}
