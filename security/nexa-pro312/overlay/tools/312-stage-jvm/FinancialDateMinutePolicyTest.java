package com.example.silenttimer;
import java.util.Calendar;
/** Synthetic exact preservation on no-op date confirmation, minute change otherwise. */
public class FinancialDateMinutePolicyTest {
 public static void main(String[] args){
  long original=PersianDateUtil.toMillis(1405,10,9,13,16)+43821L;
  int[] j=PersianDateUtil.fromMillis(original);Calendar c=Calendar.getInstance();c.setTimeInMillis(original);
  int h=c.get(Calendar.HOUR_OF_DAY),m=c.get(Calendar.MINUTE);
  FinancialDateMinutePolicy policy=new FinancialDateMinutePolicy(original,j[0],j[1],j[2],h,m);
  if(policy.resolve(j[0],j[1],j[2],h,m)!=original)throw new AssertionError("no-op must retain original exact milliseconds");
  if(policy.resolve(j[0],j[1],j[2],h,m+1)!=PersianDateUtil.toMillis(j[0],j[1],j[2],h,m+1))throw new AssertionError("explicit minute change");
  if(policy.resolve(j[0],j[1],j[2],h+1,m)!=PersianDateUtil.toMillis(j[0],j[1],j[2],h+1,m))throw new AssertionError("explicit hour change");
  if(policy.resolve(j[0],j[1],j[2]+1,h,m)!=PersianDateUtil.toMillis(j[0],j[1],j[2]+1,h,m))throw new AssertionError("explicit day change");
  System.out.println("PASS 4 exact financial date-minute assertions; no device settings changed");
 }
}
