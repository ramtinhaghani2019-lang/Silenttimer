package com.example.silenttimer;

import android.app.*;
import android.text.InputType;
import android.view.View;
import android.widget.*;
import java.math.BigInteger;
import java.util.*;

/** Independent amount-only fund UI. No market lookup or finance-ledger writes. */
final class CashValueFundUi {
    private final Activity a;
    private final LinearLayout page;
    CashValueFundUi(Activity a,LinearLayout page){this.a=a;this.page=page;}
    private String money(BigInteger value){
        String raw=value.abs().toString();StringBuilder result=new StringBuilder();
        if(value.signum()<0)result.append('−');
        for(int i=0;i<raw.length();i++){
            if(i>0&&(raw.length()-i)%3==0)result.append('٬');
            result.append((char)('۰'+raw.charAt(i)-'0'));
        }
        return result+" ریال";
    }
    private String money(long value){return money(BigInteger.valueOf(value));}
    private void line(LinearLayout panel,String text){panel.addView(UiKit.muted(a,text),UiKit.matchWrap(a,3,4));}
    private void button(LinearLayout panel,String text,Runnable action){
        Button b=UiKit.secondaryButton(a,text);b.setOnClickListener(v->action.run());panel.addView(b,UiKit.matchWrap(a,5,5));
    }
    private String label(CashValueFund.Kind k){
        switch(k){case CONTRIBUTION:return "واریز سرمایه";case WITHDRAWAL:return "برداشت خالص";case DISTRIBUTION:return "سود نقدی دریافتی";default:return "به‌روزرسانی ارزش";}
    }
    private boolean allowed(long token){return !a.isFinishing()&&!a.isDestroyed()&&(!NexaStore.lockEnabled(a)||SecurityGate.matches(token));}
    private List<CashValueFund> read(String raw)throws Exception{return CashValueFundCodec.decode(raw==null?"[]":raw);}
    void render(){
        page.removeAllViews();page.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        if(!allowed(SecurityGate.token()))return;
        String raw;
        List<CashValueFund> funds;
        try{raw=NexaStore.cashFundsRaw(a);funds=read(raw);}catch(Exception e){line(page,"اطلاعات صندوق‌ها قابل خواندن نیست؛ هیچ داده‌ای تغییر نکرد.");return;}
        line(page,"ثبت مبلغ واقعی صندوق بدون تعداد واحد. گزارش مبلغی جدا از دارایی‌های واحدی و دفتر حساب است. رویداد ثبت‌شده در این نسخه قابل حذف یا ویرایش نیست؛ پیش از تأیید، مبلغ و تاریخ را بررسی کنید.");
        BigInteger value=BigInteger.ZERO,profit=BigInteger.ZERO;
        for(CashValueFund f:funds){value=value.add(f.value());profit=profit.add(f.profit());}
        LinearLayout summary=UiKit.cardLayout(a);
        summary.addView(UiKit.title(a,"مجموع صندوق‌های مبلغی"));
        line(summary,"آخرین ارزش‌های ثبت‌شده (ممکن است تاریخ‌ها متفاوت باشند): "+money(value));
        line(summary,"سود یا زیان کل بر اساس ثبت‌ها: "+money(profit));
        page.addView(summary,UiKit.matchWrap(a,0,6));
        button(page,"＋ ثبت صندوق جدید",()->form(null,CashValueFund.Kind.CONTRIBUTION));
        if(funds.isEmpty())line(page,"هنوز صندوق مبلغی ثبت نشده است.");
        for(CashValueFund f:funds){
            LinearLayout card=UiKit.cardLayout(a);
            card.addView(UiKit.title(a,f.name));
            line(card,"آخرین ارزش: "+money(f.value())+" • "+PersianDateUtil.pretty(f.last().time));
            line(card,"سرمایه اولیه: "+money(f.events.get(0).amountRial));
            line(card,"مجموع واریزهای سرمایه: "+money(f.sum(CashValueFund.Kind.CONTRIBUTION)));
            line(card,"برداشت‌های خالص: "+money(f.sum(CashValueFund.Kind.WITHDRAWAL)));
            line(card,"سود نقدی دریافتی: "+money(f.sum(CashValueFund.Kind.DISTRIBUTION)));
            line(card,"سود یا زیان کل: "+money(f.profit()));
            for(CashValueFund.Kind k:CashValueFund.Kind.values())button(card,label(k),()->form(f.id,k));
            button(card,"تاریخچه صندوق",()->history(f.id));
            page.addView(card,UiKit.matchWrap(a,8,8));
        }
    }
    private void history(String id){
        try{
            long token=SecurityGate.token();if(!allowed(token))return;
            CashValueFund f=null;for(CashValueFund x:read(NexaStore.cashFundsRaw(a)))if(x.id.equals(id))f=x;
            if(f==null)return;
            LinearLayout panel=UiKit.dialogPanel(a);panel.setOrientation(LinearLayout.VERTICAL);
            for(int i=f.events.size()-1;i>=0;i--){
                CashValueFund.Event e=f.events.get(i);
                line(panel,PersianDateUtil.pretty(e.time)+" • "+label(e.kind)+(e.kind==CashValueFund.Kind.VALUATION?"":" • "+money(e.amountRial))+"\nارزش پس از رویداد: "+money(e.valueRial));
            }
            ScrollView scroll=new ScrollView(a);scroll.addView(panel);
            R03PlannerUi.plannerDialog(a).setTitle(f.name+" • تاریخچه").setView(scroll).setPositiveButton("بستن",null).show();
        }catch(Exception e){Toast.makeText(a,"تاریخچه قابل خواندن نیست",Toast.LENGTH_LONG).show();}
    }
    private EditText field(LinearLayout box,String title,boolean numeric){
        TextView label=UiKit.fieldLabel(a,title);
        box.addView(label);
        EditText input=new EditText(a);
        input.setId(View.generateViewId());
        label.setLabelFor(input.getId());
        input.setContentDescription(title);
        input.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        // Suggest numeric keyboard without a filtering KeyListener that could turn -100 into 100.
        if(numeric)input.setRawInputType(InputType.TYPE_CLASS_NUMBER);
        UiKit.styleField(a,input,numeric?"عدد صحیح ریال":"نام صندوق");
        box.addView(input,UiKit.matchWrap(a));
        return input;
    }
    private void form(String id,CashValueFund.Kind kind){
        final long token=SecurityGate.token();if(!allowed(token))return;
        final String raw;final List<CashValueFund> before;
        try{raw=NexaStore.cashFundsRaw(a);before=read(raw);}catch(Exception e){render();return;}
        CashValueFund chosen=null;for(CashValueFund f:before)if(f.id.equals(id))chosen=f;
        if(id!=null&&chosen==null){render();return;}
        final CashValueFund existing=chosen;
        LinearLayout panel=UiKit.dialogPanel(a);panel.setOrientation(LinearLayout.VERTICAL);panel.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        final EditText name=existing==null?field(panel,"نام صندوق",false):null;
        if(existing!=null)line(panel,existing.name+" • آخرین ارزش "+money(existing.value()));
        final EditText amount=kind==CashValueFund.Kind.VALUATION?null:field(panel,kind==CashValueFund.Kind.CONTRIBUTION?"مبلغ واریزشده (ریال)":kind==CashValueFund.Kind.WITHDRAWAL?"مبلغ خالص دریافت‌شده (ریال)":"سود نقدی واقعاً دریافت‌شده (ریال)",true);
        final EditText value=field(panel,"ارزش کل صندوق پس از رویداد (ریال)",true);
        line(panel,"ارزش باقی‌مانده در صندوق را از پنل صندوق وارد کنید. سودی که در صندوق مانده، دوباره سود نقدی محسوب نمی‌شود.");
        final long[] date={System.currentTimeMillis()};
        Button dateButton=UiKit.secondaryButton(a,"تاریخ و ساعت: "+PersianDateUtil.pretty(date[0]));
        dateButton.setOnClickListener(v->PersianDatePickerHelper.pickDateTime(a,date[0],"تاریخ و ساعت رویداد",ms->{date[0]=ms;dateButton.setText("تاریخ و ساعت: "+PersianDateUtil.pretty(ms));}));
        panel.addView(dateButton,UiKit.matchWrap(a,5,5));
        ScrollView scroll=new ScrollView(a);scroll.addView(panel);
        AlertDialog dialog=R03PlannerUi.plannerDialog(a).setTitle(existing==null?"ثبت صندوق مبلغی":label(kind)).setView(scroll).setNegativeButton("انصراف",null).setPositiveButton("بررسی ثبت",null).create();
        final boolean[] reviewing={false};
        dialog.setOnShowListener(v->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(w->{
            if(reviewing[0]||!allowed(token))return;
            try{
                if(date[0]>System.currentTimeMillis())throw new IllegalArgumentException("future date");
                long n=amount==null?0:CashValueFund.parseRial(amount.getText().toString());
                long val=CashValueFund.parseRial(value.getText().toString());
                CashValueFund.Event e=new CashValueFund.Event(CashValueFund.id(),kind,date[0],n,val);
                CashValueFund updated=existing==null?new CashValueFund(CashValueFund.id(),name.getText().toString().trim(),Collections.singletonList(e)):existing.append(e);
                List<CashValueFund> next=new ArrayList<>(before);
                if(existing==null)next.add(updated);else next.set(next.indexOf(existing),updated);
                String replacement=CashValueFundCodec.encode(next);
                reviewing[0]=true;
                AlertDialog confirm=R03PlannerUi.plannerDialog(a).setTitle("تأیید ثبت")
                    .setMessage(updated.name+"\n"+PersianDateUtil.pretty(e.time)+"\n"+label(kind)+(amount==null?"":" • "+money(n))+"\nارزش بعد از رویداد: "+money(val)+"\nسود یا زیان کل پس از ثبت: "+money(updated.profit())+"\nدر دفتر حساب ثبت خودکار انجام نمی‌شود.")
                    .setNegativeButton("بازگشت",null).setPositiveButton("ثبت قطعی",null).create();
                final boolean[] saving={false};
                confirm.setOnShowListener(q->confirm.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(x->{
                    if(saving[0])return;saving[0]=true;
                    if(allowed(token)&&NexaStore.replaceCashFunds(a,raw,replacement,token)){
                        confirm.dismiss();dialog.dismiss();render();
                    }else{
                        confirm.dismiss();dialog.dismiss();Toast.makeText(a,"ثبت نشد؛ اطلاعات یا نشست تغییر کرده است. دوباره بررسی کنید.",Toast.LENGTH_LONG).show();render();
                    }
                }));
                confirm.setOnDismissListener(q->reviewing[0]=false);confirm.show();
            }catch(Exception ex){Toast.makeText(a,"نام، مبلغ صحیح و تاریخ رویداد را بررسی کنید؛ تاریخ نباید پیش از آخرین رویداد باشد.",Toast.LENGTH_LONG).show();}
        }));
        dialog.show();
    }
}
