package com.example.silenttimer;

import org.junit.Test;
import static org.junit.Assert.*;
import java.util.List;

/** Exercises actual JSON codec -> projections -> exact target ID; no persisted data or real notes. */
public class UnifiedRecordSearchTest {
    @Test public void actualCodecAndSafePreviews()throws Exception{
        PersonalFinance.Book b=new PersonalFinance.Book();
        b.addName(true,"wallet","كيف پول");b.addName(false,"category","خرید");
        long t=PersianDateUtil.toMillis(1405,10,5,12,0);
        b.put(new PersonalFinance.Entry("row","wallet","category",PersonalFinance.EXPENSE,300001,t,"private-synthetic-note"));
        String before=PersonalFinanceStore.encode(b);
        PersonalFinance.Book decoded=PersonalFinanceStore.decode(before);
        List<UnifiedRecordSearch.Hit> h=UnifiedRecordSearch.finance(decoded,"private-synthetic-note");
        assertEquals(1,h.size());assertEquals("row",h.get(0).id);assertEquals("entry",h.get(0).kind);
        assertFalse(h.get(0).title.contains("private"));assertFalse(h.get(0).detail.contains("private"));
        assertEquals(1,UnifiedRecordSearch.finance(decoded,"۳۰٬۰۰۰٫۱ تومان").size());
        assertTrue(UnifiedRecordSearch.finance(decoded,"۳۰۰۰۰ تومان").isEmpty());
        assertEquals(2,UnifiedRecordSearch.finance(decoded,"کیف پول").size());
        assertEquals(before,PersonalFinanceStore.encode(decoded));
    }
    @Test public void documentExactIdentifiersAndExpiry(){
        long now=1700000000000L;
        UnifiedRecordSearch.Hit hit=UnifiedRecordSearch.document("doc","گواهی","مدرک","AB۱۲۳","نمونه خصوصی",now,now,"ab123");
        assertNotNull(hit);assertEquals("doc",hit.id);assertEquals(4,hit.score);
        assertTrue(hit.detail.contains("منقضی شده"));assertFalse(hit.detail.contains("AB"));assertFalse(hit.detail.contains("خصوصی"));
        assertNotNull(UnifiedRecordSearch.document("doc","گواهی","مدرک","AB۱۲۳","نمونه خصوصی",now,now,"منقضی شده"));
        assertNotNull(UnifiedRecordSearch.document("doc","گواهی","مدرک","AB۱۲۳","نمونه خصوصی",0,now,"بدون تاریخ انقضا"));
    }
}
