package com.example.silenttimer;

import java.util.*;
import java.math.BigInteger;

/** Independent income/expense ledger: all amounts are signed or unsigned integral rial, never legacy-unit amounts. */
public final class PersonalFinance {
    private PersonalFinance(){}
    static final long MAX_AMOUNT=1_000_000_000_000_000L;
    static final int MAX_ROWS=5000,MAX_NAMES=200,MAX_BUDGETS=1200;
    static final String INCOME="income",EXPENSE="expense";
    static String id(){return UUID.randomUUID().toString();}
    static String name(String text){String s=text==null?"":text.trim();if(s.isEmpty()||s.length()>80)throw new IllegalArgumentException("نام باید بین ۱ تا ۸۰ نویسه باشد.");return s;}
    static String note(String text){String s=text==null?"":text.trim();if(s.length()>280)throw new IllegalArgumentException("شرح بیش از ۲۸۰ نویسه است.");return s;}
    static long amount(String input,boolean toman){
        if(input==null)throw new IllegalArgumentException("مبلغ را وارد کنید.");
        String s=input.trim().replace("٬","").replace(",","");StringBuilder n=new StringBuilder();
        for(int i=0;i<s.length();i++){char c=s.charAt(i);int d=Character.digit(c,10);if(d<0)throw new IllegalArgumentException("مبلغ باید عدد صحیح باشد.");n.append(d);}
        if(n.length()==0||n.length()>16)throw new IllegalArgumentException("مبلغ نامعتبر است.");
        BigInteger a=new BigInteger(n.toString());if(toman)a=a.multiply(BigInteger.TEN);
        if(a.signum()<0||a.compareTo(BigInteger.valueOf(MAX_AMOUNT))>0)throw new IllegalArgumentException("مبلغ خارج از محدوده است.");// Range was proven against MAX_AMOUNT, far below Long.MAX_VALUE (API 26 compatible).
        return a.longValue();
    }
    static String rial(long r){return String.format(Locale.US,"%,d",r)+" ریال";}
    static String toman(long r){ // Never double: remainder is exactly one tenth of a toman.
        String sign=r<0?"-":"";long abs=Math.abs(r);return sign+String.format(Locale.US,"%,d",abs/10)+(abs%10==0?"":"٫"+abs%10)+" تومان";
    }
    static String month(long millis){int[] j=PersianDateUtil.fromMillis(millis);return String.format(Locale.US,"%04d/%02d",j[0],j[1]);}
    static void validateMonth(String key){if(key==null||!key.matches("[0-9]{4}/(0[1-9]|1[012])"))throw new IllegalArgumentException("ماه نامعتبر است.");}
    static final class Named {
        final String id,name;Named(String id,String name){this.id=id;this.name=name(name);if(id==null||!id.matches("[A-Za-z0-9_-]{1,80}"))throw new IllegalArgumentException("شناسه نامعتبر است.");}
    }
    static final class Entry {
        final String id,account,category,kind,note;final long rial,when;
        Entry(String id,String account,String category,String kind,long rial,long when,String note){
            if(id==null||!id.matches("[A-Za-z0-9_-]{1,80}")||account==null||category==null||(!INCOME.equals(kind)&&!EXPENSE.equals(kind))||rial<=0||rial>MAX_AMOUNT||when<=0||when>253402300799999L)throw new IllegalArgumentException("رکورد نامعتبر است.");
            this.id=id;this.account=account;this.category=category;this.kind=kind;this.rial=rial;this.when=when;this.note=note(note);
        }
    }
    static final class Totals {long income,expense;int count;long net(){return Math.subtractExact(income,expense);}void accept(Entry e){if(INCOME.equals(e.kind))income=Math.addExact(income,e.rial);else expense=Math.addExact(expense,e.rial);count++;}}
    static final class Book {
        final ArrayList<Named> accounts=new ArrayList<>(),categories=new ArrayList<>();final ArrayList<Entry> entries=new ArrayList<>();final LinkedHashMap<String,Long> budgets=new LinkedHashMap<>();
        List<Named> names(boolean account){return account?accounts:categories;}
        static String label(List<Named> list,String id){for(Named n:list)if(n.id.equals(id))return n.name;return "";}
        void addName(boolean account,String id,String name){List<Named> list=names(account);Named n=new Named(id,name);if(list.size()>=MAX_NAMES||!label(list,id).isEmpty())throw new IllegalArgumentException("شناسه تکراری یا ظرفیت تکمیل شده است.");for(Named x:list)if(x.name.equalsIgnoreCase(n.name))throw new IllegalArgumentException("این نام قبلاً ثبت شده است.");list.add(n);}
        void rename(boolean account,String id,String name){List<Named> list=names(account);Named n=new Named(id,name);int at=-1;for(int i=0;i<list.size();i++){Named x=list.get(i);if(x.id.equals(id))at=i;else if(x.name.equalsIgnoreCase(n.name))throw new IllegalArgumentException("این نام قبلاً ثبت شده است.");}if(at<0)throw new IllegalArgumentException("نام پیدا نشد.");list.set(at,n);}
        void put(Entry e){if(label(accounts,e.account).isEmpty()||label(categories,e.category).isEmpty())throw new IllegalArgumentException("حساب یا دسته وجود ندارد.");for(int i=0;i<entries.size();i++)if(entries.get(i).id.equals(e.id)){entries.set(i,e);return;}if(entries.size()>=MAX_ROWS)throw new IllegalArgumentException("ظرفیت دفتر تکمیل شده است.");entries.add(e);}
        void remove(String id){entries.removeIf(e->e.id.equals(id));}
        void setBudget(String m,long rial){validateMonth(m);if(rial<0||rial>MAX_AMOUNT)throw new IllegalArgumentException("بودجه نامعتبر است.");if(rial==0)budgets.remove(m);else{if(!budgets.containsKey(m)&&budgets.size()>=MAX_BUDGETS)throw new IllegalArgumentException("ظرفیت بودجه تکمیل شده است.");budgets.put(m,rial);}}
        long budget(String m){Long b=budgets.get(m);return b==null?0:b;}
        Totals totals(String m,String account,String category){Totals t=new Totals();for(Entry e:entries)if((m==null||m.equals(month(e.when)))&&(account==null||account.equals(e.account))&&(category==null||category.equals(e.category)))t.accept(e);return t;}
    }
}
