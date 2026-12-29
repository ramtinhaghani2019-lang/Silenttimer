package com.example.silenttimer;

import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONException;
import org.junit.Test;
import android.content.*;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import static org.junit.Assert.*;

/** Acceptance for semantic import protection and raw-preserving annual mutations. */
public class AnnualOccasionSemanticRestoreSafetyTest extends AnnualOccasionSemanticRestoreFixture {
    /** Desired safety gate: expected RED on R03, no apply attempted if review correctly rejects. */
    @Test public void desiredReviewRejectsSemanticMalformedAndPreservesExactDestination()throws Exception{
        seedDestination();List<Map<String,?>> before=snapshot();
        PilotTransfer plan=null;boolean rejected=false;
        try{plan=review(payload(2,section(malformedRows())),true);}catch(OccasionRawCodec.Invalid expected){rejected=true;}
        finally{if(plan!=null)plan.discard();}
        assertEquals("review/rejection must preserve all portable destination bytes",before,snapshot());
        assertTrue("specific malformed calendar/date rejection during review",rejected);
    }

    /** Desired defense in depth: expected RED on R03, executes the true import entry point in isolated storage only. */
    @Test public void desiredDirectImportRejectsSemanticMalformedAndPreservesExactDestination()throws Exception{
        seedDestination();List<Map<String,?>> before=snapshot();
        boolean applied=NexaStore.importJson(c,payload(2,section(malformedRows())).toString(),SecurityGate.token(),true);
        boolean exactBefore=before.equals(snapshot());
        assertTrue("malformed direct import applied="+applied+", exact prior snapshot retained="+exactBefore,!applied&&exactBefore);
    }

    @Test public void controlsValidLegacyAbsentAndExplicitEmpty()throws Exception{
        seedDestination();String old=annualRaw();List<Map<String,?>> before=snapshot();
        String validControl=occurrence("control",14).json().toString();
        for(JSONObject input:new JSONObject[]{payload(0,null),payload(2,section("["+validControl+"]")),payload(2,section("[]")),payload(2,new JSONObject())}){
            BackupComparison.Result comparison=BackupComparison.compare(c,input.toString(),null,SecurityGate.token());
            try{assertFalse(comparison.annualRestoreBlocked);assertFalse(comparison.summary.contains("بازیابی کامل این فایل ممکن نیست"));}
            finally{comparison.discard();}
            assertEquals(before,snapshot());
        }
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

    @Test public void reviewedAndDirectImportsRejectAllSemanticVariantsBeforeWrites()throws Exception{
        seedDestination();List<Map<String,?>> before=snapshot();
        String good=occurrence("valid",14).json().toString();
        String[] invalid={
            good.replace("\"id\":\"valid\",",""),
            good.replace("\"calendar\":\"gregorian\"","\"calendar\":\"foreign\""),
            good.replace("\"year\":2025","\"year\":\"2025\""),
            good.replace("\"day\":14","\"day\":30"),
            good.replace("\"hour\":9","\"hour\":24"),
            good.replace("\"minute\":0","\"minute\":-1"),
            good.replace("\"active\":false","\"active\":\"false\""),
            good.replace("\"type\":\"birthday\"","\"type\":\"future\""),
            good.replace("\"calendar\":\"gregorian\",",""),
            good+","+good
        };
        for(String row:invalid){
            String raw="["+row+"]";boolean rejected=false;
            try{PilotTransfer plan=review(payload(2,section(raw)),false);plan.discard();}
            catch(OccasionRawCodec.Invalid expected){rejected=true;}
            assertTrue("semantic review rejected variant",rejected);assertEquals(before,snapshot());
            assertFalse(NexaStore.importJson(c,payload(2,section(raw)).toString(),SecurityGate.token(),true));
            assertEquals("invalid direct input no writes",before,snapshot());
        }
    }

    private static String rawFor(String raw,String id){
        String found=null;for(OccasionRawCodec.Row row:OccasionRawCodec.rows(raw))if(row.ids().contains(id)){
            assertNull("single fixture identity",found);found=row.raw;
        }return found;
    }
    @Test public void existingInvalidAndUnknownLexemesSurviveUnrelatedAddEditDelete()throws Exception{
        String unknown="\"future\":{ \"precise\":123456789012345678901234567890,\"value\":1.2300e+4}";
        String valid="{\"id\":\"kept\",\"calendar\":\"gregorian\",\"year\":2025,\"month\":2,\"day\":14,"+unknown+"}";
        String bad=occurrence("bad",30).json().toString();
        String unsupported=occurrence("unknown-type",14).json().toString().replace("\"type\":\"birthday\"","\"type\":\"future\"");
        String missing="{\"note\":\"legacy no id\",\"calendar\":\"gregorian\",\"year\":2025,\"month\":2,\"day\":14}";
        String opaque="[1, 2e+3]";
        String original="[ "+valid+" , "+bad+" , "+unsupported+" , "+missing+" , "+opaque+" ]";
        assertTrue(annual().edit().putString("items",original).commit());
        assertEquals(1,OccasionStore.all(c).size());assertEquals("",OccasionStore.find(c,"kept").title);
        assertEquals(4,OccasionStore.scan(c).hidden);assertActualDirectory(original,"kept","bad",true);
        assertEquals(original,annualRaw());
        List<Map<String,?>> beforeExport=snapshot();
        String plain=NexaStore.exportJson(c);JSONObject exported=new JSONObject(plain).getJSONObject("annual_occasions");
        assertEquals(original,exported.getString("items"));assertFalse(OccasionRawCodec.portableValid(exported.get("items")));
        String sealed=PortableBackupUtil.seal(plain,"synthetic-only-preservation");
        assertEquals(plain,PortableBackupUtil.open(sealed,"synthetic-only-preservation"));
        BackupComparison.Result comparison=BackupComparison.compare(c,sealed,"synthetic-only-preservation",SecurityGate.token());
        try{
            assertTrue(comparison.annualRestoreBlocked);
            assertTrue(comparison.summary.contains("بازیابی کامل این فایل ممکن نیست"));
            assertTrue(comparison.detail.contains("تعداد خام فایل 5"));
            assertTrue(comparison.detail.contains("هیچ داده یا زمان‌بندی تغییر نکرد"));
        }finally{comparison.discard();}
        try{PilotTransfer plan=PilotTransfer.reviewGeneral(c,sealed,"synthetic-only-preservation",SecurityGate.token());plan.discard();fail("invalid preservation copy is not a restorable backup");}
        catch(OccasionRawCodec.Invalid expected){}
        assertFalse(NexaStore.importJson(c,plain,SecurityGate.token(),true));assertEquals(beforeExport,snapshot());
        assertTrue(OccasionStore.add(c,occurrence("new",15)));String afterAdd=annualRaw();
        assertEquals(valid,rawFor(afterAdd,"kept"));assertTrue(afterAdd.contains(bad)&&afterAdd.contains(unsupported)&&afterAdd.contains(missing)&&afterAdd.contains(opaque));
        OccasionStore.Occasion editing=OccasionStore.find(c,"kept");assertEquals(9,editing.hour);assertTrue(editing.active);
        editing.title="changed";assertTrue(OccasionStore.update(c,editing));
        String afterEdit=annualRaw();assertTrue(rawFor(afterEdit,"kept").contains(unknown));
        assertEquals("changed",OccasionStore.find(c,"kept").title);
        assertTrue(afterEdit.contains(bad)&&afterEdit.contains(unsupported)&&afterEdit.contains(missing)&&afterEdit.contains(opaque));
        assertEquals(rawFor(afterAdd,"new"),rawFor(afterEdit,"new"));
        OccasionStore.Occasion target=OccasionStore.find(c,"new");assertTrue(OccasionStore.delete(c,target));
        String afterDelete=annualRaw();assertEquals(rawFor(afterEdit,"kept"),rawFor(afterDelete,"kept"));
        assertTrue(afterDelete.contains(bad)&&afterDelete.contains(unsupported)&&afterDelete.contains(missing)&&afterDelete.contains(opaque));
        assertNull(OccasionStore.find(c,"new"));assertEquals(4,OccasionStore.scan(c).hidden);
    }

    @Test public void ambiguousStaleAndUnreadableTargetsFailClosed()throws Exception{
        String valid=occurrence("target",14).json().toString();
        assertTrue(annual().edit().putString("items","["+valid+"]").commit());
        OccasionStore.Occasion stale=OccasionStore.find(c,"target");
        String newer=valid.replace("synthetic target","newer target");
        assertTrue(annual().edit().putString("items","["+newer+"]").commit());
        stale.title="stale edit";assertFalse(OccasionStore.update(c,stale));assertFalse(OccasionStore.delete(c,stale));
        assertEquals("["+newer+"]",annualRaw());
        String duplicate="["+valid+","+newer+"]";assertTrue(annual().edit().putString("items",duplicate).commit());
        assertNull(OccasionStore.find(c,"target"));assertFalse(OccasionStore.delete(c,"target"));
        assertFalse(OccasionStore.update(c,stale));assertFalse(OccasionStore.add(c,occurrence("target",14)));assertEquals(duplicate,annualRaw());
        assertTrue(OccasionStore.add(c,occurrence("unrelated",15)));assertTrue(annualRaw().startsWith("["+valid+","+newer+","));
        OccasionStore.Occasion unique=OccasionStore.find(c,"unrelated");String broken="[{";assertTrue(annual().edit().putString("items",broken).commit());
        assertTrue(OccasionStore.scan(c).unreadable);assertFalse(OccasionStore.add(c,occurrence("another",15)));
        assertFalse(OccasionStore.update(c,unique));assertFalse(OccasionStore.delete(c,unique));assertEquals(broken,annualRaw());
    }

    @Test public void failedCommitAfterActualWriteRollsBackExactRawAndReviewToken()throws Exception{
        String valid=occurrence("target",14).json().toString(),bad=occurrence("invalid",30).json().toString();
        String raw="["+valid+","+bad+"]";assertTrue(annual().edit().putString("items",raw).commit());
        Context original=c;final boolean[] fail={true},observed={false};
        Context fault=new ContextWrapper(original){
            @Override public SharedPreferences getSharedPreferences(String name,int mode){
                SharedPreferences actual=original.getSharedPreferences(name,mode);
                if(!"nexa_annual_occasions".equals(name))return actual;
                return (SharedPreferences)Proxy.newProxyInstance(SharedPreferences.class.getClassLoader(),new Class[]{SharedPreferences.class},(obj,method,args)->{
                    if(!"edit".equals(method.getName()))return method.invoke(actual,args);
                    SharedPreferences.Editor editor=actual.edit();
                    return Proxy.newProxyInstance(SharedPreferences.Editor.class.getClassLoader(),new Class[]{SharedPreferences.Editor.class},(proxy,m,params)->{
                        Object result=m.invoke(editor,params);
                        if("commit".equals(m.getName())&&fail[0]){fail[0]=false;observed[0]=!raw.equals(actual.getString("items",null));return false;}
                        return result==editor?proxy:result;
                    });
                });
            }
        };
        OccasionStore.Occasion selected=OccasionStore.find(c,"target");String reviewed=selected.reviewHash();
        selected.title="changed";assertFalse(OccasionStore.update(fault,selected));
        assertTrue("first commit changed synthetic memory",observed[0]);assertEquals(raw,annualRaw());assertEquals(reviewed,selected.reviewHash());
        assertTrue(OccasionStore.update(c,selected));assertTrue(annualRaw().contains(bad));
    }
}
