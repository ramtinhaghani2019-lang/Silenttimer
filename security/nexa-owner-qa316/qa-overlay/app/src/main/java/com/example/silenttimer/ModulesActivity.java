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
    private int shownAppearance=-1;
    private EditText search;
    private LinearLayout categories,results,recentHost;
    private ScrollView scroll;
    private int accent(int g){return NexaDirectoryPalette.accent(R03Appearance.isOrbit(this),R03HomeUi.dark(this),g);}
    private int tinted(int g,int pct){return NexaDirectoryPalette.mix(R03HomeUi.cardColor(this),accent(g),pct);}
    private TextView count;

    @Override protected void onCreate(Bundle state){
        super.onCreate(state);R03OrbitHomeUi.applyWindow(this);
        if(state!=null)group=Math.max(0,Math.min(NexaTaskCatalog.GROUPS.length-1,state.getInt(KEY_GROUP,0)));
        build(state==null?"":state.getString(KEY_QUERY,""));
    }
    @Override protected void onResume(){super.onResume();
        if(shownAppearance!=R03Appearance.signature(this)&&search!=null){
            String q=search.getText().toString();int y=scroll==null?0:scroll.getScrollY();
            build(q);if(scroll!=null)scroll.post(()->scroll.scrollTo(0,y));
        }else redrawRecents();
    }
    @Override protected void onSaveInstanceState(Bundle state){
        state.putInt(KEY_GROUP,group);state.putString(KEY_QUERY,search==null?"":search.getText().toString());super.onSaveInstanceState(state);
    }
    private void build(String priorQuery){
        shownAppearance=R03Appearance.signature(this);R03OrbitHomeUi.applyWindow(this);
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
        TextView prompt=R03OrbitInternalUi.note(this,"مرکز ابزارهای نکسا");prompt.setTextSize(13.5f);
        page.addView(prompt,UiKit.matchWrap(this,0,5));
        categories=new LinearLayout(this);categories.setOrientation(LinearLayout.VERTICAL);page.addView(categories,UiKit.matchWrap(this,0,8));
        recentHost=new LinearLayout(this);recentHost.setOrientation(LinearLayout.VERTICAL);page.addView(recentHost,UiKit.matchWrap(this,0,8));
        count=R03OrbitInternalUi.note(this,"");count.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);page.addView(count,UiKit.matchWrap(this,0,6));
        results=new LinearLayout(this);results.setOrientation(LinearLayout.VERTICAL);page.addView(results);
        LinearLayout nav=NexaPrimaryNav.render(this);LinearLayout.LayoutParams np=UiKit.matchWrap(this);np.setMargins(0,UiKit.dp(this,4),0,UiKit.dp(this,8));frame.addView(nav,np);
        NexaOwnerQaPilotCapture.attach(this,frame);setContentView(frame);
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
        boolean stack=gridColumns(getResources().getDisplayMetrics().widthPixels/getResources().getDisplayMetrics().density,getResources().getConfiguration().fontScale)==1;
        LinearLayout row=null;
        for(int i=0;i<NexaTaskCatalog.GROUPS.length;i++){
            if(stack||i%2==0){row=new LinearLayout(this);row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);categories.addView(row,UiKit.matchWrap(this,0,5));}
            final int choice=i;
            TextView chip=R03OrbitFocusUi.chip(this,NexaTaskCatalog.GROUPS[i],i==group);
            if(i!=0){
                int ink=accent(i);
                chip.setTextColor(ink);
                android.graphics.drawable.GradientDrawable selection=R03PageUi.surface(this,tinted(i,i==group?13:4),
                        i==group?ink:NexaDirectoryPalette.mix(R03HomeUi.border(this),ink,26),14);
                if(i==group)selection.setStroke(UiKit.dp(this,2),ink);
                chip.setBackground(selection);
                UiKit.touchFeedback(this,chip,ink,14);
            }
            chip.setContentDescription(NexaTaskCatalog.GROUPS[i]+(i==group?"، انتخاب‌شده":"، نمایش دسته"));
            chip.setOnClickListener(v->{group=choice;redrawCategories();redraw();});
            LinearLayout.LayoutParams lp=stack?new LinearLayout.LayoutParams(-1,-2):new LinearLayout.LayoutParams(0,-2,1f);
            if(!stack&&i%2==1)lp.setMarginStart(UiKit.dp(this,5));
            row.addView(chip,lp);
        }
    }
    /** Two columns only where the actual text scale and viewport can support them. */
    static int gridColumns(float widthDp,float fontScale){return widthDp>=360f&&fontScale<=1.2f?2:1;}
    private int columns(){return gridColumns(getResources().getDisplayMetrics().widthPixels/getResources().getDisplayMetrics().density,getResources().getConfiguration().fontScale);}
    private LinearLayout row(NexaTaskCatalog.Entry entry){return tile(entry,false,false);}
    private LinearLayout tile(NexaTaskCatalog.Entry entry,boolean grid,boolean featured){
        int ink=accent(entry.group);
        int outline=NexaDirectoryPalette.mix(R03HomeUi.border(this),ink,featured?48:18);
        LinearLayout card=R03OrbitInternalUi.panel(this);card.setOrientation(grid?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);
        card.setGravity(grid?Gravity.START:Gravity.CENTER_VERTICAL);
        card.setBackground(R03PageUi.surface(this,tinted(entry.group,featured?10:2),outline,featured?22:14));
        card.setTag(featured?"nexa_directory_featured":grid?"nexa_directory_tile":"nexa_directory_row");
        card.setPadding(UiKit.dp(this,featured?14:10),UiKit.dp(this,featured?13:8),UiKit.dp(this,featured?14:10),UiKit.dp(this,featured?13:8));
        card.setMinimumHeight(UiKit.dp(this,featured?86:grid?100:64));
        android.widget.FrameLayout emblem=new android.widget.FrameLayout(this);
        emblem.setBackground(R03PageUi.surface(this,tinted(entry.group,15),NexaDirectoryPalette.mix(outline,ink,24),featured?16:12));
        NexaOutlineIcon icon=new NexaOutlineIcon(this,entry.icon,ink);icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        emblem.addView(icon,new android.widget.FrameLayout.LayoutParams(UiKit.dp(this,featured?29:22),UiKit.dp(this,featured?29:22),Gravity.CENTER));
        TextView arrow=R03OrbitHomeUi.heroTitle(this,"‹",18);arrow.setTextColor(ink);arrow.setGravity(Gravity.CENTER);
        arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout copy=new LinearLayout(this);copy.setOrientation(LinearLayout.VERTICAL);
        TextView title=R03OrbitInternalUi.heading(this,entry.title);title.setTextSize(featured?17f:14f);
        TextView detail=R03OrbitInternalUi.note(this,entry.detail);detail.setTextSize(featured?12.5f:11.5f);
        copy.addView(title,UiKit.matchWrap(this));copy.addView(detail,UiKit.matchWrap(this,3,0));
        if(grid){
            LinearLayout mark=new LinearLayout(this);mark.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);mark.setGravity(Gravity.CENTER_VERTICAL);
            mark.addView(emblem,new LinearLayout.LayoutParams(UiKit.dp(this,38),UiKit.dp(this,38)));
            mark.addView(new View(this),new LinearLayout.LayoutParams(0,0,1f));
            mark.addView(arrow,new LinearLayout.LayoutParams(UiKit.dp(this,18),-2));
            card.addView(mark,UiKit.matchWrap(this,0,6));card.addView(copy,UiKit.matchWrap(this));
        }else{
            card.addView(emblem,new LinearLayout.LayoutParams(UiKit.dp(this,featured?52:38),UiKit.dp(this,featured?52:38)));
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1f);lp.setMarginStart(UiKit.dp(this,10));lp.setMarginEnd(UiKit.dp(this,5));card.addView(copy,lp);
            card.addView(arrow,new LinearLayout.LayoutParams(UiKit.dp(this,18),-2));
        }
        R03HomeUi.destination(this,card,entry.title+"، "+entry.detail+"، باز کردن",ink);
        card.setOnClickListener(v->openModule(entry.source));return card;
    }
    private void groupTiles(LinearLayout host,java.util.List<NexaTaskCatalog.Entry> entries,boolean browse){
        int columns=columns();
        int start=0;
        if(browse&&!entries.isEmpty()){
            host.addView(tile(entries.get(0),false,true),UiKit.matchWrap(this,0,7));
            start=1;
        }
        // Keep short results and narrow/large-font screens in a linear reading order.
        if(columns==1||!browse){for(int i=start;i<entries.size();i++)host.addView(row(entries.get(i)),UiKit.matchWrap(this,0,6));return;}
        for(int i=start;i<entries.size();i+=2){
            if(i+1==entries.size()){
                // Remaining route occupies a full-width compact row; no dead empty tile.
                host.addView(row(entries.get(i)),UiKit.matchWrap(this,0,7));
                continue;
            }
            LinearLayout line=new LinearLayout(this);line.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);line.setGravity(Gravity.TOP);
            line.addView(tile(entries.get(i),true,false),new LinearLayout.LayoutParams(0,-2,1));
            LinearLayout.LayoutParams second=new LinearLayout.LayoutParams(0,-2,1);second.setMarginStart(UiKit.dp(this,8));line.addView(tile(entries.get(i+1),true,false),second);
            host.addView(line,UiKit.matchWrap(this,0,7));
        }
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
            java.util.ArrayList<NexaTaskCatalog.Entry> entries=new java.util.ArrayList<>();
            for(NexaTaskCatalog.Entry entry:visible)if(entry.group==g)entries.add(entry);
            if(entries.isEmpty())continue;
            LinearLayout section=new LinearLayout(this);section.setOrientation(LinearLayout.HORIZONTAL);section.setGravity(Gravity.CENTER_VERTICAL);
            int ink=accent(g);
            section.setPadding(UiKit.dp(this,9),UiKit.dp(this,7),UiKit.dp(this,9),UiKit.dp(this,7));
            section.setBackground(R03PageUi.surface(this,tinted(g,6),NexaDirectoryPalette.mix(R03HomeUi.border(this),ink,24),12));
            View marker=new View(this);marker.setBackground(R03PageUi.surface(this,ink,ink,4));
            LinearLayout.LayoutParams markerLp=new LinearLayout.LayoutParams(UiKit.dp(this,4),UiKit.dp(this,26));markerLp.setMarginEnd(UiKit.dp(this,8));section.addView(marker,markerLp);
            TextView title=R03OrbitInternalUi.heading(this,NexaTaskCatalog.GROUPS[g]);title.setTextSize(16);title.setTextColor(ink);
            section.addView(title,new LinearLayout.LayoutParams(0,-2,1f));
            TextView badge=R03HomeUi.badge(this,R03HomeUi.faDigits(String.valueOf(entries.size()))+" ابزار",R03HomeUi.accent(this));
            badge.setTextColor(ink);badge.setBackground(R03PageUi.surface(this,tinted(g,11),NexaDirectoryPalette.mix(R03HomeUi.border(this),ink,26),10));
            section.addView(badge);results.addView(section,UiKit.matchWrap(this,13,3));
            TextView detail=R03OrbitInternalUi.note(this,NexaTaskCatalog.DETAILS[g]);detail.setTextSize(12);
            results.addView(detail,UiKit.matchWrap(this,0,8));
            groupTiles(results,entries,query.trim().isEmpty());
        }
        if(visible.isEmpty()){
            results.addView(R03OrbitInternalUi.note(this,"بخشی پیدا نشد. عبارت یا دسته را تغییر بده."),UiKit.matchWrap(this,10,8));
            Button all=R03OrbitInternalUi.button(this,"نمایش همهٔ بخش‌ها",true);all.setOnClickListener(v->{group=0;search.setText("");redrawCategories();redraw();});results.addView(all,UiKit.matchWrap(this));
        }
    }
}
