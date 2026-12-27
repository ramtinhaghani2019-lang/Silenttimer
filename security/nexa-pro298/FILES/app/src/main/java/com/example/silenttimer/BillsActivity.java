package com.example.silenttimer;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class BillsActivity extends Activity {
    public static final String EXTRA_FOCUS_BILL_ID="nexa.focus_bill_id";
    private static final String[] FILTERS={"همه","معوق",BillListPolicy.SEVEN_DAY_FILTER,"آینده","پرداخت‌شده"};
    private LinearLayout list;
    private TextView summary;
    private TextView forecastTotals;
    private LinearLayout forecastRows;
    private int forecastDays=30;
    private String filter="همه";
    private final java.util.ArrayList<Button> filterChoices=new java.util.ArrayList<>();
    private TextView pendingAmount;
    private TextView billCounts;
    private LinearLayout metricsHolder;
    private String pendingVoiceTitle="",pendingVoiceType="",pendingVoiceRepeat="none";
    private long pendingVoiceAmount=0L;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        UiKit.applyWindow(this);
        pendingVoiceTitle=getIntent().getStringExtra("voice_title");
        pendingVoiceType=getIntent().getStringExtra("voice_bill_type");
        pendingVoiceAmount=getIntent().getLongExtra("voice_bill_amount",0L);
        pendingVoiceRepeat=getIntent().getStringExtra("voice_repeat");
        if(pendingVoiceRepeat==null)pendingVoiceRepeat="none";
        if(pendingVoiceTitle==null)pendingVoiceTitle="";
        if(pendingVoiceType==null)pendingVoiceType="";
        build();
        if (getIntent().getBooleanExtra("quick_add", false)) {
            getIntent().removeExtra("quick_add");
            list.post(this::addDialog);
        }else if(b==null){
            String focus=getIntent().getStringExtra(EXTRA_FOCUS_BILL_ID);
            if(focus!=null&&!focus.isEmpty()){
                getIntent().removeExtra(EXTRA_FOCUS_BILL_ID);
                list.post(()->openPendingBillActions(focus));
            }
        }
    }

    @Override protected void onResume(){super.onResume();render();}

    private void build() {
        ScrollView sc=new ScrollView(this);
        sc.setFillViewport(true);
        sc.setClipToPadding(false);
        LinearLayout root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(UiKit.dp(this,16),UiKit.dp(this,16),UiKit.dp(this,16),UiKit.dp(this,32));
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setBackground(UiKit.screenBackground(this));
        sc.addView(root);

        root.addView(UiKit.header(this,"💳 قبوض و اقساط",v->finish()),UiKit.matchWrap(this,0,3));
        root.addView(UiKit.muted(this,"مدیریت سررسیدها، قسط‌ها و پرداخت‌های دوره‌ای"),UiKit.matchWrap(this,0,12));
        Button add=UiKit.primaryButton(this,"＋ ثبت پرداخت یا سررسید جدید");
        add.setOnClickListener(v->addDialog());
        root.addView(add,UiKit.matchWrap(this,0,14));

        LinearLayout overview=UiKit.cardLayout(this);
        overview.addView(UiKit.muted(this,"مبلغ در انتظار پرداخت"),UiKit.matchWrap(this,0,3));
        pendingAmount=UiKit.title(this,"۰ تومان");
        pendingAmount.setTextSize(24f);
        pendingAmount.setTextColor(R03FinanceUi.tone(this,UiKit.GOLD));
        overview.addView(pendingAmount,UiKit.matchWrap(this,0,8));
        billCounts=UiKit.muted(this,"");
        overview.addView(billCounts,UiKit.matchWrap(this,0,2));
        metricsHolder=new LinearLayout(this);
        metricsHolder.setOrientation(LinearLayout.VERTICAL);
        overview.addView(metricsHolder,UiKit.matchWrap(this,4,0));
        summary=UiKit.muted(this,"");
        summary.setVisibility(View.GONE); // retain summary reference for compatibility
        overview.addView(summary);
        root.addView(overview,UiKit.matchWrap(this,0,12));

        LinearLayout forecastCard=UiKit.colorfulCardLayout(this,3);
        forecastCard.addView(UiKit.sectionTitle(this,"📅 پیش‌بینی تعهدات مالی"));

        LinearLayout periodButtons=new LinearLayout(this);
        for(final int days:new int[]{30,90}){
            Button period=UiKit.secondaryButton(this,days+" روز آینده");
            period.setOnClickListener(v->{forecastDays=days;render();});
            periodButtons.addView(period,new LinearLayout.LayoutParams(0,-2,1f));
        }
        forecastCard.addView(periodButtons,UiKit.matchWrap(this,2,6));
        forecastTotals=UiKit.muted(this,"");
        forecastCard.addView(forecastTotals,UiKit.matchWrap(this,4,5));
        forecastRows=new LinearLayout(this);forecastRows.setOrientation(LinearLayout.VERTICAL);
        forecastCard.addView(forecastRows,UiKit.matchWrap(this,4,0));
        Button showForecast=UiKit.secondaryButton(this,"پیش‌بینی و گزارش  ▾");
        forecastCard.setVisibility(View.GONE);
        showForecast.setOnClickListener(v->{boolean show=forecastCard.getVisibility()!=View.VISIBLE;
            forecastCard.setVisibility(show?View.VISIBLE:View.GONE);
            showForecast.setText(show?"بستن گزارش  ▴":"پیش‌بینی و گزارش  ▾");});
        root.addView(showForecast,UiKit.matchWrap(this,0,6));
        root.addView(forecastCard,UiKit.matchWrap(this,0,5));

        root.addView(UiKit.sectionTitle(this,"پرداخت‌ها و سررسیدها"),UiKit.matchWrap(this,7,6));
        // A responsive grid exposes the existing choices without horizontal hidden controls.
        LinearLayout filters=new LinearLayout(this);filters.setOrientation(LinearLayout.VERTICAL);
        filters.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);filters.setTag("nexa_bill_filters");filterChoices.clear();
        float density=getResources().getDisplayMetrics().density;
        int columns=billFilterColumns(getResources().getDisplayMetrics().widthPixels/Math.max(0.1f,density),
                getResources().getConfiguration().fontScale);
        for(int start=0;start<FILTERS.length;start+=columns){
            LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            int end=Math.min(start+columns,FILTERS.length);
            for(int index=start;index<end;index++){
                String option=FILTERS[index];Button chip=UiKit.secondaryButton(this,option);
                chip.setTextSize(12.5f);chip.setMinHeight(UiKit.dp(this,48));chip.setPadding(UiKit.dp(this,5),UiKit.dp(this,5),UiKit.dp(this,5),UiKit.dp(this,5));
                chip.setTag("nexa_bill_filter_"+index);
                chip.setOnClickListener(v->{filter=option;refreshFilterChoices();render();});
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1f);
                lp.setMargins(UiKit.dp(this,3),0,UiKit.dp(this,3),0);row.addView(chip,lp);filterChoices.add(chip);
            }
            filters.addView(row,UiKit.matchWrap(this,4,0));
        }
        root.addView(filters,UiKit.matchWrap(this,0,8));
        refreshFilterChoices();

        list=new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        root.addView(list);

        setContentView(sc);
        render();
    }

    static int billFilterColumns(float widthDp,float fontScale){
        if(fontScale>=1.6f||widthDp<280)return 1;
        return widthDp>=390&&fontScale<1.3f?3:2;
    }
    private void refreshFilterChoices(){
        String[] choices=FILTERS;
        for(int i=0;i<filterChoices.size();i++){
            Button button=filterChoices.get(i);
            boolean active=filter.equals(choices[i]);button.setSelected(active);
            button.setText((active?"✓  ":"")+choices[i]);
            button.setTextColor(active?R03HomeUi.primaryInk(this):R03FinanceUi.tone(this,UiKit.TEXT));
            button.setBackground(UiKit.rounded(this,active?R03HomeUi.primaryFill(this):R03HomeUi.subColor(this),15));
            UiKit.touchFeedback(this,button,R03HomeUi.accent(this),13);
            button.setContentDescription("نمایش "+choices[i]+(active?"، انتخاب شده":""));
        }
    }

    private EditText field(String hint){return UiKit.styleField(this,new EditText(this),hint);}

    private void addDialog() { editDialog(null); }
    private void editDialog(NexaStore.BillItem existing) {
        LinearLayout box=UiKit.dialogPanel(this);

        Spinner type=UiKit.styledSpinner(this);
        type.setAdapter(R03PlannerUi.plannerAdapter(this,android.R.layout.simple_spinner_dropdown_item,
                java.util.Arrays.asList("قسط","قبض","اجاره","اشتراک","بیمه","چک","سایر")));

        EditText title=field("عنوان؛ مثلاً قسط وام");
        final boolean voiceDraft=existing==null && !pendingVoiceTitle.isEmpty();
        final long suggestedVoiceAmount=voiceDraft?pendingVoiceAmount:0L;
        final String suggestedVoiceRepeat=voiceDraft?pendingVoiceRepeat:"none";
        if(voiceDraft){
            title.setText(pendingVoiceTitle);
            pendingVoiceTitle=""; // A later manual add must start empty.
            int typeIndex=java.util.Arrays.asList("قسط","قبض","اجاره","اشتراک","بیمه","چک","سایر").indexOf(pendingVoiceType);
            if(typeIndex>=0)type.setSelection(typeIndex);
            pendingVoiceType="";
            pendingVoiceAmount=0L;
            pendingVoiceRepeat="none";
        }
        EditText amount=field(voiceDraft?"مبلغ تومان (تأیید قبل از ذخیره)":"مبلغ تومان");
        amount.setInputType(InputType.TYPE_CLASS_NUMBER);NumberFormatUtil.attachThousands(amount);
        if(suggestedVoiceAmount>0)amount.setText(NumberFormatUtil.grouped(suggestedVoiceAmount));
        EditText note=field("توضیحات");
        final String[] sellerId={existing==null?"":existing.sellerId};
        final String[] bankCardId={existing==null?"":existing.bankCardId};
        Button sellerBtn=UiKit.secondaryButton(this,"فروشنده / دریافت‌کننده: انتخاب نشده");
        NexaStore.ShoppingSeller oldSeller=existing==null?null:NexaStore.sellerById(this,existing.sellerId);if(oldSeller!=null)sellerBtn.setText("فروشنده / دریافت‌کننده: "+oldSeller.name);
        sellerBtn.setOnClickListener(v->pickSeller(sellerId,sellerBtn));
        Button cardBtn=UiKit.secondaryButton(this,"کارت مقصد: انتخاب نشده");
        NexaStore.BankCard oldCard=existing==null?null:NexaStore.bankCardById(this,existing.bankCardId);if(oldCard!=null)cardBtn.setText("کارت مقصد: "+oldCard.display());
        cardBtn.setOnClickListener(v->pickCard(bankCardId,cardBtn));

        // Recurrence uses the same interval selector as reminders and other deadlines.
        final long[] due={System.currentTimeMillis()+24L*60L*60L*1000L};
        Button date=UiKit.secondaryButton(this,"سررسید: "+PersianDateUtil.pretty(due[0]));
        date.setOnClickListener(v->PersianDatePickerHelper.pickDateTime(this,due[0],"تاریخ و ساعت سررسید",ms->{due[0]=ms;date.setText("سررسید: "+PersianDateUtil.pretty(ms));}));

        box.addView(type);box.addView(title);box.addView(amount);box.addView(note);
        box.addView(UiKit.muted(this,"اطلاعات پرداخت (اختیاری)؛ با ＋ در پنجره انتخاب، شخص و کارت جدید بسازید."));
        box.addView(sellerBtn);box.addView(cardBtn);
        Button copyCard=UiKit.secondaryButton(this,"⧉ کپی شماره کارت مقصد");
        copyCard.setOnClickListener(v->android.widget.Toast.makeText(this,
            PaymentCardSecrets.copy(this,bankCardId[0])?"شماره کارت کپی شد":"برای این مورد شماره کارت کاملی ذخیره نشده است",android.widget.Toast.LENGTH_SHORT).show());
        box.addView(copyCard);box.addView(date);
        if(voiceDraft){
            box.addView(UiKit.muted(this,"پیش‌نویس صوتی: مبلغ، نوع پرداخت، تاریخ سررسید و تکرار را قبل از ذخیره بررسی کن. تاریخ پیش‌فرض فرداست."),UiKit.matchWrap(this,3,7));
        }
        RepeatIntervalPicker repeat=new RepeatIntervalPicker(this,box,existing==null?suggestedVoiceRepeat:existing.recurrence);
        if(existing!=null){type.setSelection(Math.max(0,java.util.Arrays.asList("قسط","قبض","اجاره","اشتراک","بیمه","چک","سایر").indexOf(existing.type)));
        title.setText(existing.title);amount.setText(NumberFormatUtil.grouped(existing.amount));note.setText(existing.note);
        
        due[0]=existing.dueDate;date.setText("سررسید: "+PersianDateUtil.pretty(due[0]));}
        AlertEditor alerts=new AlertEditor(this,box,existing==null?"1440,120,0":existing.alertRules,existing==null?5:existing.alertRepeat);

        ScrollView formScroll=new ScrollView(this);
        formScroll.setFillViewport(false);
        formScroll.addView(box);
        AlertDialog editor=R03PlannerUi.plannerDialog(this)
                .setTitle(existing==null?"سررسید جدید":"ویرایش سررسید")
                .setView(formScroll)
                .setPositiveButton("ذخیره",null)
                .setNegativeButton("انصراف",null)
                .create();
        editor.setOnShowListener(d->{
            Button save=editor.getButton(AlertDialog.BUTTON_POSITIVE);
            save.setOnClickListener(v->{
                    long toman=NumberFormatUtil.longValue(amount.getText());
                    if(!BillFormRules.validAmount(toman)){
                        amount.setError("مبلغ پرداخت باید بیشتر از صفر باشد");
                        amount.requestFocus();
                        return;
                    }
                    if(due[0]<=0){
                        android.widget.Toast.makeText(this,"یک تاریخ سررسید معتبر انتخاب کن",android.widget.Toast.LENGTH_SHORT).show();
                        return;
                    }
                    String t=title.getText().toString().trim();
                    if(t.isEmpty())t=String.valueOf(type.getSelectedItem());

                    NexaStore.BillItem x=existing==null?new NexaStore.BillItem():existing;
                    x.alertRules=alerts.rules();x.alertRepeat=alerts.repeatMinutes();
                    x.type=String.valueOf(type.getSelectedItem());
                    x.title=t;
                    x.amount=toman;
                    x.recurrence=repeat.rule();
                    x.note=note.getText().toString().trim();
                    x.sellerId=sellerId[0];x.bankCardId=bankCardId[0];
                    x.dueDate=due[0];
                    if(existing==null)NexaStore.addBill(this,x);else NexaStore.updateBill(this,x);
                    schedule(x);
                    NexaStore.addHistory(this,"پرداخت","ثبت شد: "+x.title);
                    editor.dismiss();
                    render();
            });
        });
        editor.show();
    }

    private void schedule(NexaStore.BillItem x) {
        // Explicit edits of a paid one-off record must not re-create its completed reminder.
        if(x.paid){
            String key="bill:"+x.id;
            for(NexaStore.Reminder reminder:NexaStore.reminders(this))if(key.equals(reminder.sourceKey)){
                LinkedReminderHelper.remove(this,key);break;
            }
            return;
        }
        LinkedReminderHelper.upsert(
                this,
                "bill:"+x.id,
                x.title,
                x.type,
                "💳",
                (x.amount>0?String.format(Locale.US,"%,d تومان",x.amount):"")+(x.note.isEmpty()?"":" • "+x.note),
                x.dueDate,
                x.alertRules,
                            x.alertRepeat
        );
    }

    private void markPaid(NexaStore.BillItem x) {
        if(ReminderRecurrence.isRecurring(x.recurrence)){
            x.dueDate=ReminderRecurrence.after(x.dueDate,x.recurrence,System.currentTimeMillis());
            x.paid=false;
            NexaStore.updateBill(this,x);
            schedule(x);
            NexaStore.addHistory(this,"پرداخت","پرداخت شد و سررسید بعدی ثبت شد: "+x.title);
        }else{
            x.paid=true;
            NexaStore.updateBill(this,x);
            LinkedReminderHelper.remove(this,"bill:"+x.id);
            NexaStore.addHistory(this,"پرداخت","پرداخت شد: "+x.title);
        }
        render();
    }

    private void pickSeller(String[] out,Button button){
        DirectoryPicker.seller(this,s->{out[0]=s.id;button.setText("دریافت‌کننده: "+s.name);});
    }
    private void pickCard(String[] out,Button button){
        DirectoryPicker.card(this,c->{out[0]=c.id;button.setText("کارت مقصد: "+c.display());});
    }
    private void renderForecast(List<NexaStore.BillItem> bills){
        if(forecastTotals==null||forecastRows==null)return;
        forecastRows.removeAllViews();
        List<BillForecast.Entry> source=new java.util.ArrayList<>();
        for(NexaStore.BillItem x:bills)
            source.add(new BillForecast.Entry(x.id,x.title,x.type,x.amount,x.dueDate,x.recurrence,x.paid));
        long now=System.currentTimeMillis();
        BillForecast.Result forecast=BillForecast.calculate(source,now,forecastDays);
        long firstWeek=BillForecast.sumBefore(forecast.upcoming,BillForecast.horizon(now,7));
        forecastTotals.setText("۷ روز: "+NumberFormatUtil.grouped(firstWeek)+" تومان"
                +"\n"+forecastDays+" روز: "+NumberFormatUtil.grouped(forecast.upcomingTotal)+" تومان"
                +"  •  "+forecast.upcoming.size()+" سررسید"
                +"\nمعوق جداگانه: "+NumberFormatUtil.grouped(forecast.overdueTotal)+" تومان"
                +"  •  "+forecast.overdue.size()+" مورد");
        if(forecast.upcoming.isEmpty()){
            forecastRows.addView(UiKit.muted(this,"در این بازه سررسید فعالی ثبت نشده است."),UiKit.matchWrap(this,4,0));
        }else{
            int visible=Math.min(8,forecast.upcoming.size());
            for(int i=0;i<visible;i++){
                BillForecast.Occurrence occ=forecast.upcoming.get(i);
                TextView line=UiKit.muted(this,"• "+occ.title+" • "+PersianDateUtil.pretty(occ.at)
                    +" • "+NumberFormatUtil.grouped(occ.amount)+" تومان"
                    +(occ.projected?" (تکرار پیش‌بینی‌شده)":"")+"  ✎");
                line.setMinHeight(UiKit.dp(this,44));
                line.setOnClickListener(v->{
                    for(NexaStore.BillItem bill:NexaStore.bills(this)){
                        if(occ.id.equals(bill.id)){editDialog(bill);return;}
                    }
                    android.widget.Toast.makeText(this,"این مورد دیگر وجود ندارد.",android.widget.Toast.LENGTH_SHORT).show();
                    render();
                });
                forecastRows.addView(line,UiKit.matchWrap(this,7,0));
            }
            if(forecast.upcoming.size()>visible)
                forecastRows.addView(UiKit.muted(this,"و "+(forecast.upcoming.size()-visible)+" سررسید دیگر در این بازه"),UiKit.matchWrap(this,7,0));
        }
    }

    private NexaStore.BillItem currentBill(String id){
        if(id==null)return null;
        for(NexaStore.BillItem bill:NexaStore.bills(this))if(id.equals(bill.id))return bill;
        return null;
    }
    private void openPendingBillActions(String id){
        NexaStore.BillItem x=currentBill(id);
        if(x!=null&&!x.paid){showBillActions(x);return;}
        render(); // stale, removed or now-paid agenda item: list only, no action
    }
    /** Compare a fresh record against precisely the snapshot being confirmed. No side effects. */
    static boolean samePendingPayment(NexaStore.BillItem before,NexaStore.BillItem current){
        return before!=null&&current!=null&&!before.paid&&!current.paid
                &&java.util.Objects.equals(before.id,current.id)&&before.amount==current.amount&&before.dueDate==current.dueDate
                &&java.util.Objects.equals(before.recurrence,current.recurrence)&&java.util.Objects.equals(before.title,current.title)
                &&java.util.Objects.equals(before.type,current.type)&&java.util.Objects.equals(before.note,current.note)
                &&java.util.Objects.equals(before.sellerId,current.sellerId)&&java.util.Objects.equals(before.bankCardId,current.bankCardId)
                &&java.util.Objects.equals(before.alertRules,current.alertRules)&&before.alertRepeat==current.alertRepeat;
    }
    private void paymentChanged(){
        android.widget.Toast.makeText(this,"سررسید تغییر کرده یا قبلاً پرداخت شده است؛ دوباره بررسی کنید.",android.widget.Toast.LENGTH_LONG).show();
        render();
    }
    private void confirmPayment(NexaStore.BillItem bill){
        NexaStore.BillItem snapshot=currentBill(bill.id);
        if(!samePendingPayment(bill,snapshot)){paymentChanged();return;}
        boolean recurring=ReminderRecurrence.isRecurring(snapshot.recurrence);
        R03PlannerUi.plannerDialog(this)
            .setTitle(recurring?"تأیید پرداخت این نوبت":"تأیید پرداخت")
            .setMessage(snapshot.title+"\n"+NumberFormatUtil.grouped(snapshot.amount)+" تومان\nسررسید: "+PersianDateUtil.pretty(snapshot.dueDate)+"\n"+
                (recurring?"با ثبت پرداخت، موعد بعدی طبق دوره تکرار ثبت می‌شود.":
                    "این سررسید به پرداخت‌شده تغییر می‌کند."))
            .setPositiveButton("تأیید پرداخت",(dialog,which)->{
                NexaStore.BillItem current=currentBill(snapshot.id);
                if(!samePendingPayment(snapshot,current)){paymentChanged();return;}
                markPaid(current);
            })
            .setNegativeButton("انصراف",null)
            .show();
    }

    private void showBillActions(NexaStore.BillItem x){
        String[] options=x.paid?new String[]{"ویرایش","حذف"}:
            new String[]{"پرداخت شد","ویرایش","حذف"};
        R03PlannerUi.plannerDialog(this).setTitle(x.title)
            .setItems(options,(d,which)->{
                String choice=options[which];
                if("پرداخت شد".equals(choice))confirmPayment(x);
                else if("ویرایش".equals(choice))editDialog(x);
                else R03PlannerUi.plannerDialog(this).setTitle("حذف این مورد؟")
                    .setMessage(x.title).setPositiveButton("حذف",(dialog,w)->{
                        LinkedReminderHelper.remove(this,"bill:"+x.id);
                        NexaStore.removeBill(this,x.id);render();
                    }).setNegativeButton("انصراف",null).show();
            }).show();
    }

    private void render() {
        if(list==null)return;
        List<NexaStore.BillItem> data=new java.util.ArrayList<>(NexaStore.bills(this));
        long now=System.currentTimeMillis();
        // Display priority only. Stored due dates and recurrence remain untouched.
        data.sort((a,b)->BillListPolicy.compare(a.paid,a.dueDate,b.paid,b.dueDate,now));
        renderForecast(data);
        list.removeAllViews();
        List<BillListPolicy.Entry> entries=new java.util.ArrayList<>();
        for(NexaStore.BillItem x:data)entries.add(new BillListPolicy.Entry(x.paid,x.dueDate,x.amount));
        BillListPolicy.Summary stats=BillListPolicy.summarize(entries,now);
        if(summary!=null)summary.setText("در انتظار: "+NumberFormatUtil.grouped(stats.pendingAmount)+" تومان");
        if(pendingAmount!=null)pendingAmount.setText(NumberFormatUtil.grouped(stats.pendingAmount)+" تومان");
        if(billCounts!=null)billCounts.setText("معوق: "+NumberFormatUtil.grouped(stats.overdueAmount)+" تومان"
            +"  •  ۷ روز آینده: "+NumberFormatUtil.grouped(stats.soonAmount)+" تومان");
        if(metricsHolder!=null){
            metricsHolder.removeAllViews();
            metricsHolder.addView(NexaBillsUi.metrics(this,stats.overdueCount,stats.soonCount,stats.paidCount),
                    UiKit.matchWrap(this,3,0));
        }

        if(data.isEmpty()){
            TextView e=UiKit.emptyState(this,"هنوز سررسیدی ثبت نشده است","با دکمه ثبت، قسط یا پرداخت جدید ایجاد کن.");
            list.addView(e,UiKit.matchWrap(this,20,0));
            return;
        }

        int shown=0;
        for(NexaStore.BillItem x:data){
            boolean isOverdue=BillListPolicy.overdue(x.paid,x.dueDate,now);
            boolean isSoon=BillListPolicy.soon(x.paid,x.dueDate,now);
            if(!BillListPolicy.matches(filter,x.paid,x.dueDate,now))continue;
            shown++;
            LinearLayout c=UiKit.cardLayout(this);
            c.setAlpha(x.paid?0.76f:1f);
            TextView status=NexaBillsUi.status(this,x.paid,isOverdue,isSoon);
            c.addView(status,UiKit.matchWrap(this,0,8));
            LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout labels=new LinearLayout(this);labels.setOrientation(LinearLayout.VERTICAL);
            labels.addView(UiKit.sectionTitle(this,x.title));
            labels.addView(UiKit.muted(this,PersianDateUtil.pretty(x.dueDate)+ReminderRecurrence.labelSuffix(x.recurrence)),UiKit.matchWrap(this,3,0));
            TextView amount=UiKit.muted(this,NumberFormatUtil.grouped(x.amount)+" تومان");
            amount.setTextSize(17.5f);amount.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            amount.setTextColor(x.paid?R03FinanceUi.tone(this,UiKit.GREEN):isOverdue?R03FinanceUi.tone(this,UiKit.RED):R03FinanceUi.tone(this,UiKit.GOLD));
            labels.addView(amount,UiKit.matchWrap(this,3,0));
            if(x.bankCardId!=null&&!x.bankCardId.isEmpty()){
                NexaStore.BankCard destination=NexaStore.bankCardById(this,x.bankCardId);
                if(destination!=null){
                    LinearLayout payRow=new LinearLayout(this);
                    payRow.setGravity(Gravity.CENTER_VERTICAL);
                    payRow.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
                    TextView label=UiKit.muted(this,(destination.owner.isEmpty()?"کارت مقصد: "+destination.bank:destination.owner)+" • "+PaymentCardSecrets.masked(this,x.bankCardId));
                    payRow.addView(label,new LinearLayout.LayoutParams(0,-2,1f));
                    Button copy=UiKit.iconButton(this,"⧉","کپی شماره کارت مقصد",UiKit.GOLD);
                    copy.setOnClickListener(v->android.widget.Toast.makeText(this,
                        PaymentCardSecrets.copy(this,x.bankCardId)?"شماره کارت کپی شد":"شماره کامل کارت موجود نیست",android.widget.Toast.LENGTH_SHORT).show());
                    payRow.addView(copy,new LinearLayout.LayoutParams(UiKit.dp(this,44),UiKit.dp(this,44)));
                    labels.addView(payRow,UiKit.matchWrap(this,4,0));
                }
            }
            header.addView(labels,new LinearLayout.LayoutParams(0,-2,1f));
            Button more=UiKit.iconButton(this,"⋮","عملیات پرداخت",UiKit.GOLD);
            more.setOnClickListener(v->showBillActions(x));
            header.addView(more,new LinearLayout.LayoutParams(UiKit.dp(this,48),UiKit.dp(this,48)));
            c.addView(header);
            if(!x.paid){
                Button paidButton=UiKit.secondaryButton(this,
                    ReminderRecurrence.isRecurring(x.recurrence)?"✓ پرداخت این نوبت":"✓ ثبت پرداخت");
                paidButton.setMinHeight(UiKit.dp(this,48));
                paidButton.setContentDescription("تأیید پرداخت سررسید "+x.title);
                paidButton.setOnClickListener(v->confirmPayment(x));
                c.addView(paidButton,UiKit.matchWrap(this,5,0));
            }
            c.setContentDescription("سررسید "+x.title+"، باز کردن عملیات");
            c.setOnClickListener(v->{NexaStore.BillItem current=currentBill(x.id);if(current!=null)showBillActions(current);else render();});
            list.addView(c,UiKit.matchWrap(this,0,8));
        }
        if(shown==0){TextView e=UiKit.muted(this,"موردی برای این فیلتر وجود ندارد.");e.setGravity(Gravity.CENTER);list.addView(e,UiKit.matchWrap(this,20,0));}
    }
}
