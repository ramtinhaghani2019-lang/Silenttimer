package com.example.silenttimer;
import android.content.*;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import java.util.*;
import org.junit.*;
import static org.junit.Assert.*;
import static com.example.silenttimer.HomePresets.Mode.*;

public class HomePresetsTest {
    Context base,c;
    String name;
    @Before public void setup(){
        base=ApplicationProvider.getApplicationContext();
        name="preset_"+UUID.randomUUID();
        c=new ContextWrapper(base){
            @Override public SharedPreferences getSharedPreferences(String n,int mode){
                return super.getSharedPreferences(HomeLayout.STORE.equals(n)?name:n,mode);
            }
        };
    }
    @After public void clean(){base.deleteSharedPreferences(name);}
    String visible(HomeLayout.Order o){
        List<String> keys=new ArrayList<>();
        for(String key:o.ids)if(o.shown(key))keys.add(key);
        return android.text.TextUtils.join(",",keys);
    }
    @Test public void presetLegacy(){
        c.getSharedPreferences(HomeLayout.STORE,0).edit().putString("cards","day,-finance,links,timer,attention").apply();
        assertEquals(CUSTOM,HomePresets.active(c));
        assertEquals("day,links,timer,attention",visible(CUSTOM.resolve(c).cards));
    }
    @Test public void presetRoundTrip(){
        HomeLayout h=new HomeLayout("-finance,timer,day","-today,docs,lists");h.save(c);
        for(HomePresets.Mode m:HomePresets.Mode.values()){
            HomePresets.select(c,m);
            assertSame(m,HomePresets.active(c));
            assertEquals(h.cards.encode(),HomeLayout.load(c).cards.encode());
            assertEquals(h.links.encode(),HomeLayout.load(c).links.encode());
        }
        assertEquals(h.links.encode(),HomePresets.select(c,CUSTOM).links.encode());
    }
    @Test public void presetChoices(){
        Set<String> ids=new HashSet<>();
        for(HomePresets.Mode m:HomePresets.Mode.values()){
            assertTrue(ids.add(m.id));
            if(m==CUSTOM)continue;
            HomeLayout h=m.resolve(c);
            assertEquals(m.cards,visible(h.cards));
            assertEquals(m.links,visible(h.links));
            assertTrue(h.cards.shown("links"));
            assertTrue(h.showCard("timer",true));
        }
        assertEquals(6,ids.size());
        assertEquals("ledger,bills,assets,docs",visible(MONEY.resolve(c).links));
        assertEquals("medicine",HEALTH.resolve(c).links.ids.get(0));
        assertFalse(MINIMAL.resolve(c).showCard("timer",false));
    }
    @Test public void presetEdit(){
        HomePresets.select(c,HEALTH);
        HomeLayout draft=HomeLayout.load(c);draft.cards.hidden.add("finance");
        assertSame(HEALTH,HomePresets.active(c));
        draft.save(c);
        assertSame(CUSTOM,HomePresets.active(c));
        assertFalse(CUSTOM.resolve(c).cards.shown("finance"));
    }
    @Test public void presetFallback(){
        SharedPreferences p=c.getSharedPreferences(HomeLayout.STORE,0);
        p.edit().putString(HomePresets.KEY,"retired").apply();
        assertSame(CUSTOM,HomePresets.active(c));
        p.edit().putInt(HomePresets.KEY,47).apply();
        assertSame(CUSTOM,HomePresets.active(c));
    }
    @Test public void presetIndependent(){
        PERSONAL.resolve(c).links.hidden.add("today");
        assertTrue(PERSONAL.resolve(c).links.shown("today"));
        assertEquals("attention",WORK.resolve(c).cards.ids.get(0));
    }
    @Test public void presetPicker(){
        InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
            HomeLayout[] shown={null};
            HomePresets.Picker picker=new HomePresets.Picker(c,h->shown[0]=h);
            for(HomePresets.Mode m:HomePresets.Mode.values()){
                assertTrue(picker.choices[m.ordinal()].performClick());
                assertSame(m,HomePresets.active(c));
                assertEquals(m.resolve(c).cards.encode(),shown[0].cards.encode());
                for(HomePresets.Mode other:HomePresets.Mode.values())
                    assertEquals(m==other,picker.choices[other.ordinal()].isSelected());
            }
            HomePresets.Picker next=new HomePresets.Picker(c,h->{});
            assertTrue(next.choices[MINIMAL.ordinal()].isSelected());
        });
    }
}
