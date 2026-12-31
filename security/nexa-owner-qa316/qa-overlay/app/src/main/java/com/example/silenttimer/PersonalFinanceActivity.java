package com.example.silenttimer;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import java.io.OutputStream;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import java.util.*;

/** Personal income and expense journal. Does not read or modify legacy accounting entries. */
public final class PersonalFinanceActivity extends Activity {
    private long monthAt=System.currentTimeMillis();
    private int shown=100;
    private static final int EXPORT_XLSX=6711,EXPORT_PDF=6712;
    private String pendingExportMonth=null;
    private int pendingExportFormat=0;
    private long pendingExportToken=0;
    private boolean exporting=false;
    private String selectedAccount=null;
    private String focusedEntry=null,focusedCategory=null;
    private boolean searchConsumed=false;
    private boolean managementOpen=false;
    private PersonalFinance.Book book;
    private LinearLayout root;
    @Override public void onCreate(Bundle b){super.onCreate(b);NexaQaCapturePolicy.protect(getWindow());if(b!=null){managementOpen=b.getBoolean("finance_management_open",false);monthAt=b.getLong("monthAt",monthAt);pendingExportMonth=b.getString("financeExportMonth");pendingExportFormat=b.getInt("financeExportFormat");pendingExportToken=b.getLong("financeExportToken");}UiKit.applyWindow(this);R03HomeUi.applyWindow(this);render();if(b==null&&getIntent().getBooleanExtra("quick_add",false)&&book!=null)transaction(null);}
    @Override protected void onSaveInstanceState(Bundle b){b.putBoolean("finance_management_open",managementOpen);b.putLong("monthAt",monthAt);b.putString("financeExportMonth",pendingExportMonth);b.putInt("financeExportFormat",pendingExportFormat);b.putLong("financeExportToken",pendingExportToken);super.onSaveInstanceState(b);}
    @Override protected void onResume(){super.onResume();render();}
    private void error(Exception e){Toast.makeText(this,e instanceof IllegalArgumentException?e.getMessage():"خواندن یا ذخیرهٔ دفتر انجام نشد؛ داده‌های قبلی دست‌نخورده‌اند.",Toast.LENGTH_LONG).show();}
    private void label(LinearLayout v,String value){v.addView(R03HomeUi.secondary(this,value),UiKit.matchWrap(this,3,5));}
    private void title(LinearLayout v,String value){v.addView(R03HomeUi.heading(this,value),UiKit.matchWrap(this,8,4));}
    private void button(LinearLayout v,String caption,boolean primary,Runnable action){Button b=R03HomeUi.button(this,caption,primary);b.setOnClickListener(x->action.run());v.addView(b,UiKit.matchWrap(this,5,4));}
    private LinearLayout card(LinearLayout parent){LinearLayout c=R03HomeUi.panel(this,false);c.setOrientation(LinearLayout.VERTICAL);parent.addView(c,UiKit.matchWrap(this,9,0));return c;}
    private String month(){return PersonalFinance.month(monthAt);}
    private String currency(long rial){return R03HomeUi.faDigits(PersonalFinance.toman(rial)+" • "+PersonalFinance.rial(rial));}
    private void render(){
        R03HomeUi.applyWindow(this);
        ScrollView sc=new ScrollView(this);root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(UiKit.dp(this,16),UiKit.dp(this,12),UiKit.dp(this,16),UiKit.dp(this,32));root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);root.setBackgroundColor(R03HomeUi.bg(this));sc.setFillViewport(true);sc.addView(root);LinearLayout screen=new LinearLayout(this);screen.setOrientation(LinearLayout.VERTICAL);screen.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);screen.setBackgroundColor(R03HomeUi.bg(this));screen.addView(sc,new LinearLayout.LayoutParams(-1,0,1f));LinearLayout.LayoutParams navLp=UiKit.matchWrap(this);navLp.setMargins(UiKit.dp(this,12),0,UiKit.dp(this,12),UiKit.dp(this,8));screen.addView(NexaPrimaryNav.render(this),navLp);NexaOwnerQaPilotCapture.attach(this,screen);setContentView(screen);
        LinearLayout header=new LinearLayout(this);header.setGravity(android.view.Gravity.CENTER_VERTICAL);TextView headerTitle=R03HomeUi.heading(this,"درآمد و هزینه");headerTitle.setTextSize(21);header.addView(headerTitle,new LinearLayout.LayoutParams(0,-2,1));Button back=R03HomeUi.button(this,"بازگشت",false);back.setOnClickListener(v->finish());header.addView(back);root.addView(header,UiKit.matchWrap(this,0,4));label(root,"دریافت‌ها و پرداخت‌های شخصی؛ جدا از بدهی و طلب، دارایی‌ها و قبوض. مبلغ را با ریال یا تومان وارد کنید.");
        try{book=PersonalFinanceStore.load(this);applySearchTarget();}catch(Exception e){book=null;label(root,"دفتر خوانده نشد؛ برای جلوگیری از بازنویسی داده‌ها ثبت جدید متوقف است.");button(root,"تلاش دوباره",false,this::render);return;}
        LinearLayout dates=new LinearLayout(this);dates.setOrientation(LinearLayout.HORIZONTAL);dates.setGravity(android.view.Gravity.CENTER_VERTICAL);Button prev=R03HomeUi.button(this,"ماه قبل",false),next=R03HomeUi.button(this,"ماه بعد",false);prev.setOnClickListener(v->{monthAt=PersianDateUtil.addJalaliMonths(monthAt,-1);shown=100;render();});next.setOnClickListener(v->{monthAt=PersianDateUtil.addJalaliMonths(monthAt,1);shown=100;render();});dates.addView(prev,new LinearLayout.LayoutParams(0,-2,1));TextView m=R03HomeUi.heading(this,month());m.setGravity(android.view.Gravity.CENTER);dates.addView(m,new LinearLayout.LayoutParams(0,-2,1));dates.addView(next,new LinearLayout.LayoutParams(0,-2,1));root.addView(dates,UiKit.matchWrap(this,6,6));
        button(root,"＋ ثبت درآمد یا هزینه",true,()->transaction(null));
        if(book.accounts.isEmpty()||book.categories.isEmpty())label(root,"برای شروع، همین دکمه شما را در ساخت حساب و دسته راهنمایی می‌کند.");
        PersonalFinanceReport report=new PersonalFinanceReport(book,month());PersonalFinance.Totals monthTotals=report.total;LinearLayout sum=card(root);title(sum,"خلاصه ماه: "+month());label(sum,"درآمد: "+currency(monthTotals.income));label(sum,"هزینه: "+currency(monthTotals.expense));label(sum,"خالص گردش: "+currency(monthTotals.net()));long cap=book.budget(month());label(sum,cap==0?"بودجه تعیین نشده است.":"بودجه: "+currency(cap)+"\nمانده: "+currency(cap-monthTotals.expense));button(sum,"تعیین یا تغییر بودجه ماه",false,this::budget);label(sum,"تعداد تراکنش: "+R03HomeUi.faDigits(String.valueOf(report.total.count))+" • گزارش کل ماه (بدون فیلتر حساب)");
        LinearLayout management=new LinearLayout(this);management.setOrientation(LinearLayout.VERTICAL);
        if(focusedCategory!=null)managementOpen=true;
        Button manage=R03HomeUi.button(this,managementOpen?"بستن مدیریت مالی":"حساب‌ها، دسته‌ها و گزارش‌ها  ⌄",false);
        management.setVisibility(managementOpen?View.VISIBLE:View.GONE);
        manage.setOnClickListener(v->{managementOpen=!managementOpen;management.setVisibility(managementOpen?View.VISIBLE:View.GONE);manage.setText(managementOpen?"بستن مدیریت مالی":"حساب‌ها، دسته‌ها و گزارش‌ها  ⌄");});
        root.addView(manage,UiKit.matchWrap(this,6,4));root.addView(management,UiKit.matchWrap(this,0,4));
        title(root,"تراکنش‌های ماه");List<String> filters=new ArrayList<>();filters.add("همه حساب‌ها");filters.addAll(names(book.accounts));int selected=0;for(int i=0;i<book.accounts.size();i++)if(book.accounts.get(i).id.equals(selectedAccount))selected=i+1;if(selected==0)selectedAccount=null;Spinner filter=select(root,"فیلتر نمایش حساب (خلاصه ماه بدون فیلتر است)",filters,selected);List<PersonalFinance.Named> filterAccounts=new ArrayList<>(book.accounts);filter.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onNothingSelected(android.widget.AdapterView<?> a){} public void onItemSelected(android.widget.AdapterView<?> a,View v,int pos,long id){String chosen=pos==0?null:filterAccounts.get(pos-1).id;if(!Objects.equals(chosen,selectedAccount)){selectedAccount=chosen;shown=100;render();}}});ArrayList<PersonalFinance.Entry> rows=new ArrayList<>();for(PersonalFinance.Entry e:book.entries)if(month().equals(PersonalFinance.month(e.when))&&(selectedAccount==null||selectedAccount.equals(e.account)))rows.add(e);rows.sort((a,b)->{if(a.id.equals(focusedEntry))return b.id.equals(focusedEntry)?0:-1;if(b.id.equals(focusedEntry))return 1;return Long.compare(b.when,a.when);});int displayed=0;for(PersonalFinance.Entry e:rows){if(displayed++>=shown)break;LinearLayout c=card(root);title(c,(PersonalFinance.INCOME.equals(e.kind)?"درآمد • ":"هزینه • ")+currency(e.rial));label(c,PersonalFinance.Book.label(book.accounts,e.account)+" • "+PersonalFinance.Book.label(book.categories,e.category)+"\n"+PersianDateUtil.pretty(e.when));if(e.id.equals(focusedEntry))label(c,"نتیجهٔ جست‌وجو");if(!e.note.isEmpty())label(c,e.note);NexaStore.Reminder linked=FinanceReminderController.active(this,e.id);if(linked!=null)label(c,"یادآور مالی: "+PersianDateUtil.pretty(linked.whenMillis));button(c,"ویرایش",false,()->transaction(e));button(c,"حذف تراکنش",false,()->NexaOwnerQaPilotCapture.alert(this).setTitle("حذف این تراکنش؟").setMessage(currency(e.rial)).setNegativeButton("انصراف",null).setPositiveButton("حذف",(d,w)->{try{FinanceReminderController.delete(this,e.id);render();}catch(Exception ex){error(ex);}}).show());}
        if(rows.isEmpty())label(root,"در این نمایش تراکنشی ثبت نشده است.");
        if(rows.size()>shown){label(root,"نمایش "+shown+" از "+rows.size()+" تراکنش");button(root,"نمایش ۱۰۰ تراکنش دیگر",false,()->{shown+=100;render();});}
        LinearLayout reportActions=card(management);title(reportActions,"گزارش ماه");button(reportActions,"ذخیره گزارش Excel (.xlsx)",false,()->requestExport(EXPORT_XLSX));button(reportActions,"ذخیره گزارش PDF",false,()->requestExport(EXPORT_PDF));
        LinearLayout other=card(management);title(other,"بخش‌های مالی موجود");for(Class<?> page:new Class<?>[]{LedgerActivity.class,AssetsActivity.class,BillsActivity.class,SharedEntitiesActivity.class}){String label=page==LedgerActivity.class?"حسابداری بدهی و طلب":page==AssetsActivity.class?"دارایی‌ها":page==BillsActivity.class?"قبوض و اقساط":"دفتر مشترک";button(other,label,false,()->startActivity(new android.content.Intent(this,page)));}
        LinearLayout ac=card(management);title(ac,"حساب‌ها • گردش همین ماه");if(book.accounts.isEmpty())label(ac,"هنوز حسابی ایجاد نشده است.");for(PersonalFinance.Named n:book.accounts){PersonalFinance.Totals t=book.totals(month(),n.id,null);label(ac,n.name+" • درآمد "+currency(t.income)+"\nهزینه "+currency(t.expense)+"\nخالص گردش "+currency(t.net()));button(ac,"ویرایش نام حساب: "+n.name,false,()->nameDialog(true,n));}button(ac,"＋ حساب جدید",false,()->nameDialog(true,null));
        LinearLayout cat=card(management);title(cat,"دسته‌ها • گردش همین ماه");if(book.categories.isEmpty())label(cat,"هنوز دسته‌ای ایجاد نشده است.");for(PersonalFinance.Named n:book.categories){PersonalFinance.Totals t=book.totals(month(),null,n.id);label(cat,(n.id.equals(focusedCategory)?"نتیجهٔ جست‌وجو • ":"")+n.name+" • درآمد "+currency(t.income)+" • هزینه "+currency(t.expense));button(cat,"ویرایش نام دسته: "+n.name,false,()->nameDialog(false,n));}button(cat,"＋ دسته جدید",false,()->nameDialog(false,null));
    }
    private void applySearchTarget(){
        if(searchConsumed)return;
        searchConsumed=true;
        if(NexaStore.lockEnabled(this)&&!SecurityGate.isUnlocked())return;
        String id=getIntent().getStringExtra("nexa.search.finance_id"),kind=getIntent().getStringExtra("nexa.search.finance_kind");
        if(id==null||!id.matches("[A-Za-z0-9_-]{1,80}"))return;
        if("entry".equals(kind))for(PersonalFinance.Entry e:book.entries)if(e.id.equals(id)){
            monthAt=e.when;selectedAccount=e.account;focusedEntry=id;return;
        }
        if("account".equals(kind)&&!PersonalFinance.Book.label(book.accounts,id).isEmpty())selectedAccount=id;
        if("category".equals(kind)&&!PersonalFinance.Book.label(book.categories,id).isEmpty())focusedCategory=id;
    }
    private boolean exportAuthorized(long token){return !NexaStore.lockEnabled(this)||SecurityGate.matches(token);}
    private void requestExport(int format){
        if(book==null||pendingExportFormat!=0||exporting)return;
        long token=SecurityGate.token();if(!exportAuthorized(token)){Toast.makeText(this,"ابتدا برنامه را باز کنید.",Toast.LENGTH_LONG).show();return;}
        String m=month();String ext=format==EXPORT_XLSX?"xlsx":"pdf";
        NexaOwnerQaPilotCapture.alert(this,R03HomeUi.dark(this)?android.R.style.Theme_Material_Dialog_Alert:android.R.style.Theme_Material_Light_Dialog_Alert).setTitle("خروجی گزارش ماه "+m).setMessage("تمام تراکنش‌ها، حساب‌ها، دسته‌ها و شرح‌های این ماه در فایل قرار می‌گیرند. فایل گزارش رمزگذاری نشده است؛ محل ذخیره را خودتان انتخاب کنید. فیلتر نمایش حساب روی خروجی اثر ندارد. نسخه گزارش از اطلاعات ذخیره‌شده هنگام انتخاب مقصد تهیه می‌شود.").setNegativeButton("انصراف",null).setPositiveButton("انتخاب محل ذخیره",(d,w)->{
            if(!exportAuthorized(token)||exporting||pendingExportFormat!=0)return;
            pendingExportMonth=m;pendingExportFormat=format;pendingExportToken=token;
            Intent intent=new Intent(Intent.ACTION_CREATE_DOCUMENT);intent.addCategory(Intent.CATEGORY_OPENABLE);intent.setType(format==EXPORT_XLSX?PersonalFinanceReport.XLSX_MIME:"application/pdf");intent.putExtra(Intent.EXTRA_TITLE,"Nexa_Finance_"+m.replace('/','-')+"."+ext);
            try{startActivityForResult(intent,format);}catch(Exception e){pendingExportMonth=null;pendingExportFormat=0;pendingExportToken=0;Toast.makeText(this,"انتخاب محل ذخیره ناموفق بود.",Toast.LENGTH_LONG).show();}
        }).show();
    }
    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data){
        super.onActivityResult(requestCode,resultCode,data);
        if(requestCode!=EXPORT_XLSX&&requestCode!=EXPORT_PDF)return;
        if(pendingExportFormat!=requestCode)return;
        String m=pendingExportMonth;long token=pendingExportToken;pendingExportMonth=null;pendingExportFormat=0;pendingExportToken=0;
        if(resultCode!=RESULT_OK||data==null||data.getData()==null||m==null)return;
        Uri target=data.getData();if(!"content".equals(target.getScheme())||!exportAuthorized(token)){Toast.makeText(this,"خروجی ذخیره نشد؛ برنامه را باز و دوباره تلاش کنید.",Toast.LENGTH_LONG).show();return;}
        exporting=true;
        new Thread(()->{
            String result;
            try{
                PersonalFinanceReport export=new PersonalFinanceReport(PersonalFinanceStore.load(this),m);
                if(!exportAuthorized(token))throw new IllegalStateException("session expired");
                try(OutputStream output=getContentResolver().openOutputStream(target,"w")){
                    if(output==null)throw new java.io.IOException("No destination");
                    if(requestCode==EXPORT_XLSX)export.writeXlsx(output);else PersonalFinanceReportPdf.write(export,output);
                }
                result="گزارش ماه "+m+" ذخیره شد؛ "+export.total.count+" تراکنش.";
            }catch(Exception e){result="ذخیره گزارش ناموفق بود؛ ممکن است فایل ناقص ایجاد شده باشد.";}
            String finalResult=result;runOnUiThread(()->{exporting=false;Toast.makeText(getApplicationContext(),finalResult,Toast.LENGTH_LONG).show();});
        },"nexa-finance-report").start();
    }
    private LinearLayout form(){LinearLayout f=R03HomeUi.panel(this,false);f.setFocusableInTouchMode(true);return f;}
    private EditText field(LinearLayout f,String caption,String old,boolean number){label(f,caption);EditText e=UiKit.styleField(this,new EditText(this),caption);e.setBackground(R03HomeUi.field(this));e.setTextColor(R03HomeUi.text(this));e.setHintTextColor(R03HomeUi.muted(this));e.setInputType(number?InputType.TYPE_CLASS_NUMBER:InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);e.setText(old);f.addView(e,UiKit.matchWrap(this,3,5));return e;}
    private Spinner select(LinearLayout f,String title,List<String> items,int current){label(f,title);Spinner s=UiKit.styledSpinner(this);s.setBackground(R03HomeUi.field(this));s.setContentDescription(title);ArrayAdapter<String> a=new ArrayAdapter<String>(this,android.R.layout.simple_spinner_item,items){
        @Override public View getView(int p,View v,ViewGroup parent){TextView t=(TextView)super.getView(p,v,parent);t.setTextColor(R03HomeUi.text(PersonalFinanceActivity.this));t.setPadding(10,8,10,8);return t;}
        @Override public View getDropDownView(int p,View v,ViewGroup parent){TextView t=(TextView)super.getDropDownView(p,v,parent);t.setTextColor(R03HomeUi.text(PersonalFinanceActivity.this));t.setBackground(R03HomeUi.field(PersonalFinanceActivity.this));t.setPadding(10,10,10,10);return t;}
    };a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);s.setAdapter(a);s.setSelection(Math.max(0,current));f.addView(s,UiKit.matchWrap(this,3,5));return s;}
    private void dialog(String caption,LinearLayout f,Save save){ScrollView sc=new ScrollView(this);sc.addView(f);AlertDialog d=NexaOwnerQaPilotCapture.alert(this,R03HomeUi.dark(this)?android.R.style.Theme_Material_Dialog_Alert:android.R.style.Theme_Material_Light_Dialog_Alert).setTitle(caption).setView(sc).setNegativeButton("انصراف",null).setPositiveButton("ذخیره",null).create();d.setOnShowListener(x->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{try{save.run();d.dismiss();render();}catch(Exception ex){error(ex);}}));d.show();}
    interface Save{void run()throws Exception;}
    private void nameDialog(boolean account,PersonalFinance.Named old){LinearLayout f=form();EditText e=field(f,account?"نام حساب":"نام دسته",old==null?"":old.name,false);dialog(account?"حساب":"دسته",f,()->{String n=e.getText().toString();PersonalFinanceStore.update(this,b->{if(old==null)b.addName(account,PersonalFinance.id(),n);else b.rename(account,old.id,n);});});}
    private void budget(){LinearLayout f=form();String m=month();EditText amount=field(f,"مبلغ بودجه (صفر = بدون بودجه)",String.valueOf(book.budget(m)),true);Spinner units=select(f,"واحد",Arrays.asList("ریال","تومان"),0);dialog("بودجه ماه "+m,f,()->{long r=PersonalFinance.amount(amount.getText().toString(),units.getSelectedItemPosition()==1);PersonalFinanceStore.update(this,b->b.setBudget(m,r));});}
    private int index(List<PersonalFinance.Named> names,String id){for(int i=0;i<names.size();i++)if(names.get(i).id.equals(id))return i;return 0;}
    private List<String> names(List<PersonalFinance.Named> names){List<String> r=new ArrayList<>();for(PersonalFinance.Named x:names)r.add(x.name);return r;}
    /** One explicit prerequisite save for the first registration, never a transaction save. */
    private void registrationSetup(){
        final boolean needAccount=book.accounts.isEmpty(),needCategory=book.categories.isEmpty();
        if(!needAccount&&!needCategory){transaction(null);return;}
        LinearLayout f=form();
        label(f,"برای ثبت درآمد یا هزینه، مشخص کنید پول از کدام حساب جابه‌جا شده و مربوط به چه دسته‌ای است.");
        EditText account=null,category=null;
        if(needAccount){label(f,"حساب یعنی محل پول؛ مثل کارت بانکی یا نقدی.");account=field(f,"نام اولین حساب","",false);account.setContentDescription("نام اولین حساب");}
        else label(f,"حساب‌های قبلی آماده‌اند؛ در فرم ثبت انتخابشان می‌کنید.");
        if(needCategory){label(f,"دسته یعنی موضوع دریافت یا پرداخت؛ مثل خرید یا حقوق.");category=field(f,"نام اولین دسته","",false);category.setContentDescription("نام اولین دسته");}
        else label(f,"دسته‌های قبلی آماده‌اند؛ در فرم ثبت انتخابشان می‌کنید.");
        label(f,"با «ساخت و ادامه» فقط نام‌های تازه ذخیره می‌شوند. مبلغ یا تراکنشی هنوز ثبت نمی‌شود.");
        final EditText a=account,c=category;
        ScrollView sc=new ScrollView(this);sc.addView(f);
        long token=SecurityGate.token();
        AlertDialog d=NexaOwnerQaPilotCapture.alert(this,R03HomeUi.dark(this)?android.R.style.Theme_Material_Dialog_Alert:android.R.style.Theme_Material_Light_Dialog_Alert)
            .setTitle("آماده‌سازی اولین ثبت").setView(sc).setNegativeButton("انصراف",null).setPositiveButton("ساخت و ادامه",null).create();
        d.setOnShowListener(x->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            if(!exportAuthorized(token)){Toast.makeText(this,"ابتدا برنامه را باز کنید.",Toast.LENGTH_SHORT).show();return;}
            try{
                // Validate both names before touching the store; a failed second name cannot save the first.
                String an=needAccount?PersonalFinance.name(a.getText().toString()):null;
                String cn=needCategory?PersonalFinance.name(c.getText().toString()):null;
                PersonalFinanceStore.update(this,b->{
                    if(b.accounts.isEmpty()!=needAccount||b.categories.isEmpty()!=needCategory)
                        throw new IllegalArgumentException("دفتر تغییر کرده است؛ انصراف بزنید و ثبت را دوباره باز کنید.");
                    if(needAccount)b.addName(true,PersonalFinance.id(),an);
                    if(needCategory)b.addName(false,PersonalFinance.id(),cn);
                });
                d.dismiss();render();
                if(book!=null)transaction(null);
            }catch(Exception ex){error(ex);}
        }));
        d.show();
    }
    private void transaction(PersonalFinance.Entry old){
        if(book==null)return;
        if(book.accounts.isEmpty()||book.categories.isEmpty()){
            // A valid existing entry always has both definitions; never replace any existing entry.
            if(old==null)registrationSetup();else error(new IllegalArgumentException("اطلاعات حساب یا دستهٔ این تراکنش در دسترس نیست."));
            return;
        }
        LinearLayout f=form();List<PersonalFinance.Named> accounts=new ArrayList<>(book.accounts),categories=new ArrayList<>(book.categories);
        Spinner kind=select(f,"نوع تراکنش",Arrays.asList("هزینه","درآمد"),old!=null&&PersonalFinance.INCOME.equals(old.kind)?1:0);
        Spinner a=select(f,"حساب",names(accounts),old==null?0:index(accounts,old.account));Spinner cat=select(f,"دسته",names(categories),old==null?0:index(categories,old.category));EditText amount=field(f,"مبلغ",old==null?"":String.valueOf(old.rial),true);Spinner units=select(f,"واحد",Arrays.asList("ریال","تومان"),0);
        EditText desc=field(f,"شرح اختیاری",old==null?"":old.note,false);long now=System.currentTimeMillis();int[] j=PersianDateUtil.fromMillis(monthAt);long[] when={old!=null?old.when:(month().equals(PersonalFinance.month(now))?now:PersianDateUtil.toMillis(j[0],j[1],1,12,0))};Button date=R03HomeUi.button(this,PersianDateUtil.pretty(when[0]),false);date.setOnClickListener(v->PersianDatePickerHelper.pickDateTime(this,when[0],"تاریخ و زمان تراکنش",ms->{when[0]=ms;date.setText(PersianDateUtil.pretty(ms));}));f.addView(date,UiKit.matchWrap(this,5,4));
        // Opt-in suggestion only, local read; accepting changes the draft spinner, not the ledger.
        button(f,"پیشنهاد دسته (اختیاری)",false,()->{
            long token=SecurityGate.token();
            if(!exportAuthorized(token)){Toast.makeText(this,"ابتدا برنامه را باز کنید.",Toast.LENGTH_SHORT).show();return;}
            try{
                PersonalFinance.Book current=PersonalFinanceStore.load(this);
                FinanceCategorySuggestion.Hint hint=FinanceCategorySuggestion.find(current,accounts.get(a.getSelectedItemPosition()).id,kind.getSelectedItemPosition()==1?PersonalFinance.INCOME:PersonalFinance.EXPENSE,desc.getText().toString(),old==null?null:old.id);
                int target=-1;
                if(hint!=null)for(int i=0;i<categories.size();i++)if(categories.get(i).id.equals(hint.categoryId)){target=i;break;}
                if(target<0){Toast.makeText(this,"پیشنهاد مطمئن پیدا نشد؛ دسته را خودتان انتخاب کنید.",Toast.LENGTH_SHORT).show();return;}
                final int choice=target;
                String reason=hint.fromHistory?"شرح یکسان در سابقه همین حساب و نوع تراکنش":"نام کامل دسته در شرح";
                NexaOwnerQaPilotCapture.alert(this,R03HomeUi.dark(this)?android.R.style.Theme_Material_Dialog_Alert:android.R.style.Theme_Material_Light_Dialog_Alert)
                    .setTitle("پیشنهاد محلی دسته").setMessage(PersonalFinance.Book.label(current.categories,hint.categoryId)+"\nمبنا: "+reason+"\nفقط اطلاعات دفتر روی همین دستگاه بررسی شد. تا دکمه ذخیره تراکنش را نزنید، داده‌ای تغییر نمی‌کند.")
                    .setNegativeButton("انصراف",null).setPositiveButton("انتخاب در فرم",(d,w)->{if(exportAuthorized(token))cat.setSelection(choice);}).show();
            }catch(Exception e){error(e);}
        });
        final String id=old==null?PersonalFinance.id():old.id;
        NexaStore.Reminder existing=old==null?null:FinanceReminderController.active(this,id);
        CheckBox reminder=new CheckBox(this);reminder.setText("یادآور مالی اختیاری");reminder.setTextColor(R03HomeUi.text(this));reminder.setChecked(existing!=null);
        boolean[] reminderChanged={false};long[] due={existing==null?now+3600000L:existing.whenMillis};
        f.addView(reminder,UiKit.matchWrap(this,5,4));label(f,"اعلان فقط عنوان عمومی دارد؛ مبلغ و شرح در اعلان نمایش داده نمی‌شود.");
        Button remindDate=R03HomeUi.button(this,PersianDateUtil.pretty(due[0]),false);remindDate.setEnabled(reminder.isChecked());
        reminder.setOnCheckedChangeListener((b,on)->{reminderChanged[0]=true;remindDate.setEnabled(on);});
        remindDate.setOnClickListener(v->PersianDatePickerHelper.pickDateTime(this,due[0],"زمان یادآور مالی",ms->{due[0]=ms;reminderChanged[0]=true;remindDate.setText(PersianDateUtil.pretty(ms));}));
        f.addView(remindDate,UiKit.matchWrap(this,5,4));
        dialog(old==null?"ثبت تراکنش":"ویرایش تراکنش",f,()->{long r=PersonalFinance.amount(amount.getText().toString(),units.getSelectedItemPosition()==1);PersonalFinance.Entry e=new PersonalFinance.Entry(id,accounts.get(a.getSelectedItemPosition()).id,categories.get(cat.getSelectedItemPosition()).id,kind.getSelectedItemPosition()==1?PersonalFinance.INCOME:PersonalFinance.EXPENSE,r,when[0],desc.getText().toString());FinanceReminderController.save(this,e,reminderChanged[0],reminder.isChecked()?due[0]:null);monthAt=when[0];});
    }
}
