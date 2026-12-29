package com.example.silenttimer;

import java.math.BigDecimal;

/** Strict sale-only decimal parsing; historical asset storage is double toman. */
final class AssetSaleInput {
    static double parse(String raw){
        if(raw==null||raw.length()==0||raw.length()>64)throw new IllegalArgumentException("amount");
        StringBuilder s=new StringBuilder();
        for(char c:raw.toCharArray()){
            if(c>='۰'&&c<='۹')c=(char)('0'+c-'۰');
            if(c>='٠'&&c<='٩')c=(char)('0'+c-'٠');
            if(c=='٫')c='.';
            s.append(c);
        }
        if(!s.toString().matches("[0-9]+(?:\\.[0-9]+)?"))throw new IllegalArgumentException("decimal");
        BigDecimal decimal=new BigDecimal(s.toString());
        double number=decimal.doubleValue();
        if(!Double.isFinite(number)||number<=0||BigDecimal.valueOf(number).compareTo(decimal)!=0)
            throw new IllegalArgumentException("unrepresentable");
        return number;
    }
    static double storedPrice(String rial){
        double price=parse(rial);double stored=price/10d;
        if(!Double.isFinite(stored)||stored<=0||BigDecimal.valueOf(stored).multiply(BigDecimal.TEN).compareTo(BigDecimal.valueOf(price))!=0)
            throw new IllegalArgumentException("unrepresentable rial");
        return stored;
    }
    static String text(double value){
        if(!Double.isFinite(value))throw new IllegalArgumentException("finite");
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
    }
    static String exactRial(double stored){return BigDecimal.valueOf(stored).multiply(BigDecimal.TEN).stripTrailingZeros().toPlainString();}
    static final class Result {
        final double gross,profit,feeShare;
        Result(double g,double p,double f){gross=g;profit=p;feeShare=f;}
    }
    /** Reuse the legacy engine for aggregates, but reject no-op precision loss. */
    static Result sell(NexaStore.AssetEntry lot,double qty,double price,long actual,long entered){
        if(lot==null||lot.buyDate<=0||actual<lot.buyDate||actual>entered||entered<=0||entered>253402300799999L||
                !Double.isFinite(lot.soldAmount)||lot.soldAmount<0||!Double.isFinite(lot.saleProceeds)||lot.saleProceeds<0)
            throw new IllegalArgumentException("date/basis");
        if(!Double.isFinite(qty)||qty<=0||qty>lot.amount||!Double.isFinite(price)||price<=0)
            throw new IllegalArgumentException("sale");
        double oldAmount=lot.amount,oldSold=lot.soldAmount,oldProceeds=lot.saleProceeds;
        long last=lot.lastSaleDate;
        double share=lot.fee*(qty/lot.amount),delta=qty*(price-lot.buyUnitPrice)-share,gross=qty*price;
        if(!Double.isFinite(gross)||gross<=0||!(oldAmount-qty<oldAmount)||!(oldSold+qty>oldSold)||!(oldProceeds+gross>oldProceeds))
            throw new IllegalArgumentException("precision");
        if((delta!=0&&lot.realizedProfit+delta==lot.realizedProfit)||(share>0&&lot.fee-share==lot.fee))throw new IllegalArgumentException("precision");
        if(!AssetFinanceEngine.sell(lot,qty,price,actual))throw new IllegalArgumentException("invalid sale");
        lot.lastSaleDate=Math.max(last,actual);
        return new Result(gross,delta,share);
    }
}
