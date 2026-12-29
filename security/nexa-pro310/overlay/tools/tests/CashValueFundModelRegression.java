package com.example.silenttimer;
import java.math.BigInteger;
import java.util.*;
public class CashValueFundModelRegression{
 static int passed;
 static void check(boolean ok){if(!ok)throw new AssertionError("check "+passed);passed++;}
 static void bad(Runnable r){try{r.run();throw new AssertionError("expected rejection");}catch(IllegalArgumentException expected){passed++;}}
 static CashValueFund.Event event(CashValueFund.Kind k,long t,long amount,long value){return new CashValueFund.Event(CashValueFund.id(),k,t,amount,value);}
 public static void main(String[]args){
  CashValueFund.Kind c=CashValueFund.Kind.CONTRIBUTION,w=CashValueFund.Kind.WITHDRAWAL,d=CashValueFund.Kind.DISTRIBUTION,v=CashValueFund.Kind.VALUATION;
  CashValueFund f=new CashValueFund(CashValueFund.id(),"صندوق",Arrays.asList(event(c,1,1001,1001)));
  check(f.profit().signum()==0);check(f.value().longValueExact()==1001);
  f=f.append(event(v,2,0,1101));check(f.profit().longValueExact()==100);
  f=f.append(event(c,3,2001,3102));check(f.profit().longValueExact()==100);
  f=f.append(event(w,4,301,2801));check(f.profit().longValueExact()==100);
  f=f.append(event(d,5,91,2710));check(f.profit().longValueExact()==100);
  f=f.append(event(v,6,0,2600));check(f.profit().longValueExact()==-10);
  check(f.sum(c).longValueExact()==3002);check(f.sum(w).longValueExact()==301);check(f.sum(d).longValueExact()==91);
  CashValueFund snapshot=f;
  bad(()->snapshot.append(event(c,1,1,1)));bad(()->snapshot.append(snapshot.last()));
  bad(()->event(c,7,0,0));bad(()->event(v,8,1,2));bad(()->event(w,8,-1,2));bad(()->event(c,8,1,-2));
  bad(()->event(c,0,1,0));bad(()->event(c,253402300800000L,1,0));
  bad(()->new CashValueFund(CashValueFund.id(),"",Arrays.asList(event(c,1,1,1))));
  bad(()->new CashValueFund(CashValueFund.id(),"a",Arrays.asList(event(v,1,0,1))));
  check(CashValueFund.parseRial("۱۲۳۴۵۶۷۸۹۰")==1234567890L);
  check(CashValueFund.parseRial("١٢٣٤٥٦٧٨٩٠")==1234567890L);
  check(CashValueFund.parseRial("9223372036854775807")==Long.MAX_VALUE);
  for(String invalid:Arrays.asList(""," ","-100","+100","1.5","۱٫۵","1,000","۱٬۰۰۰","1 2","1e3","9223372036854775808","۱۲abc","100\n"))bad(()->CashValueFund.parseRial(invalid));
  CashValueFund huge=new CashValueFund(CashValueFund.id(),"big",Arrays.asList(event(c,1,Long.MAX_VALUE,Long.MAX_VALUE),event(c,2,Long.MAX_VALUE,Long.MAX_VALUE),event(w,3,Long.MAX_VALUE,Long.MAX_VALUE),event(d,3,Long.MAX_VALUE,Long.MAX_VALUE)));
  check(huge.sum(c).equals(BigInteger.valueOf(Long.MAX_VALUE).multiply(BigInteger.TWO)));
  check(huge.profit().equals(BigInteger.valueOf(Long.MAX_VALUE)));
  check(huge.events.size()==4);try{huge.events.clear();throw new AssertionError();}catch(UnsupportedOperationException expected){passed++;}
  System.out.println("Fund model regression: "+passed+" checks passed; exact rial, immutable history, strict input, chronological boundaries");
 }
}
