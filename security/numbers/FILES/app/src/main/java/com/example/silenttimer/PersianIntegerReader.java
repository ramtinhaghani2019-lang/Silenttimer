package com.example.silenttimer;

import android.graphics.*;
import java.util.ArrayList;
import java.util.List;

/** Conservative extra candidate for isolated, Persian numeric cells. */
final class PersianIntegerReader {
    private static final int N=24;
    private static final String SYMBOLS="۰۱۲۳۴۵۶۷۸۹٫٬.,";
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
    private static List<Glyph> split(Bitmap b) { return split(b,false); }
    private static List<Glyph> split(Bitmap b,boolean adaptive) {
        int w=b.getWidth(),h=b.getHeight();
        List<Glyph> out=new ArrayList<>();
        if((long)w*h>1000000)return out;
        int[] px=new int[w*h];b.getPixels(px,0,w,0,0,w,h);
        if(adaptive){
            int low=255,high=0;
            for(int p:px){
                if(Color.alpha(p)<220)return out;
                int v=(Color.red(p)*3+Color.green(p)*6+Color.blue(p))/10;
                low=Math.min(low,v);high=Math.max(high,v);
            }
            if(high-low<32||high<170)return out;
            int cutoff=low+(high-low)*155/255;
            for(int i=0;i<px.length;i++){
                int p=px[i];
                px[i]=(Color.red(p)*3+Color.green(p)*6+Color.blue(p))/10<cutoff?Color.BLACK:Color.WHITE;
            }
        }
        int start=-1,top=h,bottom=0;
        for(int x=0;x<=w;x++){
            boolean used=false;
            if(x<w)for(int y=0;y<h;y++)if(ink(px[y*w+x])){
                used=true;top=Math.min(top,y);bottom=Math.max(bottom,y+1);
            }
            if(used && start<0)start=x;
            if(!used && start>=0){
                if(start==0||x==w||top==0||bottom==h||out.size()>=(adaptive?20:15))return new ArrayList<>();
                out.add(new Glyph(px,w,start,x,top,bottom));
                start=-1;top=h;bottom=0;
            }
        }
        return out;
    }
    private static final class Templates {
        static final Glyph[][] digits=make();
        static Glyph[][] make(){
            Glyph[][] result=new Glyph[2][SYMBOLS.length()];
            Bitmap b=Bitmap.createBitmap(200,200,Bitmap.Config.ARGB_8888);
            try {
                Canvas c=new Canvas(b);Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
                p.setTextSize(100);p.setColor(Color.BLACK);
                for(int style=0;style<2;style++){
                    p.setTypeface(Typeface.create("sans-serif",style));
                    for(int d=0;d<SYMBOLS.length();d++){
                        c.drawColor(Color.WHITE);c.drawText(String.valueOf(SYMBOLS.charAt(d)),40,145,p);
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

    // Require a visible decimal for weights. Never turn a fractional rial into an integer.
    static String normalize(String token,String kind){
        if(token==null||token.length()>20)return "";
        boolean weight="gross".equals(kind)||"gramFee".equals(kind);
        boolean rial="amount".equals(kind)||"price".equals(kind)||"cashFee".equals(kind);
        if(weight){
            if(!token.matches("(?:0|[1-9][0-9]{0,8})[.][0-9]{1,9}"))return "";
        }else if(rial){
            if(!token.matches("(?:[1-9][0-9]{3,14}|[1-9][0-9]{0,2}(?:,[0-9]{3}){1,4})"))return "";
        }else return "";
        String value=token.replace(",","");
        if(!value.matches(".*[1-9].*"))return "";
        return AssetReceiptParser.numericCandidate(value,kind);
    }

    static String readCell(Bitmap image,String kind){
        List<Glyph> cells=split(image,true);
        if(cells.size()<3)return "";
        // Infer the baseline and scale from the best matching tall digit.
        // The tallest glyph is not necessarily a one and can have a descender.
        int height=0;
        for(Glyph g:cells)height=Math.max(height,g.height);
        if(height<18)return "";
        double anchor=3,scale=0,base=0;
        for(Glyph g:cells)if(g.height>=height*.85){
            for(Glyph[] set:Templates.digits)for(int i=1;i<10;i++){
                Glyph ref=set[i];
                if(ref==null)continue;
                double cost=g.distance(ref);
                if(cost<anchor){
                    anchor=cost;
                    scale=g.height/(double)ref.height;
                    base=g.top+(145-ref.top)*scale;
                }
            }
        }
        if(anchor>.21)return "";
        StringBuilder token=new StringBuilder();
        int last=-1;
        for(Glyph g:cells){
            if(g.width<2||g.height<2||last>=0&&g.left-last>height*.95)return "";
            last=g.left+g.width;
            double best=3,second=3;
            char winner='?';
            // Compare shape, relative size and vertical position. A zero sits
            // higher than punctuation even when both have similar outlines.
            double[] scores=new double[12];
            java.util.Arrays.fill(scores,3);
            for(Glyph[] set:Templates.digits){
                if(set[1]==null)continue;
                for(int k=0;k<set.length;k++){
                    Glyph ref=set[k];if(ref==null)continue;

                    double dy=Math.abs((base-g.top-g.height)-(145-ref.top-ref.height)*scale)/height;
                    double size=Math.abs(g.height-ref.height*scale)/height;
                    if(dy>.19||size>.21)continue;
                    int index=k>=12?k-2:k;
                    scores[index]=Math.min(scores[index],g.distance(ref)+.45*dy+.24*size);
                }
            }
            for(int i=0;i<scores.length;i++){
                double score=scores[i];
                if(score<best){second=best;best=score;winner="0123456789.,".charAt(i);}
                else second=Math.min(second,score);
            }
            if(best>.22||second-best<.035)return "";
            token.append(winner);
        }
        return normalize(token.toString(),kind);
    }
}
