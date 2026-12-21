package com.example.silenttimer;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.regex.*;

/** Parse labelled single-asset purchases. Never join amounts from separate OCR passes. */
final class MarketReceipt {
    private static final String[] TYPES={"طلای ۱۸ عیار","طلای ۲۴ عیار","نقره","دلار","یورو"};
    private static final String[] NAMES={"طلا(?:ی)? *18(?: *عیار)?|18 *K(?: *GOLD)?",
        "طلا(?:ی)? *24(?: *عیار)?|24 *K(?: *GOLD)?","نقره|SILVER","دلار(?: آمریکا)?|USD","یورو|EUR"};
    private static final String[] LABELS={
        "مبلغ(?: کل(?: پرداختی)?| نهایی| پرداختی| پرداخت شده| خرید)?|جمع کل|جمع پرداختی|TOTAL(?: PAID)?",
        "وزن(?: خالص| خرید)?|مقدار(?: خالص| خرید(?: خالص)?| دریافتی| ارز)?|تعداد(?: واحد)?|QUANTITY|WEIGHT",
        "قیمت(?: خرید)? (?:هر گرم|هر واحد|واحد|هر دلار|هر یورو)|نرخ(?: خرید| هر گرم| واحد| هر دلار| هر یورو| ارز)?|UNIT PRICE|RATE",
        "کارمزد(?: نقدی| ریالی| پرداختی| تراکنش)?|FEE"};
    private static final String MONEY="ریال|تومان|تومن|IRR|IRT";
    private static final Pattern VALUE=Pattern.compile("([0-9][0-9.,]*) *(.*)");
    private static boolean contains(String s,String regex){
        return Pattern.compile("(?<![\\p{L}0-9])(?:"+regex+")(?![\\p{L}0-9])").matcher(s).find();
    }
    private static boolean toman(String u){return u.matches("تومان|تومن|IRT");}
    static void parse(String clean,AssetReceiptParser.Result r){
        String s=AssetReceiptParser.ascii(clean).toUpperCase(Locale.ROOT)
            .replace('٬',',').replace('٫','.').replaceAll("[\\u200e\\u200f\\u202a-\\u202e]","")
            .replaceAll("[\\t \\u00a0]+"," ");
        r.isSale|=contains(s,"فروش|SELL|SOLD|SALE");
        if("صندوق نقره کاریزما".equals(r.assetType))return;
        int kind=-1;
        for(int i=0;i<NAMES.length;i++)if(contains(s,NAMES[i])){
            if(kind!=-1){kind=-2;break;}
            kind=i;
        }
        if(kind==-1&&!contains(s,"طلا|طلای|GOLD")&&r.assetType.isEmpty())return;
        r.market=true;
        r.assetType=kind<0?"":TYPES[kind];
        r.amountRial=r.grossQuantity=r.netQuantity=r.cashFeeRial=r.unitPriceRial=r.gramFee="";
        if(kind<0||(kind>=2&&contains(s,"طلا|طلای|GOLD"))||r.isSale||!contains(s,"خرید|BUY|PURCHASE")||
            contains(s,"مالیات|اجرت|تخفیف|ابطال|لغو|ناموفق|برگشت|مثقال|اونس|سکه|TAX|CANCELLED|FAILED")){
            r.manual=true;return;
        }
        String[] v={"","","",""};
        String[] rows=s.split("\\R");
        String currency="";
        for(String row:rows){
            Matcher header=Pattern.compile("واحد پول(?:ی)? *[:：]? *("+MONEY+")").matcher(row.trim());
            if(header.matches()){
                if(!currency.isEmpty()&&toman(currency)!=toman(header.group(1))){r.manual=true;return;}
                currency=header.group(1);
            }
        }
        for(int i=0;i<rows.length;i++){
            String row=rows[i].trim();
            if(row.isEmpty())continue;
            boolean found=false;
            for(int j=0;j<4;j++){
                Matcher label=Pattern.compile("(?:"+LABELS[j]+")(?=[:： (0-9]|$) *(.*)").matcher(row);
                if(!label.matches())continue;
                found=true;
                String rest=label.group(1).replaceFirst("^[:：] *","");
                String unit="";
                Matcher bracket=Pattern.compile("\\(([^()]+)\\) *[:：]? *(.*)").matcher(rest);
                if(bracket.matches()){unit=bracket.group(1).trim();rest=bracket.group(2);}
                if(rest.isEmpty()&&i+1<rows.length)rest=rows[++i].trim();
                Matcher value=VALUE.matcher(rest);
                if(!value.matches()){r.manual=true;return;}
                String suffix=value.group(2).trim();
                if(!suffix.isEmpty()&&!unit.isEmpty()&&!suffix.equals(unit)){r.manual=true;return;}
                if(!suffix.isEmpty())unit=suffix;
                String n=ReceiptReview.number(value.group(1),j);
                if(n==null||n.isEmpty()){r.manual=true;return;}
                BigDecimal number=new BigDecimal(n);
                if(j==1){
                    if((kind>=3&&row.startsWith("وزن"))||
                       (!unit.isEmpty()&&!unit.matches(kind<3?"گرم|G|GR":NAMES[kind]))||
                       number.compareTo(new BigDecimal("1000000000"))>0){r.manual=true;return;}
                }else{
                    if(j==2&&kind>=3&&row.contains("گرم")){r.manual=true;return;}
                    if(unit.isEmpty())unit=currency;
                    if(!unit.matches(MONEY)||(!currency.isEmpty()&&toman(unit)!=toman(currency))||
                        (row.startsWith("کارمزد ریالی")&&toman(unit))){r.manual=true;return;}
                    if(toman(unit))number=number.movePointRight(1);
                    if(number.stripTrailingZeros().scale()>0||number.compareTo(new BigDecimal("100000000000000"))>0){
                        r.manual=true;return;
                    }
                }
                String canonical=number.stripTrailingZeros().toPlainString();
                if(!v[j].isEmpty()&&!v[j].equals(canonical)){r.manual=true;return;}
                v[j]=canonical;
                break;
            }
            if(!found&&contains(row,"کارمزد|FEE")){r.manual=true;return;}
        }
        r.amountRial=v[0];r.grossQuantity=r.netQuantity=v[1];r.unitPriceRial=v[2];r.cashFeeRial=v[3];
    }
    static boolean consistent(AssetReceiptParser.Result r){
        if(r.manual||r.isSale||r.assetType.isEmpty()||!r.netQuantity.equals(r.grossQuantity))return false;
        try{
            BigDecimal paid=new BigDecimal(r.amountRial),price=new BigDecimal(r.unitPriceRial);
            BigDecimal qty=new BigDecimal(r.netQuantity);
            BigDecimal fee=r.cashFeeRial.isEmpty()?BigDecimal.ZERO:new BigDecimal(r.cashFeeRial);
            return paid.signum()>0&&price.signum()>0&&qty.signum()>0&&fee.signum()>=0&&fee.compareTo(paid)<0
                &&qty.multiply(price).add(fee).subtract(paid).abs().compareTo(new BigDecimal("0.5"))<=0;
        }catch(NumberFormatException e){return false;}
    }
    static AssetReceiptParser.Result combine(AssetReceiptParser.Result a,AssetReceiptParser.Result b){
        AssetReceiptParser.Result r=a.market?a:b;
        r.isSale=a.isSale||b.isSale;
        if(!a.assetType.isEmpty()&&!b.assetType.isEmpty()&&!a.assetType.equals(b.assetType))r.manual=true;
        if(a.market&&b.market){
            String[] x=ReceiptReview.values(a),y=ReceiptReview.values(b);
            for(int i=0;i<x.length;i++)
                if(!x[i].isEmpty()&&!y[i].isEmpty()&&!x[i].equals(y[i]))r.manual=true;
            if(!r.manual&&!b.manual&&!consistent(a)&&consistent(b))r=b;
            r.manual|=a.manual||b.manual;
            r.isSale|=a.isSale||b.isSale;
        }
        return r;
    }
}
