package com.example.silenttimer;

import android.content.Context;
import java.io.InputStream;

/** Explicit read-only checks. Never pass an inspected file to a restore action. */
final class BackupHealth {
    static final int GENERAL=0,PHOTOS=1,VAULT=2;
    static String check(Context c,int kind,String raw,InputStream stream,String password,long token)throws Exception{
        if(!SecurityGate.matches(token))throw new IllegalStateException();
        String detail;
        switch(kind){
            case GENERAL:
                if(!PortableBackupUtil.encrypted(raw))throw new IllegalArgumentException();
                PilotTransfer preview=PilotTransfer.reviewGeneral(c,raw,password,token);
                try{detail=preview.healthSummary;}
                finally{preview.discard();}
                break;
            case VAULT:
                detail=VaultBackupUtil.inspect(raw,password,token)+" ورودی صندوق";
                break;
            case PHOTOS:
                detail=ReceiptMedia.inspect(c,stream,password,token)+" تصویر خوانا";
                break;
            default:throw new IllegalArgumentException();
        }
        if(!SecurityGate.matches(token))throw new IllegalStateException();
        return detail;
    }
}
