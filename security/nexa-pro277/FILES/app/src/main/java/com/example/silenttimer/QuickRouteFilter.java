package com.example.silenttimer;

/** Local quick-action labels only. No user-data search, recents changes or persistence. */
final class QuickRouteFilter {
    private QuickRouteFilter(){}
    static boolean matches(String id,String title,String detail,String group,String query){
        String alias;
        switch(id){
            case "voice":alias="میکروفون گفتار صحبت فرمان";break;
            case "occasion":alias="تولد مناسبت سالگرد";break;
            case "reminder":alias="هشدار یادآوری موعد";break;
            case "medicine":alias="دارو قرص پزشکی";break;
            case "shopping":alias="خرید فروشگاه لیست";break;
            case "todo":alias="وظیفه کارها فهرست";break;
            case "bills":alias="اقساط قبض پرداخت سررسید";break;
            case "assets":alias="سرمایه دارایی طلا";break;
            case "case":alias="پرونده دادگاه حقوقی";break;
            case "docs":alias="سند اسناد مدارک انقضا";break;
            case "homecare":alias="منزل خانه تعمیر نگهداری";break;
            case "vehicle":alias="ماشین خودرو سوخت سرویس";break;
            case "personal_finance":alias="درآمد هزینه خرج بودجه حساب شخصی";break;
            case "ledger":alias="حسابداری بدهکار بستانکار طلب بدهی";break;
            default:return false;
        }
        return FeatureSearch.matches(title,detail+" "+alias,group,query);
    }
}
