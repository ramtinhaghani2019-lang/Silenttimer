package com.example.silenttimer;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.content.Context;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.List;

/** Yearly occasions: accessible search, filter and management without home-screen clutter. */
public class AnnualOccasionsActivity extends Activity {
    private static final String[] FILTERS={OccasionDirectoryPolicy.ALL,OccasionDirectoryPolicy.SOON,
            OccasionDirectoryPolicy.BIRTHDAY,OccasionDirectoryPolicy.MARRIAGE,
            OccasionDirectoryPolicy.MEMORIAL,OccasionDirectoryPolicy.PERSONAL,OccasionDirectoryPolicy.PAUSED};
    private static final String[] LABELS={"همه","۳۰ روز آینده","تولد","ازدواج","یادبود","شخصی","متوقف"};
    public static final String EXTRA_FOCUS_OCCASION_ID="nexa.focus_occasion_id";
    private String focusedOccasionId;
    private boolean pendingOccasionScroll;
    private LinearLayout list,chips,legacyHost;
    private boolean legacyExpanded=false;
    private TextView summary;
    private EditText search;
    private String filter=OccasionDirectoryPolicy.ALL;

    @Override protected void onCreate(Bundle saved){
        super.onCreate(saved);UiKit.applyWindow(this);
        if(saved!=null){filter=saved.getString("occasion_filter",OccasionDirectoryPolicy.ALL);legacyExpanded=saved.getBoolean("occasion_legacy_expanded",false);focusedOccasionId=saved.getString("occasion.focus");}
        else {String id=getIntent().getStringExtra(EXTRA_FOCUS_OCCASION_ID);getIntent().removeExtra(EXTRA_FOCUS_OCCASION_ID);if(id!=null&&!id.isEmpty()&&id.length()<=128)focusedOccasionId=id;}
        pendingOccasionScroll=focusedOccasionId!=null;
        build();
        if(saved!=null)search.setText(saved.getString("occasion_search",""));
    }
    @Override protected void onSaveInstanceState(Bundle state){
        state.putString("occasion_filter",filter);state.putBoolean("occasion_legacy_expanded",legacyExpanded);state.putString("occasion.focus",focusedOccasionId);
        state.putString("occasion_search",search==null?"":search.getText().toString());
        super.onSaveInstanceState(state);
    }
    @Override protected void onResume(){super.onResume();render();}

    private void build(){
        ScrollView sc=new ScrollView(this);sc.setFillViewport(true);
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setBackground(UiKit.screenBackground(this));
        root.setPadding(UiKit.dp(this,14),UiKit.dp(this,10),UiKit.dp(this,14),UiKit.dp(this,28));sc.addView(root);
        root.addView(UiKit.header(this,"مناسبت‌ها",v->finish()),UiKit.matchWrap(this,0,9));
        // One concise action row replaces a tall banner and a full-width CTA.
        LinearLayout top=new LinearLayout(this);top.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView intro=UiKit.muted(this,"تولدها و سالگردها • یادآوری سالانه");
        intro.setMaxLines(2);
        top.addView(intro,new LinearLayout.LayoutParams(0,-2,1f));
        Button add=UiKit.primaryButton(this,"＋ جدید");
        add.setMinHeight(UiKit.dp(this,48));add.setMinimumHeight(UiKit.dp(this,48));
        add.setContentDescription("افزودن مناسبت جدید");
        add.setOnClickListener(v->startActivity(new Intent(this,OccasionEditActivity.class)));
        top.addView(add,new LinearLayout.LayoutParams(UiKit.dp(this,105),-2));
        root.addView(top,UiKit.matchWrap(this,0,10));

        search=UiKit.styleField(this,new EditText(this),"جست‌وجوی مناسبت…");
        search.setSingleLine(true);
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        search.setOnEditorActionListener((v,action,event)->{
            if(action==EditorInfo.IME_ACTION_SEARCH){
                InputMethodManager keyboard=(InputMethodManager)getSystemService(Context.INPUT_METHOD_SERVICE);
                if(keyboard!=null)keyboard.hideSoftInputFromWindow(search.getWindowToken(),0);
                search.clearFocus();
                render();
                return true;
            }
            return false;
        });
        search.setContentDescription("جست‌وجو در عنوان، نوع و تاریخ مناسبت");
        search.addTextChangedListener(new TextWatcher(){
            @Override public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            @Override public void onTextChanged(CharSequence s,int start,int before,int count){if(s.length()>0){focusedOccasionId=null;pendingOccasionScroll=false;}render();}
            @Override public void afterTextChanged(Editable e){}
        });
        LinearLayout searchRow=new LinearLayout(this);
        searchRow.setOrientation(LinearLayout.HORIZONTAL);
        searchRow.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        searchRow.setGravity(Gravity.CENTER_VERTICAL);
        searchRow.addView(search,new LinearLayout.LayoutParams(0,UiKit.dp(this,48),1f));
        Button reset=UiKit.iconButton(this,"×","پاک‌کردن جست‌وجو و همه فیلترها",UiKit.GOLD);
        reset.setContentDescription("پاک‌کردن جست‌وجو و نمایش همه مناسبت‌ها");
        reset.setOnClickListener(v->{
            filter=OccasionDirectoryPolicy.ALL;focusedOccasionId=null;pendingOccasionScroll=false;
            search.setText("");
            search.clearFocus();
            render();
        });
        LinearLayout.LayoutParams resetParams=new LinearLayout.LayoutParams(UiKit.dp(this,48),UiKit.dp(this,48));
        resetParams.setMargins(UiKit.dp(this,8),0,0,0);
        searchRow.addView(reset,resetParams);
        root.addView(searchRow,UiKit.matchWrap(this,0,9));

        chips=new LinearLayout(this);chips.setOrientation(LinearLayout.VERTICAL);
        chips.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.addView(chips,UiKit.matchWrap(this,0,10));
        summary=UiKit.sectionTitle(this,"");root.addView(summary,UiKit.matchWrap(this,0,10));
        legacyHost=new LinearLayout(this);legacyHost.setOrientation(LinearLayout.VERTICAL);root.addView(legacyHost,UiKit.matchWrap(this,0,8));
        list=new LinearLayout(this);list.setOrientation(LinearLayout.VERTICAL);root.addView(list);
        setContentView(sc);render();
    }
    private void renderLegacy(String query,long now){
        if(legacyHost==null)return;
        legacyHost.removeAllViews();
        List<NexaStore.Reminder> all=NexaStore.reminders(this);
        List<NexaStore.Reminder> legacy=LegacyOccasionView.select(all,query,filter,now);
        if(legacy.isEmpty()){legacyHost.setVisibility(View.GONE);return;}
        legacyHost.setVisibility(View.VISIBLE);
        LinearLayout box=R03PageUi.cardLayout(this);
        box.addView(UiKit.sectionTitle(this,"یادآورهای مرتبط با تولد و مناسبت"),UiKit.matchWrap(this,0,5));
        box.addView(UiKit.muted(this,"این "+legacy.size()+" رکورد در بخش یادآورها ذخیره شده‌اند؛ تاریخ آن‌ها موعد یادآور است، نه الزاماً تاریخ تولد. زمان‌بندی یا تکرار خودکار تغییر نمی‌کند."),UiKit.matchWrap(this,0,6));
        boolean shown=legacyExpanded||!SearchQueryPolicy.normalize(query).isEmpty();
        Button toggle=UiKit.secondaryButton(this,shown?"جمع کردن یادآورها":"نمایش "+legacy.size()+" یادآور");
        toggle.setTag("nexa_legacy_occasion_toggle");
        toggle.setOnClickListener(v->{legacyExpanded=!shown;render();});
        if(SearchQueryPolicy.normalize(query).isEmpty())box.addView(toggle,UiKit.matchWrap(this,0,6));
        if(shown)for(NexaStore.Reminder r:legacy){
            LinearLayout row=R03PageUi.cardLayout(this);
            row.setTag("nexa_legacy_occasion_"+r.id);
            row.addView(UiKit.sectionTitle(this,r.title));
            String date=r.whenMillis>0?PersianDateUtil.pretty(r.whenMillis):"ثبت نشده";
            row.addView(UiKit.muted(this,"موعد ثبت‌شده: "+date+" • "+(r.done?"انجام‌شده":r.active?"فعال":"متوقف")),UiKit.matchWrap(this,4,0));
            Button manage=UiKit.secondaryButton(this,"باز کردن یادآور اصلی");
            manage.setContentDescription("باز کردن یادآور اصلی "+r.title);
            if(LegacyOccasionView.unique(all,r.id)==null)manage.setEnabled(false);
            manage.setOnClickListener(v->{
                NexaStore.Reminder current=LegacyOccasionView.unique(NexaStore.reminders(this),r.id);
                if(current==null){render();return;}
                startActivity(new Intent(this,ReminderEditActivity.class).putExtra("edit_id",current.id));
            });
            row.addView(manage,UiKit.matchWrap(this,6,0));
            box.addView(row,UiKit.matchWrap(this,5,0));
        }
        legacyHost.addView(box,UiKit.matchWrap(this,0,0));
    }
    private void renderChips(){
        if(chips==null)return;
        chips.removeAllViews();
        float width=getResources().getDisplayMetrics().widthPixels/Math.max(0.1f,getResources().getDisplayMetrics().density);
        int columns=TimelineActivity.filterColumns(width,getResources().getConfiguration().fontScale,false);
        LinearLayout row=null;
        for(int i=0;i<FILTERS.length;i++){
            if(i%columns==0){row=new LinearLayout(this);row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);chips.addView(row,UiKit.matchWrap(this,0,5));}
            final String key=FILTERS[i];
            boolean selected=key.equals(filter);
            TextView chip=UiKit.chip(this,LABELS[i],selected);
            chip.setMinHeight(UiKit.dp(this,44));
            chip.setMinWidth(UiKit.dp(this,56));
            chip.setGravity(Gravity.CENTER);
            chip.setFocusable(true);chip.setClickable(true);
            chip.setSelected(selected);
            chip.setContentDescription("فیلتر "+LABELS[i]+(selected?"، انتخاب‌شده":""));
            chip.setTag("nexa_occasion_filter_"+key);
            chip.setOnClickListener(v->{filter=key;focusedOccasionId=null;pendingOccasionScroll=false;render();});
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1f);
            lp.setMargins(UiKit.dp(this,3),0,UiKit.dp(this,3),0);
            row.addView(chip,lp);
        }
    }
    private void render(){
        if(list==null || summary==null)return;
        renderChips();list.removeAllViews();
        OccasionStore.Scan scan=OccasionStore.scan(this);
        List<OccasionStore.Occasion> all=scan.valid;
        int matches=0;if(focusedOccasionId!=null)for(OccasionStore.Occasion e:all)if(focusedOccasionId.equals(e.id))matches++;
        if(matches!=1){focusedOccasionId=null;pendingOccasionScroll=false;}
        final String focusId=focusedOccasionId;
        long now=System.currentTimeMillis();
        String query=search==null?"":search.getText().toString();
        List<OccasionStore.Occasion> shown=OccasionDirectoryPolicy.select(all,query,filter,now);
        int active=0;for(OccasionStore.Occasion e:all)if(e.active)active++;
        summary.setText("مناسبت‌های سالانه: "+shown.size()+" مورد • "+active+" فعال از "+all.size());
        if(scan.unreadable||scan.hidden>0){
            TextView warning=UiKit.muted(this,scan.unreadable?
                "فهرست مناسبت‌ها قابل بررسی نیست؛ دادهٔ اصلی حفظ شده و تغییر آن ممکن نیست.":
                scan.hidden+" رکورد ناسازگار یا دارای شناسهٔ مبهم نمایش داده نمی‌شود؛ دادهٔ اصلی حفظ شده است. بدون بررسی حذف یا اصلاح نمی‌شود.");
            warning.setTag("nexa_occasion_retained_warning");
            list.addView(warning,UiKit.matchWrap(this,0,8));
        }
        renderLegacy(query,now);
        summary.setTextSize(13.5f);
        summary.setTextColor(R03PlannerUi.plannerTone(this,UiKit.GOLD));
        if(shown.isEmpty()){
            String message=all.isEmpty()?"هنوز مناسبت سالانه‌ای ثبت نشده. یادآورهای قدیمی، اگر وجود داشته باشند، در بخش جداگانه بالای صفحه هستند.":
                    "با این جست‌وجو یا فیلتر، مناسبتی پیدا نشد.";
            list.addView(UiKit.emptyState(this,"مناسبتی برای نمایش نیست",message),UiKit.matchWrap(this,10,8));
            if(!all.isEmpty()){
                Button clear=UiKit.secondaryButton(this,"نمایش همه مناسبت‌ها");
                clear.setOnClickListener(v->{filter=OccasionDirectoryPolicy.ALL;search.setText("");render();});
                list.addView(clear,UiKit.matchWrap(this,4,8));
            }
            return;
        }
        for(OccasionStore.Occasion e:shown){
            // Compact native surface: name and actions share a row; details remain readable.
            LinearLayout card=R03PageUi.cardLayout(this);card.setTag("nexa_occasion_row_"+e.id);
            if(focusId!=null&&focusId.equals(e.id)){
                card.setSelected(true);card.addView(R03PageUi.muted(this,"مناسبت انتخاب‌شده"),UiKit.matchWrap(this,0,6));
                if(pendingOccasionScroll)card.post(()->{if(card.isAttachedToWindow()&&pendingOccasionScroll&&focusId.equals(focusedOccasionId)){
                    pendingOccasionScroll=false;card.requestRectangleOnScreen(new android.graphics.Rect(0,0,card.getWidth(),card.getHeight()),false);
                }});
            }
            card.setMinimumHeight(UiKit.dp(this,90));
            LinearLayout line=new LinearLayout(this);
            line.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            line.setGravity(Gravity.CENTER_VERTICAL);
            TextView heading=UiKit.sectionTitle(this,e.icon()+"  "+e.title);
            heading.setMaxLines(2);
            heading.setTextSize(15f);
            line.addView(heading,new LinearLayout.LayoutParams(0,-2,1f));
            Button edit=UiKit.iconButton(this,"✎","ویرایش مناسبت "+e.title,UiKit.GOLD);
            edit.setOnClickListener(v->open(e));
            line.addView(edit,new LinearLayout.LayoutParams(UiKit.dp(this,46),UiKit.dp(this,46)));
            Button manage=UiKit.iconButton(this,"⋮","مدیریت هشدار و حذف مناسبت "+e.title,UiKit.GOLD);
            manage.setOnClickListener(v->manage(e));
            LinearLayout.LayoutParams mp=new LinearLayout.LayoutParams(UiKit.dp(this,46),UiKit.dp(this,46));
            mp.setMargins(UiKit.dp(this,6),0,0,0);
            line.addView(manage,mp);
            card.addView(line);
            card.addView(UiKit.muted(this,e.typeLabel()+"  •  "+AnnualOccasionDates.dateLabel(e)),UiKit.matchWrap(this,4,0));
            long next=AnnualOccasionDates.next(e,now);
            String nextText=e.active?"نوبت بعد: "+PersianDateUtil.pretty(next):"هشدار سالانه متوقف است";
            TextView nextLabel=UiKit.muted(this,nextText);
            nextLabel.setTextColor(R03PlannerUi.plannerTone(this,e.active?UiKit.MUTED:UiKit.ORANGE));
            nextLabel.setMaxLines(2);
            card.addView(nextLabel,UiKit.matchWrap(this,4,0));
            card.setClickable(true);card.setFocusable(true);
            card.setOnClickListener(v->open(e));
            card.setContentDescription("مناسبت "+e.title+"؛ "+e.typeLabel()+"؛ "+nextText+"؛ برای ویرایش باز کنید");
            list.addView(card,UiKit.matchWrap(this,0,8));
        }
    }
    private void open(OccasionStore.Occasion e){
        Intent i=new Intent(this,OccasionEditActivity.class);i.putExtra("id",e.id);startActivity(i);
    }
    private void manage(OccasionStore.Occasion e){
        String first=e.active?"⏸ توقف هشدار سالانه":"🔔 فعال‌سازی هشدار سالانه";
        R03PlannerUi.plannerDialog(this).setTitle(e.title)
                .setItems(new String[]{first,"حذف مناسبت"},(d,choice)->{
                    if(choice==0){
                        OccasionStore.Occasion changed=e.copy();changed.active=!e.active;
                        if(!OccasionStore.update(this,changed)){showWriteFailure();render();return;}
                        OccasionScheduler.schedule(this,changed);
                        render();
                    }else delete(e);
                }).setNegativeButton("انصراف",null).show();
    }
    private void showWriteFailure(){android.widget.Toast.makeText(this,"تغییر انجام نشد؛ اطلاعات فعلی حفظ شد. دوباره بررسی کنید.",android.widget.Toast.LENGTH_LONG).show();}
    private void delete(OccasionStore.Occasion e){
        R03PlannerUi.plannerDialog(this).setTitle("حذف مناسبت")
            .setMessage("«"+e.title+"» و هشدار سالانه‌اش حذف شود؟")
            .setPositiveButton("حذف",(d,w)->{
                if(!OccasionStore.delete(this,e)){showWriteFailure();render();return;}
                OccasionScheduler.cancel(this,e);render();
            })
            .setNegativeButton("انصراف",null).show();
    }
}
