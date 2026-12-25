package com.example.silenttimer;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.LongSupplier;
import java.util.function.Predicate;

/** Bounded, synchronous recovery of initial future reminder alarms at bulk restore. */
final class ReminderRestorePolicy {
    private ReminderRestorePolicy(){}
    @FunctionalInterface interface AlarmInstall {
        void schedule(String id,String token,long when,int repeat);
    }

    /** Immutable scheduling identity; deliberately excludes personal reminder content. */
    static final class Row {
        final String id, offsets;
        final long due;
        final int repeat;
        final boolean active, done;
        Row(String id,long due,String offsets,int repeat,boolean active,boolean done){
            this.id=id;this.due=due;this.offsets=offsets;this.repeat=repeat;
            this.active=active;this.done=done;
        }
    }
    private static final class Attempt {
        final String id, rule, token;
        final int repeat;
        Attempt(Row row,String rule){
            id=row.id;this.rule=rule;token=id+":"+rule+":"+row.due;repeat=row.repeat;
        }
    }

    /**
     * Restore initial future alarms for all rows, then retry only failed tokens
     * once after the first pass. An already-successful offset is never retried.
     * Platform installer reuses the same PendingIntent identity, so if a first
     * installation partially succeeded, retry replaces that same alarm.
     */
    static void restore(List<Row> rows,Function<String,Row> lookup,
                        Predicate<String> dismissed,LongSupplier clock,
                        AlarmInstall install,BiConsumer<String,RuntimeException> record){
        Map<String,Attempt> failed=new LinkedHashMap<>();
        for(Row r:rows){
            if(r==null||!r.active||r.done)continue;
            for(String rule:AlertRules.split(r.offsets)){
                Attempt a=new Attempt(r,rule);
                long trigger=AlertRules.trigger(r.due,rule);
                try {
                    if(trigger<=clock.getAsLong()||dismissed.test(a.token))continue;
                    install.schedule(a.id,a.token,trigger,a.repeat);
                }catch(RuntimeException e){
                    record.accept("schedule.row",e);
                    failed.putIfAbsent(a.token,a);
                }
            }
        }
        // Exactly one retry per failed token. No sleeps, no new retry alarm.
        for(Attempt a:failed.values()){
            try {
                Row current=lookup.apply(a.id);
                if(current==null||!ReminderOccurrenceGuard.isCurrent(current.id,current.due,
                        current.offsets,current.active,current.done,a.token)
                        ||current.repeat!=a.repeat||dismissed.test(a.token))continue;
                // Recompute for the current time zone; if an initial rule became due
                // while restoring other rows, do not replay it as a new past alarm.
                long trigger=AlertRules.trigger(current.due,a.rule);
                if(trigger<=clock.getAsLong())continue;
                install.schedule(a.id,a.token,trigger,current.repeat);
            }catch(RuntimeException e){
                record.accept("schedule.row.retry",e);
            }
        }
        // If a concurrent edit races after lookup, the existing receiver checks
        // current occurrence and dismissed token before ringing/posting history.
    }
}
