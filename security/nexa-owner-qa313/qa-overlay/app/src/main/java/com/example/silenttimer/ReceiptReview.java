package com.example.silenttimer;

import android.app.*;
import android.content.Context;
import android.graphics.Bitmap;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.math.BigDecimal;
import java.util.function.Consumer;

final class ReceiptReview {
    static String[] values(AssetReceiptParser.Result r){
        return new String[]{r.amountRial,r.netQuantity,r.unitPriceRial,r.cashFeeRial};
    }
    static String number(String input,int field){
        String s=AssetReceiptParser.ascii(input.trim()).replace('٬',',').replace('٫','.');
        if(s.isEmpty())return "";
        if(s.length()>32||!s.matches("(?:[0-9]{1,15}|[0-9]{1,3}(?:,[0-9]{3}){1,4})(?:[.][0-9]{1,9})?"))return null;
        BigDecimal n=new BigDecimal(s.replace(",",""));
        if(n.signum()==0 && field!=3)return null;
        return n.stripTrailingZeros().toPlainString();
    }
    static boolean mismatch(String[] v){
        for(String s:v)if(s.isEmpty())return false;
        BigDecimal paid=new BigDecimal(v[0]);
        BigDecimal total=new BigDecimal(v[1]).multiply(new BigDecimal(v[2])).add(new BigDecimal(v[3]));
        return total.subtract(paid).abs().compareTo(paid.multiply(new BigDecimal("0.005")).max(BigDecimal.ONE))>0;
    }
    private static String exactNumber(String input,int field){
        if(input.trim().isEmpty())return "";
        try{
            String s=ReceiptLotMath.asciiDigits(input.trim());
            if(field==1)return ReceiptLotMath.quantityText(ReceiptLotMath.units(s));
            if(field==2)return ReceiptLotMath.nominal(s);
            return ReceiptLotMath.rials(s,field==0).toString();
        }catch(RuntimeException invalid){return null;}
    }
    static Bitmap preview(Bitmap input){
        int w=input.getWidth(),h=input.getHeight();
        double f=Math.min(1,1440.0/Math.max(w,h));
        if(f==1)return input.copy(Bitmap.Config.ARGB_8888,false);
        return Bitmap.createScaledBitmap(input,Math.max(1,(int)Math.round(w*f)),Math.max(1,(int)Math.round(h*f)),true);
    }
    static AssetReceiptParser.Result draft(AssetReceiptParser.Result source,String[] v){
        AssetReceiptParser.Result r=new AssetReceiptParser.Result();
        r.assetType=source.assetType;r.group=source.group;r.tracking=source.tracking;
        r.hasDate=source.hasDate;r.jalaliYear=source.jalaliYear;r.jalaliMonth=source.jalaliMonth;
        r.jalaliDay=source.jalaliDay;r.hour=source.hour;r.minute=source.minute;
        r.amountRial=v[0];r.netQuantity=v[1];r.unitPriceRial=v[2];r.cashFeeRial=v[3];
        return r;
    }
    static AssetReceiptParser.Result confirmedDraft(AssetReceiptParser.Result source,String[] v,
            boolean dateApproved,boolean trackingApproved){
        AssetReceiptParser.Result r=draft(source,v);
        r.hasDate=dateApproved&&ReceiptReviewMetadata.validDate(source.hasDate,source.jalaliYear,
            source.jalaliMonth,source.jalaliDay,source.hour,source.minute);
        if(!r.hasDate){r.jalaliYear=0;r.jalaliMonth=0;r.jalaliDay=0;r.hour=0;r.minute=0;}
        r.tracking=ReceiptReviewMetadata.selectedTracking(source.tracking,trackingApproved);
        return r;
    }
    private static TextView line(Context c,String s,int color){
        TextView t=UiKit.muted(c,s);t.setTextColor(color);t.setTextSize(14);
        t.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);t.setGravity(Gravity.START);t.setSingleLine(false);t.setMaxLines(12);return t;
    }
    // Constructed only in code with a reviewed receipt, never inflated from XML.
    @android.annotation.SuppressLint("ViewConstructor")
    static final class Fields extends LinearLayout {
        final EditText[] inputs=new EditText[4];
        final TextView[] marks=new TextView[4];
        final TextView warning;
        final CheckBox confirmDate,confirmTracking;
        final boolean exact;
        Fields(Context c,AssetReceiptParser.Result trusted,String caution,String detail){this(c,trusted,caution,detail,false);}
        Fields(Context c,AssetReceiptParser.Result trusted,String caution,String detail,boolean exact){
            super(c);this.exact=exact;setOrientation(VERTICAL);setLayoutDirection(LAYOUT_DIRECTION_RTL);
            setImportantForAutofill(IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
            String[] original=values(trusted);
            String[] labels={exact?"مبلغ درج‌شده در رسید (ریال)":"مبلغ پرداختی (ریال)","مقدار خالص","قیمت هر واحد (ریال)","کارمزد (ریال)"};
            if(!caution.isEmpty())addView(line(c,caution,UiKit.GOLD));
            addView(line(c,detail,UiKit.MUTED),UiKit.matchWrap(c,4,6));
            for(int i=0;i<4;i++){
                final int index=i;
                LinearLayout row=new LinearLayout(c);row.setGravity(Gravity.CENTER_VERTICAL);
                TextView label=line(c,labels[i],UiKit.TEXT);
                TextView mark=marks[i]=line(c,"",UiKit.GOLD);
                row.addView(label,new LinearLayout.LayoutParams(0,-2,1));row.addView(mark);
                addView(row,UiKit.matchWrap(c,10,4));
                EditText field=inputs[i]=UiKit.styleField(c,new EditText(c),"از روی رسید وارد کن");
                field.setId(View.generateViewId());label.setLabelFor(field.getId());
                field.setSaveEnabled(false);field.setSingleLine(true);
                field.setRawInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
                field.setTextDirection(TEXT_DIRECTION_LTR);
                field.addTextChangedListener(new TextWatcher(){
                    public void beforeTextChanged(CharSequence s,int a,int b,int d){}
                    public void onTextChanged(CharSequence s,int a,int b,int d){}
                    public void afterTextChanged(Editable s){
                        String val=s.toString().trim();
                        boolean manual=!val.equals(original[index]);
                        boolean ok=!manual&&caution.isEmpty();
                        mark.setText(val.isEmpty()?"نیاز به تکمیل":manual?"ویرایش دستی":ok?"تطبیق عددی":"نیاز به بررسی");
                        mark.setTextColor(val.isEmpty()?UiKit.GOLD:manual?UiKit.CYAN:ok?UiKit.TEAL:UiKit.GOLD);
                    }
                });
                field.setText(original[i]);addView(field,UiKit.matchWrap(c,0,2));
            }
            boolean dateValid=ReceiptReviewMetadata.validDate(trusted.hasDate,trusted.jalaliYear,
                trusted.jalaliMonth,trusted.jalaliDay,trusted.hour,trusted.minute);
            confirmDate=new CheckBox(c);confirmDate.setSaveEnabled(false);confirmDate.setTextColor(UiKit.TEXT);
            confirmDate.setMinHeight(UiKit.dp(c,48));confirmDate.setChecked(false);
            confirmDate.setText(dateValid?"تاریخ پیشنهادی را با تصویر تطبیق دادم: "+trusted.jalaliYear+"/"+trusted.jalaliMonth+"/"+trusted.jalaliDay+"  "+String.format(java.util.Locale.US,"%02d:%02d",trusted.hour,trusted.minute):"تاریخ معتبر خوانده نشد؛ در فرم خرید انتخاب کن.");
            confirmDate.setEnabled(dateValid);addView(confirmDate,UiKit.matchWrap(c,12,4));
            boolean trackingValid=ReceiptReviewMetadata.validTracking(trusted.tracking);
            confirmTracking=new CheckBox(c);confirmTracking.setSaveEnabled(false);confirmTracking.setTextColor(UiKit.TEXT);
            confirmTracking.setMinHeight(UiKit.dp(c,48));confirmTracking.setChecked(false);
            confirmTracking.setText(trackingValid?"کد رسید را بررسی کردم و مایلم در یادداشت ذخیره شود: "+trusted.tracking:"کد رسید معتبر برای انتقال موجود نیست.");
            confirmTracking.setEnabled(trackingValid);addView(confirmTracking,UiKit.matchWrap(c,2,4));
            addView(line(c,exact?"هیچ مبلغی از ضرب مقدار و نرخ ساخته نمی‌شود. همهٔ اعداد را از تصویر بررسی یا اصلاح کنید. در فرم بعد مشخص کنید مبلغ درج‌شده بدون کارمزد است یا شامل کارمزد؛ هنوز چیزی ذخیره نمی‌شود.":"انتخاب تاریخ و کد رسید اختیاری است؛ تاریخ تأییدنشده باید در فرم خرید دستی تعیین شود. مبنای ثبت مقدار خالص است. برای محاسبه از مبلغ، مقدار خالص را خالی بگذار. انتقال، جایگزین پیش‌نویس فعلی می‌شود؛ هنوز خرید ثبت نمی‌شود.",UiKit.MUTED));
            warning=line(c,"",UiKit.RED);warning.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
            addView(warning,UiKit.matchWrap(c,8,8));
        }
        String[] checked(){
            warning.setText("");
            String[] v=new String[4];
            for(int i=0;i<4;i++){
                v[i]=exact?exactNumber(inputs[i].getText().toString(),i):number(inputs[i].getText().toString(),i);
                if(v[i]==null){inputs[i].setError("عدد یا جداکننده را بررسی کن");inputs[i].requestFocus();return null;}
            }
            if(!exact&&!v[0].isEmpty()&&!v[3].isEmpty()&&new BigDecimal(v[0]).compareTo(new BigDecimal(v[3]))<=0){
                inputs[3].setError("کارمزد باید کمتر از مبلغ پرداختی باشد");inputs[3].requestFocus();return null;
            }
            if(!exact&&mismatch(v)){
                warning.setText("مبلغ با مقدار خالص × قیمت واحد + کارمزد سازگار نیست. عددها را اصلاح کن یا فیلد نامطمئن را خالی بگذار.");
                return null;
            }
            return v;
        }
    }
    static Dialog open(Activity a,Bitmap bitmap,AssetReceiptParser.Result trusted,String caution,String detail,
            Consumer<AssetReceiptParser.Result> submit){
        return open(a,bitmap,trusted,caution,detail,false,submit);
    }
    static Dialog open(Activity a,Bitmap bitmap,AssetReceiptParser.Result trusted,String caution,String detail,
            boolean exact, Consumer<AssetReceiptParser.Result> submit){
        Dialog dialog=NexaOwnerQaPilotCapture.dialog(a,android.R.style.Theme_Material_NoActionBar);
        Window window=dialog.getWindow();
        NexaQaCapturePolicy.protect(window);
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        LinearLayout root=new LinearLayout(a);root.setOrientation(LinearLayout.VERTICAL);
        root.setFitsSystemWindows(true);root.setBackgroundColor(UiKit.BG_1);root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        int pad=UiKit.dp(a,14);root.setPadding(pad,pad,pad,pad);
        root.addView(UiKit.header(a,"بازبینی رسید خرید",v->dialog.cancel()));
        boolean wide=a.getResources().getConfiguration().screenWidthDp>=600;
        LinearLayout body=new LinearLayout(a);body.setOrientation(wide?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        root.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        ImageView photo=new ImageView(a);photo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        photo.setBackground(UiKit.rounded(a,UiKit.CARD_1,12));photo.setImageBitmap(bitmap);
        photo.setContentDescription("تصویر اصلی رسید، برای بزرگ‌نمایی لمس کن");
        photo.setSaveEnabled(false);
        body.addView(photo,wide?new LinearLayout.LayoutParams(0,-1,1):new LinearLayout.LayoutParams(-1,0,0.36f));
        ScrollView scroll=new ScrollView(a);scroll.setPadding(pad,0,pad,0);
        Fields fields=new Fields(a,trusted,caution,detail,exact);
        scroll.addView(fields);
        body.addView(scroll,wide?new LinearLayout.LayoutParams(0,-1,1):new LinearLayout.LayoutParams(-1,0,.64f));
        Button zoom=UiKit.secondaryButton(a,"بزرگ‌نمایی");
        Button transfer=UiKit.primaryButton(a,"انتقال به فرم");
        LinearLayout actions=new LinearLayout(a);
        actions.addView(zoom,new LinearLayout.LayoutParams(0,-2,1));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1.25f);lp.setMarginStart(UiKit.dp(a,8));
        actions.addView(transfer,lp);root.addView(actions,UiKit.matchWrap(a,8,0));
        zoom.setOnClickListener(v->{
            boolean expand=scroll.getVisibility()==View.VISIBLE;
            scroll.setVisibility(expand?View.GONE:View.VISIBLE);
            transfer.setVisibility(expand?View.GONE:View.VISIBLE);
            zoom.setText(expand?"بازگشت به اعداد":"بزرگ‌نمایی");
            photo.setContentDescription(zoom.getText());
            a.getSystemService(android.view.inputmethod.InputMethodManager.class).hideSoftInputFromWindow(photo.getWindowToken(),0);
        });
        photo.setOnClickListener(v->zoom.performClick());
        transfer.setOnClickListener(v->{
            String[] values=fields.checked();
            if(values==null){
                if(fields.warning.length()>0)scroll.post(()->scroll.fullScroll(View.FOCUS_DOWN));
                return;
            }
            transfer.setEnabled(false);
            dialog.dismiss();submit.accept(confirmedDraft(trusted,values,fields.confirmDate.isChecked(),fields.confirmTracking.isChecked()));
        });
        dialog.setContentView(root);
        dialog.setOnDismissListener(d->photo.setImageDrawable(null));
        dialog.show();window.setLayout(-1,-1);
        return dialog;
    }
}
