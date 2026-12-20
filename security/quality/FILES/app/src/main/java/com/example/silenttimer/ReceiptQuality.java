package com.example.silenttimer;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;

/** Local heuristics, never a probability or proof of a financial value. */
final class ReceiptQuality {
    final float slope;
    final String issue;
    private ReceiptQuality(float degrees,String message){ slope=degrees; issue=message; }

    static ReceiptQuality inspect(Bitmap input){
        int width=input.getWidth(),height=input.getHeight();
        if(width<240||height<160)return new ReceiptQuality(0,"وضوح تصویر پایین است. از نسخه اصلی رسید استفاده کن.");
        double ratio=Math.min(1,640.0/Math.max(width,height));
        int w=(int)Math.round(width*ratio),h=(int)Math.round(height*ratio);
        if(w<100||h<80)return new ReceiptQuality(0,"تصویر خیلی باریک است. کادر رسید را بررسی کن.");
        Bitmap sample=Bitmap.createScaledBitmap(input,w,h,true);
        int[] pixels=new int[w*h];
        try{ sample.getPixels(pixels,0,w,0,0,w,h); }
        finally{if(sample!=input)sample.recycle();}
        int[] hist=new int[256];
        for(int i=0;i<pixels.length;i++){
            int c=pixels[i];
            int lum=(3*Color.red(c)+6*Color.green(c)+Color.blue(c))/10;
            pixels[i]=lum;hist[lum]++;
        }
        int low=0,high=255,min=pixels.length/200,total=0;
        while(low<255 && (total+=hist[low])<min)low++;
        total=0;
        while(high>0 && (total+=hist[high])<min)high--;
        if(high-low<55)return new ReceiptQuality(0,"نوشته‌ها کم‌رنگ یا نامشخص‌اند. نور و بازتاب روی رسید را بررسی کن.");
        int[] points=new int[pixels.length];
        int count=0,sharp=0;
        int threshold=Math.max(12,(high-low)/6);
        for(int y=2;y<h-2;y++)for(int x=2;x<w-2;x++){
            int i=y*w+x,dy=Math.abs(pixels[i]-pixels[i-w]);
            if(Math.max(dy,Math.abs(pixels[i]-pixels[i-1]))>=Math.max(42,(high-low)*.38))sharp++;
            if(dy>=threshold)points[count++]=i;
        }
        if(sharp<pixels.length/500)return new ReceiptQuality(0,"لبه‌های نوشته واضح نیستند. عکس واضح‌تری بگیر.");
        if(count<w||count>pixels.length/4)return new ReceiptQuality(0,"ردیف‌های رسید واضح نیستند. کادر و اعداد را بررسی کن.");
        // Project horizontal edges over small angles. A single border cannot
        // justify rotation. Require several separated rows and a distinct peak.
        double[] scores=new double[33];
        int[] support=new int[33],bins=new int[h+200];
        int best=16;
        for(int a=0;a<scores.length;a++){
            double k=Math.tan(Math.toRadians((a-16)*.5));
            java.util.Arrays.fill(bins,0);
            for(int i=0;i<count;i++){
                int p=points[i];
                bins[p/w+100-(int)Math.round((p%w-w/2)*k)]++;
            }
            int last=-20;
            for(int y=1;y<bins.length-1;y++){
                int sum=bins[y-1]+bins[y]+bins[y+1];
                scores[a]+=(double)sum*sum;
                if(sum>=w*.22 && y-last>=10){support[a]++;last=y;}
            }
            if(scores[a]>scores[best])best=a;
        }
        float angle=(best-16)*.5f;
        if(Math.abs(angle)<1)return new ReceiptQuality(0,"");
        double rival=0;
        for(int i=0;i<scores.length;i++)if(Math.abs(i-best)>=3)rival=Math.max(rival,scores[i]);
        if(Math.abs(angle)>6||support[best]<3||scores[best]<scores[16]*1.18||scores[best]<rival*1.08)
            return new ReceiptQuality(0,"زاویه تصویر قطعی نیست. رسید را از روبه‌رو بگیر.");
        return new ReceiptQuality(angle,"");
    }

    Bitmap straighten(Bitmap src){
        if(slope==0)return src;
        int w=src.getWidth(),h=src.getHeight();
        double rad=Math.toRadians(Math.abs(slope)),c=Math.cos(rad),s=Math.sin(rad);
        int outW=(int)Math.ceil(w*c+h*s),outH=(int)Math.ceil(h*c+w*s);
        if((long)outW*outH>6500000L)return src;
        Bitmap output=Bitmap.createBitmap(outW,outH,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(output);
        canvas.drawColor(Color.WHITE);
        canvas.translate(outW/2f,outH/2f);
        canvas.rotate(-slope);
        canvas.drawBitmap(src,-w/2f,-h/2f,new Paint(Paint.FILTER_BITMAP_FLAG));
        return output;
    }
    static String warning(String issue,boolean complete,int fields){
        if(!issue.isEmpty())return issue;
        if(fields==0)return "هیچ عددی تأیید نشد. عکس واضح‌تری بگیر یا اطلاعات را دستی وارد کن.";
        if(!complete)return "بخشی از اطلاعات رسید تأیید نشد. اعداد و تاریخ را با تصویر اصلی تطبیق بده.";
        return "";
    }
}
