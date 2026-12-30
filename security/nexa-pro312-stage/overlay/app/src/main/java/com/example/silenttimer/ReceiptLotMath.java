package com.example.silenttimer;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Local proof: exact receipt facts, immutable purchase/sale events. No Android/database coupling. */
final class ReceiptLotMath {
    private static final BigInteger MAX_AMOUNT=BigInteger.valueOf(Long.MAX_VALUE);
    private static final BigInteger MAX_QTY=new BigInteger("100000000000000000000000000");
    private static final BigInteger ZERO=BigInteger.ZERO;
    private static final int QTY_SCALE=8;
    private static final long MAX_DATE=253402300799999L;
    static String asciiDigits(String s) {
        if(s==null||s.length()==0||s.length()>64) throw new IllegalArgumentException("number length");
        StringBuilder b=new StringBuilder();
        for(char c:s.toCharArray()) {
            if(c>='۰'&&c<='۹')c=(char)('0'+c-'۰');
            else if(c>='٠'&&c<='٩')c=(char)('0'+c-'٠');
            else if(c=='٫')c='.';
            b.append(c);
        }
        return b.toString();
    }
    static BigInteger rials(String raw,boolean positive) {
        String s=asciiDigits(raw);
        if(!s.matches("[0-9]+"))throw new IllegalArgumentException("integer rial");
        BigInteger n=new BigInteger(s);
        if(n.compareTo(MAX_AMOUNT)>0||(positive&&n.signum()==0))throw new IllegalArgumentException("rial range");
        return n;
    }
    static BigInteger units(String raw) {
        String s=asciiDigits(raw);
        if(!s.matches("[0-9]+(?:\\.[0-9]{1,8})?"))throw new IllegalArgumentException("quantity syntax");
        BigInteger n=new BigDecimal(s).movePointRight(QTY_SCALE).toBigIntegerExact();
        if(n.signum()<=0||n.compareTo(MAX_QTY)>0)throw new IllegalArgumentException("quantity range");
        return n;
    }
    static String quantityText(BigInteger scaled){return new BigDecimal(scaled,QTY_SCALE).stripTrailingZeros().toPlainString();}
    static String nominal(String raw) {
        if(raw==null||raw.isEmpty())return "";
        String s=asciiDigits(raw);
        if(!s.matches("[0-9]+(?:\\.[0-9]{1,12})?"))throw new IllegalArgumentException("rate syntax");
        BigDecimal v=new BigDecimal(s);
        if(v.signum()<=0||v.compareTo(new BigDecimal(MAX_AMOUNT))>0)throw new IllegalArgumentException("rate range");
        return v.stripTrailingZeros().toPlainString();
    }
    static BigInteger boundedSum(BigInteger a,BigInteger b) {
        BigInteger n=a.add(b);if(n.compareTo(MAX_AMOUNT)>0)throw new IllegalArgumentException("gross overflow");return n;
    }
    static String id(String raw) {
        if(raw==null||!raw.matches("[A-Za-z0-9_-]{1,100}"))throw new IllegalArgumentException("id");return raw;
    }
    static void date(long actual,long entered){
        if(actual<=0||actual>entered||entered>MAX_DATE)throw new IllegalArgumentException("date");
    }
    static final class Purchase {
        final String id,nominalRate;
        final BigInteger quantity,principal,fee,gross;
        final long actual,entered;
        Purchase(String id,String qty,String base,String fee,String rate,long actual,long entered) {
            this.id=id(id);quantity=units(qty);principal=rials(base,true);this.fee=rials(fee,false);
            gross=boundedSum(principal,this.fee);nominalRate=nominal(rate);date(actual,entered);this.actual=actual;this.entered=entered;
        }
        static Purchase gross(String id,String qty,String gross,String fee,String rate,long actual,long entered) {
            BigInteger total=rials(gross,true),f=rials(fee,false),p=total.subtract(f);
            if(p.signum()<=0)throw new IllegalArgumentException("fee >= gross");
            return new Purchase(id,qty,p.toString(),f.toString(),rate,actual,entered);
        }
        BigDecimal derivedRate(){return new BigDecimal(principal).divide(new BigDecimal(quantity,QTY_SCALE),12,RoundingMode.HALF_UP);}
    }
    static final class Sale {
        final String id,nominalRate; final BigInteger quantity,gross,fee,net; final long actual,entered;
        Sale(String id,String qty,String gross,String fee,String rate,long actual,long entered){
            this.id=id(id);quantity=units(qty);this.gross=rials(gross,true);this.fee=rials(fee,false);
            net=this.gross.subtract(this.fee);if(net.signum()<0)throw new IllegalArgumentException("fee > gross");
            nominalRate=nominal(rate);date(actual,entered);this.actual=actual;this.entered=entered;
        }
    }
    static BigInteger cumulative(BigInteger total,BigInteger sold,BigInteger original) {
        if(sold.signum()<0||sold.compareTo(original)>0||original.signum()<=0||total.signum()<0)throw new IllegalArgumentException("allocation range");
        BigInteger[] qr=total.multiply(sold).divideAndRemainder(original);
        return qr[1].shiftLeft(1).compareTo(original)>=0?qr[0].add(BigInteger.ONE):qr[0];
    }
    static final class Applied {
        final Sale sale;final BigInteger principal,fee,profit,remaining;
        Applied(Sale sale,BigInteger p,BigInteger f,BigInteger remaining){
            this.sale=sale;principal=p;fee=f;profit=sale.net.subtract(p).subtract(f);this.remaining=remaining;
        }
    }
    static final class Lot {
        final Purchase purchase;final List<Applied> events;final BigInteger sold,remaining,remainingPrincipal,remainingFee,netProceeds,realized;
        Lot(Purchase p){this(p,Collections.emptyList(),ZERO,ZERO,ZERO);}
        private Lot(Purchase p,List<Applied> e,BigInteger sold,BigInteger net,BigInteger realized){
            purchase=p;events=Collections.unmodifiableList(new ArrayList<>(e));this.sold=sold;remaining=p.quantity.subtract(sold);
            remainingPrincipal=p.principal.subtract(cumulative(p.principal,sold,p.quantity));
            remainingFee=p.fee.subtract(cumulative(p.fee,sold,p.quantity));netProceeds=net;this.realized=realized;
        }
        BigInteger openCost(){return remainingPrincipal.add(remainingFee);}
        BigInteger unrealized(String actualMarkRial){
            BigInteger m=rials(actualMarkRial,false);
            if(remaining.signum()==0&&m.signum()!=0)throw new IllegalArgumentException("closed lot");
            return m.subtract(openCost());
        }
        BigInteger totalProfit(String actualMarkRial){return realized.add(unrealized(actualMarkRial));}
        Lot sale(Sale s){
            if(s.actual<purchase.actual||s.entered<purchase.entered||(!events.isEmpty()&&s.entered<events.get(events.size()-1).sale.entered))
                throw new IllegalArgumentException("entry/date order");
            if(s.id.equals(purchase.id))throw new IllegalArgumentException("duplicate id");
            for(Applied e:events)if(e.sale.id.equals(s.id))throw new IllegalArgumentException("duplicate id");
            BigInteger next=sold.add(s.quantity);
            if(next.compareTo(purchase.quantity)>0)throw new IllegalArgumentException("oversell");
            BigInteger p=cumulative(purchase.principal,next,purchase.quantity).subtract(cumulative(purchase.principal,sold,purchase.quantity));
            BigInteger f=cumulative(purchase.fee,next,purchase.quantity).subtract(cumulative(purchase.fee,sold,purchase.quantity));
            Applied a=new Applied(s,p,f,purchase.quantity.subtract(next));
            List<Applied> copy=new ArrayList<>(events);copy.add(a);
            return new Lot(purchase,copy,next,netProceeds.add(s.net),realized.add(a.profit));
        }
    }
}
