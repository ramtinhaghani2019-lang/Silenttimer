package com.example.silenttimer;

import java.math.BigInteger;
import java.util.*;

/** An independent, manually valued holding. All event amounts are integral rial. */
final class CashValueFund {
    enum Kind { CONTRIBUTION, WITHDRAWAL, DISTRIBUTION, VALUATION }
    final String id,name;
    final List<Event> events;
    static String id(){return UUID.randomUUID().toString();}
    static void checkId(String id){
        if(id==null||!id.matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"))throw new IllegalArgumentException("id");
    }
    static final class Event {
        final String id;
        final Kind kind;
        final long time,amountRial,valueRial;
        Event(String id,Kind kind,long time,long amount,long value){
            checkId(id);
            if(kind==null||time<=0||time>253402300799999L||amount<0||value<0||(kind==Kind.VALUATION?amount!=0:amount==0))throw new IllegalArgumentException("event");
            this.id=id;this.kind=kind;this.time=time;this.amountRial=amount;this.valueRial=value;
        }
    }
    CashValueFund(String id,String name,List<Event> events){
        checkId(id);
        if(name==null||name.trim().isEmpty()||name.length()>160||name.matches("(?s).*\\p{Cc}.*")||events==null||events.isEmpty()||events.size()>10000)throw new IllegalArgumentException("fund");
        if(events.get(0).kind!=Kind.CONTRIBUTION)throw new IllegalArgumentException("opening contribution");
        long last=0;
        Set<String> ids=new HashSet<>();
        for(Event event:events){
            if(event==null||event.time<last||!ids.add(event.id))throw new IllegalArgumentException("chronology");
            last=event.time;
        }
        this.id=id;this.name=name;this.events=Collections.unmodifiableList(new ArrayList<>(events));
    }
    CashValueFund append(Event e){
        List<Event> next=new ArrayList<>(events);next.add(e);return new CashValueFund(id,name,next);
    }
    Event last(){return events.get(events.size()-1);}
    BigInteger sum(Kind kind){
        BigInteger sum=BigInteger.ZERO;
        for(Event event:events)if(event.kind==kind)sum=sum.add(BigInteger.valueOf(event.amountRial));
        return sum;
    }
    BigInteger value(){return BigInteger.valueOf(last().valueRial);}
    BigInteger profit(){return value().add(sum(Kind.WITHDRAWAL)).add(sum(Kind.DISTRIBUTION)).subtract(sum(Kind.CONTRIBUTION));}
    static long parseRial(String raw){
        if(raw==null||raw.length()<1||raw.length()>19)throw new IllegalArgumentException("rial");
        StringBuilder ascii=new StringBuilder();
        for(char c:raw.toCharArray()){
            if(c>='۰'&&c<='۹')c=(char)('0'+c-'۰');
            if(c>='٠'&&c<='٩')c=(char)('0'+c-'٠');
            if(c<'0'||c>'9')throw new IllegalArgumentException("rial");
            ascii.append(c);
        }
        return Long.parseLong(ascii.toString());
    }
}
