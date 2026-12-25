package com.example.silenttimer;

import java.util.*;

public final class ReminderRestorePolicySmokeTest {
    private static int checks;
    private static void eq(Object expected,Object actual){
        checks++;
        if(!Objects.equals(expected,actual))throw new AssertionError("expected "+expected+" got "+actual);
    }
    private static ReminderRestorePolicy.Row row(String id,long due,String rules,int repeat,boolean active,boolean done){
        return new ReminderRestorePolicy.Row(id,due,rules,repeat,active,done);
    }
    private static ReminderRestorePolicy.Row row(String id,long due,String rules){
        return row(id,due,rules,5,true,false);
    }
    public static void main(String[] args){
        long now=1800000000000L,due=now+120000L;
        ReminderRestorePolicy.Row a=row("A",due,"0,1,1"),b=row("B",due,"0");
        List<String> seen=new ArrayList<>(),labels=new ArrayList<>();
        Map<String,Long> effective=new HashMap<>();
        ReminderRestorePolicy.restore(Arrays.asList(a,null,b,row("C",due,"0",5,false,false),
                row("D",due,"0",5,true,true),row("E",now-1,"0"),row("F",due,"bad")),
            id->id.equals("A")?a:b,token->false,()->now,(id,token,when,repeat)->{
                seen.add(token);
                effective.put(token,when);
                if(seen.size()==1)throw new IllegalStateException("transient");
            },(label,error)->labels.add(label));
        String a0="A:0:"+due,a1="A:1:"+due,b0="B:0:"+due;
        eq(Arrays.asList(a0,a1,b0,a0),seen);
        eq(3,effective.size());eq(due,effective.get(a0));eq(due-60000L,effective.get(a1));
        eq(Collections.singletonList("schedule.row"),labels);

        seen.clear();labels.clear();
        ReminderRestorePolicy.restore(Arrays.asList(a,b),id->a,token->false,()->now,
            (id,token,when,repeat)->{seen.add(token);if(token.equals(a0))throw new IllegalStateException();},
            (label,error)->labels.add(label));
        eq(Arrays.asList(a0,a1,b0,a0),seen);
        eq(Arrays.asList("schedule.row","schedule.row.retry"),labels);

        // Independent, fresh test of every stale guard; keep clock constant
        // except in the single explicit overdue scenario.
        for(int scenario=0;scenario<8;scenario++){
            final int mode=scenario;
            seen.clear();labels.clear();
            ReminderRestorePolicy.Row[] current={row("A",due,"0")};
            long[] clock={now}; Set<String> dismissed=new HashSet<>();
            ReminderRestorePolicy.restore(Arrays.asList(current[0],b),id->current[0],
                dismissed::contains,()->clock[0],(id,token,when,repeat)->{
                    seen.add(token);
                    if(id.equals("A"))throw new IllegalStateException();
                    switch(mode){
                        case 0: current[0]=null;break;
                        case 1: current[0]=row("A",due,"0",5,false,false);break;
                        case 2: current[0]=row("A",due,"0",5,true,true);break;
                        case 3: current[0]=row("A",due+10000,"0");break;
                        case 4: current[0]=row("A",due,"1");break;
                        case 5: current[0]=row("A",due,"0",7,true,false);break;
                        case 6: dismissed.add(a0);break;
                        case 7: clock[0]=due;break;
                    }
                },(label,error)->labels.add(label));
            eq(Arrays.asList(a0,b0),seen);
            eq(Collections.singletonList("schedule.row"),labels);
        }

        // Failed lookup itself is bounded and does not prevent the next retry.
        seen.clear();labels.clear();
        ReminderRestorePolicy.restore(Arrays.asList(row("A",due,"0"),b),
            id->{if(id.equals("A"))throw new IllegalStateException();return b;},token->false,()->now,
            (id,token,when,repeat)->{seen.add(token);if(seen.size()<3)throw new IllegalStateException();},
            (label,error)->labels.add(label));
        eq(Arrays.asList(a0,b0,b0),seen);
        eq(Arrays.asList("schedule.row","schedule.row","schedule.row.retry"),labels);
        System.out.println("Reminder restore policy checks passed: "+checks);
    }
}
