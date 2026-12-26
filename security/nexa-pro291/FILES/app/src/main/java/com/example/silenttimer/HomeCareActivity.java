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

import java.util.List;
import java.util.Locale;

public class HomeCareActivity extends Activity {
    public static final String EXTRA_FOCUS_HOME_ID="nexa.focus_home_id";
    private String focusedHomeId;private boolean pendingHomeScroll;private int savedFilter;
    private LinearLayout list, summaryBox;
    private Spinner statusFilter;
    private static final long DAY=24L*60L*60L*1000L;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if(b!=null){
            focusedHomeId=b.getString("home.focus");pendingHomeScroll=focusedHomeId!=null;
            savedFilter=Math.max(0,Math.min(3,b.getInt("home.filter",0)));
        }else if(!getIntent().getBooleanExtra("quick_add",false)){
            String id=getIntent().getStringExtra(EXTRA_FOCUS_HOME_ID);getIntent().removeExtra(EXTRA_FOCUS_HOME_ID);
            if(id!=null&&!id.isEmpty()&&id.length()<=128){focusedHomeId=id;pendingHomeScroll=true;}
        }
        UiKit.applyWindow(this);
        build();
        if(getIntent().getBooleanExtra("quick_add",false))list.postDelayed(this::addDialog,250);
    }
    @Override protected void onResume(){super.onResume();render();}
    @Override protected void onSaveInstanceState(Bundle out){
        out.putString("home.focus",focusedHomeId);out.putInt("home.filter",statusFilter==null?savedFilter:statusFilter.getSelectedItemPosition());super.onSaveInstanceState(out);
    }

    private void build() {
        ScrollView sc=new ScrollView(this);
        LinearLayout root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(UiKit.dp(this,14),UiKit.dp(this,12),UiKit.dp(this,14),UiKit.dp(this,26));
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setBackground(UiKit.screenBackground(this));
        sc.addView(root);

        root.addView(UiKit.header(this,"خانه و نگهداری",v->finish()),UiKit.matchWrap(this,0,4));
        root.addView(UiKit.muted(this,"مدیریت سرویس‌های منزل و موعدهای دوره‌ای"),UiKit.matchWrap(this,0,12));

        LinearLayout hero=UiKit.colorfulCardLayout(this,7);
        hero.addView(UiKit.sectionTitle(this,"🏠 نگهداری خانه"));
        Button add=UiKit.primaryButton(this,"＋ ثبت سرویس منزل");
        add.setOnClickListener(v->addDialog());
        hero.addView(add,UiKit.matchWrap(this,10,0));
        root.addView(hero,UiKit.matchWrap(this,0,10));

        summaryBox=new LinearLayout(this);summaryBox.setOrientation(LinearLayout.VERTICAL);
        root.addView(summaryBox,UiKit.matchWrap(this,0,10));

        statusFilter=UiKit.styledSpinner(this);
        statusFilter.setAdapter(R03LifeUi.adapter(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"همه سرویس‌ها","موعد گذشته","تا ۳۰ روز آینده","بعداً"}));
        statusFilter.setSelection(savedFilter,false);statusFilter.setContentDescription("فیلتر موعدهای نگهداری خانه");
        statusFilter.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onItemSelected(android.widget.AdapterView<?> p,View v,int pos,long id){
            if(pos!=0){focusedHomeId=null;pendingHomeScroll=false;}render();
        }public void onNothingSelected(android.widget.AdapterView<?> p){}});
        root.addView(statusFilter,UiKit.matchWrap(this,0,10));

        list=new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        root.addView(list);
        setContentView(sc);
        render();
    }

    private EditText field(String hint){return UiKit.styleField(this,new EditText(this),hint);}

    private void addDialog() { editDialog(null); }
    private void editDialog(NexaStore.HomeItem existing) {
        LinearLayout box=UiKit.dialogPanel(this);

        Spinner cat=UiKit.styledSpinner(this);
        cat.setAdapter(R03LifeUi.adapter(
                this,
                android.R.layout.simple_spinner_dropdown_item,
                new String[]{"کولر","پکیج","فیلتر آب","تصفیه هوا","برق","لوله‌کشی","آسانسور","نظافت/سرویس","سایر"}
        ));

        EditText title=field("عنوان؛ مثلاً تعویض فیلتر آب");
        EditText cost=field("هزینه (اختیاری)");
        cost.setInputType(InputType.TYPE_CLASS_NUMBER);NumberFormatUtil.attachThousands(cost);
        EditText note=field("توضیحات");

        final long[] last={System.currentTimeMillis()};
        final long[] next={System.currentTimeMillis()+180L*24L*60L*60L*1000L};

        Button lastBtn=UiKit.secondaryButton(this,"آخرین سرویس: "+PersianDateUtil.pretty(last[0]));
        lastBtn.setOnClickListener(v->PersianDatePickerHelper.pickDateTime(this,last[0],"تاریخ و ساعت آخرین سرویس",ms->{last[0]=ms;lastBtn.setText("آخرین سرویس: "+PersianDateUtil.pretty(ms));}));

        Button nextBtn=UiKit.secondaryButton(this,"سرویس بعدی: "+PersianDateUtil.pretty(next[0]));
        nextBtn.setOnClickListener(v->PersianDatePickerHelper.pickDateTime(this,next[0],"تاریخ و ساعت سرویس بعدی",ms->{next[0]=ms;nextBtn.setText("سرویس بعدی: "+PersianDateUtil.pretty(ms));}));

        box.addView(NexaCareUi.formHeading(this,"🏠 جزئیات سرویس"));
        box.addView(UiKit.fieldLabel(this,"نوع سرویس"));box.addView(cat);
        box.addView(UiKit.fieldLabel(this,"عنوان"));box.addView(title);
        box.addView(UiKit.fieldLabel(this,"هزینه، اختیاری"));box.addView(cost);
        box.addView(UiKit.fieldLabel(this,"توضیحات"));box.addView(note);
        box.addView(NexaCareUi.formHeading(this,"📆 برنامه سرویس"));
        box.addView(lastBtn);box.addView(nextBtn);
        RepeatIntervalPicker interval=new RepeatIntervalPicker(this,box,existing==null?"none":existing.recurrence);
        if(existing!=null){cat.setSelection(Math.max(0,java.util.Arrays.asList("کولر","پکیج","فیلتر آب","تصفیه هوا","برق","لوله‌کشی","آسانسور","نظافت/سرویس","سایر").indexOf(existing.category)));
        title.setText(existing.title);if(existing.cost>0)cost.setText(NumberFormatUtil.grouped(existing.cost));note.setText(existing.note);
        last[0]=existing.lastServiceDate;next[0]=existing.nextDueDate;
        lastBtn.setText("آخرین سرویس: "+PersianDateUtil.pretty(last[0]));nextBtn.setText("سرویس بعدی: "+PersianDateUtil.pretty(next[0]));}
        AlertEditor alerts=new AlertEditor(this,box,existing==null?"10080,1440,0":existing.alertRules,existing==null?5:existing.alertRepeat);

        ScrollView formScroll=new ScrollView(this);formScroll.setFillViewport(false);formScroll.addView(box);
        R03PlannerUi.plannerDialog(this)
                .setTitle(existing==null?"سرویس جدید منزل":"ویرایش سرویس منزل")
                .setView(formScroll)
                .setPositiveButton("ذخیره",(d,w)->{
                    String t=title.getText().toString().trim();
                    if(t.isEmpty())t=String.valueOf(cat.getSelectedItem());

                    NexaStore.HomeItem x=existing==null?new NexaStore.HomeItem():existing;
                    x.alertRules=alerts.rules();x.alertRepeat=alerts.repeatMinutes();
                    x.category=String.valueOf(cat.getSelectedItem());
                    x.title=t;
                    x.lastServiceDate=last[0];
                    x.nextDueDate=next[0];x.recurrence=interval.rule();
                    x.note=note.getText().toString().trim();
                    x.cost=NumberFormatUtil.longValue(cost.getText());

                    if(existing==null)NexaStore.addHomeItem(this,x);else NexaStore.updateHomeItem(this,x);
                    LinkedReminderHelper.upsert(
                            this,
                            "home:"+x.id,
                            "سرویس خانه: "+x.title,
                            "خانه",
                            "🏠",
                            x.note,
                            x.nextDueDate,
                            x.alertRules,
                            x.alertRepeat,
                            x.recurrence
                    );
                    NexaStore.addHistory(this,"خانه","ثبت سرویس: "+x.title);
                    render();
                })
                .setNegativeButton("انصراف",null)
                .show();
    }

    private void render() {
        if(list==null)return;
        list.removeAllViews();
        List<NexaStore.HomeItem> data=NexaStore.homeItems(this);
        int matched=0;if(focusedHomeId!=null)for(NexaStore.HomeItem x:data)if(focusedHomeId.equals(x.id))matched++;
        if(matched!=1){focusedHomeId=null;pendingHomeScroll=false;}
        final String focusId=focusedHomeId;
        long now=System.currentTimeMillis(), soon=now+30L*DAY;
        int overdue=0, near=0, later=0; long totalCost=0;
        for(NexaStore.HomeItem x:data){
            totalCost+=Math.max(0,x.cost);
            if(x.nextDueDate>0 && x.nextDueDate<now)overdue++;
            else if(x.nextDueDate>0 && x.nextDueDate<=soon)near++; else later++;
        }
        if(summaryBox!=null){
            summaryBox.removeAllViews();
            summaryBox.addView(NexaCareUi.metrics(this,new String[]{"موعد گذشته","تا ۳۰ روز","برنامه‌ریزی‌شده"},
                    new int[]{overdue,near,later},new int[]{UiKit.RED,UiKit.GOLD,UiKit.GREEN}));
            TextView costNote=UiKit.muted(this,"مجموع "+data.size()+" سرویس • هزینه ثبت‌شده: "+
                    NumberFormatUtil.grouped(totalCost)+" تومان");
            summaryBox.addView(costNote,UiKit.matchWrap(this,8,0));
        }

        String filter=statusFilter==null?"همه سرویس‌ها":String.valueOf(statusFilter.getSelectedItem());
        int shown=0;
        for(NexaStore.HomeItem x:data){
            boolean isOver=x.nextDueDate>0 && x.nextDueDate<now;
            boolean isNear=x.nextDueDate>=now && x.nextDueDate<=soon;
            boolean isLater=!isOver&&!isNear;
            if("موعد گذشته".equals(filter)&&!isOver)continue;
            if("تا ۳۰ روز آینده".equals(filter)&&!isNear)continue;
            if("بعداً".equals(filter)&&!isLater)continue;
            shown++;
            LinearLayout c=NexaCareUi.record(this,isOver,isNear);
            c.addView(UiKit.sectionTitle(this,"🏠 "+x.title));
            String state=isOver?"موعد گذشته":(isNear?"نزدیک موعد":"برنامه‌ریزی‌شده");
            c.addView(UiKit.muted(this,x.category+" • موعد "+PersianDateUtil.format(x.nextDueDate)+ReminderRecurrence.labelSuffix(x.recurrence)),UiKit.matchWrap(this,5,7));
            c.addView(NexaCareUi.state(this,state,isOver?UiKit.RED:isNear?UiKit.GOLD:UiKit.GREEN));
            if(x.lastServiceDate>0)c.addView(UiKit.muted(this,"آخرین سرویس: "+PersianDateUtil.pretty(x.lastServiceDate)));
            if(x.cost>0)c.addView(UiKit.muted(this,String.format(Locale.US,"هزینه قبلی: %,d تومان",x.cost)));
            if(!x.note.isEmpty())c.addView(UiKit.muted(this,x.note),UiKit.matchWrap(this,4,0));

            Button edit=UiKit.editIconButton(this);edit.setOnClickListener(v->editDialog(x));
            LinearLayout iconActions=new LinearLayout(this);iconActions.setGravity(Gravity.CENTER_VERTICAL);iconActions.addView(edit,new LinearLayout.LayoutParams(UiKit.dp(this,44),UiKit.dp(this,44)));
            Button del=UiKit.deleteIconButton(this);
            del.setOnClickListener(v->R03PlannerUi.plannerDialog(this).setTitle("حذف این مورد؟")
                .setMessage(x.title).setPositiveButton("حذف",(d,w)->{
                LinkedReminderHelper.remove(this,"home:"+x.id);
                NexaStore.removeHomeItem(this,x.id);render();
                }).setNegativeButton("انصراف",null).show());
            LinearLayout.LayoutParams idlp=new LinearLayout.LayoutParams(UiKit.dp(this,44),UiKit.dp(this,44));idlp.setMargins(UiKit.dp(this,5),0,0,0);iconActions.addView(del,idlp);c.addView(iconActions,UiKit.matchWrap(this,8,0));
            c.setTag("nexa_home_row_"+x.id);list.addView(c,UiKit.matchWrap(this,0,10));
            if(focusId!=null&&focusId.equals(x.id)){
                c.setSelected(true);c.setBackground(R03PageUi.surface(this,R03HomeUi.cardColor(this),R03HomeUi.accent(this),18));
                if(pendingHomeScroll)c.post(()->{if(c.isAttachedToWindow()&&pendingHomeScroll&&focusId.equals(focusedHomeId)){
                    c.requestRectangleOnScreen(new android.graphics.Rect(0,0,c.getWidth(),c.getHeight()),false);pendingHomeScroll=false;
                }});
            }
        }
        if(shown==0){
            TextView e=UiKit.muted(this,data.isEmpty()?"سرویسی برای خانه ثبت نشده.":"موردی برای این فیلتر وجود ندارد.");
            e.setGravity(Gravity.CENTER);list.addView(e,UiKit.matchWrap(this,20,0));
        }
    }
}
