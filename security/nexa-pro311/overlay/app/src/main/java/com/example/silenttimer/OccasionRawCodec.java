package com.example.silenttimer;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Strict structural JSON scanning and annual-record semantics. A raw row/value is never
 * converted through double or rewritten merely to edit another row. Existing invalid
 * records remain opaque raw values; incoming backups must be fully valid.
 */
final class OccasionRawCodec {
    private static final Set<String> KNOWN=new HashSet<>(Arrays.asList(
        "id","title","type","calendar","note","year","month","day","hour","minute","active","oneDay","threeDays","sevenDays"));
    private static final int MAX_DEPTH=128;
    private OccasionRawCodec(){}
    static final class Invalid extends IllegalArgumentException {
        Invalid(){super("Invalid annual occasion data");}
    }
    private static Invalid invalid(){return new Invalid();}
    static final class Data {
        final String id,title,type,calendar,note;
        final int year,month,day,hour,minute;
        final boolean active,oneDay,threeDays,sevenDays;
        Data(Row row){
            id=row.requiredText("id");
            if(id.trim().isEmpty()||id.matches("(?s).*\\p{Cc}.*"))throw invalid();
            title=row.optionalText("title","");
            type=row.optionalText("type","personal");
            if(!Arrays.asList("birthday","marriage","memorial","personal").contains(type))throw invalid();
            calendar=row.requiredText("calendar");note=row.optionalText("note","");
            year=row.requiredInt("year");month=row.requiredInt("month");day=row.requiredInt("day");
            if(!AnnualOccasionDates.valid(calendar,year,month,day))throw invalid();
            // The previous reader explicitly supported omissions with these exact defaults.
            // These are non-date UI/alert defaults; preserved raw on untouched historical rows.
            hour=row.optionalInt("hour",9);minute=row.optionalInt("minute",0);
            if(hour<0||hour>23||minute<0||minute>59)throw invalid();
            active=row.optionalBoolean("active",true);oneDay=row.optionalBoolean("oneDay",true);
            threeDays=row.optionalBoolean("threeDays",false);sevenDays=row.optionalBoolean("sevenDays",false);
        }
    }
    static final class Member {
        final String key,raw,value;
        Member(String key,String raw,String value){this.key=key;this.raw=raw;this.value=value;}
    }
    static final class Row {
        final String raw;
        final List<Member> members;
        Row(String raw){
            this.raw=raw;
            members=raw.startsWith("{")?new Scanner(raw).objectMembers():null;
        }
        List<String> ids(){
            List<String> ids=new ArrayList<>();
            if(members!=null)for(Member m:members)if("id".equals(m.key)&&m.value.startsWith("\"")){
                String id=new Scanner(m.value).string();
                if(!id.trim().isEmpty())ids.add(id);
            }
            return ids;
        }
        Data data(){
            if(members==null)throw invalid();
            Set<String> keys=new HashSet<>();
            for(Member m:members)if(!keys.add(m.key))throw invalid();
            return new Data(this);
        }
        private String value(String key){
            if(members!=null)for(Member m:members)if(key.equals(m.key))return m.value;
            return null;
        }
        String requiredText(String key){
            String v=value(key);if(v==null||!v.startsWith("\""))throw invalid();
            return new Scanner(v).string();
        }
        String optionalText(String key,String fallback){return value(key)==null?fallback:requiredText(key);}
        int requiredInt(String key){
            String v=value(key);if(v==null||!v.matches("-?(0|[1-9][0-9]*)"))throw invalid();
            try{return Integer.parseInt(v);}catch(NumberFormatException e){throw invalid();}
        }
        int optionalInt(String key,int fallback){return value(key)==null?fallback:requiredInt(key);}
        boolean optionalBoolean(String key,boolean fallback){
            String v=value(key);if(v==null)return fallback;
            if("true".equals(v))return true;if("false".equals(v))return false;throw invalid();
        }
        /** Replace only known fields, keep the exact original unknown member lexemes. */
        String mergeKnown(Row replacement){
            Data before=data(),after=replacement.data();
            if(!before.id.equals(after.id))throw invalid();
            List<String> next=new ArrayList<>();Set<String> seen=new HashSet<>();
            for(Member m:members){
                if(!KNOWN.contains(m.key)){next.add(m.raw);continue;}
                Member chosen=null;for(Member x:replacement.members)if(m.key.equals(x.key))chosen=x;
                if(chosen==null)throw invalid();
                next.add(chosen.raw);seen.add(m.key);
            }
            for(Member m:replacement.members)if(KNOWN.contains(m.key)&&seen.add(m.key))next.add(m.raw);
            return "{"+join(next)+"}";
        }
    }
    private static String join(List<String> rows){
        StringBuilder out=new StringBuilder();for(String r:rows){if(out.length()>0)out.append(',');out.append(r);}return out.toString();
    }
    static String array(List<String> rows){return "["+join(rows)+"]";}
    static List<Row> rows(String raw){return new Scanner(raw).arrayRows();}
    static String validatePortable(Object value){
        if(!(value instanceof String))throw invalid();
        String raw=(String)value;Set<String> ids=new HashSet<>();
        for(Row row:rows(raw))if(!ids.add(row.data().id))throw invalid();
        return raw;
    }
    static boolean portableValid(Object value){
        try{validatePortable(value);return true;}catch(Invalid invalid){return false;}
    }
    /** Strict JSON grammar, preserves value/member substrings and checks full input. */
    private static final class Scanner {
        final String s; int p;
        Scanner(String s){if(s==null)throw invalid();this.s=s;}
        void ws(){while(p<s.length()&&(s.charAt(p)==' '||s.charAt(p)=='\t'||s.charAt(p)=='\r'||s.charAt(p)=='\n'))p++;}
        char peek(){ws();return p<s.length()?s.charAt(p):0;}
        void take(char c){ws();if(p>=s.length()||s.charAt(p++)!=c)throw invalid();}
        boolean eat(char c){if(peek()!=c)return false;p++;return true;}
        void end(){ws();if(p!=s.length())throw invalid();}
        String string(){
            take('"');StringBuilder out=new StringBuilder();
            while(p<s.length()){
                char c=s.charAt(p++);
                if(c=='"')return out.toString();
                if(c<0x20)throw invalid();
                if(c!='\\'){out.append(c);continue;}
                if(p>=s.length())throw invalid();char e=s.charAt(p++);
                switch(e){
                    case '"':case '\\':case '/':out.append(e);break;
                    case 'b':out.append('\b');break;case 'f':out.append('\f');break;
                    case 'n':out.append('\n');break;case 'r':out.append('\r');break;case 't':out.append('\t');break;
                    case 'u':
                        if(p+4>s.length())throw invalid();int n=0;
                        for(int i=0;i<4;i++){char h=s.charAt(p++);int d=h>='0'&&h<='9'?h-'0':h>='a'&&h<='f'?h-'a'+10:h>='A'&&h<='F'?h-'A'+10:-1;if(d<0)throw invalid();n=(n<<4)|d;}
                        out.append((char)n);break;
                    default:throw invalid();
                }
            }
            throw invalid();
        }
        boolean digit(){return p<s.length()&&s.charAt(p)>='0'&&s.charAt(p)<='9';}
        void number(){
            if(p<s.length()&&s.charAt(p)=='-')p++;
            if(!digit())throw invalid();
            if(s.charAt(p)=='0')p++;else while(digit())p++;
            if(p<s.length()&&s.charAt(p)=='.'){p++;if(!digit())throw invalid();while(digit())p++;}
            if(p<s.length()&&(s.charAt(p)=='e'||s.charAt(p)=='E')){
                p++;if(p<s.length()&&(s.charAt(p)=='+'||s.charAt(p)=='-'))p++;
                if(!digit())throw invalid();while(digit())p++;
            }
        }
        void literal(String literal){if(!s.startsWith(literal,p))throw invalid();p+=literal.length();}
        void value(int depth){
            if(depth>MAX_DEPTH)throw invalid();
            char c=peek();
            if(c=='"'){string();return;}
            if(c=='{'){
                take('{');if(eat('}'))return;
                do{string();take(':');value(depth+1);}while(eat(','));take('}');return;
            }
            if(c=='['){
                take('[');if(eat(']'))return;
                do{value(depth+1);}while(eat(','));take(']');return;
            }
            if(c=='t'){literal("true");return;}if(c=='f'){literal("false");return;}if(c=='n'){literal("null");return;}
            if(c=='-'||digit()){number();return;}throw invalid();
        }
        List<Row> arrayRows(){
            List<Row> out=new ArrayList<>();take('[');
            if(!eat(']')){
                do{ws();int start=p;value(0);out.add(new Row(s.substring(start,p)));}while(eat(','));
                take(']');
            }
            end();return out;
        }
        List<Member> objectMembers(){
            List<Member> out=new ArrayList<>();take('{');
            if(!eat('}')){
                do{ws();int start=p;String key=string();take(':');ws();int v=p;value(0);out.add(new Member(key,s.substring(start,p),s.substring(v,p)));}while(eat(','));
                take('}');
            }
            end();return out;
        }
    }
}
