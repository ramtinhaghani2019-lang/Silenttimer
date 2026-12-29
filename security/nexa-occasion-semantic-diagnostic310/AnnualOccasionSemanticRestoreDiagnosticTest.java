package com.example.silenttimer;

import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONException;
import org.junit.Test;
import java.util.List;
import java.util.Map;
import static org.junit.Assert.*;

/** Baseline-only witness and controls; run this exact class separately from the future red gates. */
public class AnnualOccasionSemanticRestoreDiagnosticTest extends AnnualOccasionSemanticRestoreFixture {
    /** Baseline evidence: expected to PASS only if the exact R03 discrepancy and subsequent deletion occur. */
    @Test public void witnessShapeValidInvalidDateCountedThenHiddenAndLostOnUnrelatedSave()throws Exception{
        seedDestination();List<Map<String,?>> before=snapshot();String raw=malformedRows();
        PilotTransfer plan=review(payload(2,section(raw)),true);
        assertTrue(plan.summary.contains("مناسبت‌های سالانه: فعلی 1، فایل 2، پس از بازیابی 2"));
        assertEquals("review must not write",before,snapshot());
        assertTrue(plan.apply(c));assertEquals(raw,annualRaw());
        assertEquals(2,new JSONArray(annualRaw()).length());
        assertEquals(findRow(raw,"from-invalid").toString(),findRow(annualRaw(),"from-invalid").toString());
        String validBefore=findRow(raw,"from-valid").toString();
        assertEquals(1,OccasionStore.all(c).size());
        assertNotNull(OccasionStore.find(c,"from-valid"));assertNull(OccasionStore.find(c,"from-invalid"));
        assertActualDirectory(annualRaw(),"from-valid","from-invalid");
        assertEquals(raw,annualRaw());
        // Exactly the persistence method called by the normal occasion editor; no scheduler side effects.
        OccasionStore.save(c,occurrence("unrelated-new",15));
        String after=annualRaw();assertEquals(2,new JSONArray(after).length());
        assertTrue(containsRow(after,"from-valid"));assertTrue(containsRow(after,"unrelated-new"));
        assertEquals("unrelated valid sibling remains exact",validBefore,findRow(after,"from-valid").toString());
        assertFalse("a later unrelated save discarded the original invalid row",containsRow(after,"from-invalid"));
        assertActualDirectory(after,"unrelated-new","from-invalid");
    }

    @Test public void controlsValidLegacyAbsentAndExplicitEmpty()throws Exception{
        seedDestination();String old=annualRaw();List<Map<String,?>> before=snapshot();
        PilotTransfer missing=review(payload(0,null),false);
        assertTrue(missing.summary.contains("داده فعلی این بخش حفظ می‌شود"));assertEquals(before,snapshot());
        assertTrue(missing.apply(c));assertEquals(old,annualRaw());assertNotNull(OccasionStore.find(c,"destination"));
        PilotTransfer schemaOne=review(payload(1,null),true);
        assertTrue(schemaOne.summary.contains("داده فعلی این بخش حفظ می‌شود"));assertTrue(schemaOne.apply(c));assertEquals(old,annualRaw());

        String valid=new JSONArray().put(occurrence("from-valid",14).json()).toString();
        PilotTransfer good=review(payload(2,section(valid)),true);
        assertTrue(good.summary.contains("مناسبت‌های سالانه: فعلی 1، فایل 1، پس از بازیابی 1"));
        assertTrue(good.apply(c));assertEquals(valid,annualRaw());assertEquals(1,OccasionStore.all(c).size());
        assertNotNull(OccasionStore.find(c,"from-valid"));assertNull(OccasionStore.find(c,"destination"));
        assertActualDirectory(valid,"from-valid","from-invalid");

        List<Map<String,?>> priorEmpty=snapshot();
        PilotTransfer cancelled=review(payload(2,section("[]")),true);
        assertTrue(cancelled.summary.contains("مناسبت‌های سالانه فعلی جایگزین می‌شوند"));
        cancelled.discard();assertFalse(cancelled.apply(c));assertEquals(priorEmpty,snapshot());
        PilotTransfer explicitEmpty=review(payload(2,section("[]")),true);
        assertTrue(explicitEmpty.apply(c));assertEquals("[]",annualRaw());assertTrue(OccasionStore.all(c).isEmpty());

        OccasionStore.save(c,occurrence("reseed",17));List<Map<String,?>> previous=snapshot();
        PilotTransfer absentItems=review(payload(2,new JSONObject()),true);
        assertTrue(absentItems.summary.contains("مناسبت‌های سالانه فعلی جایگزین می‌شوند"));
        absentItems.discard();assertEquals(previous,snapshot());
        PilotTransfer emptySection=review(payload(2,new JSONObject()),true);
        assertTrue(emptySection.apply(c));assertNull(annualRaw());assertTrue(OccasionStore.all(c).isEmpty());
    }

    @Test public void controlMalformedJsonShapeRejectedWithoutWrite()throws Exception{
        seedDestination();List<Map<String,?>> before=snapshot();
        try{review(payload(2,section("not JSON")),true);fail("non-array must reject");}catch(IllegalArgumentException|JSONException expected){}
        assertEquals(before,snapshot());
        assertFalse(NexaStore.importJson(c,payload(2,section("not JSON")).toString(),SecurityGate.token(),true));
        assertEquals(before,snapshot());
    }
}
