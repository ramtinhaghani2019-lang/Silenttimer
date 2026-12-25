package com.example.silenttimer;
public final class DocumentExpiryPolicySmokeTest {
    private static int n;
    private static void expect(boolean v){n++;if(!v)throw new AssertionError("case "+n);}
    public static void main(String[] args){
        long now=1800000000000L,day=DocumentExpiryPolicy.DAY_MS;
        expect(DocumentExpiryPolicy.status(0,now)==DocumentExpiryPolicy.Status.UNKNOWN);
        expect(DocumentExpiryPolicy.status(now-1,now)==DocumentExpiryPolicy.Status.EXPIRED);
        expect(DocumentExpiryPolicy.status(now,now)==DocumentExpiryPolicy.Status.EXPIRED);
        expect(DocumentExpiryPolicy.status(now+1,now)==DocumentExpiryPolicy.Status.SOON);
        expect(DocumentExpiryPolicy.status(now+30*day,now)==DocumentExpiryPolicy.Status.SOON);
        expect(DocumentExpiryPolicy.status(now+30*day+1,now)==DocumentExpiryPolicy.Status.VALID);
        expect(DocumentExpiryPolicy.wholeDays(now-1,now)==0);
        expect(DocumentExpiryPolicy.wholeDays(now-day,now)==1);
        expect(DocumentExpiryPolicy.canSave(now,now+day,false,0,0));
        expect(!DocumentExpiryPolicy.canSave(now+day,now,false,0,0));
        expect(DocumentExpiryPolicy.canSave(0,0,true,0,0));
        expect(!DocumentExpiryPolicy.canSave(0,0,false,0,0));
        expect(DocumentExpiryPolicy.canSave(0,now,true,0,0));
        expect(!DocumentExpiryPolicy.hasFutureAlert(now,"0",now));
        expect(!DocumentExpiryPolicy.hasFutureAlert(now+day,"1440",now));
        expect(DocumentExpiryPolicy.hasFutureAlert(now+day,"1440,0",now));
        expect(!DocumentExpiryPolicy.validAlertRules(now+day,""));
        expect(!DocumentExpiryPolicy.validAlertRules(now+day,"0,bad"));
        expect(DocumentExpiryPolicy.validAlertRules(now+day,"0,1440"));
        System.out.println("Document expiry checks passed: "+n);
    }
}
