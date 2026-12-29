package com.example.silenttimer;
import java.util.ArrayList;
import java.util.List;
final class OccasionRawCodecRegression {
    private static int checked;
    private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);checked++;}
    private static void rejects(String raw,String name){try{OccasionRawCodec.validatePortable(raw);throw new AssertionError("accepted "+name);}catch(OccasionRawCodec.Invalid expected){checked++;}}
    private static String basic(String id){return "{\"id\":\""+id+"\",\"calendar\":\"gregorian\",\"year\":2024,\"month\":2,\"day\":29}";}
    private static String full(String id){return "{\"id\":\""+id+"\",\"title\":\"new\",\"type\":\"personal\",\"calendar\":\"gregorian\",\"note\":\"\",\"year\":2024,\"month\":2,\"day\":29,\"hour\":9,\"minute\":0,\"active\":false,\"oneDay\":true,\"threeDays\":false,\"sevenDays\":false}";}
    public static void main(String[] args){
        String minimal=basic("one");
        check(OccasionRawCodec.validatePortable("["+minimal+"]").equals("["+minimal+"]"),"valid legacy omitted optional");
        OccasionRawCodec.Data data=OccasionRawCodec.rows("["+minimal+"]").get(0).data();
        check(data.id.equals("one")&&data.title.isEmpty()&&data.note.isEmpty()&&data.type.equals("personal"),"historical text defaults");
        check(data.hour==9&&data.minute==0&&data.active&&data.oneDay&&!data.threeDays&&!data.sevenDays,"historical alert defaults");
        check(OccasionRawCodec.validatePortable("[]").equals("[]"),"explicit empty");
        check(OccasionRawCodec.validatePortable("["+full("x")+"]").contains("personal"),"valid full");
        rejects("[{}]","missing fields");rejects("[null]","not object");
        rejects("["+minimal.replace("\"id\":\"one\",","")+"]","missing id");
        rejects("["+minimal.replace("\"one\"","\"  \"")+"]","blank id");
        rejects("["+minimal.replace("\"id\":\"one\"","\"id\":5")+"]","numeric id");
        rejects("["+minimal.replace("\"calendar\":\"gregorian\",","")+"]","missing calendar");
        rejects("["+minimal.replace("gregorian","unknown")+"]","explicit calendar");
        rejects("["+minimal.replace("2024","2025")+"]","nonleap feb29");
        rejects("["+minimal.replace("\"day\":29","\"day\":30")+"]","feb30");
        rejects("["+minimal.replace("\"year\":2024","\"year\":\"2024\"")+"]","raw string year");
        rejects("["+minimal.replace("\"day\":29","\"day\":29.0")+"]","raw decimal day");
        rejects("["+minimal.replace("\"day\":29","\"day\":2.9e1")+"]","raw exponent day");
        rejects("["+minimal.replace("\"day\":29","\"day\":29,\"hour\":24")+"]","hour");
        rejects("["+minimal.replace("\"day\":29","\"day\":29,\"minute\":60")+"]","minute");
        rejects("["+minimal.replace("\"day\":29","\"day\":29,\"active\":\"true\"")+"]","raw string boolean");
        rejects("["+minimal.replace("\"day\":29","\"day\":29,\"title\":null")+"]","explicit null title");
        rejects("["+minimal.replace("\"day\":29","\"day\":29,\"type\":\"foreign\"")+"]","unknown type");
        rejects("["+minimal+","+minimal+"]","duplicate id");
        rejects("["+minimal+","+minimal.replace("\"one\"","\"o\\u006ee\"")+"]","escaped duplicate id");
        rejects("["+minimal.replace("\"day\":29","\"day\":29,\"id\":\"other\"")+"]","duplicate field");
        rejects("["+minimal+",]","trailing comma");
        rejects("["+minimal+"] trailing","trailing text");
        rejects("["+minimal.replace("2024","02024")+"]","leading zero number");
        rejects("["+minimal.replace("\"year\":2024","\"year\":true")+"]","bool year");
        rejects("[{\"broken\":\"\\x\"}]","bad escape");
        String unknown="\"u\\u006eknown\" : { \"big\" : 123456789012345678901234567890123456789, \"x\":[null,\"a,{}\", 1.2300e+4] }";
        String original=minimal.substring(0,minimal.length()-1)+", "+unknown+"}";
        String invalid=basic("old").replace("2024","2025");
        String opaque="[1, 2e+3, \"later\"]";
        List<OccasionRawCodec.Row> rows=OccasionRawCodec.rows("[ "+original+" , "+invalid+" , "+opaque+" ]");
        check(rows.size()==3&&rows.get(0).raw.equals(original)&&rows.get(1).raw.equals(invalid)&&rows.get(2).raw.equals(opaque),"exact untouched slices");
        String merged=rows.get(0).mergeKnown(new OccasionRawCodec.Row(full("one")));
        check(merged.contains(unknown),"unknown member bytes preserved exact");
        check(new OccasionRawCodec.Row(merged).data().title.equals("new"),"known title updated");
        List<String> replaced=new ArrayList<>();replaced.add(merged);replaced.add(rows.get(1).raw);replaced.add(rows.get(2).raw);
        List<OccasionRawCodec.Row> reparsed=OccasionRawCodec.rows(OccasionRawCodec.array(replaced));
        check(reparsed.get(1).raw.equals(invalid)&&reparsed.get(2).raw.equals(opaque),"invalid/opaque rows retained exact");
        String duplicates=minimal.replace("\"day\":29","\"day\":29,\"id\":\"other\"");
        check(new OccasionRawCodec.Row(duplicates).ids().size()==2,"duplicate keys expose all potential targets");
        try{rows.get(0).mergeKnown(new OccasionRawCodec.Row(full("different")));throw new AssertionError("changed ID");}catch(OccasionRawCodec.Invalid expected){checked++;}
        System.out.println("PASS "+checked+" exact annual semantic and raw lexeme cases");
    }
}
