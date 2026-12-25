package com.example.silenttimer;
import android.content.Context;
/** Scoped visual translation of existing ledger/bill semantics; no amounts or data changes. */
final class R03FinanceUi {
    private R03FinanceUi(){}
    static boolean enabled(Context c){return c instanceof LedgerActivity||c instanceof BillsActivity;}
    static int tone(Context c,int old){
        if(old==UiKit.TEXT)return R03HomeUi.text(c);
        if(old==UiKit.RED||old==LedgerPresentation.RED)return R03HomeUi.negative(c);
        if(old==UiKit.GREEN||old==LedgerPresentation.GREEN)return R03HomeUi.positive(c);
        if(old==UiKit.GOLD||old==LedgerPresentation.YELLOW)return R03HomeUi.dark(c)?0xFFF4CB85:0xFF815814;
        if(old==LedgerPresentation.PURPLE)return R03HomeUi.accent(c);
        return R03HomeUi.muted(c);
    }
    static int kind(Context c,String kind){return tone(c,LedgerPresentation.color(kind));}
}
