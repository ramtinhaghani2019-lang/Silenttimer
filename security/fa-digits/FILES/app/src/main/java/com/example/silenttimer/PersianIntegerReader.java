package com.example.silenttimer;

import android.graphics.*;
import java.util.ArrayList;
import java.util.List;

/** Conservative extra candidate for isolated, ungrouped Persian rial cells. */
final class PersianIntegerReader {
    private static final int N=24;
    private static final class Glyph {
        final int height, width, top, left;
        final boolean[] mask=new boolean[N*N];
        Glyph(int[] px,int stride,int x,int end,int y,int bottom) {
            left=x;top=y;width=end-x;height=bottom-y;
            for(int r=0;r<N;r++)for(int c=0;c<N;c++)
                mask[r*N+c]=ink(px[(y+(2*r+1)*height/(2*N))*stride+x+(2*c+1)*width/(2*N)]);
        }
        double distance(Glyph b) {
            int diff=0;
            for(int k=0;k<mask.length;k++)if(mask[k]!=b.mask[k])diff++;
            return diff/(double)mask.length+0.18*Math.abs(Math.log(width*(double)b.height/(height*(double)b.width)));
        }
    }
    private static boolean ink(int p) {
        return Color.alpha(p)>160 && Color.green(p)<155;
    }
    private static List<Glyph> split(Bitmap b) {
        int w=b.getWidth(),h=b.getHeight();
        List<Glyph> out=new ArrayList<>();
        if((long)w*h>1000000)return out;
        int[] px=new int[w*h];b.getPixels(px,0,w,0,0,w,h);
        int start=-1,top=h,bottom=0;
        for(int x=0;x<=w;x++){
            boolean used=false;
            if(x<w)for(int y=0;y<h;y++)if(ink(px[y*w+x])){
                used=true;top=Math.min(top,y);bottom=Math.max(bottom,y+1);
            }
            if(used && start<0)start=x;
            if(!used && start>=0){
                if(start==0||x==w||top==0||bottom==h||out.size()>=15)return new ArrayList<>();
                out.add(new Glyph(px,w,start,x,top,bottom));
                start=-1;top=h;bottom=0;
            }
        }
        return out;
    }
    private static final class Templates {
        static final Glyph[][] digits=make();
        static Glyph[][] make(){
            Glyph[][] result=new Glyph[2][10];
            Bitmap b=Bitmap.createBitmap(200,200,Bitmap.Config.ARGB_8888);
            try {
                Canvas c=new Canvas(b);Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
                p.setTextSize(100);p.setColor(Color.BLACK);
                for(int style=0;style<2;style++){
                    p.setTypeface(Typeface.create("sans-serif",style));
                    for(int d=0;d<10;d++){
                        c.drawColor(Color.WHITE);c.drawText(String.valueOf((char)('۰'+d)),40,145,p);
                        List<Glyph> g=split(b);
                        if(g.size()==1)result[style][d]=g.get(0);
                    }
                }
            } finally {b.recycle();}
            return result;
        }
    }
    static String read(Bitmap b){
        List<Glyph> cells=split(b);
        if(cells.size()<4)return "";
        int max=0;
        for(Glyph g:cells)max=Math.max(max,g.height);
        if(max<18)return "";
        StringBuilder digits=new StringBuilder();
        int last=-1;
        for(Glyph g:cells){
            if(g.width<2||g.height<4||g.height<max*.18||last>=0&&g.left-last>max*.65)return "";
            last=g.left+g.width;
            double best=2,next=2;int digit=-1;
            for(int d=0;d<10;d++){
                double score=2;
                for(Glyph[] set:Templates.digits)if(set[d]!=null&&set[1]!=null){
                    double size=set[d].height/(double)set[1].height;
                    score=Math.min(score,g.distance(set[d])+.20*Math.abs(g.height/(double)max-size));
                }
                if(score<best){next=best;best=score;digit=d;}
                else next=Math.min(next,score);
            }
            if(best>.21||next-best<.033||digit==0&&digits.length()==0)return "";
            digits.append(digit);
        }
        return digits.toString();
    }
}
