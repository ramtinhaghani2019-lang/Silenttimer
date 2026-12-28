package com.example.silenttimer;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import static org.junit.Assert.*;

/** Real navigation/catalog and explicit quick-editor entry. No button that saves data is clicked. */
public class NexaReorganizationTest {
    @Test public void taskDirectoryPreservesEveryDestinationAndSearch(){
        Set<Class<?>> legacy=new HashSet<>(),actual=new HashSet<>();
        for(ModulesCatalog.Item item:ModulesCatalog.ALL)legacy.add(item.destination);
        for(NexaTaskCatalog.Entry entry:NexaTaskCatalog.all()){
            assertTrue(actual.add(entry.source.destination));assertTrue(entry.group>=1&&entry.group<=5);
            assertFalse(entry.title.isEmpty());assertFalse(entry.detail.isEmpty());
            assertSame(entry.source.destination,NexaTaskCatalog.byClassName(entry.source.destination.getName()).source.destination);
        }
        assertEquals(23,actual.size());assertEquals(legacy,actual);
        int[] counts={4,4,4,5,6};for(int i=1;i<=5;i++)assertEquals(counts[i-1],NexaTaskCatalog.filter("",i).size());
        assertEquals(1,NexaTaskCatalog.filter("دارو",0).size());assertSame(MedicineActivity.class,NexaTaskCatalog.filter("دارو",0).get(0).source.destination);
        assertEquals(1,NexaTaskCatalog.filter("بانك",4).size());assertSame(SharedEntitiesActivity.class,NexaTaskCatalog.filter("بانك",4).get(0).source.destination);
        assertTrue(NexaTaskCatalog.filter("دارو",1).isEmpty());
        assertEquals(1,NexaTaskCatalog.filter("طلب",0).size());assertSame(LedgerActivity.class,NexaTaskCatalog.filter("طلب",0).get(0).source.destination);
        assertTrue(NexaTaskCatalog.filter("not-a-nexa-route",0).isEmpty());
    }

    private static void horizontalBounds(View v){
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){View child=g.getChildAt(i);assertTrue(child.getClass().getName(),child.getLeft()>=0&&child.getRight()<=g.getWidth());horizontalBounds(child);}}
        if(v instanceof TextView){TextView t=(TextView)v;if(t.getLayout()!=null)for(int i=0;i<t.getLayout().getLineCount();i++)assertEquals(0,t.getLayout().getEllipsisCount(i));}
    }
    @Test public void oneNavSupportsEveryThemeAndWidth(){
        Context base=ApplicationProvider.getApplicationContext();String id="nexa_nav285_"+UUID.randomUUID(),style=id+"_style";
        Context c=new ContextWrapper(base){@Override public SharedPreferences getSharedPreferences(String name,int mode){return super.getSharedPreferences(R03Appearance.STORE.equals(name)?style:R03HomeUi.STORE.equals(name)?id:name,mode);}};
        try{InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
            Class<?>[] expected={MainActivity.class,TodayActivity.class,QuickAddActivity.class,PersonalFinanceActivity.class,ModulesActivity.class};
            for(int i=0;i<expected.length;i++)assertSame(expected[i],NexaPrimaryNav.Tab.values()[i].target);
            for(boolean orbit:new boolean[]{true,false})for(boolean dark:new boolean[]{true,false}){
                R03Appearance.choose(c,orbit);R03HomeUi.setDark(c,dark);
                for(int width:new int[]{280,320,360,440}){
                    final List<NexaPrimaryNav.Tab> hits=new ArrayList<>();
                    LinearLayout nav=NexaPrimaryNav.build(c,NexaPrimaryNav.Tab.TODAY,hits::add);
                    nav.measure(View.MeasureSpec.makeMeasureSpec(UiKit.dp(c,width),View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
                    nav.layout(0,0,nav.getMeasuredWidth(),nav.getMeasuredHeight());horizontalBounds(nav);
                    assertEquals(5,nav.getChildCount());assertTrue(nav.getChildAt(1).isSelected());
                    for(int i=0;i<5;i++){View v=nav.getChildAt(i);assertTrue(v.isFocusable()&&v.isClickable());assertTrue(v.getHeight()>=UiKit.dp(c,48));assertTrue(v.performClick());}
                    assertEquals(java.util.Arrays.asList(NexaPrimaryNav.Tab.HOME,NexaPrimaryNav.Tab.ADD,NexaPrimaryNav.Tab.FINANCE,NexaPrimaryNav.Tab.ALL),hits);
                }
            }
        });}finally{base.deleteSharedPreferences(id);base.deleteSharedPreferences(style);}
    }

    private static View findDescription(View v,String label){
        if(label.contentEquals(v.getContentDescription()==null?"":v.getContentDescription()))return v;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){View x=findDescription(g.getChildAt(i),label);if(x!=null)return x;}}
        return null;
    }
    private static boolean hasText(View v,String label){
        if(v instanceof TextView&&label.contentEquals(((TextView)v).getText()))return true;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++)if(hasText(g.getChildAt(i),label))return true;}
        return false;
    }
    private static void proof(Context base,View screen,String name){
        assertTrue(screen.getWidth()>0&&screen.getHeight()>0);
        Bitmap bmp=Bitmap.createBitmap(screen.getWidth(),screen.getHeight(),Bitmap.Config.ARGB_8888);
        screen.draw(new Canvas(bmp));
        try(FileOutputStream out=new FileOutputStream(new File(base.getCacheDir(),name+".png"))){assertTrue(bmp.compress(Bitmap.CompressFormat.PNG,100,out));}catch(java.io.IOException e){throw new AssertionError(e);}finally{bmp.recycle();}
    }

    private static int countTag(View v,String tag){
        int n=tag.equals(v.getTag())?1:0;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++)n+=countTag(g.getChildAt(i),tag);}
        return n;
    }
    private static double luminance(int color){
        double[] rgb={android.graphics.Color.red(color)/255.0,android.graphics.Color.green(color)/255.0,android.graphics.Color.blue(color)/255.0};
        for(int i=0;i<3;i++)rgb[i]=rgb[i]<=.04045?rgb[i]/12.92:Math.pow((rgb[i]+.055)/1.055,2.4);
        return .2126*rgb[0]+.7152*rgb[1]+.0722*rgb[2];
    }
    private static double contrast(int a,int b){
        double x=luminance(a),y=luminance(b);return (Math.max(x,y)+.05)/(Math.min(x,y)+.05);
    }
    @Test public void directoryCategoryColorsAreDistinctAndReadable(){
        for(boolean orbit:new boolean[]{true,false})for(boolean dark:new boolean[]{true,false}){
            int panel=orbit?(dark?0xFF151D37:0xFFFFFFFF):(dark?0xFF10283A:0xFFFFFDF7);
            int note=orbit?(dark?0xFFB3BEDB:0xFF59698F):(dark?0xFFC1CCD5:0xFF5F5746);
            Set<Integer> accents=new HashSet<>();
            for(int g=1;g<=5;g++){
                int ink=NexaDirectoryPalette.accent(orbit,dark,g);assertTrue(accents.add(ink));
                for(int tint:new int[]{2,4,6,10,11,13,15})
                    assertTrue("category "+g+" tint "+tint,contrast(ink,NexaDirectoryPalette.mix(panel,ink,tint))>=4.5);
                assertTrue(contrast(note,NexaDirectoryPalette.mix(panel,ink,10))>=4.5);
            }
            assertEquals(5,accents.size());
        }
    }
    @Test public void actualDirectoryShowsFiveIdentitiesAndPreservesAll23Routes(){
        Context c=ApplicationProvider.getApplicationContext();Instrumentation inst=InstrumentationRegistry.getInstrumentation();
        SharedPreferences style=c.getSharedPreferences(R03Appearance.STORE,0),mode=c.getSharedPreferences(R03HomeUi.STORE,0);
        Object oldStyle=style.getAll().get(R03Appearance.KEY),oldMode=mode.getAll().get(R03HomeUi.MODE);
        try{
            for(boolean orbit:new boolean[]{true,false})for(boolean dark:new boolean[]{true,false}){
                R03Appearance.choose(c,orbit);R03HomeUi.setDark(c,dark);
                Activity a=inst.startActivitySync(new Intent(c,ModulesActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                try{
                    inst.waitForIdleSync();inst.runOnMainSync(()->{
                        ViewGroup content=a.findViewById(android.R.id.content);
                        assertEquals(5,countTag(content,"nexa_directory_featured"));
                        for(NexaTaskCatalog.Entry entry:NexaTaskCatalog.all()){
                            View target=findDescription(content,entry.title+"، "+entry.detail+"، باز کردن");
                            assertNotNull(entry.title,target);
                            assertTrue(target.isClickable()&&target.isFocusable());
                            int expected=NexaDirectoryPalette.accent(orbit,dark,entry.group);
                            int tint="nexa_directory_featured".equals(target.getTag())?10:2;
                            assertEquals(NexaDirectoryPalette.mix(R03HomeUi.cardColor(a),expected,tint),
                                ((android.graphics.drawable.GradientDrawable)target.getBackground()).getColor().getDefaultColor());
                        }
                        proof(c,content,"nexa309-directory-"+(orbit?"orbit":"classic")+"-"+(dark?"dark":"light"));
                        EditText query=(EditText)content.findViewWithTag("nexa_directory_search_field");
                        query.setText("دارو");
                        assertEquals(0,countTag(content,"nexa_directory_featured"));
                        assertEquals(1,countTag(content,"nexa_directory_row"));
                        assertTrue(hasText(content,"دارو و سلامت"));
                        assertFalse(hasText(content,"درآمد و هزینه"));
                        query.setText("");
                        assertEquals(5,countTag(content,"nexa_directory_featured"));
                    });
                }finally{inst.runOnMainSync(a::finish);inst.waitForIdleSync();}
            }
        }finally{
            SharedPreferences.Editor se=style.edit(),me=mode.edit();
            if(oldStyle instanceof String)se.putString(R03Appearance.KEY,(String)oldStyle);else se.remove(R03Appearance.KEY);
            if(oldMode instanceof Boolean)me.putBoolean(R03HomeUi.MODE,(Boolean)oldMode);else if(oldMode instanceof String)me.putString(R03HomeUi.MODE,(String)oldMode);else me.remove(R03HomeUi.MODE);
            se.commit();me.commit();
        }
    }

    @Test public void actualDirectorySearchAndTodayNavigation(){
        Context c=ApplicationProvider.getApplicationContext();Instrumentation inst=InstrumentationRegistry.getInstrumentation();
        ModulesActivity a=(ModulesActivity)inst.startActivitySync(new Intent(c,ModulesActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        Instrumentation.ActivityMonitor m=inst.addMonitor(TodayActivity.class.getName(),null,false);
        Activity next=null;
        try{
            inst.waitForIdleSync();
            inst.runOnMainSync(()->{
                ViewGroup content=a.findViewById(android.R.id.content);
                assertTrue(hasText(content,"همهٔ بخش‌ها"));assertTrue(hasText(content,"گوشی و حریم خصوصی"));
                proof(c,content,"nexa285-directory");
                EditText search=(EditText)content.findViewWithTag("nexa_directory_search_field");
                search.setText("دارو");
                assertTrue(hasText(content,"دارو و سلامت"));assertFalse(hasText(content,"درآمد و هزینه"));
                assertTrue(hasText(content,"۱ بخش • همه"));
                search.setText("");assertTrue(hasText(content,"درآمد و هزینه"));
                View nav=findDescription(content,"امروز، باز کردن");assertNotNull(nav);assertTrue(nav.performClick());
            });
            next=inst.waitForMonitorWithTimeout(m,6000);assertNotNull("Today from consistent nav",next);
        }finally{
            inst.removeMonitor(m);if(next!=null){Activity n=next;inst.runOnMainSync(n::finish);}inst.runOnMainSync(a::finish);
        }
    }

    @Test public void quickRoutesKeepIdsAndCorrectExplicitExtras(){
        Context c=ApplicationProvider.getApplicationContext();
        Set<String> ids=new HashSet<>();
        for(QuickAddActivity.Item i:QuickAddActivity.routes()){
            assertTrue(ids.add(i.id));assertTrue(QuickAccessRecentPolicy.isAllowed(i.id));
            Intent intent=QuickAddActivity.intentFor(c,i.target,i.quick);assertEquals(i.target.getName(),intent.getComponent().getClassName());
            if("medicine".equals(i.id)){assertTrue(intent.getBooleanExtra("quick_add",false));assertTrue(intent.getBooleanExtra("nexa_direct_medicine_form",false));}
            else if("vehicle".equals(i.id)){assertTrue(intent.getBooleanExtra("quick_add",false));assertFalse(intent.hasExtra("nexa_direct_medicine_form"));}
            else if("ledger".equals(i.id)){assertTrue(intent.getBooleanExtra(LedgerActivity.EXTRA_REGISTER_ENTRY,false));assertFalse(intent.hasExtra("quick_add"));}
            else if("shopping".equals(i.id)||"todo".equals(i.id))assertEquals(i.id,intent.getStringExtra("quick_add"));
            else if("bool".equals(i.quick))assertTrue(intent.getBooleanExtra("quick_add",false));
            else assertFalse(intent.hasExtra("quick_add"));
        }
        assertEquals(14,ids.size());
    }

    private static boolean nodeHasText(AccessibilityNodeInfo node,String text){
        if(node==null)return false;
        if(node.getText()!=null&&node.getText().toString().contains(text))return true;
        for(int i=0;i<node.getChildCount();i++)if(nodeHasText(node.getChild(i),text))return true;
        return false;
    }

    @Test public void actualQuickMedicineOpensEditorWithoutSaving(){
        Context c=ApplicationProvider.getApplicationContext();Instrumentation inst=InstrumentationRegistry.getInstrumentation();
        int before=NexaStore.medicines(c).size();
        QuickAddActivity a=(QuickAddActivity)inst.startActivitySync(new Intent(c,QuickAddActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        Instrumentation.ActivityMonitor monitor=inst.addMonitor(MedicineActivity.class.getName(),null,false);Activity editor=null;
        try{
            inst.waitForIdleSync();
            inst.runOnMainSync(()->{
                ViewGroup content=a.findViewById(android.R.id.content);assertTrue(hasText(content,"ثبت درآمد یا هزینه"));proof(c,content,"nexa285-quick");
                View item=findDescription(content,"داروی جدید، باز کردن فرم دارو و هشدار مصرف");assertNotNull(item);assertTrue(item.performClick());
            });
            editor=inst.waitForMonitorWithTimeout(monitor,6000);assertNotNull(editor);
            boolean visible=false;long deadline=android.os.SystemClock.elapsedRealtime()+5000;
            while(android.os.SystemClock.elapsedRealtime()<deadline){
                if(nodeHasText(inst.getUiAutomation().getRootInActiveWindow(),"نام دارو")){visible=true;break;}
                android.os.SystemClock.sleep(150);
            }
            assertTrue("explicit medicine editor visible",visible);
            assertEquals(before,NexaStore.medicines(c).size());
        }finally{
            inst.removeMonitor(monitor);if(editor!=null){Activity e=editor;inst.runOnMainSync(e::finish);}inst.runOnMainSync(a::finish);
        }
        assertEquals(before,NexaStore.medicines(c).size());
    }
}
