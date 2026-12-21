package com.example.silenttimer;
import org.junit.Test;
import static org.junit.Assert.*;
public class MarketReceiptTest {
    private static final String GOLD="خرید طلای ۱۸ عیار\nوزن خالص: ۲٫۵ گرم\nقیمت هر گرم ۴٬۰۰۰٬۰۰۰ تومان\nکارمزد ۱۰۰۰ تومان\nمبلغ پرداختی ۱۰٬۰۰۱٬۰۰۰ تومان";
    private static final String USD="خرید دلار\nتعداد 100 USD\nنرخ خرید 600000 ریال\nمبلغ کل 60000000 ریال";
    private AssetReceiptImportPlan.Decision plan(String s,String type){
        return AssetReceiptImportPlan.evaluate(AssetReceiptParser.parse(s),type);
    }
    private void manual(String s){
        AssetReceiptImportPlan.Decision d=plan(s,"");
        assertEquals(0,d.verifiedNumericFields);
        assertArrayEquals(new String[]{"","","",""},ReceiptReview.values(d.trusted));
    }
    @Test public void goldToman(){
        AssetReceiptImportPlan.Decision d=plan(GOLD,"طلای ۱۸ عیار");
        assertEquals(4,d.verifiedNumericFields);
        assertArrayEquals(new String[]{"100010000","2.5","40000000","10000"},ReceiptReview.values(d.trusted));
    }
    @Test public void alternateGold(){
        assertEquals("طلای ۲۴ عیار",plan(GOLD.replace("طلای ۱۸","طلا 24"),"").trusted.assetType);
        assertEquals(4,plan(GOLD.replace("طلای ۱۸","طلای ٢٤"),"طلای ۲۴ عیار").verifiedNumericFields);
    }
    @Test public void silverSeparateRows(){
        String s="خرید نقره\nواحد پول: تومان\nوزن (گرم)\n۳٫۲\nقیمت هر گرم\n۱۰۰۰۰۰\nجمع کل\n۳۲۰۰۰۰";
        assertArrayEquals(new String[]{"3200000","3.2","1000000",""},ReceiptReview.values(plan(s,"نقره").trusted));
    }
    @Test public void dollarsWithoutFee(){
        assertEquals(3,plan(USD,"دلار").verifiedNumericFields);
        assertEquals("",plan(USD,"دلار").trusted.cashFeeRial);
        assertEquals(0,plan(USD,"یورو").verifiedNumericFields);
    }
    @Test public void euroEnglish(){
        String s="BUY EUR\nQuantity 50 EUR\nRate 800000 IRR\nTotal paid 40000000 IRR\nFee 0 IRR";
        assertEquals(4,plan(s,"یورو").verifiedNumericFields);
    }
    @Test public void saleOrCancellation(){
        assertTrue(AssetReceiptParser.parse("فروش دلار\n"+USD).isSale);
        manual("فروش\n"+GOLD);manual("لغو خرید\n"+USD);manual(USD.replace("خرید",""));
    }
    @Test public void ambiguousAssets(){
        manual(USD+"\nیورو");manual(GOLD.replace("طلای ۱۸ عیار","طلا"));
        manual(GOLD+"\nطلا 24 عیار");manual(GOLD+"\nمالیات ۵۰۰ ریال");
    }
    @Test public void unitsAndGrouping(){
        manual(USD.replace(" ریال",""));manual(GOLD.replace("گرم","مثقال"));
        manual(USD.replace("60000000","60,00,000"));manual(USD.replace("100 USD","100 گرم"));
        manual("واحد پول: ریال\n"+GOLD);
    }
    @Test public void rejectConflicts(){
        manual(USD+"\nمبلغ 61000000 ریال");manual(GOLD.replace("۱۰۰۰ تومان","۱۰۰ تومان"));
        manual(USD+"\nکارمزد گرمی ۲ گرم");
    }
    @Test public void independentPasses(){
        AssetReceiptParser.Result x=AssetReceiptParser.parse(USD.split("نرخ")[0]);
        AssetReceiptParser.Result y=AssetReceiptParser.parse(USD.replace("تعداد 100 USD",""));
        assertFalse(AssetReceiptParser.financiallyConsistent(AssetReceiptParser.supplement(x,y)));
        x=AssetReceiptParser.parse(USD);y=AssetReceiptParser.parse(USD.replace("60000000","61000000"));
        assertFalse(AssetReceiptParser.financiallyConsistent(AssetReceiptParser.supplement(x,y)));
    }
    @Test public void trackingAndDate(){
        AssetReceiptParser.Result r=plan(USD+"\nتاریخ خرید ۱۴۰۵/۰۸/۰۵\nشماره پیگیری ۱۲۳۴۵۶","دلار").trusted;
        assertTrue(r.hasDate);assertEquals("123456",r.tracking);assertEquals("60000000",r.amountRial);
    }
}
