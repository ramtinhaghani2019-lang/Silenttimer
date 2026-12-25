package com.example.silenttimer;

/** A scan is evidence, not consent to store an identifier/date. */
final class ReceiptReviewMetadata {
    private ReceiptReviewMetadata(){}
    static boolean validDate(boolean found,int y,int m,int d,int h,int min){
        if(!found||y<1300||y>1600||m<1||m>12||d<1||h<0||h>23||min<0||min>59)return false;
        if(d>PersianDateUtil.monthLength(y,m))return false;
        int[] actual=PersianDateUtil.fromMillis(PersianDateUtil.toMillis(y,m,d,h,min));
        return actual[0]==y&&actual[1]==m&&actual[2]==d;
    }
    static boolean validTracking(String value){return value!=null&&value.matches("[0-9]{6,30}");}
    static String selectedTracking(String value,boolean approved){return approved&&validTracking(value)?value:"";}
}
