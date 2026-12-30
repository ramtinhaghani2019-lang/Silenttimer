package com.example.silenttimer;
import java.math.BigInteger;
import java.util.*;
/** Reviewed immutable mutations; no writes, no legacy asset conversion. */
final class ReceiptLotDraft {
    final String before,replacement;
    final ReceiptLotCodec.Entry result;
    final ReceiptLotMath.Applied sale;
    final ReceiptLotMark mark;
    private ReceiptLotDraft(String before,List<ReceiptLotCodec.Entry> next,ReceiptLotCodec.Entry result,ReceiptLotMath.Applied sale){this(before,next,result,sale,null);}
    private ReceiptLotDraft(String before,List<ReceiptLotCodec.Entry> next,ReceiptLotCodec.Entry result,ReceiptLotMath.Applied sale,ReceiptLotMark mark){
        this.before=before;this.replacement=ReceiptLotCodec.preserve(before,ReceiptLotCodec.encode(next));this.result=result;this.sale=sale;this.mark=mark;
    }
    static List<ReceiptLotCodec.Entry> read(String raw){return ReceiptLotCodec.decode(raw==null?ReceiptLotCodec.EMPTY:raw);}
    static ReceiptLotDraft buy(String raw,String id,String group,String label,String note,String qty,String amount,String fee,String rate,boolean total,long actual,long entered){
        List<ReceiptLotCodec.Entry> next=new ArrayList<>(read(raw));
        ReceiptLotMath.Purchase p=total?ReceiptLotMath.Purchase.gross(id,qty,amount,fee,rate,actual,entered):new ReceiptLotMath.Purchase(id,qty,amount,fee,rate,actual,entered);
        ReceiptLotCodec.Entry e=new ReceiptLotCodec.Entry(group,label,note,new ReceiptLotMath.Lot(p));next.add(e);
        return new ReceiptLotDraft(raw,next,e,null);
    }
    static ReceiptLotDraft sell(String raw,String purchaseId,String id,String qty,String amount,String fee,String rate,boolean net,long actual,long entered){
        List<ReceiptLotCodec.Entry> next=new ArrayList<>(read(raw));
        for(int i=0;i<next.size();i++){
            ReceiptLotCodec.Entry e=next.get(i);if(!e.lot.purchase.id.equals(purchaseId))continue;
            String gross=net?ReceiptLotMath.boundedSum(ReceiptLotMath.rials(amount,false),ReceiptLotMath.rials(fee,false)).toString():amount;
            ReceiptLotMath.Lot updated=e.lot.sale(new ReceiptLotMath.Sale(id,qty,gross,fee,rate,actual,entered));
            ReceiptLotCodec.Entry r=new ReceiptLotCodec.Entry(e.group,e.label,e.note,updated,e.marks);next.set(i,r);
            return new ReceiptLotDraft(raw,next,r,updated.events.get(updated.events.size()-1));
        }
        throw new IllegalArgumentException("purchase missing");
    }
    static ReceiptLotDraft mark(String raw,String purchaseId,String id,String value,long actual,long entered){
        List<ReceiptLotCodec.Entry> next=new ArrayList<>(read(raw));
        for(int i=0;i<next.size();i++){
            ReceiptLotCodec.Entry e=next.get(i);if(!e.lot.purchase.id.equals(purchaseId))continue;
            ReceiptLotMark m=new ReceiptLotMark(id,value,ReceiptLotMath.quantityText(e.lot.remaining),e.lot.events.size(),actual,entered);
            List<ReceiptLotMark> marks=new ArrayList<>(e.marks);marks.add(m);
            ReceiptLotCodec.Entry r=new ReceiptLotCodec.Entry(e.group,e.label,e.note,e.lot,marks);next.set(i,r);
            return new ReceiptLotDraft(raw,next,r,null,m);
        }
        throw new IllegalArgumentException("purchase missing");
    }
    static final class Summary {
        BigInteger units=BigInteger.ZERO,cost=BigInteger.ZERO,realized=BigInteger.ZERO,invested=BigInteger.ZERO;
        int lots,unknown;
        BigInteger known=BigInteger.ZERO;
        long oldest=Long.MAX_VALUE,newest=0;
        BigInteger value(){return unknown==0?known:null;}
        BigInteger profit(){return unknown==0?realized.add(known).subtract(cost):null;}
        void add(ReceiptLotCodec.Entry e){lots++;units=units.add(e.lot.remaining);cost=cost.add(e.lot.openCost());realized=realized.add(e.lot.realized);invested=invested.add(e.lot.purchase.gross);
            BigInteger v=ReceiptLotMark.currentValue(e);if(v==null)unknown++;else known=known.add(v);
            ReceiptLotMark m=ReceiptLotMark.current(e);if(m!=null){oldest=Math.min(oldest,m.actual);newest=Math.max(newest,m.actual);}
        }
    }
    static Summary portfolio(List<ReceiptLotCodec.Entry> rows){Summary sum=new Summary();for(ReceiptLotCodec.Entry e:rows)sum.add(e);return sum;}
    static Map<String,Summary> groups(List<ReceiptLotCodec.Entry> rows){
        Map<String,Summary> groups=new LinkedHashMap<>();
        for(ReceiptLotCodec.Entry x:rows)groups.computeIfAbsent(x.group,k->new Summary()).add(x);
        return groups;
    }
}
