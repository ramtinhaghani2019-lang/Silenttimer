package com.example.silenttimer;
import java.math.BigInteger;
import java.util.*;
final class ReceiptLotMarkTest {
 static int n;
 static void same(Object a,Object b){n++;if(!Objects.equals(a,b))throw new AssertionError(a+" != "+b);}
 static void bad(Runnable r){n++;try{r.run();}catch(IllegalArgumentException ex){return;}throw new AssertionError("accepted invalid");}
 static ReceiptLotCodec.Entry only(String raw){return ReceiptLotDraft.read(raw).get(0);}
 static BigInteger b(String s){return new BigInteger(s);}
 public static void main(String[] args){
  long t=1730000000000L;
  ReceiptLotDraft buy=ReceiptLotDraft.buy(null,"A","x","","","13.125","450003","101","",false,t,t+1);
  same(ReceiptLotMark.currentValue(buy.result),null);same(ReceiptLotMark.currentProfit(buy.result),null);
  ReceiptLotDraft mark=ReceiptLotDraft.mark(buy.replacement,"A","M1","500000",t+2,t+3);
  same(mark.mark.quantity,b("1312500000"));same(mark.mark.afterSales,0);same(ReceiptLotMark.currentValue(mark.result),b("500000"));same(ReceiptLotMark.currentProfit(mark.result),b("49896"));
  same(ReceiptLotCodec.encode(ReceiptLotDraft.read(mark.replacement)),mark.replacement);same(ReceiptLotCodec.preserve(buy.replacement,mark.replacement),mark.replacement);
  ReceiptLotDraft sale=ReceiptLotDraft.sell(mark.replacement,"A","S1","3.125","130001","8","",false,t+2,t+4);
  same(sale.result.marks.size(),1);same(ReceiptLotMark.currentValue(sale.result),null);same(ReceiptLotMark.currentProfit(sale.result),null);
  same(ReceiptLotCodec.preserve(mark.replacement,sale.replacement),sale.replacement);
  ReceiptLotDraft mark2=ReceiptLotDraft.mark(sale.replacement,"A","M2","400000",t+5,t+6);
  same(mark2.mark.afterSales,1);same(mark2.mark.quantity,b("1000000000"));same(ReceiptLotMark.currentValue(mark2.result),b("400000"));
  same(ReceiptLotMark.currentProfit(mark2.result),b("79889"));
  ReceiptLotDraft mark0=ReceiptLotDraft.mark(mark2.replacement,"A","M3","0",t+5,t+7);
  same(ReceiptLotMark.currentValue(mark0.result),BigInteger.ZERO);same(ReceiptLotMark.currentProfit(mark0.result),b("-320111"));
  ReceiptLotDraft buy2=ReceiptLotDraft.buy(mark2.replacement,"B","x","","","2","25","1","",false,t+6,t+7);
  ReceiptLotDraft.Summary s=ReceiptLotDraft.portfolio(ReceiptLotDraft.read(buy2.replacement));
  same(s.unknown,1);same(s.known,b("400000"));same(s.value(),null);same(s.profit(),null);
  ReceiptLotDraft markB=ReceiptLotDraft.mark(buy2.replacement,"B","M4","0",t+8,t+9);
  s=ReceiptLotDraft.portfolio(ReceiptLotDraft.read(markB.replacement));same(s.unknown,0);same(s.value(),b("400000"));same(s.profit(),b("79863"));same(s.oldest,t+5);same(s.newest,t+8);
  ReceiptLotDraft close=ReceiptLotDraft.sell(markB.replacement,"A","S2","10","420000","10","",false,t+8,t+10);
  same(ReceiptLotMark.current(only(close.replacement)),null);same(ReceiptLotMark.currentValue(only(close.replacement)),BigInteger.ZERO);
  same(ReceiptLotMark.currentProfit(only(close.replacement)),b("99879"));
  bad(()->ReceiptLotDraft.mark(close.replacement,"A","M5","0",t+11,t+12));
  bad(()->ReceiptLotDraft.mark(mark2.replacement,"A","M5","1",t+4,t+7));
  bad(()->ReceiptLotDraft.mark(sale.replacement,"A","M5","1",t+1,t+5));
  bad(()->ReceiptLotDraft.mark(mark2.replacement,"A","S1","1",t+6,t+7));
  bad(()->ReceiptLotDraft.mark(mark2.replacement,"A","M2","1",t+6,t+7));
  bad(()->ReceiptLotDraft.mark(mark2.replacement,"A","M5","-1",t+6,t+7));
  bad(()->ReceiptLotDraft.mark(mark2.replacement,"A","M5","1",t+8,t+7));
  bad(()->ReceiptLotCodec.preserve(mark2.replacement,sale.replacement));
  bad(()->ReceiptLotCodec.preserve(mark2.replacement,mark2.replacement.replace("\"valueRial\":\"500000\"","\"valueRial\":\"500001\"")));
  bad(()->ReceiptLotCodec.validate(mark2.replacement.replace("\"afterSales\":\"1\"","\"afterSales\":\"0\"")));
  bad(()->ReceiptLotCodec.validate(mark2.replacement.replace("\"afterSales\":\"1\"","\"afterSales\":\"2\"")));
  bad(()->ReceiptLotCodec.validate(mark2.replacement.replace("\"valueRial\":\"400000\"","\"valueRial\":400000")));
  bad(()->ReceiptLotCodec.validate(mark2.replacement.replace("\"qty\":\"10\"","\"qty\":\"11\"")));
  bad(()->ReceiptLotCodec.validate(mark2.replacement.replace("\"marks\":[","\"extra\":\"x\",\"marks\":[")));
  same(ReceiptLotCodec.restore(mark2.replacement,false,null),mark2.replacement);
  bad(()->ReceiptLotCodec.restore(mark2.replacement,true,ReceiptLotCodec.EMPTY));
  System.out.println("PASS "+n+" exact mark, stale basis, aggregates and backup assertions; synthetic Java only");
 }
}
