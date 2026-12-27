package com.example.silenttimer;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.content.Intent;

import java.util.Comparator;
import java.util.List;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;

public class TimelineActivity extends Activity {
    private static final long DAY=24L*60L*60L*1000L;
    private static final class Event {
        long time; String icon,title,sub,kind; Intent target; boolean completed;
        Event(long t,String i,String ti,String s,String k){this(t,i,ti,s,k,null);}
        Event(long t,String i,String ti,String s,String k,Intent target){time=t;icon=i;title=ti;sub=s;kind=k;this.target=target;}
    }
    private final List<Event> future=new ArrayList<>();
    private final List<Event> past=new ArrayList<>();
    private LinearLayout content,filters,windows,summaryStats;
    private TextView visibleCount,clearFilters,nextSeven;
    private int futureLimit=40,pastLimit=60;
    private String filter="all";
    private String window="all";
    private final Set<String> expandedHistoryGroups=new HashSet<>();
    private final Map<String,Integer> historyDetailLimits=new HashMap<>();
    private static final String STATE_HISTORY_EXPANDED="timeline_history_expanded";
    private void resetLimits(){futureLimit=40;pastLimit=60;}
    private void navigate(Class<?> target){startActivity(new Intent(this,target));finish();}

    private static final String STATE_FILTER="timeline_filter";
    private static final String STATE_WINDOW="timeline_window";
    private static final String STATE_FUTURE_LIMIT="timeline_future_limit";
    private static final String STATE_PAST_LIMIT="timeline_past_limit";

    @Override protected void onCreate(Bundle b){
        super.onCreate(b);
        R03PageUi.applyWindow(this);
        if(b!=null){
            filter=b.getString(STATE_FILTER,"all");
            window=b.getString(STATE_WINDOW,"all");
            futureLimit=Math.max(40,b.getInt(STATE_FUTURE_LIMIT,40));
            pastLimit=Math.max(60,b.getInt(STATE_PAST_LIMIT,60));
            ArrayList<String> expanded=b.getStringArrayList(STATE_HISTORY_EXPANDED);
            if(expanded!=null)expandedHistoryGroups.addAll(expanded);
        }
        build();
    }

    @Override protected void onSaveInstanceState(Bundle out){
        out.putString(STATE_FILTER,filter);
        out.putString(STATE_WINDOW,window);
        out.putInt(STATE_FUTURE_LIMIT,futureLimit);
        out.putInt(STATE_PAST_LIMIT,pastLimit);
        out.putStringArrayList(STATE_HISTORY_EXPANDED,new ArrayList<>(expandedHistoryGroups));
        super.onSaveInstanceState(out);
    }

    private int shownAppearance=-1;
    private ScrollView pageScroll;
    private void build(){
        shownAppearance=R03Appearance.signature(this);R03PageUi.applyWindow(this);
        LinearLayout frame=new LinearLayout(this);
        frame.setOrientation(LinearLayout.VERTICAL);
        frame.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        frame.setBackground(R03PageUi.screenBackground(this));
        ScrollView sc=new ScrollView(this);pageScroll=sc;
        sc.setFillViewport(true);
        LinearLayout root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(UiKit.dp(this,12),UiKit.dp(this,10),UiKit.dp(this,12),UiKit.dp(this,16));
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setBackground(R03PageUi.screenBackground(this)); sc.addView(root);
        frame.addView(sc,new LinearLayout.LayoutParams(-1,0,1f));
        root.addView(R03PageUi.header(this,"خط زمانی",v->finish()),UiKit.matchWrap(this,0,4));
        root.addView(R03PageUi.muted(this,"موعدها، سررسیدها و سابقه فعالیت‌ها"),UiKit.matchWrap(this,0,9));

        collect();
        root.addView(R03PageUi.muted(this,"آمار کل رویدادها، مستقل از فیلترهای پایین"),UiKit.matchWrap(this,0,4));
        summaryStats=new LinearLayout(this);summaryStats.setOrientation(LinearLayout.VERTICAL);
        summaryStats.setTag("nexa_timeline_summary");root.addView(summaryStats,UiKit.matchWrap(this,0,7));
        nextSeven=R03PageUi.muted(this,"");nextSeven.setTextColor(R03HomeUi.accent(this));
        nextSeven.setTag("nexa_timeline_week_summary");root.addView(nextSeven,UiKit.matchWrap(this,0,10));
        LinearLayout filterHeader=new LinearLayout(this);
        filterHeader.setGravity(android.view.Gravity.CENTER_VERTICAL);
        filterHeader.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        TextView filterLabel=R03PageUi.sectionTitle(this,"فیلتر رویدادها");
        filterLabel.setTextSize(13.5f);
        filterHeader.addView(filterLabel,new LinearLayout.LayoutParams(0,-2,1f));
        clearFilters=R03PageUi.chip(this,"نمایش همه",false);
        clearFilters.setContentDescription("پاک کردن همه فیلترهای خط زمانی");
        clearFilters.setOnClickListener(v->{
            filter="all";window="all";resetLimits();
            renderFilters();renderWindows();render();
        });
        filterHeader.addView(clearFilters);
        root.addView(filterHeader,UiKit.matchWrap(this,0,6));

        filters=new LinearLayout(this);filters.setOrientation(LinearLayout.VERTICAL);
        filters.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);filters.setTag("nexa_timeline_categories");
        root.addView(filters,UiKit.matchWrap(this,0,8));
        root.addView(R03PageUi.muted(this,"بازهٔ زمانی"),UiKit.matchWrap(this,0,4));
        windows=new LinearLayout(this);windows.setOrientation(LinearLayout.VERTICAL);
        windows.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);windows.setTag("nexa_timeline_windows");
        renderWindows();
        root.addView(windows,UiKit.matchWrap(this,0,7));
        visibleCount=R03PageUi.muted(this,"");
        visibleCount.setTextSize(11.5f);
        root.addView(visibleCount,UiKit.matchWrap(this,0,7));
        content=new LinearLayout(this); content.setOrientation(LinearLayout.VERTICAL); root.addView(content);
        renderFilters(); render();
        LinearLayout nav=NexaPrimaryNav.render(this);
        LinearLayout.LayoutParams navLp=new LinearLayout.LayoutParams(-1,-2);
        navLp.setMargins(UiKit.dp(this,12),0,UiKit.dp(this,12),UiKit.dp(this,9));
        frame.addView(nav,navLp);
        setContentView(frame);
    }

    private boolean isActionable(Event e){return !e.completed&&!"history".equals(e.kind)&&!"service".equals(e.kind)&&!"occasion".equals(e.kind);}

    private void collect(){
        future.clear(); past.clear(); long now=System.currentTimeMillis();
        long todayStart=AgendaDuePolicy.startOfDay(now);
        for(NexaStore.Reminder r:NexaStore.reminders(this)) if(AgendaDuePolicy.includeReminder(r.active,r.done)&&r.whenMillis>0){
            long shown=r.done?r.whenMillis:AgendaDuePolicy.shownDue(r.whenMillis,r.recurrence,todayStart);
            Intent i=new Intent(this,ReminderEditActivity.class);
            i.putExtra("edit_id",r.id);
            Event e=new Event(shown,r.icon,r.title,r.category,"reminder",i);e.completed=r.done;put(e,now);
        }
        for(OccasionStore.Occasion e:OccasionStore.all(this))if(e.active){
            long at=AnnualOccasionDates.next(e,todayStart-1);
            if(at>0)put(new Event(at,e.icon(),e.title,e.typeLabel()+" • مناسبت سالانه","occasion",new Intent(this,AnnualOccasionsActivity.class).putExtra(AnnualOccasionsActivity.EXTRA_FOCUS_OCCASION_ID,e.id)),now);
        }
        for(NexaStore.Medicine m:NexaStore.medicines(this)) if(m.active&&m.nextDoseMillis>0) put(new Event(m.nextDoseMillis,"💊",m.name,m.dose,"medicine",new Intent(this,MedicineActivity.class).putExtra(MedicineActivity.EXTRA_FOCUS_MEDICINE_ID,m.id)),now);
        for(NexaStore.CaseItem x:NexaStore.cases(this)){
            long shown=CaseOverviewPolicy.shownDate(x.whenMillis,x.recurrence,now);
            if(shown>0)put(new Event(shown,"⚖️",x.title,"دادگاه • "+x.caseNumber,"case",new Intent(this,CaseActivity.class).putExtra(CaseActivity.EXTRA_FOCUS_CASE_ID,x.id)),now);
        }
        for(NexaStore.BillItem x:NexaStore.bills(this)) if(!x.paid&&x.dueDate>0) put(new Event(x.dueDate,"💳",x.title,x.type,"bill",new Intent(this,BillsActivity.class).putExtra(BillsActivity.EXTRA_FOCUS_BILL_ID,x.id)),now);
        for(NexaStore.DocumentItem x:NexaStore.documents(this)) if(x.expiryDate>0) put(new Event(x.expiryDate,"📄","انقضای "+x.title,x.type,"doc",new Intent(this,DocsActivity.class).putExtra("nexa.search.document_id",x.id)),now);
        for(NexaStore.HomeItem x:NexaStore.homeItems(this)) if(x.nextDueDate>0) put(new Event(x.nextDueDate,"🏠",x.title,x.category,"home",new Intent(this,HomeCareActivity.class).putExtra(HomeCareActivity.EXTRA_FOCUS_HOME_ID,x.id)),now);
        for(NexaStore.TodoItem x:NexaStore.todos(this)) if(!x.done&&x.dueMillis>0) put(new Event(x.dueMillis,"✅",x.title,x.category,"todo",new Intent(this,NexaListActivity.class).putExtra(NexaListActivity.EXTRA_FOCUS_TODO_ID,x.id)),now);
        for(NexaStore.ServiceRecord x:NexaStore.services(this)) if(x.nextDueDate>0) put(new Event(x.nextDueDate,"🚗",x.category,x.km+" km • "+VehicleActivity.serviceVehicleLabel(this,x.vehicleId),"vehicle",VehicleActivity.serviceIntent(this,x.vehicleId,x.id)),now);
        for(NexaStore.ServiceRecord x:NexaStore.services(this)) if(x.dateMillis>0) past.add(new Event(x.dateMillis,"🔧",x.category,x.km+" km • "+x.note,"service"));
        for(NexaStore.HistoryItem x:NexaStore.history(this)) if(x.time>0) past.add(new Event(x.time,"◷",x.type,x.text,"history"));
        future.sort(Comparator.comparingLong(a->a.time)); past.sort((a,b)->Long.compare(b.time,a.time));
    }
    private void put(Event e,long now){(!e.completed&&e.time>now?future:past).add(e);}

    /** All options sit in visible, accessible rows; no horizontal strip hides categories. */
    private static final String[] CATEGORY_LABELS={"همه","یادآور","دارو","مالی","دادگاه","کارها","مدارک","خانه","خودرو","سابقه"};
    private static final String[] CATEGORY_KEYS={"all","reminder","medicine","bill","case","todo","doc","home","vehicle","history"};
    private static final String[] WINDOW_LABELS={"همه زمان‌ها","امروز","۷ روز","معوق"};
    private static final String[] WINDOW_KEYS={"all","today","7d","overdue"};
    static int filterColumns(float widthDp,float fontScale,boolean timeWindow){
        if(fontScale>=1.6f||widthDp<280f)return 1;
        return timeWindow||widthDp<350f||fontScale>=1.3f?2:3;
    }
    private void renderChoiceRows(LinearLayout target,String[] labels,String[] keys,String selected,boolean timeWindow){
        target.removeAllViews();
        float density=getResources().getDisplayMetrics().density;
        int columns=filterColumns(getResources().getDisplayMetrics().widthPixels/Math.max(0.1f,density),
                getResources().getConfiguration().fontScale,timeWindow);
        for(int start=0;start<labels.length;start+=columns){
            LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);
            row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);int end=Math.min(start+columns,labels.length);
            for(int pos=start;pos<end;pos++){
                String key=keys[pos];TextView chip=NexaAgendaUi.chip(this,labels[pos],key.equals(selected));
                chip.setMinHeight(UiKit.dp(this,48));chip.setPadding(UiKit.dp(this,5),UiKit.dp(this,5),UiKit.dp(this,5),UiKit.dp(this,5));
                chip.setContentDescription((timeWindow?"بازه: ":"نوع: ")+labels[pos]);
                chip.setTag((timeWindow?"timeline_window_":"timeline_kind_")+key);
                chip.setOnClickListener(v->{
                    if(timeWindow){window=key;resetLimits();renderWindows();render();}
                    else{filter=key;resetLimits();renderFilters();render();}
                });
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1f);
                lp.setMargins(UiKit.dp(this,3),0,UiKit.dp(this,3),0);row.addView(chip,lp);
            }
            target.addView(row,UiKit.matchWrap(this,4,0));
        }
    }
    private void renderFilters(){renderChoiceRows(filters,CATEGORY_LABELS,CATEGORY_KEYS,filter,false);}
    private void renderWindows(){renderChoiceRows(windows,WINDOW_LABELS,WINDOW_KEYS,window,true);}
    private void refreshSummary(long now){
        int overdue=0,next7=0;
        long weekEnd=AgendaDuePolicy.afterCalendarDays(AgendaDuePolicy.startOfDay(now),7);
        for(Event e:past)if(isActionable(e)&&e.time>0&&e.time<now)overdue++;
        for(Event e:future)if(e.time<weekEnd)next7++;
        summaryStats.removeAllViews();
        summaryStats.addView(NexaAgendaUi.stats(this,new String[]{"پیش رو","معوق","گذشته و تکمیل‌شده"},
                new String[]{String.valueOf(future.size()),String.valueOf(overdue),String.valueOf(past.size())},
                new int[]{UiKit.PURPLE,UiKit.RED,UiKit.BLUE}),UiKit.matchWrap(this,0,0));
        nextSeven.setText("۷ روز آینده: "+next7+" رویداد");
    }
    private boolean matchesWindow(Event e,long now){
        if("all".equals(window))return true;
        if("overdue".equals(window))return isActionable(e)&&e.time>0&&e.time<now;
        long start=AgendaDuePolicy.startOfDay(now);
        long end=AgendaDuePolicy.afterCalendarDays(start,"today".equals(window)?1:7);
        return e.time>=start&&e.time<end;
    }
    private boolean matches(Event e){
        if("all".equals(filter))return true;
        if("reminder".equals(filter)&&"occasion".equals(e.kind))return true;
        if("due".equals(filter))return !"history".equals(e.kind)&&!"service".equals(e.kind)&&!"medicine".equals(e.kind);
        if("history".equals(filter))return "history".equals(e.kind)||"service".equals(e.kind);
        return filter.equals(e.kind);
    }

    private void render(){
        content.removeAllViews();long now=System.currentTimeMillis();refreshSummary(now);
        List<Event> visibleFuture=new ArrayList<>(),visiblePast=new ArrayList<>();
        for(Event e:future)if(matches(e)&&matchesWindow(e,now))visibleFuture.add(e);
        for(Event e:past)if(matches(e)&&matchesWindow(e,now))visiblePast.add(e);
        int visible=visibleFuture.size()+visiblePast.size();
        if(visibleCount!=null)visibleCount.setText(visible+" رویداد در این نمایش");
        if(clearFilters!=null)clearFilters.setVisibility(
                "all".equals(filter)&&"all".equals(window)?View.GONE:View.VISIBLE);
        if(visibleFuture.isEmpty()&&visiblePast.isEmpty()){
            content.addView(R03PageUi.emptyState(this,"موردی پیدا نشد","فیلتر یا بازه زمانی را تغییر بده."));
            return;
        }
        if(!visibleFuture.isEmpty())renderSection("پیش رو",visibleFuture,now,true);
        if(!visiblePast.isEmpty())renderSection("معوق، تکمیل‌شده و سابقه",visiblePast,now,false);
    }
    private static final class HistoryRow {
        final String key;
        final String medicine;
        final List<Event> events=new ArrayList<>();
        HistoryRow(String key,String medicine){this.key=key;this.medicine=medicine;}
    }

    private List<HistoryRow> groupHistory(List<Event> events){
        List<HistoryRow> rows=new ArrayList<>();
        Map<String,HistoryRow> byMedicine=new LinkedHashMap<>();
        for(Event e:events){
            String key=TimelineHistoryGroupPolicy.keyFor(e.kind,e.title,e.sub);
            HistoryRow row=key==null?null:byMedicine.get(key);
            if(row==null){
                row=new HistoryRow(key,key==null?null:
                        TimelineHistoryGroupPolicy.medicineName(e.title,e.sub));
                rows.add(row);
                if(key!=null)byMedicine.put(key,row);
            }
            row.events.add(e);
        }
        return rows;
    }

    private void renderSection(String title,List<Event> events,long now,boolean upcoming){
        LinearLayout card=new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        List<HistoryRow> rows=upcoming?null:groupHistory(events);
        TextView heading=R03PageUi.sectionTitle(this,upcoming?title+" ("+events.size()+")":
                title+" ("+events.size()+" رویداد • "+rows.size()+" کارت)");
        heading.setTextSize(14.5f);
        card.addView(heading,UiKit.matchWrap(this,3,5));
        int limit=upcoming?futureLimit:pastLimit;
        int total=upcoming?events.size():rows.size();
        int count=Math.min(limit,total);
        for(int k=0;k<count;k++){
            if(upcoming)addEvent(card,events.get(k),now);
            else{
                HistoryRow row=rows.get(k);
                if(row.key!=null && row.events.size()>1)addGroupedHistory(card,row);
                else addEvent(card,row.events.get(0),now);
            }
        }
        if(count<total){
            Button more=R03PageUi.secondaryButton(this,"نمایش "+Math.min(40,total-count)+" کارت دیگر");
            more.setContentDescription("نمایش رویدادهای بیشتر؛ "+(total-count)+" کارت باقی‌مانده");
            more.setOnClickListener(v->{
                if(upcoming)futureLimit+=40;else pastLimit+=40;
                render();
            });
            card.addView(more,UiKit.matchWrap(this,12,0));
        }
        content.addView(card,UiKit.matchWrap(this,0,12));
    }

    private void addGroupedHistory(LinearLayout parent,HistoryRow group){
        LinearLayout card=R03PageUi.cardLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(UiKit.dp(this,11),UiKit.dp(this,9),UiKit.dp(this,11),UiKit.dp(this,9));
        card.setBackground(R03PageUi.card(this));
        card.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        LinearLayout head=new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(android.view.Gravity.CENTER_VERTICAL);
        head.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        NexaOutlineIcon icon=new NexaOutlineIcon(this,"medicine",R03HomeUi.accent(this));
        head.addView(icon,new LinearLayout.LayoutParams(UiKit.dp(this,38),UiKit.dp(this,38)));
        LinearLayout labels=new LinearLayout(this);
        labels.setOrientation(LinearLayout.VERTICAL);
        TextView name=R03PageUi.sectionTitle(this,"دارو • "+group.medicine);
        name.setTextSize(14f);
        labels.addView(name);
        int warnings=0;
        for(Event e:group.events)if(e.sub!=null && e.sub.contains("هشدار"))warnings++;
        String summary=group.events.size()+" سابقه"+(warnings>0?" • "+warnings+" هشدار":"")+
                " • آخرین: "+PersianDateUtil.pretty(group.events.get(0).time);
        TextView detail=R03PageUi.muted(this,summary);detail.setTextSize(11.5f);detail.setMaxLines(2);
        labels.addView(detail,UiKit.matchWrap(this,3,0));
        head.addView(labels,new LinearLayout.LayoutParams(0,-2,1f));
        boolean expanded=expandedHistoryGroups.contains(group.key);
        TextView expand=R03PageUi.muted(this,expanded?"▴ بستن":"▾ بازکردن");
        expand.setTextColor(R03HomeUi.accent(this));expand.setTextSize(11f);
        expand.setGravity(android.view.Gravity.CENTER);
        head.addView(expand,new LinearLayout.LayoutParams(UiKit.dp(this,70),UiKit.dp(this,44)));
        head.setMinimumHeight(UiKit.dp(this,56));
        head.setClickable(true);head.setFocusable(true);
        head.setContentDescription((expanded?"بستن":"نمایش")+" سوابق "+group.medicine+
                "، "+group.events.size()+" مورد");
        UiKit.touchFeedback(this,head,R03HomeUi.accent(this),14);
        head.setOnClickListener(v->{
            if(!expandedHistoryGroups.add(group.key))expandedHistoryGroups.remove(group.key);
            render();
        });
        card.addView(head,UiKit.matchWrap(this,0,0));
        if(expanded){
            int count=Math.min(group.events.size(),historyDetailLimits.containsKey(group.key)?
                    historyDetailLimits.get(group.key):8);
            for(int index=0;index<count;index++){
                Event e=group.events.get(index);
                LinearLayout compact=new LinearLayout(this);
                compact.setOrientation(LinearLayout.VERTICAL);
                compact.setPadding(UiKit.dp(this,8),UiKit.dp(this,7),UiKit.dp(this,8),UiKit.dp(this,7));
                if(index%2==0)compact.setBackground(UiKit.rounded(this,R03HomeUi.subColor(this),9));
                TextView state=R03PageUi.muted(this,TimelineHistoryGroupPolicy.actionFor(e.sub));
                state.setTextSize(12f);
                state.setTextColor(e.sub!=null&&e.sub.contains("هشدار")?R03HomeUi.accent(this):R03HomeUi.text(this));
                compact.addView(state);
                TextView date=R03PageUi.muted(this,PersianDateUtil.pretty(e.time));
                date.setTextSize(10.5f);
                compact.addView(date,UiKit.matchWrap(this,2,0));
                card.addView(compact,UiKit.matchWrap(this,index==0?8:3,0));
            }
            if(count<group.events.size()){
                TextView more=R03PageUi.chip(this,"نمایش "+Math.min(8,group.events.size()-count)+" سابقه دیگر",false);
                more.setTextColor(R03HomeUi.accent(this));
                more.setContentDescription("نمایش سابقه‌های بیشتر "+group.medicine);
                more.setOnClickListener(v->{historyDetailLimits.put(group.key,count+8);render();});
                card.addView(more,UiKit.matchWrap(this,7,0));
            }
        }
        parent.addView(card,UiKit.matchWrap(this,5,3));
    }

    private void addEvent(LinearLayout parent,Event e,long now){
        boolean isPast=e.time<=now;
        int tone=e.completed?UiKit.GREEN:isPast?(isActionable(e)?UiKit.RED:UiKit.BLUE):UiKit.PURPLE;
        long start=AgendaDuePolicy.startOfDay(now);
        long tomorrow=AgendaDuePolicy.afterCalendarDays(start,1);
        long week=AgendaDuePolicy.afterCalendarDays(start,7);
        String status="occasion".equals(e.kind)&&e.time>=start&&e.time<tomorrow?"مناسبت امروز":e.completed?"انجام‌شده":isPast?(isActionable(e)?"معوق":"سابقه"):
                (e.time<tomorrow?"امروز":e.time<week?"این هفته":"پیش رو");
        LinearLayout row=NexaAgendaUi.event(this,e.icon,e.title,
                PersianDateUtil.pretty(e.time)+(e.sub==null||e.sub.isEmpty()?"":" • "+e.sub),
                status,tone,e.target!=null);
        if(e.target!=null){ row.setOnClickListener(v->startActivity(e.target)); row.setContentDescription("باز کردن "+e.title); }
        parent.addView(row,UiKit.matchWrap(this,8,2));
    }

    @Override protected void onResume(){super.onResume();
        if(content!=null){
            if(shownAppearance!=R03Appearance.signature(this)){
                int y=pageScroll==null?0:pageScroll.getScrollY();build();
                if(pageScroll!=null)pageScroll.post(()->pageScroll.scrollTo(0,y));
            }else{collect();render();}
        }
    }
}
