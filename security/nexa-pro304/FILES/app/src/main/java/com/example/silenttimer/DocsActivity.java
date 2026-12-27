package com.example.silenttimer;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.widget.CheckBox;
import android.widget.Toast;
import android.view.Gravity;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import java.util.List;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

public class DocsActivity extends Activity {
    private LinearLayout list, metricsBox, quickFilters;
    private TextView summary;
    private String filter="همه";
    private String searchDocumentId;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        UiKit.applyWindow(this);
        searchDocumentId=getIntent().getStringExtra("nexa.search.document_id");
        if(searchDocumentId!=null&&(searchDocumentId.isEmpty()||searchDocumentId.length()>128))searchDocumentId=null;
        build();
        if (getIntent().getBooleanExtra("quick_add", false)) {
            list.postDelayed(this::addDialog, 250);
        }
    }

    @Override protected void onResume(){super.onResume();render();}

    private void build() {
        ScrollView sc=new ScrollView(this);
        LinearLayout root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(UiKit.dp(this,14),UiKit.dp(this,12),UiKit.dp(this,14),UiKit.dp(this,26));
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setBackground(UiKit.screenBackground(this));
        sc.addView(root);

        root.addView(UiKit.header(this,"اسناد و مدارک",v->finish()),UiKit.matchWrap(this,0,4));
        root.addView(UiKit.muted(this,"مدارک مهم و تمدیدها، یک‌جا و در دسترس"),UiKit.matchWrap(this,0,12));

        LinearLayout hero=UiKit.colorfulCardLayout(this,1);
        hero.addView(UiKit.sectionTitle(this,"📄 مدارک و تمدیدها"));
        hero.addView(UiKit.muted(this,"یادآور تمدید اختیاری است؛ زمان هشدارها را هنگام ثبت مدرک انتخاب کن."),UiKit.matchWrap(this,6,10));
        Button add=UiKit.primaryButton(this,"＋ ثبت مدرک");
        add.setOnClickListener(v->addDialog());
        hero.addView(add);
        root.addView(hero,UiKit.matchWrap(this,0,10));
        metricsBox=new LinearLayout(this);metricsBox.setOrientation(LinearLayout.VERTICAL);
        root.addView(metricsBox,UiKit.matchWrap(this,0,10));
        summary=UiKit.muted(this,"");root.addView(summary,UiKit.matchWrap(this,0,8));
        quickFilters=new LinearLayout(this);quickFilters.setGravity(Gravity.CENTER_VERTICAL);
        quickFilters.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.addView(quickFilters,UiKit.matchWrap(this,0,12));

        list=new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        root.addView(list);

        setContentView(sc);
        render();
    }

    private EditText field(String hint){return UiKit.styleField(this,new EditText(this),hint);}

    private void addDialog() { editDialog(null); }
    private void editDialog(NexaStore.DocumentItem existing) {
        LinearLayout box=new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(UiKit.dp(this,18),UiKit.dp(this,8),UiKit.dp(this,18),0);

        Spinner type=UiKit.styledSpinner(this);
        List<String> types=new ArrayList<>(Arrays.asList("کارت ملی","گواهینامه","پاسپورت","بیمه","معاینه فنی","قرارداد","مجوز","سایر"));
        if(existing!=null&&!types.contains(existing.type))types.add(existing.type);
        type.setAdapter(R03PlannerUi.plannerAdapter(this,android.R.layout.simple_spinner_dropdown_item,types));

        EditText title=field("عنوان مدرک");
        EditText number=field("شماره / شناسه");
        EditText note=field("توضیحات");

        final long[] issue={System.currentTimeMillis()};
        final long[] expiry={System.currentTimeMillis()+365L*24L*60L*60L*1000L};

        Button issueBtn=UiKit.secondaryButton(this,"تاریخ صدور: "+PersianDateUtil.pretty(issue[0]));
        issueBtn.setOnClickListener(v->PersianDatePickerHelper.pickDateTime(this,issue[0]>0?issue[0]:System.currentTimeMillis(),"تاریخ و ساعت صدور",ms->{issue[0]=ms;issueBtn.setText("تاریخ صدور: "+PersianDateUtil.pretty(ms));}));

        Button expiryBtn=UiKit.secondaryButton(this,"تاریخ انقضا: "+PersianDateUtil.pretty(expiry[0]));
        expiryBtn.setOnClickListener(v->PersianDatePickerHelper.pickDateTime(this,expiry[0]>0?expiry[0]:System.currentTimeMillis(),"تاریخ و ساعت انقضا",ms->{expiry[0]=ms;expiryBtn.setText("تاریخ انقضا: "+PersianDateUtil.pretty(ms));}));

        box.addView(NexaCareUi.formHeading(this,"📄 اطلاعات مدرک"));
        box.addView(UiKit.fieldLabel(this,"نوع مدرک"));box.addView(type);
        box.addView(UiKit.fieldLabel(this,"عنوان"));box.addView(title);
        box.addView(UiKit.fieldLabel(this,"شماره یا شناسه"));box.addView(number);
        box.addView(UiKit.fieldLabel(this,"یادداشت"));box.addView(note);
        box.addView(NexaCareUi.formHeading(this,"📆 زمان و تمدید"));
        box.addView(issueBtn);box.addView(expiryBtn);
        final long oldIssue=existing==null?0:existing.issueDate;
        final long oldExpiry=existing==null?0:existing.expiryDate;
        final String oldTitle=existing==null?"":existing.title;
        final NexaStore.Reminder initialLink=DocumentReminderController.active(this,existing);
        final boolean originallyEnabled=initialLink!=null;
        if(existing!=null){
            type.setSelection(types.indexOf(existing.type));
            title.setText(existing.title);number.setText(existing.number);note.setText(existing.note);
            issue[0]=oldIssue;expiry[0]=oldExpiry;
            issueBtn.setText("تاریخ صدور: "+dateLabel(issue[0]));
            expiryBtn.setText("تاریخ انقضا: "+dateLabel(expiry[0]));
        }

        CheckBox enable=R03PlannerUi.plannerCheck(this);
        enable.setText("ثبت یادآور تمدید");enable.setTextColor(R03HomeUi.text(this));
        enable.setMinHeight(UiKit.dp(this,48));enable.setChecked(originallyEnabled);
        box.addView(enable);
        box.addView(UiKit.muted(this,"بدون فعال‌کردن این گزینه، یادآوری تازه‌ای ساخته نمی‌شود."),UiKit.matchWrap(this,0,6));
        LinearLayout alertBox=new LinearLayout(this);alertBox.setOrientation(LinearLayout.VERTICAL);
        box.addView(alertBox);
        RepeatIntervalPicker interval=new RepeatIntervalPicker(this,alertBox,
                initialLink!=null?initialLink.recurrence:existing==null?"none":existing.recurrence);
        AlertEditor alerts=new AlertEditor(this,alertBox,initialLink!=null?initialLink.offsetsMinutes:
                existing==null?"43200,10080,1440,0":existing.alertRules,
                initialLink!=null?initialLink.repeatMinutes:existing==null?0:existing.alertRepeat);
        final String initialRules=alerts.rules(),initialInterval=interval.rule();
        final int initialRepeat=alerts.repeatMinutes();
        alertBox.setVisibility(enable.isChecked()?View.VISIBLE:View.GONE);
        enable.setOnCheckedChangeListener((v,checked)->alertBox.setVisibility(checked?View.VISIBLE:View.GONE));

        ScrollView formScroll=new ScrollView(this);formScroll.setFillViewport(false);formScroll.addView(box);
        AlertDialog dialog=R03PlannerUi.plannerDialog(this)
                .setTitle(existing==null?"مدرک جدید":"ویرایش مدرک").setView(formScroll)
                .setPositiveButton("ذخیره",null).setNegativeButton("انصراف",null).create();
        dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            long now=System.currentTimeMillis();
            boolean scheduleChanged=expiry[0]!=oldExpiry||!initialRules.equals(alerts.rules())
                    ||initialRepeat!=alerts.repeatMinutes()||!initialInterval.equals(interval.rule());
            boolean updateLinked=enable.isChecked()&&(!originallyEnabled||scheduleChanged);
            if(!DocumentExpiryPolicy.canSave(issue[0],expiry[0],existing!=null,oldIssue,oldExpiry)){
                Toast.makeText(this,"تاریخ انقضا نباید قبل از تاریخ صدور باشد.",Toast.LENGTH_LONG).show();return;
            }
            if(updateLinked&&(!DocumentExpiryPolicy.validAlertRules(expiry[0],alerts.rules())
                    ||!DocumentExpiryPolicy.hasFutureAlert(expiry[0],alerts.rules(),now))){
                Toast.makeText(this,"برای فعال‌کردن یادآور، تاریخ و حداقل یک هشدار آینده را انتخاب کن.",Toast.LENGTH_LONG).show();return;
            }
            String t=title.getText().toString().trim();if(t.isEmpty())t=String.valueOf(type.getSelectedItem());
            NexaStore.DocumentItem x=existing==null?new NexaStore.DocumentItem():existing;
            x.type=String.valueOf(type.getSelectedItem());x.title=t;
            x.number=number.getText().toString().trim();x.note=note.getText().toString().trim();
            x.issueDate=issue[0];x.expiryDate=expiry[0];
            // Existing preferences remain intact when no alert settings were changed.
            if(existing==null||updateLinked){x.alertRules=alerts.rules();x.alertRepeat=alerts.repeatMinutes();x.recurrence=interval.rule();}
            if(existing==null)NexaStore.addDocument(this,x);else NexaStore.updateDocument(this,x);
            if(updateLinked||(!enable.isChecked()&&originallyEnabled))
                DocumentReminderController.apply(this,x,enable.isChecked(),now,oldTitle);
            else if(enable.isChecked()&&!x.title.equals(oldTitle))
                DocumentReminderController.rename(this,x,oldTitle);
            else BackgroundReliability.run(this,"doc.refresh",()->TodayNotificationManager.refresh(this));
            NexaStore.addHistory(this,"مدارک","ثبت شد: "+x.title);
            dialog.dismiss();render();
        }));
        dialog.show();
    }

    private String dateLabel(long at){return at>0?PersianDateUtil.pretty(at):"ثبت نشده";}

    /** Fast filter chips retain the four original filter values and do not touch stored documents. */
    private void showQuickFilters(){
        quickFilters.removeAllViews();
        for(String item:new String[]{"همه","منقضی","۳۰ روز","معتبر"}){
            TextView chip=NexaCareUi.filter(this,item,item.equals(filter));
            chip.setMinHeight(UiKit.dp(this,48));chip.setMinimumHeight(UiKit.dp(this,48));
            chip.setOnClickListener(v->{filter=item;render();});
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1f);
            if(quickFilters.getChildCount()>0)lp.leftMargin=UiKit.dp(this,5);
            quickFilters.addView(chip,lp);
        }
    }

    private void render() {
        if(list==null)return;
        list.removeAllViews();
        List<NexaStore.DocumentItem> data=NexaStore.documents(this);
        // Only focus a single exact live row on the normal authenticated list.
        int matches=0;
        if(searchDocumentId!=null)for(NexaStore.DocumentItem x:data)if(searchDocumentId.equals(x.id))matches++;
        final String focusId=matches==1?searchDocumentId:null;
        if(focusId==null)searchDocumentId=null;

        long now=System.currentTimeMillis();
        int expired=0, soon=0, valid=0, unknown=0;
        for(NexaStore.DocumentItem x:data)switch(DocumentExpiryPolicy.status(x.expiryDate,now)){
            case EXPIRED:expired++;break;case SOON:soon++;break;case VALID:valid++;break;case UNKNOWN:unknown++;break;
        }
        metricsBox.removeAllViews();
        metricsBox.addView(NexaCareUi.metrics(this,new String[]{"منقضی","تا ۳۰ روز","معتبر"},
                new int[]{expired,soon,valid},new int[]{UiKit.RED,UiKit.GOLD,UiKit.GREEN}));
        summary.setText("مجموع "+data.size()+" مدرک"+(unknown>0?" • بدون تاریخ: "+unknown:"")+" • برای ویرایش، از دکمه کنار هر مورد استفاده کن");
        showQuickFilters();
        if(data.isEmpty()){
            TextView e=UiKit.muted(this,"هنوز مدرکی ثبت نشده؛ از دکمه ثبت مدرک شروع کن.");
            e.setGravity(Gravity.CENTER);list.addView(e,UiKit.matchWrap(this,20,0));return;
        }
        int shown=0;
        Set<String> activeKeys=new HashSet<>();
        for(NexaStore.Reminder r:NexaStore.reminders(this))if(r.active&&!r.done)activeKeys.add(r.sourceKey);
        for(NexaStore.DocumentItem x:data){
            DocumentExpiryPolicy.Status status=DocumentExpiryPolicy.status(x.expiryDate,now);
            boolean late=status==DocumentExpiryPolicy.Status.EXPIRED,soonDue=status==DocumentExpiryPolicy.Status.SOON;
            boolean known=status!=DocumentExpiryPolicy.Status.UNKNOWN;
            if("منقضی".equals(filter)&&!late)continue;
            if("۳۰ روز".equals(filter)&&!soonDue)continue;
            if("معتبر".equals(filter)&&status!=DocumentExpiryPolicy.Status.VALID)continue;
            shown++;
            long days=DocumentExpiryPolicy.wholeDays(x.expiryDate,now);
            boolean linked=activeKeys.contains(DocumentReminderController.key(x));
            LinearLayout c=NexaCareUi.record(this,late,soonDue);
            c.setTag("nexa_document_row_"+x.id);
            c.addView(UiKit.sectionTitle(this,"📄 "+x.title));
            c.addView(UiKit.muted(this,x.type+" • انقضا "+(known?PersianDateUtil.format(x.expiryDate):"ثبت نشده")
                    +(linked?ReminderRecurrence.labelSuffix(x.recurrence):"")),UiKit.matchWrap(this,5,8));
            String stateText=!known?"بدون تاریخ انقضا":late?(days==0?"منقضی • کمتر از یک روز گذشته":"منقضی • "+days+" روز گذشته"):
                    soonDue?(days==0?"نیاز به تمدید • کمتر از یک روز":"نیاز به تمدید • "+days+" روز"):"معتبر • "+days+" روز باقی‌مانده";
            c.addView(NexaCareUi.state(this,stateText,!known?UiKit.MUTED:late?UiKit.RED:soonDue?UiKit.GOLD:UiKit.GREEN));
            c.addView(UiKit.muted(this,linked?
                    "یادآور تمدید ثبت شده":"یادآور فعال نیست"),UiKit.matchWrap(this,4,0));

            if(!x.number.isEmpty())c.addView(UiKit.muted(this,"شماره: "+x.number),UiKit.matchWrap(this,4,0));
            if(!x.note.isEmpty())c.addView(UiKit.muted(this,x.note),UiKit.matchWrap(this,4,0));

            Button edit=UiKit.editIconButton(this);edit.setOnClickListener(v->editDialog(x));
            LinearLayout iconActions=new LinearLayout(this);iconActions.setGravity(Gravity.CENTER_VERTICAL);iconActions.addView(edit,new LinearLayout.LayoutParams(UiKit.dp(this,44),UiKit.dp(this,44)));
            Button del=UiKit.deleteIconButton(this);
            del.setOnClickListener(v->R03PlannerUi.plannerDialog(this).setTitle("حذف این مورد؟")
                .setMessage(x.title).setPositiveButton("حذف",(d,w)->{
                DocumentReminderController.delete(this,x);render();
                }).setNegativeButton("انصراف",null).show());
            LinearLayout.LayoutParams idlp=new LinearLayout.LayoutParams(UiKit.dp(this,44),UiKit.dp(this,44));idlp.setMargins(UiKit.dp(this,5),0,0,0);iconActions.addView(del,idlp);c.addView(iconActions,UiKit.matchWrap(this,8,0));
            list.addView(c,UiKit.matchWrap(this,0,10));
            if(focusId!=null&&focusId.equals(x.id)){
                c.setSelected(true);
                c.setBackground(R03PageUi.surface(this,R03HomeUi.cardColor(this),R03HomeUi.accent(this),18));
                c.post(()->{if(c.isAttachedToWindow()&&focusId.equals(searchDocumentId)){
                    c.requestRectangleOnScreen(new android.graphics.Rect(0,0,c.getWidth(),c.getHeight()),false);
                    searchDocumentId=null;
                }});
            }
        }
        if(shown==0){TextView e=UiKit.muted(this,"مدرکی برای این فیلتر وجود ندارد.");e.setGravity(Gravity.CENTER);list.addView(e,UiKit.matchWrap(this,20,0));}
    }
}
