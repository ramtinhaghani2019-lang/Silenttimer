package com.example.silenttimer;

import android.graphics.*;

/** Only discard uninterrupted, exactly uniform paper. Keep the review and row images intact. */
final class ReceiptFrame {
    final Rect area;
    final float gain,offset;
    ReceiptFrame(Rect bounds,float gain,float offset){
        this.area=bounds;this.gain=gain;this.offset=offset;
    }
    static ReceiptFrame baseline(Bitmap b){
        return new ReceiptFrame(new Rect(0,0,b.getWidth(),b.getHeight()),1.2f,-23f);
    }
    static ReceiptFrame inspect(Bitmap b){
        int w=b.getWidth(),h=b.getHeight();
        ReceiptFrame standard=baseline(b);
        if(w<240||h<160||w>4096||h>4096)return standard;
        int paper=b.getPixel(0,0);
        if(Color.alpha(paper)!=255||Math.min(Color.red(paper),Math.min(Color.green(paper),Color.blue(paper)))<205)
            return standard;
        int[] stripe=new int[w*32],hist=new int[256];
        int left=w,right=-1,top=h,bottom=-1,ink=0,background=0;
        for(int y=0;y<h;y+=32){
            int rows=Math.min(32,h-y);
            b.getPixels(stripe,0,w,0,y,w,rows);
            for(int i=0;i<w*rows;i++){
                int c=stripe[i];
                if(c==paper){background++;continue;}
                if(Color.alpha(c)!=255)return standard;
                int x=i%w,yy=y+i/w;
                left=Math.min(left,x);right=Math.max(right,x);
                top=Math.min(top,yy);bottom=Math.max(bottom,yy);
                int level=(3*Color.red(c)+6*Color.green(c)+Color.blue(c))/10;
                hist[level]++;ink++;
            }
        }
        if(background<w*h/3||ink<128||right-left<80||bottom-top<32)return standard;
        int pad=Math.max(24,Math.min(w,h)/30);
        Rect box=new Rect(Math.max(0,left-pad),Math.max(0,top-pad),
            Math.min(w,right+1+pad),Math.min(h,bottom+1+pad));
        if(box.width()<160||box.height()<96||box.width()*box.height()>w*h*.88f)box=standard.area;
        int low=0,count=0;
        while(low<255&&(count+=hist[low])<Math.max(12,ink/100))low++;
        int light=(3*Color.red(paper)+6*Color.green(paper)+Color.blue(paper))/10;
        int span=light-low;
        // Stretch faint strokes without thresholding dots or amplifying nearly blank noise.
        if(span>=12&&span<135){
            float factor=Math.min(4f,200f/span);
            return new ReceiptFrame(box,factor,248f-light*factor);
        }
        return new ReceiptFrame(box,standard.gain,standard.offset);
    }
    Bitmap render(Bitmap source){
        float scale=Math.min(2f,Math.min(2600f/source.getHeight(),1600f/source.getWidth()));
        int w=Math.max(1,Math.round(area.width()*scale));
        int h=Math.max(1,Math.round(area.height()*scale));
        Bitmap dst=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        ColorMatrix grey=new ColorMatrix();grey.setSaturation(0f);
        grey.postConcat(new ColorMatrix(new float[]{
            gain,0,0,0,offset, 0,gain,0,0,offset, 0,0,gain,0,offset, 0,0,0,1,0
        }));
        paint.setColorFilter(new ColorMatrixColorFilter(grey));
        new Canvas(dst).drawBitmap(source,area,new Rect(0,0,w,h),paint);
        return dst;
    }
}
