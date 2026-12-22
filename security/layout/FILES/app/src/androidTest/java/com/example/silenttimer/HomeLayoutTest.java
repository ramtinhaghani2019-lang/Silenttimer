package com.example.silenttimer;
import android.content.*;
import android.widget.*;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import java.util.*;
import org.junit.*;
import static org.junit.Assert.*;

public class HomeLayoutTest {
    Context base,c;
    String name;
    @Before public void setup(){
        base=ApplicationProvider.getApplicationContext();
        name="layout_"+UUID.randomUUID();
        c=new ContextWrapper(base){
            @Override public SharedPreferences getSharedPreferences(String n,int mode){
                return super.getSharedPreferences(HomeLayout.STORE.equals(n)?name:n,mode);
            }
        };
    }
    @After public void clean(){base.deleteSharedPreferences(name);}
    @Test public void layoutDefaults(){
        HomeLayout h=HomeLayout.load(c);
        assertEquals("finance,day,attention,links,timer",h.cards.encode());
        assertEquals(4,h.links.ids.size()-h.links.hidden.size());
        assertTrue(h.links.encode().startsWith("today,reminders,quick,modules,-assets"));
    }
    @Test public void layoutRestore(){
        HomeLayout h=HomeLayout.load(c);
        h.links.hidden.remove("bills");h.links.hidden.add("today");
        h.cards.hidden.add("finance");h.cards.move("day",-1);
        h.links.move("bills",-1);h.save(c);
        HomeLayout copy=HomeLayout.load(c);
        assertEquals("day",copy.cards.ids.get(0));
        assertEquals(h.cards.encode(),copy.cards.encode());
        assertEquals(h.links.encode(),copy.links.encode());
        new HomeLayout(null,null).save(c);
        assertTrue(HomeLayout.load(c).cards.hidden.isEmpty());
    }
    @Test public void layoutBoundary(){
        HomeLayout h=HomeLayout.load(c);
        String before=h.cards.encode();
        h.cards.move("finance",-1);h.cards.move("timer",1);h.cards.move("missing",1);
        assertEquals(before,h.cards.encode());
    }
    @Test public void layoutRepair(){
        HomeLayout h=new HomeLayout("unknown,day,-day,-timer","-bills,bills,old");
        assertEquals("day,-timer,finance,attention,links",h.cards.encode());
        assertEquals(HomeLayout.ICONS.length,new HashSet<>(h.links.ids).size());
        assertFalse(h.links.shown("bills"));
        c.getSharedPreferences(HomeLayout.STORE,0).edit().putInt("links",99).apply();
        assertEquals(5,HomeLayout.load(c).cards.ids.size());
    }
    @Test public void layoutActiveTimer(){
        HomeLayout h=HomeLayout.load(c);
        h.cards.hidden.addAll(h.cards.ids);
        for(String id:h.cards.ids){
            assertFalse(h.showCard(id,false));
            assertEquals(id.equals("timer"),h.showCard(id,true));
        }
    }
    @Test public void layoutDestinations()throws Exception{
        assertEquals(HomeLayout.ICONS.length,HomeLayout.TARGETS.length);
        assertEquals(HomeLayout.ICONS.length,HomeLayout.TITLES.length);
        for(Class<?> target:HomeLayout.TARGETS)
            assertNotNull(c.getPackageManager().getActivityInfo(new ComponentName(c,target),0));
    }
    @Test public void layoutEditor(){
        InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
            HomeLayout.Editor e=new HomeLayout.Editor(c);
            LinearLayout rows=(LinearLayout)e.body.getChildAt(2);
            LinearLayout first=(LinearLayout)rows.getChildAt(0);
            assertFalse(first.getChildAt(1).isEnabled());
            first.getChildAt(0).performClick();
            first.getChildAt(2).performClick();
            assertSame(first,rows.getChildAt(1));
            assertFalse(e.draft.cards.shown("finance"));
            assertTrue(HomeLayout.load(c).cards.shown("finance"));
            e.body.getChildAt(e.body.getChildCount()-1).performClick();
            assertEquals(HomeLayout.load(c).cards.encode(),e.draft.cards.encode());
        });
    }
}
