package com.example.silenttimer;
import org.junit.Test;
import static org.junit.Assert.*;
/** Synthetic read-only records: no timer activation, storage, notifications or DND settings. */
public class FocusHistoryTest {
    @Test public void actualKnownLogEventsAreCountedSeparately(){
        long now=1800000000000L;
        FocusHistoryPolicy.Counts counts=new FocusHistoryPolicy.Counts();
        counts.accept(now,now,"سایلنت","Silent فعال شد");
        counts.accept(now,now,"پروفایل","نمونه فعال شد");
        counts.accept(now,now,"سایلنت","تایمر پایان یافت");
        counts.accept(now+1,now,"سایلنت","Vibrate فعال شد");
        counts.accept(now-FocusHistoryPolicy.MONTH_MS-1,now,"سایلنت","تایمر پایان یافت");
        counts.accept(now,now,"یادآور","تایمر پایان یافت");
        assertEquals(1,counts.starts);
        assertEquals(1,counts.ends);
        assertEquals(1,counts.profiles);
        assertTrue(HistoryScopePolicy.inWindow(HistoryScopePolicy.MONTH,now-FocusHistoryPolicy.MONTH_MS,now));
        assertFalse(HistoryScopePolicy.inWindow(HistoryScopePolicy.MONTH,now-FocusHistoryPolicy.MONTH_MS-1,now));
    }
}
