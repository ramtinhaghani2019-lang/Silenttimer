package com.example.silenttimer;
public class ReceiptLotScanTest {
    static int n;
    static void check(boolean b){n++;if(!b)throw new AssertionError("case "+n);}
    public static void main(String[] args){
        String good="نوع: خرید\nبورس باکس\nارزش: ۱۲,۳۴۵ تومان\nمقدار: ۷.۱۲۳۴۵۶۷۸ بورس باکس\nقیمت بورس باکس: ۱,۷۳۲ تومان\nکارمزد: ۵۵ تومان\nقیمت تتر در لحظه: ۹۹۹ تومان";
        ReceiptLotScan.Suggestion s=ReceiptLotScan.suggest(good);
        check(s.group.equals("بورس باکس"));check(s.amount.equals("123450"));check(s.quantity.equals("7.12345678"));check(s.rate.equals("17320"));check(s.fee.equals("550"));check(!s.ambiguous);
        check(ReceiptLotScan.suggest(good.replace("تومان","ریال")).amount.equals("12345"));
        check(ReceiptLotScan.suggest(good.replace("۱۲,۳۴۵ تومان","۱۲,۳۴۵")).amount.isEmpty());
        check(ReceiptLotScan.suggest(good+"\nارزش: 1 ریال").amount.isEmpty());
        check(ReceiptLotScan.suggest(good.replace("۷.۱۲۳۴۵۶۷۸","۷.۱۲۳۴۵۶۷۸۹")).quantity.isEmpty());
        check(ReceiptLotScan.suggest(good.replace("۱۲,۳۴۵","۱۲,۳۴")).amount.isEmpty());
        check(ReceiptLotScan.suggest(good.replace("۱۲,۳۴۵","-12345")).amount.isEmpty());
        check(ReceiptLotScan.suggest(good+"\nنوع تراکنش: فروش").sale);
        check(ReceiptLotScan.suggest(good+"\nنوع تراکنش: فروش").amount.isEmpty());
        check(ReceiptLotScan.suggest(good+"\nتتر باکس").group.isEmpty());
        check(ReceiptLotScan.suggest("no OCR").amount.isEmpty());
        check(ReceiptLotScan.suggest("تتر باکس\nمقدار\n12.34 تتر باکس\nارزش\n345 تومان\nکارمزد\n0 تومان").fee.equals("0"));
        check(ReceiptLotScan.suggest("تتر باکس\nمقدار\n12.34 تتر باکس\nارزش\n345 تومان\nکارمزد\n0 تومان").amount.equals("3450"));
        check(ReceiptLotScan.suggest(good.replace("کارمزد: ۵۵ تومان","کارمزد: ۵۵ ریال")).fee.equals("55"));
        check(ReceiptLotScan.suggest(good.replace("ارزش: ۱۲,۳۴۵ تومان","ارزش: 0.1 ریال")).amount.isEmpty());
        System.out.println("ReceiptLotScan assertions "+n+" PASS");
    }
}
