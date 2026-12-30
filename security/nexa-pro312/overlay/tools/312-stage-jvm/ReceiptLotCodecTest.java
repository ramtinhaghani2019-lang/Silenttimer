package com.example.silenttimer;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.math.BigInteger;
final class ReceiptLotCodecTest {
 static int pass;
 static void check(boolean b,String n){if(!b)throw new AssertionError(n);pass++;}
 static void eq(Object a,Object b,String n){check(a.equals(b),n+" actual="+a+" expected="+b);}
 static void fail(Runnable r,String n){try{r.run();}catch(IllegalArgumentException ex){pass++;return;}throw new AssertionError(n);}
 static ReceiptLotMath.Purchase p(String id,String qty){return new ReceiptLotMath.Purchase(id,qty,"8711","21","2345.12",10,20);}
 static ReceiptLotMath.Sale s(String id,String q,long a,long e){return new ReceiptLotMath.Sale(id,q,"2219","17","2450",a,e);}
 static ReceiptLotCodec.Entry row(ReceiptLotMath.Lot lot){return new ReceiptLotCodec.Entry("گروه مصنوعی 😀","عنوان \"آزمایشی\"","line1\nline2\\end",lot);}
 static String enc(ReceiptLotCodec.Entry... e){return ReceiptLotCodec.encode(Arrays.asList(e));}
 public static void main(String[] args) {
  ReceiptLotMath.Lot before=new ReceiptLotMath.Lot(p("lotsA","3.7"));
  ReceiptLotMath.Lot first=before.sale(s("s1","1.2",30,31));
  ReceiptLotMath.Lot next=first.sale(s("s2","2.5",25,40));
  String raw=enc(row(first)),full=enc(row(next)),base=enc(row(before));
  List<ReceiptLotCodec.Entry> decoded=ReceiptLotCodec.decode(raw);
  eq(decoded.size(),1,"one lot");
  eq(decoded.get(0).group,"گروه مصنوعی 😀","unicode");
  eq(decoded.get(0).label,"عنوان \"آزمایشی\"","quote");
  eq(decoded.get(0).note,"line1\nline2\\end","note");
  eq(decoded.get(0).lot.purchase.gross,new BigInteger("8732"),"gross exact");
  eq(decoded.get(0).lot.realized,first.realized,"replayed exact profit");
  eq(decoded.get(0).lot.openCost(),first.openCost(),"replayed exact cost");
  eq(ReceiptLotCodec.encode(decoded),raw,"byte roundtrip");
  eq(ReceiptLotCodec.encode(Collections.emptyList()),ReceiptLotCodec.EMPTY,"empty exact");
  eq(ReceiptLotCodec.restore(raw,false,null),raw,"legacy absent preserves exact");
  eq(ReceiptLotCodec.restore(null,false,null),ReceiptLotCodec.EMPTY,"empty destination legacy absent");
  eq(ReceiptLotCodec.restore(ReceiptLotCodec.EMPTY,true,base),base,"explicit new receipt");
  eq(ReceiptLotCodec.restore(base,true,raw),raw,"append");
  eq(ReceiptLotCodec.restore(raw,true,full),full,"append backdated actual");
  String appendedLot=enc(row(first),row(new ReceiptLotMath.Lot(p("lotsB","0.1"))));
  eq(ReceiptLotCodec.preserve(raw,appendedLot),appendedLot,"new lot");
  fail(()->ReceiptLotCodec.restore(raw,true,null),"present null");
  fail(()->ReceiptLotCodec.restore(raw,true,ReceiptLotCodec.EMPTY),"explicit empty cannot erase history");
  fail(()->ReceiptLotCodec.preserve(raw,base),"missing event prefix");
  fail(()->ReceiptLotCodec.preserve(raw,raw.replace("8711","8712")),"different principal");
  fail(()->ReceiptLotCodec.preserve(raw,raw.replace("2219","2220")),"different gross sale");
  fail(()->ReceiptLotCodec.preserve(raw,raw.replace("line1","lineX")),"changed provenance note");
  fail(()->ReceiptLotCodec.validate(raw.replace("\"v\":1","\"v\":2")),"unknown version");
  fail(()->ReceiptLotCodec.validate(raw.replace("\"v\":1","\"v\":1,\"v\":1")),"duplicate field");
  fail(()->ReceiptLotCodec.validate(raw.replace("\"principalRial\":\"8711\"","\"principalRial\":8711")),"numeric not exact string");
  fail(()->ReceiptLotCodec.validate(raw.replace("\"principalRial\":\"8711\"","\"principalRial\":\"08711\"")),"leading zero");
  fail(()->ReceiptLotCodec.validate(raw.replace("\"qty\":\"3.7\"","\"qty\":\"3.70\"")),"noncanonical qty");
  fail(()->ReceiptLotCodec.validate(raw.replace("\"qty\":\"1.2\"","\"qty\":\"4\"")),"oversell replay");
  fail(()->ReceiptLotCodec.validate(raw.replace("\"actual\":\"30\"","\"actual\":\"9\"")),"sale before buy");
  fail(()->ReceiptLotCodec.validate(raw+"x"),"trailing");
  fail(()->ReceiptLotCodec.validate(" "+raw),"noncanonical whitespace");
  fail(()->ReceiptLotCodec.validate(raw.replace("\"sales\":[","\"extra\":\"x\",\"sales\":[")),"unknown field");
  fail(()->ReceiptLotCodec.validate(raw.replace("\\ud83d\\ude00","\\ud83d")),"lone surrogate");
  fail(()->enc(row(first),row(first)),"duplicate purchase across lots");
  fail(()->enc(row(first),row(new ReceiptLotMath.Lot(p("s1","0.1")))),"purchase sale cross duplicate");
  fail(()->enc(row(first),row(new ReceiptLotMath.Lot(p("p2","3.7")).sale(s("s1","1",25,40)))),"sale duplicate across lots");
  fail(()->ReceiptLotCodec.validate(new String(new char[ReceiptLotCodec.MAX_CHARS+1])),"size cap");
  check(ReceiptLotCodec.decode(full).get(0).lot.openCost().signum()==0,"closed exact");
  ReceiptLotCodec.knownKeys(Arrays.asList("assets",ReceiptLotCodec.KEY,"other"));pass++;
  fail(()->ReceiptLotCodec.knownKeys(Arrays.asList("assets","receipt_unit_lots_v2")),"unknown current version must not be erased");
  fail(()->ReceiptLotCodec.knownKeys(Arrays.asList("receipt_unit_lots_v1","receipt_unit_lots_v99")),"unknown parallel key");
  System.out.println("PASS "+pass+" canonical codec and append-only restore assertions; synthetic Java only");
 }
}
