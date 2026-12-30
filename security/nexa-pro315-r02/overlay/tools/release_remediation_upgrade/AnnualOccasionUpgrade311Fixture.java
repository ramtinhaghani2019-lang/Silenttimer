package com.example.silenttimer;
import android.content.Context;
import android.content.SharedPreferences;
import androidx.test.core.app.ApplicationProvider;
import java.io.File;
import java.nio.file.Files;
import org.junit.Test;
import static org.junit.Assert.*;

/** Copied only to candidate in the disposable in-place 310/311/312/314 upgrade paths. */
public class AnnualOccasionUpgrade311Fixture {
    @Test public void actualPriorRawPreservedAfterInPlaceUpgrade()throws Exception{
        Context c=ApplicationProvider.getApplicationContext();
        assertEquals("com.example.silenttimer.regression",c.getPackageName());
        assertEquals(315,BuildConfig.VERSION_CODE);
        String prior=new String(Files.readAllBytes(new File(c.getFilesDir(),"upgrade-prior-version.fixture").toPath()),"UTF-8");assertTrue("310".equals(prior)||"311".equals(prior)||"312".equals(prior)||"314".equals(prior));
        String expected=androidx.test.platform.app.InstrumentationRegistry.getArguments().getString("nexaExpectedPrior","");assertEquals("exact requested prior build",expected,prior);
        String before=new String(Files.readAllBytes(new File(c.getFilesDir(),"upgrade-annual-raw.fixture").toPath()),"UTF-8");
        SharedPreferences annual=c.getSharedPreferences("nexa_annual_occasions",0);
        assertEquals(before,annual.getString("items",null));
        assertEquals(1,OccasionStore.scan(c).hidden);assertNotNull(OccasionStore.find(c,"upgrade-valid"));
        assertEquals("",OccasionStore.find(c,"upgrade-valid").title);assertNull(OccasionStore.find(c,"upgrade-invalid"));
        OccasionStore.Occasion next=new OccasionStore.Occasion();next.id="upgrade-safe-unrelated";next.title="synthetic unrelated";next.active=false;
        assertTrue(OccasionStore.add(c,next));
        String after=annual.getString("items",null);assertTrue(after.startsWith(before.substring(0,before.length()-1)+","));
        assertTrue(OccasionStore.delete(c,OccasionStore.find(c,next.id)));
        assertEquals(before,annual.getString("items",null));assertEquals(1,OccasionStore.scan(c).hidden);
    }
}
