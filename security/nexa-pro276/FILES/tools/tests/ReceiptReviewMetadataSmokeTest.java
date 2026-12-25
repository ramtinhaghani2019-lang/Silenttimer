package com.example.silenttimer;
public final class ReceiptReviewMetadataSmokeTest {
    static int checks;
    static void check(boolean yes){checks++;if(!yes)throw new AssertionError("check "+checks);}
    public static void main(String[] args){
        check(ReceiptReviewMetadata.validDate(true,1405,10,5,12,3));
        check(!ReceiptReviewMetadata.validDate(false,1405,10,5,12,3));
        check(!ReceiptReviewMetadata.validDate(true,1405,13,5,12,3));
        check(!ReceiptReviewMetadata.validDate(true,1405,7,31,12,3));
        check(!ReceiptReviewMetadata.validDate(true,1405,1,1,24,0));
        check(!ReceiptReviewMetadata.validDate(true,1405,1,1,0,60));
        check(!ReceiptReviewMetadata.validDate(true,0,1,1,0,0));
        check(!ReceiptReviewMetadata.validDate(true,1405,1,0,0,0));
        check(ReceiptReviewMetadata.validTracking("001234"));
        check(!ReceiptReviewMetadata.validTracking("12345"));
        check(!ReceiptReviewMetadata.validTracking("123456A"));
        check(!ReceiptReviewMetadata.validTracking(null));
        check(ReceiptReviewMetadata.selectedTracking("001234",true).equals("001234"));
        check(ReceiptReviewMetadata.selectedTracking("001234",false).isEmpty());
        check(ReceiptReviewMetadata.selectedTracking("invalid",true).isEmpty());
        System.out.println("PASS receipt metadata: "+checks+" checks");
    }
}
