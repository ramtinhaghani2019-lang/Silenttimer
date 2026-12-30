package com.example.silenttimer;
import java.math.BigInteger;
import java.util.*;
/** Actual manually measured market value of a specific remaining quantity. Never a quote. */
final class ReceiptLotMark {
    final String id;
    final BigInteger value,quantity;
    final int afterSales;
    final long actual,entered;
    ReceiptLotMark(String id,String value,String quantity,int afterSales,long actual,long entered){
        this.id=ReceiptLotMath.id(id);this.value=ReceiptLotMath.rials(value,false);this.quantity=ReceiptLotMath.units(quantity);
        if(afterSales<0||afterSales>ReceiptLotCodec.MAX_EVENTS)throw ReceiptLotCodec.invalid();
        this.afterSales=afterSales;ReceiptLotMath.date(actual,entered);this.actual=actual;this.entered=entered;
    }
    static void validate(ReceiptLotMath.Lot lot,List<ReceiptLotMark> history){
        if(history==null||history.size()>ReceiptLotCodec.MAX_EVENTS)throw ReceiptLotCodec.invalid();
        ReceiptLotMark prior=null;
        for(ReceiptLotMark m:history){
            if(m==null||m.afterSales>lot.events.size())throw ReceiptLotCodec.invalid();
            BigInteger expected=m.afterSales==0?lot.purchase.quantity:lot.events.get(m.afterSales-1).remaining;
            if(expected.signum()<=0||!expected.equals(m.quantity))throw ReceiptLotCodec.invalid();
            long min=lot.purchase.actual,entryMin=lot.purchase.entered;
            for(int i=0;i<m.afterSales;i++){
                ReceiptLotMath.Sale s=lot.events.get(i).sale;
                min=Math.max(min,s.actual);entryMin=Math.max(entryMin,s.entered);
            }
            if(m.actual<min||m.entered<entryMin)throw ReceiptLotCodec.invalid();
            // The mark was recorded before the next sale was recorded, irrespective of its historical date.
            if(m.afterSales<lot.events.size()&&m.entered>lot.events.get(m.afterSales).sale.entered)throw ReceiptLotCodec.invalid();
            if(prior!=null&&(m.afterSales<prior.afterSales||m.entered<prior.entered||
                    (m.afterSales==prior.afterSales&&m.actual<prior.actual)))throw ReceiptLotCodec.invalid();
            prior=m;
        }
    }
    static ReceiptLotMark current(ReceiptLotCodec.Entry e){
        if(e.marks.isEmpty()||e.lot.remaining.signum()==0)return null;
        ReceiptLotMark last=e.marks.get(e.marks.size()-1);
        return last.afterSales==e.lot.events.size()&&last.quantity.equals(e.lot.remaining)?last:null;
    }
    /** null means unknown (including an outdated mark after a sale); zero is a genuine measured zero or closed lot. */
    static BigInteger currentValue(ReceiptLotCodec.Entry e){
        if(e.lot.remaining.signum()==0)return BigInteger.ZERO;
        ReceiptLotMark mark=current(e);return mark==null?null:mark.value;
    }
    static BigInteger currentProfit(ReceiptLotCodec.Entry e){
        BigInteger value=currentValue(e);return value==null?null:e.lot.realized.add(value).subtract(e.lot.openCost());
    }
}
