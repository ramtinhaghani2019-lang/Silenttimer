package com.example.silenttimer;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.List;

/** A single directory organized by what the person wants to do, not by technical modules. */
public final class ModulesActivity extends Activity {
    private static final String KEY_QUERY="modules_query",KEY_GROUP="modules_task_group";
    private int group=0;
    private boolean recentsExpanded=false;
    private EditText search;
    private LinearLayout categories,results,recentHost;
    private ScrollView scroll;
    private TextView count;

    @Override protected void onCreate(Bundle state){
        super.onCreate(state);R03OrbitHomeUi.applyWindow(this);
        if(state!=null)group=Math.max(0,Math.min(NexaTaskCatalog.GROUPS.length-1,state.getInt(KEY_GROUP,0)));
        build(state==null?"":state.getString(KEY_QUERY,""));
    }
    @Override protected void onResume(){super.onResume();redrawRecents();}
    @Override protected void onSaveInstanceState(Bundle state){
        state.putInt(KEY_GROUP,group);state.putString(KEY_QUERY,search==null?"":search.getText().toString());super.onSaveInstanceState(state);
    }
    private void build(String priorQuery){
        LinearLayout frame=new LinearLayout(this);frame.setOrientation(LinearLayout.VERTICAL);frame.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        frame.setBackgroundColor(R03OrbitHomeUi.bg(this));frame.setPadding(UiKit.dp(this,12),UiKit.dp(this,10),UiKit.dp(this,12),0);
        frame.addView(R03OrbitInternalUi.header(this,"همهٔ بخش‌ها",v->finish()),UiKit.matchWrap(this,0,8));
        LinearLayout searchBar=new LinearLayout(this);searchBar.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);searchBar.setGravity(Gravity.CENTER_VERTICAL);
        search=R03OrbitFocusUi.field(this,new EditText(this),"جست‌وجو: هزینه، دارو، مدارک...");
        search.setTag("nexa_directory_search_field");search.setSingleLine(true);search.setContentDescription("جست‌وجوی نام ابزارهای نکسا");
        searchBar.addView(search,new LinearLayout.LayoutParams(0,-2,1f));
        Button clear=R03OrbitInternalUi.button(this,"×",false);clear.setContentDescription("پاک کردن عبارت جست‌وجو");clear.setMinWidth(UiKit.dp(this,48));clear.setMinimumWidth(UiKit.dp(this,48));clear.setPadding(0,0,0,0);
        LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(UiKit.dp(this,48),UiKit.dp(this,48));cp.setMarginStart(UiKit.dp(this,6));
        searchBar.addView(clear,cp);clear.setOnClickListener(v->search.setText(""));
        frame.addView(searchBar,UiKit.matchWrap(this,0,8));

        scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setClipToPadding(false);
        LinearLayout page=new LinearLayout(this);page.setOrientation(LinearLayout.VERTICAL);page.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);page.setPadding(0,0,0,UiKit.dp(this,16));
        scroll.addView(page);frame.addView(scroll,new LinearLayout.LayoutParams(-1,0,1f));
        TextView prompt=R03OrbitInternalUi.note(this,"می‌خواهی چه کاری انجام بدهی؟ یک دسته را انتخاب کن.");
        page.addView(prompt,UiKit.matchWrap(this,0,5));
        categories=new LinearLayout(this);categories.setOrientation(LinearLayout.VERTICAL);page.addView(categories,UiKit.matchWrap(this,0,8));
        recentHost=new LinearLayout(this);recentHost.setOrientation(LinearLayout.VERTICAL);page.addView(recentHost,UiKit.matchWrap(this,0,8));
        count=R03OrbitInternalUi.note(this,"");count.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);page.addView(count,UiKit.matchWrap(this,0,6));
        results=new LinearLayout(this);results.setOrientation(LinearLayout.VERTICAL);page.addView(results);
        LinearLayout nav=NexaPrimaryNav.render(this);LinearLayout.LayoutParams np=UiKit.matchWrap(this);np.setMargins(0,UiKit.dp(this,4),0,UiKit.dp(this,8));frame.addView(nav,np);
        setContentView(frame);
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int st,int n,int after){}
            public void onTextChanged(CharSequence s,int st,int before,int n){clear.setVisibility(s.length()>0?View.VISIBLE:View.GONE);redraw();scroll.smoothScrollTo(0,0);}
            public void afterTextChanged(Editable s){}
        });
        search.setText(priorQuery);clear.setVisibility(priorQuery.isEmpty()?View.GONE:View.VISIBLE);
        redrawCategories();redraw();
        frame.setFocusableInTouchMode(true);frame.requestFocus();
    }
    private void openModule(ModulesCatalog.Item item){
        android.content.SharedPreferences p=getSharedPreferences("nexa_navigation",MODE_PRIVATE);
        p.edit().putString("recent_modules",ModuleRecentPolicy.opened(p.getString("recent_modules",""),item.destination.getName())).apply();
        startActivity(new Intent(this,item.destination));
    }
    private void redrawCategories(){
        categories.removeAllViews();
        boolean stack=getResources().getConfiguration().fontScale>=1.30f;
        LinearLayout row=null;
        for(int i=0;i<NexaTaskCatalog.GROUPS.length;i++){
            if(stack||i%2==0){row=new LinearLayout(this);row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);categories.addView(row,UiKit.matchWrap(this,0,5));}
            final int choice=i;
            TextView chip=R03OrbitFocusUi.chip(this,NexaTaskCatalog.GROUPS[i],i==group);
            chip.setContentDescription(NexaTaskCatalog.GROUPS[i]+(i==group?"، انتخاب‌شده":"، نمایش دسته"));
            chip.setOnClickListener(v->{group=choice;redrawCategories();redraw();});
            LinearLayout.LayoutParams lp=stack?new LinearLayout.LayoutParams(-1,-2):new LinearLayout.LayoutParams(0,-2,1f);
            if(!stack&&i%2==1)lp.setMarginStart(UiKit.dp(this,5));
            row.addView(chip,lp);
        }
    }
    private LinearLayout row(NexaTaskCatalog.Entry entry){
        LinearLayout card=R03OrbitInternalUi.panel(this);card.setOrientation(LinearLayout.HORIZONTAL);card.setGravity(Gravity.CENTER_VERTICAL);card.setMinimumHeight(UiKit.dp(this,66));
        NexaOutlineIcon icon=new NexaOutlineIcon(this,entry.icon,R03OrbitHomeUi.actionColor(this));icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        card.addView(icon,new LinearLayout.LayoutParams(UiKit.dp(this,26),UiKit.dp(this,26)));
        LinearLayout copy=new LinearLayout(this);copy.setOrientation(LinearLayout.VERTICAL);
        copy.addView(R03OrbitInternalUi.heading(this,entry.title),UiKit.matchWrap(this));
        copy.addView(R03OrbitInternalUi.note(this,entry.detail),UiKit.matchWrap(this,3,0));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1f);lp.setMarginStart(UiKit.dp(this,12));lp.setMarginEnd(UiKit.dp(this,6));card.addView(copy,lp);
        TextView arrow=R03OrbitHomeUi.heroTitle(this,"‹",21);arrow.setTextColor(R03OrbitHomeUi.actionColor(this));arrow.setGravity(Gravity.CENTER);
        arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);card.addView(arrow,new LinearLayout.LayoutParams(UiKit.dp(this,18),-2));
        R03HomeUi.destination(this,card,entry.title+"، "+entry.detail+"، باز کردن",R03OrbitHomeUi.actionColor(this));
        card.setOnClickListener(v->openModule(entry.source));return card;
    }
    private void redrawRecents(){
        if(recentHost==null||search==null)return;recentHost.removeAllViews();
        if(group!=0||search.length()>0){recentHost.setVisibility(View.GONE);return;}
        java.util.List<String> keys=ModuleRecentPolicy.read(getSharedPreferences("nexa_navigation",MODE_PRIVATE).getString("recent_modules",""));
        if(keys.isEmpty()){recentHost.setVisibility(View.GONE);return;}
        recentHost.setVisibility(View.VISIBLE);
        Button recentToggle=R03OrbitFocusUi.secondary(this,(recentsExpanded?"بستن بخش‌های اخیر":"آخرین بخش‌ها ("+R03HomeUi.faDigits(String.valueOf(keys.size()))+")  ⌄"));recentToggle.setOnClickListener(v->{recentsExpanded=!recentsExpanded;redrawRecents();});recentHost.addView(recentToggle,UiKit.matchWrap(this,0,5));
        if(!recentsExpanded)return;
        for(String key:keys){
            NexaTaskCatalog.Entry item=NexaTaskCatalog.byClassName(key);if(item==null)continue;
            recentHost.addView(row(item),UiKit.matchWrap(this,0,5));
        }
        if(recentHost.getChildCount()==1)recentHost.setVisibility(View.GONE);
    }
    private void redraw(){
        if(results==null||search==null)return;redrawRecents();results.removeAllViews();
        String query=search.getText().toString();
        List<NexaTaskCatalog.Entry> visible=NexaTaskCatalog.filter(query,group);
        count.setText(R03HomeUi.faDigits(String.valueOf(visible.size()))+" بخش • "+NexaTaskCatalog.GROUPS[group]);
        for(int g=1;g<NexaTaskCatalog.GROUPS.length;g++){
            boolean heading=false;
            for(NexaTaskCatalog.Entry entry:visible){
                if(entry.group!=g)continue;
                if(!heading){
                    results.addView(R03OrbitInternalUi.heading(this,NexaTaskCatalog.GROUPS[g]),UiKit.matchWrap(this,8,2));
                    results.addView(R03OrbitInternalUi.note(this,NexaTaskCatalog.DETAILS[g]),UiKit.matchWrap(this,0,6));heading=true;
                }
                results.addView(row(entry),UiKit.matchWrap(this,0,6));
            }
        }
        if(visible.isEmpty()){
            results.addView(R03OrbitInternalUi.note(this,"بخشی پیدا نشد. عبارت یا دسته را تغییر بده."),UiKit.matchWrap(this,10,8));
            Button all=R03OrbitInternalUi.button(this,"نمایش همهٔ بخش‌ها",true);all.setOnClickListener(v->{group=0;search.setText("");redrawCategories();redraw();});results.addView(all,UiKit.matchWrap(this));
        }
    }
}
