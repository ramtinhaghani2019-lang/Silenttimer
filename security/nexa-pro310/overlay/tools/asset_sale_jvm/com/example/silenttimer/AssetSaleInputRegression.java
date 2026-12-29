package com.example.silenttimer;
import java.util.*;
public class AssetSaleInputRegression {
 static int passed;
 static void check(boolean ok){if(!ok)throw new AssertionError("check "+passed);passed++;}
 static void bad(Runnable r){try{r.run();throw new AssertionError("accepted invalid");}catch(IllegalArgumentException expected){passed++;}}
 static NexaStore.AssetEntry lot(){NexaStore.AssetEntry x=new NexaStore.AssetEntry();x.amount=8;x.buyUnitPrice=100;x.currentUnitPrice=200;x.fee=8;x.buyDate=100;x.lastSaleDate=0;return x;}
 public static void main(String[] args){
  check(AssetSaleInput.parse("۱٫۵")==1.5d);check(AssetSaleInput.parse("٠.٢٥")==.25d);
  check(AssetSaleInput.storedPrice("۱۲۳٫۴۵")==12.345d);
  check(AssetSaleInput.exactRial(12.345).equals("123.45"));
  for(String s:Arrays.asList("","-100","+100","1e3","1,000","۱٬۰۰۰","NaN","Infinity","0","1.2.3","1 2","0.12345678901234567890123","١abc"," 2","1."))bad(()->AssetSaleInput.parse(s));
  NexaStore.AssetEntry x=lot();
  AssetSaleInput.Result a=AssetSaleInput.sell(x,2,150,300,600);
  check(a.gross==300);check(a.profit==98);check(a.feeShare==2);check(x.amount==6);check(x.fee==6);check(x.lastSaleDate==300);
  AssetSaleInput.Result b=AssetSaleInput.sell(x,1,180,200,700);
  check(b.gross==180);check(b.profit==79);check(x.amount==5);check(x.lastSaleDate==300);
  check(x.soldAmount==3);check(x.saleProceeds==480);check(x.realizedProfit==177);
  bad(()->AssetSaleInput.sell(x,6,180,400,700));bad(()->AssetSaleInput.sell(x,1,180,99,700));bad(()->AssetSaleInput.sell(x,1,180,701,700));
  check(x.amount==5);check(x.soldAmount==3);
  AssetSaleInput.sell(x,5,200,500,700);check(x.amount==0);check(x.fee==0);check(x.lastSaleDate==500);check(x.soldAmount==8);
  NexaStore.AssetEntry tiny=lot();tiny.amount=1e20;bad(()->AssetSaleInput.sell(tiny,1,1,200,300));check(tiny.amount==1e20);
  System.out.println("Unit sale regression: "+passed+" checks passed");
 }
}
