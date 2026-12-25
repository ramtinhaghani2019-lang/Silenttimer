package com.example.silenttimer;
public final class PersonalFinanceSmokeTest {
 static int checks=0;
 static void ok(boolean v){checks++;if(!v)throw new AssertionError("check "+checks);}
 static void fails(Runnable r){boolean bad=false;try{r.run();}catch(IllegalArgumentException ex){bad=true;}ok(bad);}
 public static void main(String[] args){
  ok(PersonalFinance.amount("۳۰۰٬۰۰۱",false)==300001L);ok(PersonalFinance.amount("٣٠٠٠١",true)==300010L);ok(PersonalFinance.toman(300001).equals("30,000٫1 تومان"));ok(PersonalFinance.toman(-1).equals("-0٫1 تومان"));fails(()->PersonalFinance.amount("1.5",false));fails(()->PersonalFinance.amount("-1",false));fails(()->PersonalFinance.amount("9999999999999999",true));
  PersonalFinance.Book b=new PersonalFinance.Book();b.addName(true,"a","حساب شخصی");b.addName(true,"b","نقد");b.addName(false,"c","خوراک");b.addName(false,"d","حقوق");fails(()->b.addName(false,"z","خوراک"));
  long t=PersianDateUtil.toMillis(1405,10,5,12,0), other=PersianDateUtil.toMillis(1405,11,1,12,0);String m=PersonalFinance.month(t);ok(m.equals("1405/10"));
  b.put(new PersonalFinance.Entry("x","a","c",PersonalFinance.EXPENSE,300001L,t,"note"));b.put(new PersonalFinance.Entry("y","b","d",PersonalFinance.INCOME,1000000,t,""));b.put(new PersonalFinance.Entry("z","a","c",PersonalFinance.EXPENSE,99,other,""));ok(b.totals(m,null,null).expense==300001L);ok(b.totals(m,null,null).net()==699999);ok(b.totals(m,"a",null).count==1);ok(b.totals(null,null,"c").expense==300100);
  b.put(new PersonalFinance.Entry("x","b","c",PersonalFinance.EXPENSE,400001,t,"changed"));ok(b.entries.size()==3);ok(b.totals(m,"a",null).expense==0);ok(b.totals(m,"b",null).expense==400001L);ok(b.totals(m,null,null).net()==599999L);b.rename(true,"b","نقد جدید");ok(b.totals(m,"b",null).count==2);fails(()->b.put(new PersonalFinance.Entry("unknown","missing","c",PersonalFinance.INCOME,1,t,"")));fails(()->new PersonalFinance.Entry("bad","a","c",PersonalFinance.EXPENSE,0,t,""));
  b.setBudget(m,600000);ok(b.budget(m)-b.totals(m,null,null).expense==199999L);ok(b.budget(PersonalFinance.month(other))==0);b.setBudget(m,0);ok(b.budget(m)==0);b.remove("x");ok(b.entries.size()==2);ok(b.totals(m,null,null).expense==0);fails(()->b.setBudget("1405/13",1));System.out.println("PASS PersonalFinance: "+checks+" checks");
 }
}
