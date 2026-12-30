package com.example.silenttimer;

import android.app.Activity;
import android.os.Bundle;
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
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import android.content.Intent;
import android.text.Editable;
import android.text.TextWatcher;
import java.util.HashMap;
import java.util.Map;

public class SearchActivity extends Activity {
    private EditText q;
    private LinearLayout results;
    private TextView summary;
    private String lastQuery = "";
    private final List<SearchHit> hits=new ArrayList<>();
    private LinearLayout filterBar;
    private LinearLayout filters;
    private int selectedFilter=SearchDisplayPolicy.ALL;
    private int pageSize=100;
    private boolean financeUnavailable;
    private boolean resumedOnce;
    private static final class SearchHit{
        final String title,detail;final Intent target;final int score,group,order;
        SearchHit(String t,String d,Intent i,int s,int g,int o){title=t;detail=d;target=i;score=s;group=g;order=o;}
    }

    @Override
    protected void onCreate(Bundle b){
        super.onCreate(b);
        UiKit.applyWindow(this);
        R03PageUi.applyWindow(this);
        if(!authorized()){finish();return;}
        build();
        if(b!=null){
            String restored=b.getString("nexa.search.query","");
            if(!restored.trim().isEmpty()){
                q.setText(restored);
                search();
                int previous=b.getInt("nexa.search.filter",SearchDisplayPolicy.ALL);
                if(previous>=SearchDisplayPolicy.ALL && previous<SearchDisplayPolicy.FILTERS.length){
                    selectedFilter=previous;
                    showResults();
                }
            }
        }
    }

    private void build(){
        ScrollView sc=new ScrollView(this);
        LinearLayout root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(UiKit.dp(this,20),UiKit.dp(this,18),UiKit.dp(this,20),UiKit.dp(this,30));
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setBackground(R03PageUi.screenBackground(this));
        sc.addView(root);

        root.addView(R03PageUi.header(this,"جستجوی نِکسا",v->finish()),UiKit.matchWrap(this,0,4));
        root.addView(R03PageUi.muted(this,"یادآوری‌ها، درآمد و هزینه، حساب‌ها، اسناد و سایر بخش‌ها را یکجا پیدا کن."),UiKit.matchWrap(this,0,12));

        q=UiKit.styleField(this,new EditText(this),"حساب، هزینه، سند، شماره پرونده، قبض...");
        root.addView(q,UiKit.matchWrap(this,0,8));
        q.setBackground(R03PageUi.field(this));q.setTextColor(R03HomeUi.text(this));q.setHintTextColor(R03HomeUi.muted(this));
        q.setSingleLine(true);
        q.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        q.setContentDescription("عبارت جست‌وجو در همه بخش‌های نکسا");
        q.setOnEditorActionListener((v,action,event)->{
            search();
            InputMethodManager keyboard=(InputMethodManager)getSystemService(Context.INPUT_METHOD_SERVICE);
            if(keyboard!=null)keyboard.hideSoftInputFromWindow(q.getWindowToken(),0);
            q.clearFocus();
            return true;
        });
        q.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int st,int c,int a){}
            public void onTextChanged(CharSequence s,int st,int b,int c){
                if(summary==null||results==null)return;
                if(!norm(s.toString()).equals(lastQuery)){
                    hits.clear();results.removeAllViews();selectedFilter=SearchDisplayPolicy.ALL;pageSize=100;
                    if(filters!=null)filters.setVisibility(View.GONE);
                    summary.setText(s.length()==0?"برای شروع، عبارت جستجو را بنویس.":"برای مشاهده نتیجه‌ها، جستجو را بزن.");
                }
            }
            public void afterTextChanged(Editable e){}
        });

        LinearLayout searchActions=new LinearLayout(this);
        // Large accessibility font or a narrow display must not squeeze actions.
        boolean compact=getResources().getDisplayMetrics().widthPixels /
                getResources().getDisplayMetrics().density < 360f ||
                getResources().getConfiguration().fontScale > 1.2f;
        searchActions.setOrientation(compact?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);
        searchActions.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        Button go=R03PageUi.primaryButton(this,"🔎 جستجو");
        go.setOnClickListener(v->search());
        go.setContentDescription("اجرای جست‌وجو در همه بخش‌های نکسا");
        searchActions.addView(go,compact?UiKit.matchWrap(this,0,6):new LinearLayout.LayoutParams(0,-2,1f));
        Button clear=R03PageUi.secondaryButton(this,"پاک‌کردن");
        clear.setOnClickListener(v->{q.setText("");q.requestFocus();});
        LinearLayout.LayoutParams clearParams=new LinearLayout.LayoutParams(0,-2,1f);
        clearParams.setMargins(UiKit.dp(this,8),0,0,0);
        clear.setContentDescription("پاک‌کردن عبارت جست‌وجو");
        searchActions.addView(clear,compact?UiKit.matchWrap(this):clearParams);
        root.addView(searchActions,UiKit.matchWrap(this,0,12));

        summary=R03PageUi.muted(this,"برای شروع، عبارت جستجو را بنویس.");
        summary.setGravity(Gravity.CENTER);
        root.addView(summary,UiKit.matchWrap(this,0,10));

        LinearLayout shortcuts=new LinearLayout(this);shortcuts.setOrientation(LinearLayout.HORIZONTAL);
        Button today=R03PageUi.secondaryButton(this,"امروز");today.setOnClickListener(v->startActivity(new Intent(this,TodayActivity.class)));
        Button timeline=R03PageUi.secondaryButton(this,"تایم‌لاین");timeline.setOnClickListener(v->startActivity(new Intent(this,TimelineActivity.class)));
        shortcuts.addView(today,new LinearLayout.LayoutParams(0,-2,1f));
        LinearLayout.LayoutParams tlp=new LinearLayout.LayoutParams(0,-2,1f);tlp.setMargins(UiKit.dp(this,6),0,0,0);shortcuts.addView(timeline,tlp);
        root.addView(shortcuts,UiKit.matchWrap(this,0,12));

        LinearLayout filters=new LinearLayout(this);
        filters.setOrientation(LinearLayout.VERTICAL);
        filterBar=new LinearLayout(this);
        filterBar.setOrientation(LinearLayout.VERTICAL);
        filterBar.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        filters.addView(filterBar);
        filters.setVisibility(View.GONE);
        root.addView(filters,UiKit.matchWrap(this,0,12));
        this.filters=filters;

        results=new LinearLayout(this);
        results.setOrientation(LinearLayout.VERTICAL);
        root.addView(results);

        setContentView(sc);
    }

    private String norm(String s){return SearchQueryPolicy.normalize(s);}
    private boolean has(String hay,String x){return SearchQueryPolicy.matches(hay,x);}
    private int score(String hay,String x){return SearchQueryPolicy.score(hay,x);}

    @Override protected void onSaveInstanceState(Bundle state){
        state.putString("nexa.search.query",q==null||!authorized()?"":q.getText().toString());
        state.putInt("nexa.search.filter",selectedFilter);
        super.onSaveInstanceState(state);
    }

    @Override protected void onResume(){
        super.onResume();
        if(!authorized()){getWindow().getDecorView().setVisibility(View.INVISIBLE);if(!NexaApplication.resumeExpiredPage(this))finish();return;}
        if(resumedOnce&&q!=null&&!lastQuery.isEmpty()&&lastQuery.equals(norm(q.getText().toString()))){
            // Returned from a result: discard stale records and preserve selected filter.
            int filter=selectedFilter,limit=pageSize;
            search();selectedFilter=filter;pageSize=limit;showResults();
        }
        resumedOnce=true;
    }
    private boolean authorized(){return !NexaStore.lockEnabled(this)||SecurityGate.isUnlocked();}
    private void search(){
        if(!authorized()){finish();return;}
        financeUnavailable=false;pageSize=100;
        hits.clear();results.removeAllViews();
        String x=norm(q.getText().toString());
        lastQuery=x;
        selectedFilter=SearchDisplayPolicy.ALL;
        if(x.isEmpty()){filters.setVisibility(View.GONE);summary.setText("برای شروع، عبارت جستجو را بنویس.");return;}

        for(NexaStore.Reminder r:NexaStore.reminders(this)){
            String hay=r.title+" "+r.category+" "+r.note+" "+r.doctorName+" "+r.doctorFileNumber+" "+r.doctorCenter+" "+r.doctorPhone+" "+r.doctorAddress;
            if(has(hay,x)){Intent i=new Intent(this,ReminderEditActivity.class);i.putExtra("edit_id",r.id);add("📅 "+r.title,r.category+" • "+PersianDateUtil.pretty(r.whenMillis),i,score(r.title,x),SearchDisplayPolicy.TASKS);}
        }

        // Search by account name, phone, private notes or transaction descriptions;
        // previews intentionally reveal neither phone numbers nor transaction notes.
        Map<String,StringBuilder> partyNotes=new HashMap<>();
        for(NexaStore.LedgerEntry entry:NexaStore.ledgerEntries(this)){
            if(entry==null || entry.partyId==null || entry.note==null || entry.note.isEmpty())continue;
            StringBuilder notes=partyNotes.get(entry.partyId);
            if(notes==null){notes=new StringBuilder();partyNotes.put(entry.partyId,notes);}
            notes.append(' ').append(entry.note);
        }
        for(NexaStore.LedgerParty p:NexaStore.ledgerParties(this)){
            if(p==null || p.id==null || p.id.isEmpty())continue;
            String label=p.name==null?"":p.name;
            String content=label+" "+p.phone+" "+p.note+" "+
                    (partyNotes.containsKey(p.id)?partyNotes.get(p.id).toString():"");
            if(!has(content,x))continue;
            Intent target=new Intent(this,LedgerActivity.class);
            target.putExtra(LedgerActivity.EXTRA_OPEN_PARTY_ID,p.id);
            long balance=NexaStore.ledgerBalance(this,p.id);
            String status=balance>0?"طلب من":balance<0?"بدهی من":"تسویه‌شده";
            // Avoid Math.abs(Long.MIN_VALUE) overflow in the read-only preview.
            long absolute=balance==Long.MIN_VALUE?Long.MAX_VALUE:Math.abs(balance);
            String info=balance==0?"طرف‌حساب • تسویه‌شده":
                    "طرف‌حساب • "+status+": "+PersianFinancialDisplay.amount(absolute)+" تومان";
            add("👤 "+label,info,target,score(label,x)>0?score(label,x):score(content,x),SearchDisplayPolicy.FINANCE);
        }

        try{
            for(UnifiedRecordSearch.Hit hit:UnifiedRecordSearch.finance(PersonalFinanceStore.load(this),q.getText().toString())){
                Intent i=new Intent(this,PersonalFinanceActivity.class);
                i.putExtra(UnifiedRecordSearch.FINANCE_ID,hit.id);i.putExtra(UnifiedRecordSearch.FINANCE_KIND,hit.kind);
                add("💰 "+hit.title,hit.detail,i,hit.score,SearchDisplayPolicy.FINANCE);
            }
        }catch(Exception unavailable){financeUnavailable=true;}

        for(OccasionStore.Occasion event:OccasionStore.all(this)){
            String title=event.title;
            String detail=event.typeLabel()+" • "+AnnualOccasionDates.dateLabel(event);
            if(has(title+" "+detail,x)){
                Intent i=new Intent(this,AnnualOccasionsActivity.class).putExtra(AnnualOccasionsActivity.EXTRA_FOCUS_OCCASION_ID,event.id);
                add(event.icon()+" "+title,detail,i,score(title,x),SearchDisplayPolicy.TASKS);
            }
        }
        for(NexaStore.Medicine m:NexaStore.medicines(this))
            if(has(m.name+" "+m.dose,x)){add("💊 "+m.name,m.dose,new Intent(this,MedicineActivity.class).putExtra(MedicineActivity.EXTRA_FOCUS_MEDICINE_ID,m.id),score(m.name,x),SearchDisplayPolicy.HEALTH);}

        for(NexaStore.ServiceRecord s:NexaStore.services(this))
            if(has(s.category+" "+s.note,x)){add("🔧 "+s.category,s.km+" km • "+VehicleActivity.serviceVehicleLabel(this,s.vehicleId),VehicleActivity.serviceIntent(this,s.vehicleId,s.id),score(s.category,x),SearchDisplayPolicy.CARE);}

        for(NexaStore.Vehicle v:NexaStore.vehicles(this))
            if(has(v.name+" "+v.type,x)){Intent i=new Intent(this,VehicleActivity.class);i.putExtra("id",v.id);add("🚗 "+v.name,v.currentKm+" km",i,score(v.name,x),SearchDisplayPolicy.CARE);}

        for(NexaStore.ShoppingItem i:NexaStore.shoppingItems(this))
            if(has(i.listName+" "+i.name+" "+i.quantity+" "+i.category,x)){add("🛒 "+i.name,i.listName+(i.done?" • خریده شده":""),new Intent(this,NexaListActivity.class),score(i.name,x),SearchDisplayPolicy.TASKS);}

        for(NexaStore.TodoItem t:NexaStore.todos(this))
            if(has(t.title+" "+t.category+" "+t.note,x)){add("✓ "+t.title,t.category+(t.done?" • انجام شده":""),new Intent(this,NexaListActivity.class).putExtra(NexaListActivity.EXTRA_FOCUS_TODO_ID,t.id),score(t.title,x),SearchDisplayPolicy.TASKS);}

        for(NexaStore.CaseItem c:NexaStore.cases(this))
            if(has(c.title+" "+c.caseNumber+" "+c.court+" "+c.branch+" "+c.counterparty+" "+c.lawyer+" "+c.note,x)){
                add("⚖️ "+c.title,"پرونده "+c.caseNumber+" • "+c.court,new Intent(this,CaseActivity.class).putExtra(CaseActivity.EXTRA_FOCUS_CASE_ID,c.id),score(c.title,x),SearchDisplayPolicy.OTHER);
            }

        for(NexaStore.VaultEntry v:NexaStore.vault(this))
            if(has(v.title+" "+v.type,x)){add("🔐 "+v.title,v.type+" • جزئیات محرمانه در جستجو نمایش داده نمی‌شود",new Intent(this,VaultActivity.class),score(v.title,x),SearchDisplayPolicy.OTHER);}

        for(NexaStore.AssetEntry a:NexaStore.assets(this))
            if(has(a.name+" "+a.type+" "+a.note,x)){add("📈 "+a.name,a.type+" • مقدار "+a.amount,new Intent(this,AssetsActivity.class),score(a.name,x),SearchDisplayPolicy.FINANCE);}

        long now=System.currentTimeMillis();
        for(NexaStore.DocumentItem d:NexaStore.documents(this)){
            UnifiedRecordSearch.Hit hit=UnifiedRecordSearch.document(d.id,d.title,d.type,d.number,d.note,d.expiryDate,now,x);
            if(hit!=null){Intent i=new Intent(this,DocsActivity.class);
                i.putExtra(UnifiedRecordSearch.DOCUMENT_ID,hit.id);
                add("📄 "+hit.title,hit.detail,i,hit.score,SearchDisplayPolicy.OTHER);}
        }

        for(NexaStore.BillItem b:NexaStore.bills(this))
            if(has(b.title+" "+b.type+" "+b.note,x)){add("💳 "+b.title,b.type+" • "+PersianDateUtil.pretty(b.dueDate),new Intent(this,BillsActivity.class).putExtra(BillsActivity.EXTRA_FOCUS_BILL_ID,b.id),score(b.title,x),SearchDisplayPolicy.FINANCE);}

        for(NexaStore.HomeItem h:NexaStore.homeItems(this))
            if(has(h.title+" "+h.category+" "+h.note,x)){add("🏠 "+h.title,h.category+" • "+PersianDateUtil.format(h.nextDueDate),new Intent(this,HomeCareActivity.class).putExtra(HomeCareActivity.EXTRA_FOCUS_HOME_ID,h.id),score(h.title,x),SearchDisplayPolicy.CARE);}

        Collections.sort(hits,(a,b)->SearchDisplayPolicy.compare(a.score,a.order,b.score,b.order));
        filters.setVisibility(View.VISIBLE);
        showResults();
    }

    private void showResults(){
        results.removeAllViews();filterBar.removeAllViews();
        float width=getResources().getDisplayMetrics().widthPixels/Math.max(0.1f,getResources().getDisplayMetrics().density);
        int columns=TimelineActivity.filterColumns(width,getResources().getConfiguration().fontScale,false);
        LinearLayout row=null;
        for(int i=0;i<SearchDisplayPolicy.FILTERS.length;i++){
            if(i%columns==0){row=new LinearLayout(this);row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);filterBar.addView(row,UiKit.matchWrap(this,0,5));}
            final int which=i;
            TextView chip=R03PageUi.chip(this,SearchDisplayPolicy.FILTERS[i],selectedFilter==i);
            chip.setTag("nexa_search_filter_"+i);chip.setSelected(selectedFilter==i);
            chip.setContentDescription("فیلتر "+SearchDisplayPolicy.FILTERS[i]+(selectedFilter==i?"، انتخاب‌شده":""));
            chip.setMinHeight(UiKit.dp(this,44));chip.setGravity(Gravity.CENTER);
            chip.setOnClickListener(v->{selectedFilter=which;pageSize=100;showResults();});
            LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(0,-2,1f);
            if(i%columns>0)cp.setMargins(UiKit.dp(this,4),0,0,0);
            row.addView(chip,cp);
        }
        int shown=0;
        for(SearchHit h:hits){
            if(!SearchDisplayPolicy.matches(selectedFilter,h.group))continue;
            shown++;
            if(shown>pageSize)continue;
            LinearLayout card=R03PageUi.cardLayout(this);
            card.setMinimumHeight(UiKit.dp(this,82));
            card.addView(R03PageUi.sectionTitle(this,h.title),UiKit.matchWrap(this,0,4));
            card.addView(R03PageUi.muted(this,h.detail),UiKit.matchWrap(this,0,6));
            card.addView(R03HomeUi.badge(this,SearchDisplayPolicy.FILTERS[h.group]+(h.score==4?" • تطابق دقیق":""),R03HomeUi.accent(this)));
            card.setFocusable(true);card.setContentDescription("باز کردن "+h.title+"، "+SearchDisplayPolicy.FILTERS[h.group]);
            if(h.target!=null)card.setOnClickListener(v->{if(authorized())startActivity(h.target);else finish();});
            results.addView(card,UiKit.matchWrap(this,0,8));
        }
        summary.setText("🔎 "+SearchDisplayPolicy.countLabel(shown,hits.size(),selectedFilter)
                +(financeUnavailable?"\nدفتر درآمد و هزینه خوانده نشد؛ سایر نتایج نمایش داده شده‌اند.":""));
        if(shown>pageSize){
            Button more=R03PageUi.secondaryButton(this,"نمایش ۱۰۰ نتیجهٔ دیگر ("+pageSize+" از "+shown+")");
            more.setOnClickListener(v->{pageSize+=100;showResults();});
            results.addView(more,UiKit.matchWrap(this,8,4));
        }
        if(shown==0)results.addView(R03PageUi.emptyState(this,"نتیجه‌ای در این دسته پیدا نشد", 
                 "فیلتر «همه» یا عبارت دیگری را امتحان کن."),UiKit.matchWrap(this,8,4));
    }

    private void add(String title,String detail,Intent target,int relevance,int group){
        hits.add(new SearchHit(title,detail,target,relevance,group,hits.size()));
    }
}
