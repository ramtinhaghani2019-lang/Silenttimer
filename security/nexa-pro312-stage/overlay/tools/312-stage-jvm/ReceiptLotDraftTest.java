package com.example.silenttimer;
import java.math.BigInteger;
import java.util.*;
public final class ReceiptLotDraftTest {
    static int n;
    static void same(Object a,Object b){n++;if(!Objects.equals(a,b))throw new AssertionError(a+" != "+b);}
    static void bad(Runnable r){n++;try{r.run();}catch(IllegalArgumentException ex){return;}throw new AssertionError("accepted invalid");}
    static void check(ReceiptLotDraft d,String p,String f,String g){same(d.result.lot.purchase.principal.toString(),p);same(d.result.lot.purchase.fee.toString(),f);same(d.result.lot.purchase.gross.toString(),g);}
    public static void main(String[] args){
        long t=1730000000000L;
        ReceiptLotDraft a=ReceiptLotDraft.buy(null,"A","گروه نمونه","نمونه اول","","12.31234567","1234567","120","100000.123456789012",false,t,t+1);
        check(a,"1234567","120","1234687");same(a.before,null);same(a.result.lot.purchase.nominalRate,"100000.123456789012");
        ReceiptLotDraft b=ReceiptLotDraft.buy(a.replacement,"B","گروه نمونه","نمونه دوم","","۳٫۱۲۵","۲۰۰۰۷۷","۷۷","",true,t,t+2);
        check(b,"200000","77","200077");same(b.before,a.replacement);same(ReceiptLotDraft.read(b.replacement).size(),2);
        ReceiptLotDraft c=ReceiptLotDraft.buy(b.replacement,"C","گروه دیگر","","","8","900","1","",false,t,t+3);
        Map<String,ReceiptLotDraft.Summary> groups=ReceiptLotDraft.groups(ReceiptLotDraft.read(c.replacement));
        same(groups.size(),2);same(groups.get("گروه نمونه").lots,2);same(ReceiptLotMath.quantityText(groups.get("گروه نمونه").units),"15.43734567");same(groups.get("گروه نمونه").cost.toString(),"1434764");
        ReceiptLotDraft d=ReceiptLotDraft.sell(c.replacement,"B","S1","1.125","85001","1","",false,t+10,t+11);
        same(d.sale.sale.net.toString(),"85000");same(d.sale.sale.gross.toString(),"85001");same(ReceiptLotMath.quantityText(d.sale.remaining),"2");same(d.sale.principal.toString(),"72000");same(d.sale.fee.toString(),"28");
        ReceiptLotDraft e=ReceiptLotDraft.sell(d.replacement,"B","S2","2","160000","125","",true,t+9,t+12);
        same(e.sale.sale.gross.toString(),"160125");same(e.sale.sale.net.toString(),"160000");same(e.result.lot.remaining,BigInteger.ZERO);same(e.result.lot.openCost(),BigInteger.ZERO);
        same(e.result.lot.realized.toString(),"44923");same(e.result.lot.netProceeds.toString(),"245000");same(e.result.lot.events.get(0).sale.actual,t+10);same(e.result.lot.events.get(1).sale.actual,t+9);
        groups=ReceiptLotDraft.groups(ReceiptLotDraft.read(e.replacement));same(groups.get("گروه نمونه").cost.toString(),"1234687");same(groups.get("گروه نمونه").realized.toString(),"44923");same(groups.get("گروه دیگر").cost.toString(),"901");
        same(ReceiptLotCodec.preserve(c.replacement,e.replacement),e.replacement);same(ReceiptLotDraft.read(c.replacement).get(1).lot.events.size(),0);
        bad(()->ReceiptLotDraft.sell(e.replacement,"B","S3","0.1","10","0","",false,t+13,t+14));
        bad(()->ReceiptLotDraft.sell(e.replacement,"unknown","S3","0.1","10","0","",false,t+13,t+14));
        bad(()->ReceiptLotDraft.sell(e.replacement,"A","S1","0.1","10","0","",false,t+13,t+14));
        bad(()->ReceiptLotDraft.sell(e.replacement,"A","S3","0.1","9223372036854775807","1","",true,t+13,t+14));
        bad(()->ReceiptLotDraft.buy(e.replacement,"D"," ","","","1","10","0","",false,t,t+1));
        bad(()->ReceiptLotDraft.buy(e.replacement,"D","x","","","1","10","10","",true,t,t+1));
        bad(()->ReceiptLotDraft.buy(e.replacement,"D","x","","","-1","10","0","",false,t,t+1));
        bad(()->ReceiptLotDraft.buy(e.replacement,"D","x","","","1","1,000","0","",false,t,t+1));
        bad(()->ReceiptLotDraft.buy(e.replacement,"D","x","","","1","10","0","",false,t+1,t));
        bad(()->ReceiptLotDraft.sell(e.replacement,"A","S3","1","5","6","",false,t+13,t+14));
        bad(()->ReceiptLotCodec.preserve(e.replacement,c.replacement));
        System.out.println("PASS "+n+" exact reviewed-draft/group assertions; synthetic only.");
    }
}
