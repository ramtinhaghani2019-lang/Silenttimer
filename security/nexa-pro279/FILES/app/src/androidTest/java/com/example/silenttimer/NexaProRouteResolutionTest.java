package com.example.silenttimer;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.ActivityInfo;
import androidx.test.core.app.ApplicationProvider;
import org.junit.Test;
import java.util.HashSet;
import java.util.Set;
import static org.junit.Assert.*;

/** Resolve every actual catalog destination on the isolated APK, without starting
 * activities or touching records, permissions, alerts or online services. */
public class NexaProRouteResolutionTest {
    @Test public void allTwentyThreeCatalogTargetsRegisteredAndEnabled() throws Exception {
        Context c=ApplicationProvider.getApplicationContext();
        Set<Class<?>> seen=new HashSet<>();
        assertEquals(23,ModulesCatalog.ALL.length);
        for(ModulesCatalog.Item item:ModulesCatalog.ALL){
            assertTrue("Duplicated catalog destination",seen.add(item.destination));
            ActivityInfo info=c.getPackageManager().getActivityInfo(new ComponentName(c,item.destination),0);
            assertNotNull(info);
            assertEquals(c.getPackageName(),info.packageName);
            assertTrue(info.enabled);
        }
        assertEquals(23,seen.size());
    }
}
