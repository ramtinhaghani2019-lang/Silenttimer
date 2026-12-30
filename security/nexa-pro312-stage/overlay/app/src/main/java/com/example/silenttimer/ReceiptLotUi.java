package com.example.silenttimer;
import android.app.Activity;
import android.text.InputType;
import android.view.View;
import android.widget.*;
import java.math.BigInteger;
import java.util.*;
import java.util.function.Supplier;

/** Native inline reviewed exact-receipt workflow. No automatic ledger or market writes. */
final class ReceiptLotUi {
    private final Activity a;private final LinearLayout page;private final Supplier<List<String>> types;private final Runnable scan;
    ReceiptLotUi(Activity a,LinearLayout page,Supplier<List<String>> types,Runnable scan){this.a=a;this.page=page;this.types=types;this.scan=scan;}
    private String number(BigInteger n){
        String s=n.abs().toString();StringBuilder b=new StringBuilder();if(n.signum()<0)b.append('−');
        for(int i=0;i<s.length();i++){if(i>0&&(s.length()-i)%3==0)b.append('٬');b.append((char)('۰'+s.charAt(i)-'0'));}return b.toString();
    }
    private String money(BigInteger n){return number(n)+" ریال";}
    private String units(BigInteger n){return ReceiptLotMath.quantityText(n);}
    private String time(long millis){return PersianDateUtil.pretty(millis);}
    private String id(){return UUID.randomUUID().toString();}
    private boolean allowed(long token){return page.isShown()&&!a.isFinishing()&&!a.isDestroyed()&&(!NexaStore.lockEnabled(a)||SecurityGate.matches(token));}
    private void line(LinearLayout panel,String text){panel.addView(UiKit.muted(a,text),UiKit.matchWrap(a,3,4));}
    private void title(LinearLayout panel,String text){panel.addView(UiKit.sectionTitle(a,text),UiKit.matchWrap(a,6,5));}
    private Button button(LinearLayout panel,String text,Runnable run){Button b=UiKit.secondaryButton(a,text);b.setOnClickListener(v->run.run());panel.addView(b,UiKit.matchWrap(a,5,5));return b;}
    private void scrollTop(){
        android.view.ViewParent parent=page.getParent();
        while(parent!=null){if(parent instanceof ScrollView){ScrollView sc=(ScrollView)parent;sc.post(()->{if(page.isShown())sc.scrollTo(0,0);});return;}parent=parent.getParent();}
    }
    private void reset(){page.removeAllViews();page.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);scrollTop();}
    private void error(String msg){Toast.makeText(a,msg,Toast.LENGTH_LONG).show();}
    private ReceiptLotCodec.Entry find(List<ReceiptLotCodec.Entry> xs,String id){for(ReceiptLotCodec.Entry x:xs)if(x.lot.purchase.id.equals(id))return x;return null;}
    void render(){
        reset();if(!allowed(SecurityGate.token()))return;
        final List<ReceiptLotCodec.Entry> rows;
        try{rows=ReceiptLotDraft.read(NexaStore.receiptLotsRaw(a));}catch(Exception e){line(page,"سوابق رسید قابل خواندن نیست؛ هیچ داده‌ای تغییر نکرد.");return;}
        line(page,"مبلغ و مقدار واقعی را مستقیماً از رسید وارد کنید. نرخ اعلامی فقط اطلاع‌رسانی است؛ مبلغ قرارداد از ضرب نرخ گرد‌شده محاسبه نمی‌شود.");
        line(page,"این بخش فقط خریدهای ثبت‌شده مطابق رسید را نشان می‌دهد. خریدهای قبلی را دوباره ثبت نکنید. ارزش ثبت‌شدهٔ رسیدها از گزارش دارایی‌های قبلی جداست تا مبلغی دوبار شمرده نشود.");
        button(page,"＋ ثبت خرید مطابق رسید",()->form(null,null));
        button(page,"خواندن تصویر رسید خرید",scan);
        if(rows.isEmpty()){line(page,"هنوز خریدی مطابق رسید ثبت نشده است.");return;}
        LinearLayout overview=UiKit.cardLayout(a);title(overview,"جمع خریدهای مطابق رسید");
        ReceiptLotDraft.Summary portfolio=ReceiptLotDraft.portfolio(rows);
        line(overview,"بهای تمام‌شده موجودی: "+money(portfolio.cost));
        line(overview,"سود یا زیان فروش‌های قطعی: "+money(portfolio.realized));showValue(overview,portfolio);
        page.addView(overview,UiKit.matchWrap(a,5,10));
        for(Map.Entry<String,ReceiptLotDraft.Summary> group:ReceiptLotDraft.groups(rows).entrySet()){
            ReceiptLotDraft.Summary s=group.getValue();LinearLayout card=UiKit.cardLayout(a);
            title(card,group.getKey());line(card,"مقدار باقی‌مانده: "+units(s.units));
            line(card,"بهای تمام‌شده موجودی: "+money(s.cost));line(card,"سود یا زیان فروش‌های قطعی: "+money(s.realized));
            line(card,"کل بهای خریدها: "+money(s.invested));showValue(card,s);
            button(card,"＋ خرید جدید همین دارایی",()->form(null,group.getKey()));
            for(ReceiptLotCodec.Entry e:rows)if(group.getKey().equals(e.group)){
                button(card,(e.label.isEmpty()?"جزئیات خرید":e.label)+" • "+time(e.lot.purchase.actual),()->detail(e.lot.purchase.id));
            }
            page.addView(card,UiKit.matchWrap(a,5,10));
        }
    }
    private String percent(BigInteger profit,BigInteger invested){
        if(invested.signum()==0)return "—";
        return new java.math.BigDecimal(profit).multiply(java.math.BigDecimal.valueOf(100))
            .divide(new java.math.BigDecimal(invested),2,java.math.RoundingMode.HALF_UP).toPlainString()+"٪";
    }
    private void showValue(LinearLayout card,ReceiptLotDraft.Summary s){
        if(s.unknown>0){
            line(card,"ارزش کل نامشخص؛ "+s.unknown+" خرید باز بدون ارزش معتبر برای مقدار فعلی.");
            line(card,"جمع ارزش‌های معتبرِ موجود (ناقص): "+money(s.known));
            line(card,"سود/زیان کل و بازده: نامشخص");
        }else{
            line(card,"جمع آخرین ارزش ثبت‌شده: "+money(s.value()));
            line(card,"سود یا زیان کل: "+money(s.profit())+" • بازده بر کل بهای خرید: "+percent(s.profit(),s.invested));
        }
        if(s.newest>0)line(card,"تاریخ ارزش‌ها: "+time(s.oldest)+(s.oldest==s.newest?"":" تا "+time(s.newest))+"؛ قیمت زنده نیست.");
    }
    private void detail(String purchaseId){
        long token=SecurityGate.token();if(!allowed(token))return;
        ReceiptLotCodec.Entry e;
        try{e=find(ReceiptLotDraft.read(NexaStore.receiptLotsRaw(a)),purchaseId);}catch(Exception ex){render();return;}
        if(e==null){render();return;}reset();
        button(page,"بازگشت به فهرست رسیدها",this::render);
        title(page,e.group);if(!e.label.isEmpty())line(page,e.label);
        ReceiptLotMath.Purchase p=e.lot.purchase;
        line(page,"تاریخ واقعی خرید: "+time(p.actual));line(page,"زمان ثبت: "+time(p.entered));
        line(page,"مقدار خرید: "+units(p.quantity));line(page,"ارزش خرید بدون کارمزد: "+money(p.principal));
        line(page,"کارمزد خرید: "+money(p.fee));line(page,"کل مبلغ پرداختی: "+money(p.gross));
        if(!p.nominalRate.isEmpty())line(page,"نرخ اعلامی رسید (ریال): "+p.nominalRate);
        line(page,"نرخ مؤثر بدون کارمزد (تقریبی، ریال): "+p.derivedRate().stripTrailingZeros().toPlainString());
        if(!e.note.isEmpty())line(page,e.note);
        title(page,"موجودی باقی‌مانده");line(page,"مقدار: "+units(e.lot.remaining));line(page,"بهای تمام‌شده: "+money(e.lot.openCost()));
        line(page,"سود یا زیان قطعی: "+money(e.lot.realized));
        ReceiptLotMark current=ReceiptLotMark.current(e);BigInteger value=ReceiptLotMark.currentValue(e);
        if(value!=null){line(page,"آخرین ارزش معتبر برای مقدار فعلی: "+money(value));
            if(current!=null)line(page,"تاریخ ارزش: "+time(current.actual)+" • ثبت دستی، نه قیمت زنده");
            line(page,"سود یا زیان نگهداری: "+money(value.subtract(e.lot.openCost())));
            line(page,"سود یا زیان کل: "+money(ReceiptLotMark.currentProfit(e))+" • بازده: "+percent(ReceiptLotMark.currentProfit(e),e.lot.purchase.gross));
        }else line(page,e.marks.isEmpty()?"ارزش فعلی هنوز ثبت نشده است.":"ارزش قبلی مربوط به مقدار پیش از فروش است؛ برای مقدار باقی‌مانده ارزش جدید ثبت کنید.");
        if(e.lot.remaining.signum()>0){
            button(page,"ثبت ارزش فعلی مقدار باقی‌مانده",()->markForm(purchaseId));
            button(page,"ثبت فروش مطابق رسید",()->form(purchaseId,null));
        }
        if(!e.marks.isEmpty()){
            title(page,"سوابق ثبت ارزش دستی");
            for(ReceiptLotMark m:e.marks)line(page,time(m.actual)+" • "+money(m.value)+" • مقدار "+units(m.quantity)+(m==current?" • آخرین معتبر":" • تاریخی"));
        }
        title(page,"تاریخچه فروش‌ها");
        List<ReceiptLotMath.Applied> events=new ArrayList<>(e.lot.events);
        // Actual historical date order; allocation is computed in reviewed recording order.
        events.sort(Comparator.comparingLong(x->x.sale.actual));
        for(ReceiptLotMath.Applied x:events){
            LinearLayout card=UiKit.cardLayout(a);line(card,"تاریخ واقعی: "+time(x.sale.actual));line(card,"زمان ثبت: "+time(x.sale.entered));
            line(card,"مقدار: "+units(x.sale.quantity));line(card,"ارزش ناخالص فروش: "+money(x.sale.gross));
            line(card,"کارمزد: "+money(x.sale.fee));line(card,"دریافت خالص: "+money(x.sale.net));
            if(!x.sale.nominalRate.isEmpty())line(card,"نرخ اعلامی (ریال): "+x.sale.nominalRate);
            line(card,"بهای خرید تخصیص‌یافته: "+money(x.principal.add(x.fee)));
            line(card,"سود یا زیان قطعی: "+money(x.profit));page.addView(card,UiKit.matchWrap(a,4,6));
        }
        if(events.isEmpty())line(page,"هنوز فروشی ثبت نشده است.");
    }
    private EditText field(LinearLayout box,String label,String hint,int keyboard){
        TextView t=UiKit.fieldLabel(a,label);box.addView(t);
        EditText e=new EditText(a);e.setId(View.generateViewId());t.setLabelFor(e.getId());e.setContentDescription(label);
        e.setInputType(InputType.TYPE_CLASS_TEXT);
        // Keep pasted raw text; never filter signs, separators or invalid decimals silently.
        if(keyboard!=0)e.setRawInputType(keyboard);
        UiKit.styleField(a,e,hint);box.addView(e,UiKit.matchWrap(a));return e;
    }
    private String raw(EditText e){return e.getText().toString();}
    void scannedPurchase(AssetReceiptParser.Result receipt){
        if(receipt==null||receipt.isSale||!allowed(SecurityGate.token()))return;
        form(null,receipt.assetType,receipt);
    }
    private void form(String purchaseId,String selectedGroup){form(purchaseId,selectedGroup,null);}
    private void form(String purchaseId,String selectedGroup,AssetReceiptParser.Result scanned){
        final long token=SecurityGate.token();if(!allowed(token))return;
        final String before;final List<ReceiptLotCodec.Entry> rows;
        try{before=NexaStore.receiptLotsRaw(a);rows=ReceiptLotDraft.read(before);}catch(Exception ex){render();return;}
        final ReceiptLotCodec.Entry existing=purchaseId==null?null:find(rows,purchaseId);
        if(purchaseId!=null&&existing==null){render();return;}
        final boolean sale=existing!=null;reset();
        LinearLayout form=new LinearLayout(a);form.setOrientation(LinearLayout.VERTICAL);page.addView(form,UiKit.matchWrap(a));
        Runnable back=()->{if(sale)detail(purchaseId);else render();};
        button(form,"انصراف و بازگشت",back);title(form,sale?"ثبت فروش مطابق رسید":"ثبت خرید مطابق رسید");
        EditText group=null,name=null,note=null;
        if(!sale){
            group=field(form,"نوع دارایی / نام گروه","مانند نام صندوق یا دارایی",0);
            if(selectedGroup!=null)group.setText(selectedGroup);
            final EditText groupField=group;
            List<String> options=new ArrayList<>(types.get());for(ReceiptLotCodec.Entry r:rows)if(!options.contains(r.group))options.add(r.group);
            if(!options.isEmpty()){
                Spinner picker=UiKit.styledSpinner(a);ArrayList<String> selection=new ArrayList<>();selection.add("انتخاب نوع موجود (اختیاری)");selection.addAll(options);
                picker.setAdapter(R03PlannerUi.plannerAdapter(a,android.R.layout.simple_spinner_item,selection));
                form.addView(picker,UiKit.matchWrap(a,4,4));button(form,"استفاده از نوع انتخاب‌شده",()->{int i=picker.getSelectedItemPosition();if(i>0)groupField.setText(selection.get(i));});
            }
            name=field(form,"عنوان خرید (اختیاری)","عنوان",0);note=field(form,"یادداشت (اختیاری)","توضیحات",0);
        }else line(form,existing.group+" • مقدار قابل فروش: "+units(existing.lot.remaining));
        final EditText groupField=group,nameField=name,noteField=note;
        final EditText qty=field(form,"مقدار دقیق واحد","حداکثر ۸ رقم اعشار",InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
        final RadioGroup choice=new RadioGroup(a);choice.setOrientation(RadioGroup.VERTICAL);
        final RadioButton base=new RadioButton(a),total=new RadioButton(a);
        base.setId(View.generateViewId());total.setId(View.generateViewId());base.setText(sale?"ارزش ناخالص فروش (پیش از کارمزد)":"ارزش خرید (بدون کارمزد)");
        total.setText(sale?"مبلغ خالص دریافتی (پس از کارمزد)":"کل مبلغ پرداختی (با کارمزد)");
        base.setTextColor(R03HomeUi.text(a));total.setTextColor(R03HomeUi.text(a));
        base.setMinHeight(UiKit.dp(a,48));total.setMinHeight(UiKit.dp(a,48));choice.addView(base);choice.addView(total);form.addView(choice,UiKit.matchWrap(a));
        final EditText amount=field(form,"مبلغ مطابق گزینه بالا (ریال)","عدد صحیح بدون جداکننده",InputType.TYPE_CLASS_NUMBER);
        final EditText fee=field(form,"کارمزد همان معامله (ریال)","اگر ندارد ۰ وارد کنید",InputType.TYPE_CLASS_NUMBER);
        final EditText rate=field(form,"قیمت اعلامی هر واحد (اختیاری، ریال)","حداکثر ۱۲ رقم اعشار",InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
        line(form,"ریال وارد کنید، نه تومان. نرخ اعلامی مبنای محاسبه مبلغ نیست.");
        final long[] date={System.currentTimeMillis()};
        final boolean[] dateReviewed={scanned==null};
        if(scanned!=null){
            qty.setText(scanned.netQuantity);amount.setText(scanned.amountRial);
            fee.setText(scanned.cashFeeRial);rate.setText(scanned.unitPriceRial);
            if(!scanned.tracking.isEmpty())noteField.setText("کد رسید: "+scanned.tracking);
            if(scanned.hasDate){date[0]=PersianDateUtil.toMillis(scanned.jalaliYear,scanned.jalaliMonth,scanned.jalaliDay,scanned.hour,scanned.minute);dateReviewed[0]=true;}
        }
        final Button dateBtn=UiKit.secondaryButton(a,dateReviewed[0]?"تاریخ واقعی معامله: "+time(date[0]):"تاریخ واقعی معامله را انتخاب کنید");form.addView(dateBtn,UiKit.matchWrap(a,5,5));
        dateBtn.setOnClickListener(v->{if(allowed(token))PersianDatePickerHelper.pickFinancialDateTime(a,date[0],"تاریخ و ساعت واقعی معامله",ms->{if(allowed(token)&&form.getParent()==page){date[0]=ms;dateReviewed[0]=true;dateBtn.setText("تاریخ واقعی معامله: "+time(ms));}});});
        final CheckBox confirmedNew=new CheckBox(a);
        confirmedNew.setTextColor(R03HomeUi.text(a));
        confirmedNew.setText("این یک خرید جدید است و قبلاً در دارایی‌ها ثبت نشده است.");
        if(!sale)form.addView(confirmedNew,UiKit.matchWrap(a,6,6));
        final String eventId=id();
        button(form,"بررسی پیش از ثبت",()->{
            if(!allowed(token)||form.getParent()!=page)return;
            try{
                if(!dateReviewed[0]){error("تاریخ واقعی معامله را انتخاب کنید.");return;}
                if(!sale&&!confirmedNew.isChecked()){error("جدید بودن خرید را بررسی و تأیید کنید.");return;}
                if(choice.getCheckedRadioButtonId()==-1){error("نوع مبلغ رسید را انتخاب کنید.");return;}
                boolean totalMode=choice.getCheckedRadioButtonId()==total.getId();
                long now=System.currentTimeMillis();
                ReceiptLotDraft draft=sale?ReceiptLotDraft.sell(before,purchaseId,eventId,raw(qty),raw(amount),raw(fee),raw(rate),totalMode,date[0],now):
                    ReceiptLotDraft.buy(before,eventId,raw(groupField).trim(),raw(nameField).trim(),raw(noteField),raw(qty),raw(amount),raw(fee),raw(rate),totalMode,date[0],now);
                review(form,draft,token,back);
            }catch(Exception invalid){error("مقدار دقیق، مبلغ صحیح ریال، کارمزد، نوع و تاریخ را بررسی کنید؛ فروش بیش از موجودی مجاز نیست.");}
        });
    }
    private void markForm(String purchaseId){
        long token=SecurityGate.token();if(!allowed(token))return;
        final String before;final ReceiptLotCodec.Entry existing;
        try{before=NexaStore.receiptLotsRaw(a);existing=find(ReceiptLotDraft.read(before),purchaseId);}catch(Exception ex){render();return;}
        if(existing==null||existing.lot.remaining.signum()==0){render();return;}
        reset();LinearLayout form=new LinearLayout(a);form.setOrientation(LinearLayout.VERTICAL);page.addView(form,UiKit.matchWrap(a));
        Runnable back=()->detail(purchaseId);button(form,"انصراف و بازگشت",back);title(form,"ارزش دستی "+existing.group);
        line(form,"مقدار موجودی همین خرید: "+units(existing.lot.remaining));
        line(form,"فقط ارزش مجموع مقدار باقی‌مانده همین خرید را وارد کنید؛ مبلغ سایر خریدها یا وجوه برداشت‌شده را اضافه نکنید.");
        EditText amount=field(form,"ارزش کل مقدار باقی‌مانده (ریال)","عدد صحیح؛ صفر هم مجاز است",InputType.TYPE_CLASS_NUMBER);
        final long[] date={System.currentTimeMillis()};Button choose=UiKit.secondaryButton(a,"تاریخ اندازه‌گیری: "+time(date[0]));form.addView(choose,UiKit.matchWrap(a,5,5));
        choose.setOnClickListener(v->{if(allowed(token))PersianDatePickerHelper.pickFinancialDateTime(a,date[0],"زمان اندازه‌گیری ارزش",ms->{if(allowed(token)&&form.getParent()==page){date[0]=ms;choose.setText("تاریخ اندازه‌گیری: "+time(ms));}});});
        String markId=id();
        button(form,"بررسی ارزش",()->{if(!allowed(token)||form.getParent()!=page)return;
            try{review(form,ReceiptLotDraft.mark(before,purchaseId,markId,raw(amount),date[0],System.currentTimeMillis()),token,back);}
            catch(Exception invalid){error("ارزش صحیح ریال و تاریخ معتبر پس از خرید و فروش‌ها را وارد کنید.");}
        });
    }
    private void review(LinearLayout form,ReceiptLotDraft draft,long token,Runnable back){
        form.setVisibility(View.GONE);
        LinearLayout review=new LinearLayout(a);review.setOrientation(LinearLayout.VERTICAL);page.addView(review,UiKit.matchWrap(a));scrollTop();
        title(review,"تأیید نهایی، "+draft.result.group);
        if(draft.mark!=null){
            ReceiptLotMark m=draft.mark;line(review,"تاریخ اندازه‌گیری: "+time(m.actual));line(review,"مقدار باقی‌مانده: "+units(m.quantity));
            line(review,"ارزش دستی جدید: "+money(m.value));line(review,"بهای موجودی: "+money(draft.result.lot.openCost()));
            line(review,"سود یا زیان کل بر اساس این ثبت: "+money(ReceiptLotMark.currentProfit(draft.result)));
            line(review,"پس از ثبت فروش جدید، این ارزش دیگر برای مقدار باقی‌مانده معتبر نیست.");
        }else if(draft.sale==null){
            ReceiptLotMath.Purchase p=draft.result.lot.purchase;line(review,"تاریخ: "+time(p.actual));line(review,"مقدار: "+units(p.quantity));line(review,"ارزش خرید: "+money(p.principal));
            line(review,"کارمزد: "+money(p.fee));line(review,"کل مبلغ پرداختی: "+money(p.gross));if(!p.nominalRate.isEmpty())line(review,"نرخ اعلامی: "+p.nominalRate+" ریال");
        }else{
            ReceiptLotMath.Applied e=draft.sale;line(review,"تاریخ: "+time(e.sale.actual));line(review,"مقدار فروش: "+units(e.sale.quantity));line(review,"ارزش ناخالص فروش: "+money(e.sale.gross));line(review,"کارمزد: "+money(e.sale.fee));
            line(review,"دریافت خالص: "+money(e.sale.net));line(review,"سود یا زیان قطعی: "+money(e.profit));line(review,"موجودی پس از فروش: "+units(e.remaining));if(!e.sale.nominalRate.isEmpty())line(review,"نرخ اعلامی: "+e.sale.nominalRate+" ریال");
        }
        if(draft.mark==null&&draft.sale==null){
            boolean duplicate=false;
            ReceiptLotMath.Purchase current=draft.result.lot.purchase;
            for(NexaStore.AssetEntry prior:NexaStore.assets(a)){
                if(!draft.result.note.isEmpty()&&draft.result.note.startsWith("کد رسید: ")&&prior.note!=null&&prior.note.contains(draft.result.note))duplicate=true;
                if(draft.result.group.equals(prior.type)&&Math.abs(prior.amount-new java.math.BigDecimal(current.quantity,8).doubleValue())<0.0000005)duplicate=true;
            }
            for(ReceiptLotCodec.Entry prior:ReceiptLotDraft.read(draft.before)){
                if(!draft.result.note.isEmpty()&&draft.result.note.startsWith("کد رسید: ")&&draft.result.note.equals(prior.note))duplicate=true;
                if(draft.result.group.equals(prior.group)&&current.quantity.equals(prior.lot.purchase.quantity)&&current.gross.equals(prior.lot.purchase.gross))duplicate=true;
            }
            if(duplicate)line(review,"هشدار: ثبت قبلی مشابه پیدا شد. برای جلوگیری از دوباره‌شماری، فقط اگر معامله واقعاً جدید است ادامه دهید.");
        }
        line(review,"در دفتر درآمد و هزینه ثبت خودکار انجام نمی‌شود. این نسخه ثبت قطعی را بدون حذف یا ویرایش نگه می‌دارد.");
        button(review,"بازگشت و اصلاح",()->{if(review.getParent()==page){page.removeView(review);form.setVisibility(View.VISIBLE);}});
        final boolean[] saved={false};
        button(review,"ثبت قطعی",()->{
            if(saved[0]||review.getParent()!=page||!allowed(token))return;saved[0]=true;
            if(NexaStore.replaceReceiptLots(a,draft.before,draft.replacement,token))detail(draft.result.lot.purchase.id);
            else{error("ثبت نشد؛ داده یا نشست تغییر کرده است. دوباره بررسی کنید.");back.run();}
        });
    }
}
