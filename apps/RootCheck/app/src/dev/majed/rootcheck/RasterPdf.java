package dev.majed.rootcheck;

import java.io.*;
import java.util.*;
import java.util.zip.DeflaterOutputStream;
import android.graphics.Bitmap;
import android.graphics.Canvas;

/** Offline PDF export with consistent Arabic text across different readers.
 *  A4 pages use lossless RGB images, one page at a time. All PDF syntax is constant
 *  or generated from integers. Untrusted text is only painted on the canvas. */
final class RasterPdf {
    private final OutputStream out;
    private int cursor;
    private final Map<Integer,Integer> addresses=new HashMap<>();
    private RasterPdf(OutputStream stream){out=stream;}
    private void bytes(byte[] data)throws IOException{out.write(data);cursor+=data.length;}
    private void write(String ascii)throws IOException{bytes(ascii.getBytes("ISO-8859-1"));}
    private void start(int n)throws IOException{addresses.put(n,cursor);write(n+" 0 obj\n");}
    private void obj(int n,String body)throws IOException{start(n);write(body+"\nendobj\n");}
    private void stream(int n,String header,byte[] data)throws IOException{
        start(n);write("<< "+header+" /Length "+data.length+" >>\nstream\n");bytes(data);write("\nendstream\nendobj\n");
    }
    private static byte[] compress(Bitmap b)throws IOException{
        ByteArrayOutputStream dst=new ByteArrayOutputStream();
        int w=b.getWidth();
        int[] line=new int[w];
        byte[] rgb=new byte[w*3];
        try(DeflaterOutputStream zip=new DeflaterOutputStream(dst)){
            for(int y=0;y<b.getHeight();y++){
                b.getPixels(line,0,w,0,y,w,1);
                int n=0;
                for(int col:line){rgb[n++]=(byte)(col>>>16);rgb[n++]=(byte)(col>>>8);rgb[n++]=(byte)col;}
                zip.write(rgb);
            }
        }
        return dst.toByteArray();
    }
    static void render(Report source,OutputStream output)throws IOException{
        RasterPdf file=new RasterPdf(output);
        file.write("%PDF-1.4\n%\u00e2\u00e3\u00cf\u00d3\n");
        file.obj(1,"<< /Type /Catalog /Pages 2 0 R >>");
        Report.Paginator pages=new Report.Paginator(source);
        StringBuilder kids=new StringBuilder();
        Bitmap b=Bitmap.createBitmap(1488,2105,Bitmap.Config.ARGB_8888);
        int num=0;
        try{
            do{
                Canvas c=new Canvas(b);c.scale(1488f/595f,2.5f);
                pages.draw(c,++num);
                int page=num*3;
                file.obj(page,"<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /XObject << /Img "+
                        (page+1)+" 0 R >> >> /Contents "+(page+2)+" 0 R >>");
                file.stream(page+1,"/Type /XObject /Subtype /Image /Width 1488 /Height 2105 /ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /FlateDecode",compress(b));
                file.stream(page+2,"","q\n595 0 0 842 0 0 cm\n/Img Do\nQ\n".getBytes("US-ASCII"));
                kids.append(page).append(" 0 R ");
            }while(pages.more());
        }finally{b.recycle();}
        file.obj(2,"<< /Type /Pages /Count "+num+" /Kids ["+kids+"] >>");
        int offset=file.cursor;
        int size=num*3+3;
        file.write("xref\n0 "+size+"\n0000000000 65535 f \n");
        for(int i=1;i<size;i++)file.write(String.format(Locale.US,"%010d 00000 n \n",file.addresses.get(i)));
        file.write("trailer\n<< /Size "+size+" /Root 1 0 R >>\nstartxref\n"+offset+"\n%%EOF\n");
    }
}
