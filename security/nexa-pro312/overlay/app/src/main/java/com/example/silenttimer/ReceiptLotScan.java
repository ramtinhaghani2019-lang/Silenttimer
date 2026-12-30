package com.example.silenttimer;
import java.math.BigDecimal;
import java.util.regex.*;

/** Strict label suggestions for explicit-currency box receipts; never a confirmation. */
final class ReceiptLotScan {
    static final class Suggestion {
        String group="", amount="", quantity="", rate="", fee="";
        boolean sale, ambiguous;
    }
    private static String normalize(String s) {
        return s.replace('ي','ی').replace('ك','ک').replace('\u200c',' ')
            .replaceAll("[\\u200e\\u200f\\u202a-\\u202e]","").replace('٬',',').replace('٫','.');
    }
    private static final String NUM="([0-9۰-۹٠-٩]+(?:,[0-9۰-۹٠-٩]{3})*(?:\\.[0-9۰-۹٠-٩]+)?)";
    private static final Pattern MONEY=Pattern.compile("^"+NUM+"\\s*(ریال|تومان)$");
    private static final Pattern QTY=Pattern.compile("^"+NUM+"(?:\\s+(بورس باکس|تتر باکس))?$");
    private static String decimal(String s) {
        String n=ReceiptLotMath.asciiDigits(s);
        if(n.contains(",")&&!n.matches("[0-9]{1,3}(?:,[0-9]{3})+(?:\\.[0-9]+)?"))throw new IllegalArgumentException();
        return n.replace(",","");
    }
    private static String amount(String value,boolean rate,boolean positive){
        Matcher m=MONEY.matcher(value);
        if(!m.matches())throw new IllegalArgumentException();
        BigDecimal n=new BigDecimal(decimal(m.group(1)));
        if(m.group(2).equals("تومان"))n=n.movePointRight(1);
        String raw=n.stripTrailingZeros().toPlainString();
        return rate?ReceiptLotMath.nominal(raw):ReceiptLotMath.rials(raw,positive).toString();
    }
    private static String merge(String old,String next,Suggestion s){
        if(!old.isEmpty()&&!next.equals(old))s.ambiguous=true;
        return next;
    }
    static Suggestion suggest(String raw){
        Suggestion s=new Suggestion();
        if(raw==null||raw.length()>50000)return s;
        String cleaned=normalize(raw);
        s.sale=Pattern.compile("(?:^|\\n)\\s*(?:نوع(?: تراکنش)?\\s*[:：]?\\s*)?فروش\\s*(?:$|\\n)").matcher(cleaned).find();
        boolean b=cleaned.contains("بورس باکس"),t=cleaned.contains("تتر باکس");
        if(b==t)return s;
        s.group=b?"بورس باکس":"تتر باکس";
        String[] rows=cleaned.split("\\R");
        String amountLabel="";
        for(int i=0;i<rows.length;i++){
            String row=rows[i].trim();
            Matcher label=Pattern.compile("^(ارزش|مبلغ کل پرداختی|مقدار|قیمت "+s.group+"|کارمزد)\\s*[:：]?\\s*(.*)$").matcher(row);
            if(!label.matches())continue;
            String value=label.group(2).trim();
            if(value.isEmpty()&&i+1<rows.length)value=rows[i+1].trim();
            try{
                switch(label.group(1)){
                    // Values have different meanings. Both labelled amounts are not one field.
                    case "ارزش":case "مبلغ کل پرداختی":
                        if(!amountLabel.isEmpty()&&!amountLabel.equals(label.group(1)))s.ambiguous=true;
                        amountLabel=label.group(1);
                        s.amount=merge(s.amount,amount(value,false,true),s);break;
                    case "مقدار":
                        Matcher q=QTY.matcher(value);
                        if(!q.matches()||(q.group(2)!=null&&!s.group.equals(q.group(2))))throw new IllegalArgumentException();
                        s.quantity=merge(s.quantity,ReceiptLotMath.quantityText(ReceiptLotMath.units(decimal(q.group(1)))),s);break;
                    case "کارمزد":s.fee=merge(s.fee,amount(value,false,false),s);break;
                    default:s.rate=merge(s.rate,amount(value,true,true),s);
                }
            }catch(RuntimeException invalid){s.ambiguous=true;}
        }
        // An ambiguous scan is useful only as an image for manual review.
        if(s.ambiguous||s.sale)s.amount=s.quantity=s.rate=s.fee="";
        return s;
    }
}
