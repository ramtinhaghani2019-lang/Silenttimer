package com.example.silenttimer;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Canonical, bounded, versioned JSON grammar for this one independent domain.
 * Replays facts; never trusts totals supplied by a file. No dependencies on Android.
 */
final class ReceiptLotCodec {
    static final String KEY="receipt_unit_lots_v1";
    static final String EMPTY="{\"v\":1,\"lots\":[]}";
    static final int MAX_CHARS=1_000_000,MAX_LOTS=1000,MAX_EVENTS=1000,MAX_TOTAL_EVENTS=10_000;
    static final class Entry {
        final String group,label,note;
        final ReceiptLotMath.Lot lot;
        final List<ReceiptLotMark> marks;
        Entry(String group,String label,String note,ReceiptLotMath.Lot lot) {this(group,label,note,lot,Collections.emptyList());}
        Entry(String group,String label,String note,ReceiptLotMath.Lot lot,List<ReceiptLotMark> marks) {
            this.group=text(group,128,false);this.label=text(label,256,true);
            this.note=text(note,2048,true);
            if(lot==null)throw invalid();
            this.lot=lot;ReceiptLotMark.validate(lot,marks);this.marks=Collections.unmodifiableList(new ArrayList<>(marks));
        }
    }
    static void knownKeys(Iterable<String> keys){
        for(String k:keys)if(k!=null&&k.startsWith("receipt_unit_lots_")&&!KEY.equals(k))throw invalid();
    }
    static IllegalArgumentException invalid(){return new IllegalArgumentException("Invalid receipt unit ledger");}
    static String text(String s,int max,boolean empty) {
        if(s==null||s.length()>max||(!empty&&s.trim().isEmpty()))throw invalid();
        for(int i=0;i<s.length();i++){
            char c=s.charAt(i);
            if(Character.isHighSurrogate(c)){
                if(i+1==s.length()||!Character.isLowSurrogate(s.charAt(++i)))throw invalid();
            }else if(Character.isLowSurrogate(c))throw invalid();
            else if(c<32&&c!='\n'&&c!='\r'&&c!='\t')throw invalid();
        }
        return s;
    }
    // One deterministic representation. Non-ASCII UTF16 code units encoded as four-digit Unicode escape;
    // valid surrogate pairs are preserved, malformed inputs rejected.
    static void quote(StringBuilder b,String s){
        b.append('"');
        for(int i=0;i<s.length();i++){
            char c=s.charAt(i);
            if(c=='"'||c=='\\')b.append('\\').append(c);
            else if(c<32||c>126){
                b.append("\\u");
                for(int n=12;n>=0;n-=4)b.append("0123456789abcdef".charAt((c>>n)&15));
            }else b.append(c);
        }
        b.append('"');
    }
    static void field(StringBuilder b,String name,String value){quote(b,name);b.append(':');quote(b,value);}
    static void purchase(StringBuilder b,ReceiptLotMath.Purchase p){
        b.append('{');field(b,"id",p.id);b.append(',');field(b,"qty",ReceiptLotMath.quantityText(p.quantity));b.append(',');
        field(b,"principalRial",p.principal.toString());b.append(',');field(b,"feeRial",p.fee.toString());b.append(',');
        field(b,"nominalRate",p.nominalRate);b.append(',');field(b,"actual",Long.toString(p.actual));b.append(',');
        field(b,"entered",Long.toString(p.entered));b.append('}');
    }
    static void sale(StringBuilder b,ReceiptLotMath.Sale s){
        b.append('{');field(b,"id",s.id);b.append(',');field(b,"qty",ReceiptLotMath.quantityText(s.quantity));b.append(',');
        field(b,"grossRial",s.gross.toString());b.append(',');field(b,"feeRial",s.fee.toString());b.append(',');
        field(b,"nominalRate",s.nominalRate);b.append(',');field(b,"actual",Long.toString(s.actual));b.append(',');
        field(b,"entered",Long.toString(s.entered));b.append('}');
    }
    static void mark(StringBuilder b,ReceiptLotMark m){
        b.append('{');field(b,"id",m.id);b.append(',');field(b,"valueRial",m.value.toString());b.append(',');
        field(b,"qty",ReceiptLotMath.quantityText(m.quantity));b.append(',');field(b,"afterSales",Integer.toString(m.afterSales));b.append(',');
        field(b,"actual",Long.toString(m.actual));b.append(',');field(b,"entered",Long.toString(m.entered));b.append('}');
    }
    static String mark(ReceiptLotMark m){StringBuilder b=new StringBuilder();mark(b,m);return b.toString();}
    static String purchase(ReceiptLotMath.Purchase p){StringBuilder b=new StringBuilder();purchase(b,p);return b.toString();}
    static String sale(ReceiptLotMath.Sale s){StringBuilder b=new StringBuilder();sale(b,s);return b.toString();}
    static void checkEntries(List<Entry> entries){
        if(entries==null||entries.size()>MAX_LOTS)throw invalid();Set<String> ids=new HashSet<>();int events=0;
        for(Entry e:entries){
            if(e==null||!ids.add(e.lot.purchase.id)||e.lot.events.size()>MAX_EVENTS)throw invalid();
            for(ReceiptLotMath.Applied a:e.lot.events){
                if(!ids.add(a.sale.id)||++events>MAX_TOTAL_EVENTS)throw invalid();
            }
            ReceiptLotMark.validate(e.lot,e.marks);
            for(ReceiptLotMark m:e.marks)if(!ids.add(m.id)||++events>MAX_TOTAL_EVENTS)throw invalid();
        }
    }
    static String encode(List<Entry> entries){
        checkEntries(entries);StringBuilder b=new StringBuilder("{\"v\":1,\"lots\":[");
        for(int i=0;i<entries.size();i++){
            if(i!=0)b.append(',');Entry e=entries.get(i);b.append('{');
            field(b,"group",e.group);b.append(',');field(b,"label",e.label);b.append(',');field(b,"note",e.note);b.append(",\"purchase\":");
            purchase(b,e.lot.purchase);b.append(",\"sales\":[");
            for(int j=0;j<e.lot.events.size();j++){
                if(j>0)b.append(',');sale(b,e.lot.events.get(j).sale);
            }
            b.append("],\"marks\":[");
            for(int j=0;j<e.marks.size();j++){if(j!=0)b.append(',');mark(b,e.marks.get(j));}
            b.append("]}");if(b.length()>MAX_CHARS)throw invalid();
        }
        b.append("]}");if(b.length()>MAX_CHARS)throw invalid();return b.toString();
    }
    static final class Reader {
        final String raw;int pos;
        Reader(String raw){if(raw==null||raw.length()>MAX_CHARS)throw invalid();this.raw=raw;}
        void expect(String token){if(!raw.startsWith(token,pos))throw invalid();pos+=token.length();}
        boolean eat(char c){if(pos<raw.length()&&raw.charAt(pos)==c){pos++;return true;}return false;}
        String string(){
            expect("\"");StringBuilder b=new StringBuilder();
            while(pos<raw.length()){
                char c=raw.charAt(pos++);
                if(c=='"')return b.toString();
                if(c<32||c>126)throw invalid();
                if(c!='\\'){b.append(c);continue;}
                if(pos>=raw.length())throw invalid();char e=raw.charAt(pos++);
                if(e=='"'||e=='\\')b.append(e);
                else if(e=='u'){
                    if(pos+4>raw.length())throw invalid();
                    int v=0;for(int n=0;n<4;n++){
                        char h=raw.charAt(pos++);int d="0123456789abcdef".indexOf(h);
                        if(d<0)throw invalid();v=(v<<4)|d;
                    }b.append((char)v);
                }else throw invalid();
            }throw invalid();
        }
        String field(String key){expect("\""+key+"\":");return string();}
        String next(String key){expect(",");return field(key);}
        long date(String key){
            String s=next(key);if(!s.matches("[1-9][0-9]{0,14}"))throw invalid();return Long.parseLong(s);
        }
        ReceiptLotMath.Purchase purchase(){
            expect("{");String id=field("id"),q=next("qty"),p=next("principalRial"),f=next("feeRial"),rate=next("nominalRate");
            long a=date("actual"),e=date("entered");expect("}");
            return new ReceiptLotMath.Purchase(id,q,p,f,rate,a,e);
        }
        ReceiptLotMark mark(){
            expect("{");String id=field("id"),value=next("valueRial"),q=next("qty"),count=next("afterSales");
            if(!count.matches("0|[1-9][0-9]{0,3}"))throw invalid();
            long a=date("actual"),e=date("entered");expect("}");
            return new ReceiptLotMark(id,value,q,Integer.parseInt(count),a,e);
        }
        ReceiptLotMath.Sale sale(){
            expect("{");String id=field("id"),q=next("qty"),g=next("grossRial"),f=next("feeRial"),rate=next("nominalRate");
            long a=date("actual"),e=date("entered");expect("}");
            return new ReceiptLotMath.Sale(id,q,g,f,rate,a,e);
        }
    }
    static List<Entry> decode(String raw) {
        Reader r=new Reader(raw);r.expect("{\"v\":1,\"lots\":[");List<Entry> entries=new ArrayList<>();int total=0;
        if(!r.eat(']'))while(true){
            if(entries.size()>=MAX_LOTS)throw invalid();
            r.expect("{");String group=r.field("group"),label=r.next("label"),note=r.next("note");
            r.expect(",\"purchase\":");ReceiptLotMath.Lot lot=new ReceiptLotMath.Lot(r.purchase());
            r.expect(",\"sales\":[");int count=0;
            if(!r.eat(']'))while(true){
                if(++count>MAX_EVENTS||++total>MAX_TOTAL_EVENTS)throw invalid();
                lot=lot.sale(r.sale());
                if(r.eat(']'))break;r.expect(",");
            }
            r.expect(",\"marks\":[");List<ReceiptLotMark> marks=new ArrayList<>();
            if(!r.eat(']'))while(true){
                if(marks.size()>=MAX_EVENTS||++total>MAX_TOTAL_EVENTS)throw invalid();
                marks.add(r.mark());if(r.eat(']'))break;r.expect(",");
            }
            r.expect("}");entries.add(new Entry(group,label,note,lot,marks));
            if(r.eat(']'))break;r.expect(",");
        }
        r.expect("}");if(r.pos!=raw.length())throw invalid();
        // This verifies canonical lexical quantities, no extra/missing keys, no alternative encodings,
        // and global distinct IDs including collisions between purchase and sale events.
        if(!encode(entries).equals(raw))throw invalid();
        return Collections.unmodifiableList(entries);
    }
    static String validate(Object raw){if(!(raw instanceof String))throw invalid();decode((String)raw);return (String)raw;}
    /** Preserve every existing lot and exact original event prefix. Explicit empty cannot
     * delete a nonempty financial history; future destructive/correction UX is a separate task. */
    static String preserve(Object current,Object proposed){
        List<Entry> old=current==null?Collections.emptyList():decode(validate(current));
        String target=validate(proposed);Map<String,Entry> next=new HashMap<>();
        for(Entry e:decode(target))next.put(e.lot.purchase.id,e);
        for(Entry before:old){
            Entry after=next.get(before.lot.purchase.id);
            if(after==null||!before.group.equals(after.group)||!before.label.equals(after.label)||!before.note.equals(after.note)
                ||!purchase(before.lot.purchase).equals(purchase(after.lot.purchase))
                ||after.lot.events.size()<before.lot.events.size()||after.marks.size()<before.marks.size())throw invalid();
            for(int i=0;i<before.lot.events.size();i++)
                if(!sale(before.lot.events.get(i).sale).equals(sale(after.lot.events.get(i).sale)))throw invalid();
            for(int i=0;i<before.marks.size();i++)if(!mark(before.marks.get(i)).equals(mark(after.marks.get(i))))throw invalid();
        }
        return target;
    }
    /** Distinguish missing key in a legacy backup from present null or explicit empty. */
    static String restore(Object current,boolean incomingPresent,Object incoming){
        if(!incomingPresent)return current==null?EMPTY:validate(current);
        return preserve(current,incoming);
    }
}
