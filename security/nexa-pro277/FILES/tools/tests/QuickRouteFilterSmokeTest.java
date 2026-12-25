package com.example.silenttimer;
public final class QuickRouteFilterSmokeTest {
 private static int n;
 private static void ok(boolean v){n++;if(!v)throw new AssertionError("case "+n);}
 public static void main(String[] args){
  String[] keys={"voice","occasion","reminder","medicine","shopping","todo","bills","assets","case","docs","homecare","vehicle","personal_finance","ledger"};
  for(String k:keys)ok(QuickRouteFilter.matches(k,"","","",""));
  ok(!QuickRouteFilter.matches("unexpected_private_id","","","",""));
  ok(QuickRouteFilter.matches("personal_finance","ثبت درآمد یا هزینه","دفتر مستقل و بودجه","مالی و دارایی","خرج"));
  ok(QuickRouteFilter.matches("bills","قسط و قبض","موعد پرداخت","مالی و دارایی","اقساط"));
  ok(QuickRouteFilter.matches("docs","مدرک","اسناد و انقضا","مدیریت شخصی","مدارك"));
  ok(QuickRouteFilter.matches("ledger","حسابداری","بدهی و طلب","مالی و دارایی","بستانكار"));
  ok(QuickRouteFilter.matches("voice","ثبت صوتی","ثبت فرمان با گفتار","ثبت‌های روزمره","ميكروفون"));
  ok(!QuickRouteFilter.matches("shopping","قلم خرید","فهرست خرید","ثبت‌های روزمره","انقضا"));
  ok(!QuickRouteFilter.matches("voice","ثبت صوتی","ثبت فرمان با گفتار","ثبت‌های روزمره","حسابداری"));
  ok(QuickRouteFilter.matches("personal_finance","ثبت درآمد یا هزینه","دفتر مستقل و بودجه","مالی و دارایی","هزینه بودجه"));
  ok(QuickRouteFilter.matches("personal_finance","ثبت درآمد یا هزینه","دفتر مستقل و بودجه","مالی و دارایی","مالی خرج"));
  ok(!QuickRouteFilter.matches("ledger","حسابداری","بدهی و طلب","مالی و دارایی","خرج"));
  System.out.println("PASS: "+n+" quick route checks");
 }
}
