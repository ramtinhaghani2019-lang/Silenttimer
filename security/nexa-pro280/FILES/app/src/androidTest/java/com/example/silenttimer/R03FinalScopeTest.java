package com.example.silenttimer;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.UUID;
/** Construct only synthetic widgets; no activity launch or permission/data action. */
public class R03FinalScopeTest {
 @Test public void finalFiveScopesAndReadableSyntheticWidgets(){
  Context base=ApplicationProvider.getApplicationContext();String isolated="r03_final_"+UUID.randomUUID();
  Context c=new ContextWrapper(base){@Override public SharedPreferences getSharedPreferences(String name,int mode){return super.getSharedPreferences(R03HomeUi.STORE.equals(name)?isolated:"nexa_ui_sections".equals(name)?isolated+"_sections":name,mode);}};
  try {InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
   assertTrue(R03EverydayUi.enabled(new SharedEntitiesActivity()));
   assertTrue(R03EverydayUi.enabled(new BatteryGuardActivity()));
   assertTrue(R03EverydayUi.enabled(new EmergencyActivity()));
   assertTrue(R03PrivatePageUi.enabled(new VaultActivity()));
   assertTrue(R03PrivatePageUi.enabled(new SettingsActivity()));
   assertFalse(R03EverydayUi.enabled(base));assertFalse(R03PrivatePageUi.enabled(base));
   for(boolean dark:new boolean[]{false,true}){
    R03HomeUi.setDark(c,dark);
    LinearLayout row=R03PrivatePageUi.settingsRow(c,"★","نمونه","شرح نمونه");
    LinearLayout words=(LinearLayout)row.getChildAt(1);
    assertEquals(R03HomeUi.text(c),((TextView)words.getChildAt(0)).getCurrentTextColor());
    assertEquals(R03HomeUi.muted(c),((TextView)words.getChildAt(1)).getCurrentTextColor());
    assertTrue(row.isFocusable());
    LinearLayout group=R03PrivatePageUi.vaultGroup(c,"test","نمونه","شرح",1,true,new TextView(c));
    assertEquals(R03HomeUi.muted(c),((TextView)((LinearLayout)group.getChildAt(0)).getChildAt(1)).getCurrentTextColor());
    assertEquals(R03HomeUi.text(c),R03PrivatePageUi.styledSwitch(c).getCurrentTextColor());
   }
  });}finally{base.deleteSharedPreferences(isolated);base.deleteSharedPreferences(isolated+"_sections");}
 }
}
