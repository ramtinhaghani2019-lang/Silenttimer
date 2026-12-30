package com.example.silenttimer;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.app.AlertDialog;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.GridLayout;
import android.widget.HorizontalScrollView;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.FrameLayout;
import java.text.DecimalFormat;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Editable, grouped portfolio. No online price is represented as verified Iranian consensus. */
public class AssetsActivity extends Activity {
    private static final int REQUEST_RECEIPT_IMAGE=8137, REQUEST_EXACT_RECEIPT_IMAGE=8139;
    private java.util.function.Consumer<AssetReceiptParser.Result> receiptFormCallback;
    private AssetReceiptParser.Result deferredReceiptResult;
    private boolean receiptReading=false,receiptForeground;
    private android.app.Dialog receiptReview;
    private String receiptExpectedAssetType="";
    private String receiptImportExplanation="";
    private int receiptImportTrustedCount=0;
    private LinearLayout list;
    private ScrollView assetsScroll;
    private TextView assetScreenTitle, holdingsCount;
    private View gearButton;
    private final Map<String,LinearLayout> assetsPages=new LinkedHashMap<>();
    private String assetPage="overview";
    private long receiptPageGeneration=0;
    // Screen-local state: keep expanded purchase groups when market refresh or onResume rebuilds cards.
    private final java.util.LinkedHashSet<String> expandedAssetGroups=new java.util.LinkedHashSet<>();
    // Purchase rows mirror the approved dark HTML: one expanded, the rest compact by default.
    // Explicit overrides persist across onResume, live quotes and Activity recreation.
    private final java.util.LinkedHashMap<String,Boolean> purchaseExpansion=new java.util.LinkedHashMap<>();
    private static final String STATE_PAGE="nexa_asset_page";
    private static final String STATE_SCROLL="nexa_asset_scroll";
    private static final String STATE_GROUPS="nexa_asset_open_groups";
    private static final String STATE_FILTER="nexa_asset_filter";
    private static final String STATE_PURCHASE_OPEN="nexa_asset_purchase_open";
    private static final String STATE_PURCHASE_CLOSED="nexa_asset_purchase_closed";
    private int deferredRestoreScroll=-1;
    private LinearLayout assetHistoryRows;
    private boolean assetsInitialized=false;
    private static final int REQUEST_ASSETS_UNLOCK=8138;
    private boolean awaitingAssetsUnlock=false;
    private boolean assetsUiReady=false;
    private boolean marketListenerRegistered=false;
    boolean waitingForSecurityUnlock(){return awaitingAssetsUnlock;}
    private void requestAssetsUnlock(){
        if(awaitingAssetsUnlock || isFinishing())return;
        awaitingAssetsUnlock=true;
        startActivityForResult(new Intent(this,UnlockActivity.class),REQUEST_ASSETS_UNLOCK);
    }
    private final Runnable marketUiListener=()->{
        if(marketListenerRegistered&&!isFinishing()&&(!NexaStore.lockEnabled(this)||SecurityGate.isUnlocked())){
            updateMarketText();render();
        }
    };
    private String pendingVoiceTitle;
    private GridLayout typeManagerList;
    private TextView summary,marketStatus,marketSource,marketFeedback,portfolioTotal,portfolioChange,marketHeaderFreshness;
    private LinearLayout marketRateContainer;
    private LinearLayout metricContainer,filterContainer;
    private int assetFilter=0;
    // Flat positions first; legacy hierarchical operations stay available on demand.
    private boolean groupedView=true; // Show each asset type once; expand to see individual purchases.
    private Button holdingsCardMode,holdingsListMode;
    private EditText usdToman;
    private final DecimalFormat df=new DecimalFormat("#,##0.###");
    private final DecimalFormat moneyFormat=new DecimalFormat("#,##0.##");
    private final List<String> standardTypes=new ArrayList<>();
    @Override protected void onCreate(Bundle b){super.onCreate(b);UiKit.applyWindow(this);
        // Enforce the same app lock on direct and exported ACTION_SEND entry points.
        if(NexaStore.lockEnabled(this) && !SecurityGate.isUnlocked()){
            getWindow().getDecorView().setVisibility(View.INVISIBLE);
            requestAssetsUnlock();
            return;
        }
        java.util.Collections.addAll(standardTypes,"طلای ۱۸ عیار","طلای ۲۴ عیار","نقره","مس","دلار","یورو","سکه تمام بهار آزادی","نیم‌سکه بهار آزادی","ربع‌سکه بهار آزادی","سکه گرمی","سکه امامی","اونس جهانی","سهام / بورس","سایر");
        groupedView=getSharedPreferences("nexa_assets_ui",MODE_PRIVATE).getBoolean("grouped_holdings",true);
        pendingVoiceTitle=getIntent().getStringExtra("voice_title");
        // Restore UI state only after Activity recreation; regular app switching keeps fields in memory.
        String restoredPage=b==null?null:b.getString(STATE_PAGE);
        int restoredScroll=b==null?0:b.getInt(STATE_SCROLL,0);
        if(b!=null){
            assetFilter=b.getInt(STATE_FILTER,0);
            java.util.ArrayList<String> open=b.getStringArrayList(STATE_GROUPS);
            if(open!=null)expandedAssetGroups.addAll(open);
            java.util.ArrayList<String> openedLots=b.getStringArrayList(STATE_PURCHASE_OPEN);
            if(openedLots!=null)for(String id:openedLots)purchaseExpansion.put(id,true);
            java.util.ArrayList<String> closedLots=b.getStringArrayList(STATE_PURCHASE_CLOSED);
            if(closedLots!=null)for(String id:closedLots)purchaseExpansion.put(id,false);
        }
        build();
        assetsUiReady=true;
        if(restoredPage!=null){
            openAssetsPage(restoredPage);
            deferredRestoreScroll=restoredScroll;
        }
        final long startupToken=SecurityGate.token();
        if(getIntent().getBooleanExtra("quick_add",false)){
            getIntent().removeExtra("quick_add");
            list.postDelayed(()->{
                if(isFinishing() || isDestroyed())return;
                if(NexaStore.lockEnabled(this) && !SecurityGate.isUnlocked())return;
                if(NexaStore.lockEnabled(this) && !SecurityGate.matches(startupToken))return;
                editForm(null);
            },250);
        }
        if(Intent.ACTION_SEND.equals(getIntent().getAction()) &&
            getIntent().getType()!=null && getIntent().getType().startsWith("image/")){
            Uri shared;
            if(android.os.Build.VERSION.SDK_INT>=33)
                shared=getIntent().getParcelableExtra(Intent.EXTRA_STREAM,Uri.class);
            else shared=(Uri)getIntent().getParcelableExtra(Intent.EXTRA_STREAM);
            if(shared!=null)list.post(()->{
                if(isFinishing() || isDestroyed())return;
                if(NexaStore.lockEnabled(this) && !SecurityGate.isUnlocked())return;
                if(NexaStore.lockEnabled(this) && !SecurityGate.matches(startupToken))return;
                readReceiptFromImage(shared);
            });
        }
    }
    /** A single compact scan control launches system picker. No extra workflow page. */
    private long receiptPickerToken;
    private void chooseReceiptImage(){chooseReceiptImage(false);}
    private void chooseReceiptImage(boolean exact){
        if(NexaStore.lockEnabled(this)&&!SecurityGate.isUnlocked())return;receiptPickerToken=SecurityGate.token();
        // Android 13+ system Photo Picker: photos appear directly, not DocumentsUI's "Open from" sidebar.
        Intent picker;
        if(android.os.Build.VERSION.SDK_INT>=33){
            picker=new Intent(android.provider.MediaStore.ACTION_PICK_IMAGES);
            picker.setType("image/*");
        }else{
            // Older Android versions: constrain selection to images, with no broad storage permission.
            picker=new Intent(Intent.ACTION_GET_CONTENT);
            picker.addCategory(Intent.CATEGORY_OPENABLE);
            picker.setType("image/*");
        }
        picker.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try{startActivityForResult(picker,exact?REQUEST_EXACT_RECEIPT_IMAGE:REQUEST_RECEIPT_IMAGE);}
        catch(Exception ex){
            // Graceful fallback when the device lacks Photo Picker.
            Intent backup=new Intent(Intent.ACTION_GET_CONTENT);
            backup.addCategory(Intent.CATEGORY_OPENABLE);
            backup.setType("image/*");
            try{startActivityForResult(backup,exact?REQUEST_EXACT_RECEIPT_IMAGE:REQUEST_RECEIPT_IMAGE);}
            catch(Exception ignored){Toast.makeText(this,"گالری تصاویر در دسترس نیست.",Toast.LENGTH_LONG).show();}
        }
    }
    @Override protected void onActivityResult(int request,int resultCode,Intent data){
        super.onActivityResult(request,resultCode,data);
        if(request==REQUEST_ASSETS_UNLOCK){
            awaitingAssetsUnlock=false;
            if(resultCode==RESULT_OK && SecurityGate.isUnlocked())recreate();
            else finish();
            return;
        }
        if(NexaStore.lockEnabled(this) && !SecurityGate.isUnlocked())return;
        if(request==REQUEST_RECEIPT_IMAGE||request==REQUEST_EXACT_RECEIPT_IMAGE){
            long requested=receiptPickerToken;receiptPickerToken=0;
            if(resultCode==RESULT_OK&&data!=null&&data.getData()!=null&&(!NexaStore.lockEnabled(this)||SecurityGate.matches(requested))){
                if(request==REQUEST_EXACT_RECEIPT_IMAGE){if("receipts".equals(assetPage)&&receiptFormCallback==null)readExactReceipt(data.getData());}
                else readReceiptFromImage(data.getData());
            }
        }
    }
    private void readExactReceipt(Uri uri){
        if(receiptReading||!"receipts".equals(assetPage)||receiptFormCallback!=null||
            (NexaStore.lockEnabled(this)&&!SecurityGate.isUnlocked()))return;
        final long token=SecurityGate.token();final long pageGeneration=receiptPageGeneration;
        final java.util.function.BooleanSupplier active=()->receiptForeground&&!isFinishing()&&!isDestroyed()
            &&"receipts".equals(assetPage)&&receiptPageGeneration==pageGeneration&&receiptFormCallback==null
            &&(!NexaStore.lockEnabled(this)||SecurityGate.matches(token));
        receiptReading=true;
        Toast.makeText(this,"در حال خواندن رسید…",Toast.LENGTH_SHORT).show();
        AssetReceiptOcr.readForReview(this,uri,"",(receipt,error,preview)->{
            receiptReading=false;if(!active.getAsBoolean())return;
            if(preview==null){Toast.makeText(this,"تصویر در دسترس نیست؛ دستی ثبت کنید.",Toast.LENGTH_LONG).show();return;}
            ReceiptLotScan.Suggestion suggested=ReceiptLotScan.suggest(receipt==null?"":receipt.rawText);
            if((receipt!=null&&receipt.isSale)||suggested.sale){
                Toast.makeText(this,"رسید فروش را از تاریخچه همان خرید ثبت کنید؛ این مسیر مخصوص خرید است.",Toast.LENGTH_LONG).show();return;
            }
            AssetReceiptParser.Result candidate=new AssetReceiptParser.Result();
            candidate.assetType=suggested.group;
            candidate.amountRial=suggested.amount;candidate.netQuantity=suggested.quantity;
            candidate.unitPriceRial=suggested.rate;candidate.cashFeeRial=suggested.fee;
            if(receipt!=null){
                candidate.hasDate=receipt.hasDate;candidate.jalaliYear=receipt.jalaliYear;
                candidate.jalaliMonth=receipt.jalaliMonth;candidate.jalaliDay=receipt.jalaliDay;
                candidate.hour=receipt.hour;candidate.minute=receipt.minute;candidate.tracking=receipt.tracking;
            }
            receiptReview=ReceiptReview.open(this,preview,candidate,"اعداد پیشنهادی اسکن قطعی نیستند.",
                "مبلغ رسید مستقل است؛ مبلغ و واحد پول را با تصویر مطابقت دهید. اگر اعداد خوانده نشده‌اند دستی وارد کنید.",true,reviewed->{
                    receiptReview=null;if(active.getAsBoolean()&&receiptLotUi!=null)receiptLotUi.scannedPurchase(reviewed);
                });
        });
    }
    private void readReceiptFromImage(Uri uri){
        if(receiptReading||(NexaStore.lockEnabled(this)&&!SecurityGate.isUnlocked()))return;
        final long receiptToken=SecurityGate.token();
        final java.util.function.Consumer<AssetReceiptParser.Result> target=receiptFormCallback;
        final String selected=receiptExpectedAssetType;
        receiptReading=true;
        Toast.makeText(this,"در حال خواندن رسید…",Toast.LENGTH_SHORT).show();
        AssetReceiptOcr.readForReview(this,uri,selected,(receipt,error,preview)->{
            receiptReading=false;
            if(!receiptForeground||target!=receiptFormCallback)return;
            if(isFinishing()||isDestroyed()||(NexaStore.lockEnabled(this)&&!SecurityGate.matches(receiptToken)))return;
            if(receipt==null || (receipt.recognizedCount()==0 &&
                    (receipt.rawText==null || receipt.rawText.trim().isEmpty()))){
                Toast.makeText(this,error==null?"رسید قابل خواندن نبود؛ اطلاعات را دستی وارد کن.":error,
                    Toast.LENGTH_LONG).show();return;
            }
            if(receipt.isSale){
                R03PlannerUi.plannerDialog(this).setTitle("رسید فروش")
                    .setMessage("این تصویر مربوط به فروش است؛ برای جلوگیری از ثبت اشتباه به‌عنوان خرید، اطلاعات را دستی بررسی کن.")
                    .setPositiveButton("بستن",null).show();return;
            }
            // Per-field monetary proof: import only reconciled numbers. Unlike the
            // previous all-or-nothing gate, an unreadable date or one fee does not
            // silently discard independently validated values.
            AssetReceiptImportPlan.Decision plan=
                AssetReceiptImportPlan.evaluate(receipt,selected);
            String caution=ReceiptQuality.warning(receipt.qualityIssue,plan.complete,plan.verifiedNumericFields);
            if(preview==null){
                Toast.makeText(this,"نمایش تصویر ممکن نیست. اطلاعات را دستی وارد کن.",Toast.LENGTH_LONG).show();return;
            }
            String detail=(receipt.straightened?"کجی تصویر برای خواندن اصلاح شد. ":"")+plan.explanation;
            receiptReview=ReceiptReview.open(this,preview,plan.trusted,caution,detail,reviewed->{
                receiptReview=null;
                java.util.function.BooleanSupplier active=()->receiptForeground&&!isFinishing()&&!isDestroyed()
                    &&target==receiptFormCallback&&(!NexaStore.lockEnabled(this)||SecurityGate.matches(receiptToken));
                if(!active.getAsBoolean())return;
                Runnable apply=()->{
                    if(!active.getAsBoolean())return;
                    boolean modified=!java.util.Arrays.equals(ReceiptReview.values(reviewed),ReceiptReview.values(plan.trusted));
                    receiptImportExplanation=modified?"اطلاعات دستی را با رسید تطبیق بده.":detail;
                    if(!reviewed.hasDate)receiptImportExplanation+=" تاریخ را در فرم تعیین کن.";
                    receiptImportTrustedCount=!modified&&caution.isEmpty()?plan.verifiedNumericFields:0;
                    if(target!=null)target.accept(reviewed);
                    else{deferredReceiptResult=reviewed;editForm(null);}
                };
                if(isReceiptDuplicate(plan.trusted)||isReceiptDuplicate(reviewed)){
                    AlertDialog confirm=R03PlannerUi.plannerDialog(this).setTitle("احتمال ثبت تکراری")
                        .setMessage("رسیدی با این مشخصات قبلاً ثبت شده است. فقط برای خرید جدید ادامه بده.")
                        .setPositiveButton("بررسی در فرم",(d,w)->apply.run())
                        .setNegativeButton("انصراف",null).create();
                    NexaQaCapturePolicy.protect(confirm.getWindow());
                    receiptReview=confirm;
                    confirm.setOnDismissListener(d->{if(receiptReview==d)receiptReview=null;});
                    confirm.show();
                }else apply.run();
            });
            receiptReview.setOnCancelListener(d->{if(receiptReview==d)receiptReview=null;});
        });
    }
    private boolean isReceiptDuplicate(AssetReceiptParser.Result receipt){
        for(NexaStore.AssetEntry item:NexaStore.assets(this)){
            if(!receipt.tracking.isEmpty() && item.note!=null &&
                item.note.contains("کد رسید: "+receipt.tracking))return true;
            // A loose match is a warning, not a silent denial.
            if(!receipt.netQuantity.isEmpty() && !receipt.unitPriceRial.isEmpty()){
                try {
                    double q=Double.parseDouble(receipt.netQuantity);
                    double p=Double.parseDouble(receipt.unitPriceRial)/10.0;
                    if(Math.abs(item.amount-q)<0.0000005 &&
                        Math.abs(item.buyUnitPrice-p)<0.02 &&
                        (receipt.assetType.isEmpty()||receipt.assetType.equals(item.type)))return true;
                }catch(NumberFormatException ignored){}
            }
        }
        return false;
    }
    private EditText field(String hint){return UiKit.styleField(this,new EditText(this),hint);}
    private Spinner picker(List<String> values){
        Spinner s=new Spinner(this,Spinner.MODE_DIALOG);
        s.setMinimumHeight(UiKit.dp(this,48));
        s.setBackground(R03PageUi.field(this));
        s.setContentDescription("انتخاب گزینه");
        ArrayAdapter<String> a=R03LifeUi.adapter(AssetsActivity.this,android.R.layout.simple_spinner_item,values);
        s.setAdapter(a);return s;
    }
    private void build(){
        ScrollView sc=new ScrollView(this);
        sc.setFillViewport(true);
        LinearLayout root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setPadding(UiKit.dp(this,16),UiKit.dp(this,14),UiKit.dp(this,16),UiKit.dp(this,28));
        root.setBackground(UiKit.screenBackground(this));
        sc.addView(root);
        // Header is moved into the page router at the end of build().
        root.addView(UiKit.header(this,"دارایی‌ها",v->finish()),UiKit.matchWrap(this,0,14));

        // One primary number, one secondary result. No duplicate market/portfolio banners.
        LinearLayout hero=NexaAssetsUi.hero(this);
        hero.addView(UiKit.muted(this,"ارزش روز خریدهای واحدی قبلی (بدون خرید مطابق رسید و صندوق مبلغی)"),UiKit.matchWrap(this,0,5));
        portfolioTotal=UiKit.title(this,"—");
        portfolioTotal.setTextSize(22f);
        portfolioTotal.setMaxLines(2);
        portfolioTotal.setTextColor(R03DocumentUi.tone(this,UiKit.TEXT));
        hero.addView(portfolioTotal,UiKit.matchWrap(this,0,9));
        portfolioChange=UiKit.muted(this,"سود یا زیان کل");
        portfolioChange.setTextSize(13f);
        hero.addView(portfolioChange);
        root.addView(hero,UiKit.matchWrap(this,0,14));

        // One primary action. Market refresh is an icon beside its own section title.
        Button add=UiKit.primaryButton(this,"＋  ثبت خرید جدید");
        add.setContentDescription("ثبت خرید جدید دارایی");
        add.setOnClickListener(v->editForm(null));
        root.addView(add,new LinearLayout.LayoutParams(-1,UiKit.dp(this,50)));

        LinearLayout listTitle=new LinearLayout(this);
        listTitle.setGravity(Gravity.CENTER_VERTICAL);
        listTitle.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        listTitle.addView(UiKit.sectionTitle(this,"دارایی‌های من"),new LinearLayout.LayoutParams(0,-2,1f));
        // Compact view selector replaces the large "فهرست ساده" action.
        LinearLayout viewSelector=new LinearLayout(this);
        viewSelector.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        viewSelector.setBackground(UiKit.rounded(this,R03HomeUi.subColor(this),12));
        holdingsCardMode=UiKit.secondaryButton(this,"کارتی");
        holdingsListMode=UiKit.secondaryButton(this,"لیستی");
        holdingsCardMode.setTextSize(11f);holdingsListMode.setTextSize(11f);
        holdingsCardMode.setOnClickListener(v->setGroupedAssets(true));
        holdingsListMode.setOnClickListener(v->setGroupedAssets(false));
        viewSelector.addView(holdingsCardMode,new LinearLayout.LayoutParams(0,-2,1f));
        viewSelector.addView(holdingsListMode,new LinearLayout.LayoutParams(0,-2,1f));
        listTitle.addView(viewSelector,new LinearLayout.LayoutParams(UiKit.dp(this,145),-2));
        updateHoldingsModeStyle();
        root.addView(listTitle,UiKit.matchWrap(this,0,8));
        filterContainer=new LinearLayout(this);
        filterContainer.setOrientation(LinearLayout.VERTICAL);
        root.addView(filterContainer,UiKit.matchWrap(this,0,10));
        list=new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        root.addView(list,UiKit.matchWrap(this,0,14));

        // Advanced reporting does not compete with the main task (viewing a purchase).
        LinearLayout report=new LinearLayout(this);
        report.setOrientation(LinearLayout.VERTICAL);
        metricContainer=new LinearLayout(this);
        metricContainer.setOrientation(LinearLayout.VERTICAL);
        report.addView(metricContainer,UiKit.matchWrap(this,0,8));
        summary=UiKit.muted(this,"");
        summary.setTextSize(13f);
        report.addView(summary);
        View assetReportSection=UiKit.collapsible(this,"asset_breakdown_199","گزارش مالی","بهای خرید و سود/زیان",2,false,report);
        root.addView(assetReportSection,UiKit.matchWrap(this,0,10));

        LinearLayout market=new LinearLayout(this);
        market.setOrientation(LinearLayout.VERTICAL);
        market.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        marketStatus=UiKit.muted(this,"");
        marketStatus.setTextSize(12f);
        market.addView(marketStatus,UiKit.matchWrap(this,2,8));
        marketRateContainer=new LinearLayout(this);
        marketRateContainer.setOrientation(LinearLayout.VERTICAL);
        marketRateContainer.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        market.addView(marketRateContainer,UiKit.matchWrap(this,0,8));
        marketSource=UiKit.muted(this,"");
        marketSource.setTextSize(11.5f);
        market.addView(marketSource,UiKit.matchWrap(this,0,11));
        Button history=UiKit.secondaryButton(this,"نمودار و تاریخچه نرخ‌ها");
        history.setTextSize(13f);
        history.setOnClickListener(v->showMarketHistory());
        market.addView(history,new LinearLayout.LayoutParams(-1,UiKit.dp(this,48)));
        Button alerts=UiKit.secondaryButton(this,"مدیریت هشدار قیمت");
        alerts.setTextSize(13f);
        alerts.setOnClickListener(v->showPriceAlertManager());
        market.addView(alerts,new LinearLayout.LayoutParams(-1,UiKit.dp(this,48)));
        marketFeedback=UiKit.muted(this,"");
        marketFeedback.setTextSize(12f);
        market.addView(marketFeedback,UiKit.matchWrap(this,5,0));
        LinearLayout modePanel=new LinearLayout(this);
        modePanel.setOrientation(LinearLayout.VERTICAL);
        List<String> modes=new ArrayList<>();
        java.util.Collections.addAll(modes,"خاموش (بدون دریافت)","دریافت دستی با دکمه تازه‌سازی","خودکار: ۵ دقیقه در برنامه، حدود ۴ بار در روز پس‌زمینه");
        Spinner mode=picker(modes);
        mode.setSelection(NexaStore.marketRefreshMode(this));
        mode.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){
            public void onNothingSelected(android.widget.AdapterView<?> p){}
            public void onItemSelected(android.widget.AdapterView<?> p,View v,int position,long id){
                NexaStore.setMarketRefreshMode(AssetsActivity.this,position);
                MarketRefreshScheduler.sync(AssetsActivity.this);
            }
        });
        modePanel.addView(UiKit.fieldLabel(this,"روش دریافت قیمت"),UiKit.matchWrap(this,0,5));
        modePanel.addView(mode,UiKit.matchWrap(this,0,5));
        modePanel.addView(UiKit.muted(this,"به‌روزرسانی پس‌زمینه به محدودیت‌های باتری و اینترنت اندروید وابسته است؛ ساعت دقیق تضمین نمی‌شود."),UiKit.matchWrap(this,5,0));
        market.addView(UiKit.collapsible(this,"asset_market_mode_207","تنظیمات دریافت نرخ","",3,false,modePanel),UiKit.matchWrap(this,10,0));
        LinearLayout assetMarketSection=UiKit.collapsible(this,"market_controls_176","نرخ‌های بازار","ارز، طلا و سکه • آخرین قیمت‌ها",5,false,market);
        // Header-level refresh stays visible when rates are collapsed and does not open the panel.
        LinearLayout marketHeader=(LinearLayout)assetMarketSection.getChildAt(0);
        TextView marketHeading=(TextView)marketHeader.getChildAt(0);
        marketHeader.removeViewAt(0);
        LinearLayout titleStack=new LinearLayout(this);
        titleStack.setOrientation(LinearLayout.VERTICAL);
        titleStack.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        titleStack.addView(marketHeading);
        marketHeaderFreshness=UiKit.muted(this,"هنوز دریافت نشده");
        marketHeaderFreshness.setTextSize(11f);
        marketHeaderFreshness.setMaxLines(1);
        titleStack.addView(marketHeaderFreshness,UiKit.matchWrap(this,1,0));
        marketHeader.addView(titleStack,0,new LinearLayout.LayoutParams(0,-2,1f));
        Button compactRefresh=UiKit.secondaryButton(this,"⟳");
        compactRefresh.setTextSize(22f);compactRefresh.setTextColor(R03DocumentUi.tone(this,UiKit.GOLD));
        compactRefresh.setContentDescription("به‌روزرسانی نرخ‌های بازار");
        compactRefresh.setOnClickListener(v->refreshMarket(compactRefresh));
        marketHeader.addView(compactRefresh,1,new LinearLayout.LayoutParams(UiKit.dp(this,48),UiKit.dp(this,48)));
        root.addView(assetMarketSection,UiKit.matchWrap(this,0,10));

        // Category management retains all legacy commands, but does not clutter the portfolio.
        LinearLayout typesBody=new LinearLayout(this);
        typesBody.setOrientation(LinearLayout.VERTICAL);
        LinearLayout typeHead=new LinearLayout(this);
        typeHead.setGravity(Gravity.CENTER_VERTICAL);
        typeHead.addView(UiKit.sectionTitle(this,"دسته‌بندی دارایی‌ها"),new LinearLayout.LayoutParams(0,-2,1f));
        Button typePlus=UiKit.addIconButton(this);
        typePlus.setOnClickListener(v->addAssetTypeDialog());
        typeHead.addView(typePlus,new LinearLayout.LayoutParams(UiKit.dp(this,48),UiKit.dp(this,48)));
        typesBody.addView(typeHead);
        typeManagerList=new GridLayout(this);
        typeManagerList.setColumnCount(getResources().getDisplayMetrics().widthPixels/getResources().getDisplayMetrics().density>=390?3:2);
        typesBody.addView(typeManagerList);
        Button typeInfo=UiKit.secondaryButton(this,"راهنمای دسته‌بندی‌ها");
        typeInfo.setOnClickListener(v->R03PlannerUi.plannerDialog(this).setTitle("راهنمای انواع دارایی").setMessage("دسته‌بندی برای مرتب‌کردن خریدهاست. نوع جدید را اینجا اضافه کنید تا خریدها و گزارش‌ها یکدست بمانند.").setPositiveButton("بستن",null).show());
        typesBody.addView(typeInfo,UiKit.matchWrap(this,10,0));
        Button typeManager=UiKit.secondaryButton(this,"مدیریت دسته‌بندی‌ها");
        typeManager.setOnClickListener(v->{
            android.view.ViewGroup parent=(android.view.ViewGroup)typesBody.getParent();
            if(parent!=null)parent.removeView(typesBody);
            renderAssetTypes();
            ScrollView box=new ScrollView(this);
            box.addView(typesBody);
            R03PlannerUi.plannerDialog(this).setTitle("دسته‌بندی دارایی‌ها").setView(box).setNegativeButton("بستن",null).show();
        });
        root.addView(typeManager,UiKit.matchWrap(this,0,10));
        // Split the previous extra-long page into native, separately navigable sections.
        // Reuse each legacy view and data source rather than forking finance/storage logic.
        root.removeAllViews();
        LinearLayout top=new LinearLayout(this);
        top.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        Button goBack=UiKit.secondaryButton(this,"‹");
        goBack.setContentDescription("بازگشت از بخش دارایی‌ها");
        goBack.setOnClickListener(v->{if("overview".equals(assetPage))finish();else openAssetsPage("overview");});
        assetScreenTitle=UiKit.title(this,"دارایی‌های من");
        assetScreenTitle.setTextSize(22f);
        top.addView(assetScreenTitle,new LinearLayout.LayoutParams(0,UiKit.dp(this,52),1f));
        Button gear=UiKit.secondaryButton(this,"⚙");
        gear.setContentDescription("تنظیمات اختصاصی دارایی‌ها");
        gear.setTextColor(R03DocumentUi.tone(this,UiKit.GOLD));gear.setTextSize(22f);
        gear.setOnClickListener(v->openAssetsPage("settings"));
        gearButton=gear;
        top.addView(gear,new LinearLayout.LayoutParams(UiKit.dp(this,48),UiKit.dp(this,48)));
        top.addView(goBack,new LinearLayout.LayoutParams(UiKit.dp(this,48),UiKit.dp(this,48)));
        root.addView(top,UiKit.matchWrap(this,0,13));
        assetsScroll=sc;

        LinearLayout home=page("overview");
        moveTo(hero,home,UiKit.matchWrap(this,0,13));
        moveTo(add,home,new LinearLayout.LayoutParams(-1,UiKit.dp(this,50)));
        TextView shortcutLabel=UiKit.sectionTitle(this,"دسترسی سریع");
        home.addView(shortcutLabel,UiKit.matchWrap(this,16,10));
        LinearLayout first=new LinearLayout(this);first.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        first.addView(assetShortcut("سبد دارایی","موجودی و خریدها","assets","holdings"),new LinearLayout.LayoutParams(0,UiKit.dp(this,108),1f));
        first.addView(assetShortcut("سوابق","تاریخچه خرید و فروش","history","history"),tileSecond());
        home.addView(first,UiKit.matchWrap(this,0,8));
        LinearLayout second=new LinearLayout(this);second.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        second.addView(assetShortcut("قیمت بازار","نرخ‌ها و نمودار","ounce","market"),new LinearLayout.LayoutParams(0,UiKit.dp(this,108),1f));
        second.addView(assetShortcut("گزارش‌ها","بهای خرید و سود","docs","reports"),tileSecond());
        home.addView(second,UiKit.matchWrap(this,0,16));
        Button cashFund=UiKit.secondaryButton(this,"صندوق درآمد ثابت مبلغی");
        cashFund.setOnClickListener(v->openAssetsPage("funds"));
        home.addView(cashFund,UiKit.matchWrap(this,0,5));
        receiptShortcut(home,"ثبت و سوابق خرید مطابق رسید");
        home.addView(UiKit.muted(this,"صندوق‌هایی که فقط مبلغ کل را نشان می‌دهند؛ بدون تعداد یا قیمت واحد."),UiKit.matchWrap(this,0,12));
        holdingsCount=UiKit.muted(this,"سابقه خرید و جزئیات دارایی‌های شما در بخش سبد دارایی قابل مشاهده است.");
        // Avoid explanatory boilerplate in the first viewport; counts live in the history screen.

        LinearLayout holdings=page("holdings");
        Button holdingFund=UiKit.secondaryButton(this,"صندوق‌های مبلغی (جداگانه)");
        holdingFund.setOnClickListener(v->openAssetsPage("funds"));
        holdings.addView(holdingFund,UiKit.matchWrap(this,0,8));
        receiptShortcut(holdings,"خریدهای مطابق رسید (مبلغ و مقدار دقیق)");
        moveTo(listTitle,holdings,UiKit.matchWrap(this,0,8));
        moveTo(filterContainer,holdings,UiKit.matchWrap(this,0,10));
        moveTo(list,holdings,UiKit.matchWrap(this,0,14));
        Button holdingAdd=UiKit.secondaryButton(this,"＋  ثبت خرید جدید");
        holdingAdd.setOnClickListener(v->editForm(null));
        holdings.addView(holdingAdd,UiKit.matchWrap(this,0,11));

        LinearLayout historyPage=page("history");
        historyPage.addView(UiKit.sectionTitle(this,"سوابق دارایی‌ها"),UiKit.matchWrap(this,0,7));
        historyPage.addView(UiKit.muted(this,"این سوابق مربوط به خریدهای واحدی قبلی است؛ سوابق رسیدها جداست."),UiKit.matchWrap(this,0,7));
        Button fundHistory=UiKit.secondaryButton(this,"سوابق صندوق‌های مبلغی");
        fundHistory.setOnClickListener(v->openAssetsPage("funds"));
        historyPage.addView(fundHistory,UiKit.matchWrap(this,0,8));
        receiptShortcut(historyPage,"سوابق دقیق خرید و فروش رسیدها");
        historyPage.addView(UiKit.muted(this,"رویدادهای خرید و فروش و جزئیات موجودی‌ها بر اساس اطلاعات ذخیره‌شده Nexa."),UiKit.matchWrap(this,0,12));
        assetHistoryRows=new LinearLayout(this);
        assetHistoryRows.setOrientation(LinearLayout.VERTICAL);
        historyPage.addView(assetHistoryRows,UiKit.matchWrap(this,0,8));

        LinearLayout reports=page("reports");
        reports.addView(UiKit.sectionTitle(this,"گزارش و تحلیل دارایی‌ها"),UiKit.matchWrap(this,0,8));
        reports.addView(UiKit.muted(this,"ارزش روز، بهای تمام‌شده و سود فروش‌ها از معاملات ذخیره‌شده محاسبه می‌شوند."),UiKit.matchWrap(this,0,9));
        moveTo(report,reports,UiKit.matchWrap(this,0,10));
        reports.addView(UiKit.muted(this,"این گزارش مربوط به خریدهای واحدی قبلی است؛ خرید مطابق رسید و صندوق مبلغی جداست."),UiKit.matchWrap(this,0,7));
        Button fundReport=UiKit.secondaryButton(this,"گزارش صندوق‌های مبلغی");
        fundReport.setOnClickListener(v->openAssetsPage("funds"));
        reports.addView(fundReport,UiKit.matchWrap(this,0,8));
        receiptShortcut(reports,"گزارش خریدهای مطابق رسید (جداگانه)");

        LinearLayout fundPage=page("funds");
        cashFundUi=new CashValueFundUi(this,fundPage);
        receiptLotUi=new ReceiptLotUi(this,page("receipts"),this::assetTypeValues,()->chooseReceiptImage(true));
        LinearLayout prices=page("market");
        LinearLayout priceHead=new LinearLayout(this);
        priceHead.setGravity(Gravity.CENTER_VERTICAL);priceHead.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        TextView priceTitle=UiKit.sectionTitle(this,"قیمت‌های بازار");
        priceHead.addView(priceTitle,new LinearLayout.LayoutParams(0,-2,1f));
        Button refresh=UiKit.secondaryButton(this,"⟳");
        refresh.setContentDescription("تازه‌سازی قیمت بازار");
        refresh.setTextColor(R03DocumentUi.tone(this,UiKit.GOLD));refresh.setTextSize(23f);
        refresh.setOnClickListener(v->refreshMarket(refresh));
        priceHead.addView(refresh,new LinearLayout.LayoutParams(UiKit.dp(this,48),UiKit.dp(this,48)));
        prices.addView(priceHead,UiKit.matchWrap(this,0,12));
        moveTo(market,prices,UiKit.matchWrap(this,0,12));
        // Refresh mode is a settings concern: move its actual control, not a second copy.
        market.removeViewAt(market.getChildCount()-1);

        LinearLayout settings=page("settings");
        settings.addView(UiKit.sectionTitle(this,"تنظیمات دارایی‌ها"),UiKit.matchWrap(this,0,7));
        settings.addView(UiKit.muted(this,"این تنظیمات فقط به دارایی‌ها مربوط‌اند و تنظیمات عمومی Nexa را تغییر نمی‌دهند."),UiKit.matchWrap(this,0,14));
        settings.addView(UiKit.sectionTitle(this,"دسته‌بندی دارایی‌ها"),UiKit.matchWrap(this,0,8));
        moveTo(typeManager,settings,UiKit.matchWrap(this,0,12));
        settings.addView(UiKit.sectionTitle(this,"دریافت قیمت بازار"),UiKit.matchWrap(this,4,8));
        moveTo(modePanel,settings,UiKit.matchWrap(this,0,12));
        settings.addView(UiKit.sectionTitle(this,"چیدمان سبد دارایی"),UiKit.matchWrap(this,10,7));
        Button groupedPref=UiKit.secondaryButton(this,"نمایش خریدها به‌صورت گروه‌بندی‌شده");
        groupedPref.setOnClickListener(v->{setGroupedAssets(!groupedView);
            groupedPref.setText(groupedView?"✓ گروه‌بندی دارایی‌ها فعال است":"نمایش به‌صورت لیستی");});
        groupedPref.setText(groupedView?"✓ گروه‌بندی دارایی‌ها فعال است":"نمایش به‌صورت لیستی");
        settings.addView(groupedPref,UiKit.matchWrap(this,0,9));
        settings.addView(UiKit.muted(this,"واحد نمایش مبلغ معاملات جدید: ریال. تبدیل از ذخیره قدیمی تومانی به شکل عددی انجام می‌شود."),UiKit.matchWrap(this,8,10));
        Button allAlerts=UiKit.secondaryButton(this,"مدیریت هشدارهای قیمت دارایی‌ها");
        allAlerts.setOnClickListener(v->showPriceAlertManager());
        settings.addView(allAlerts,UiKit.matchWrap(this,0,7));

        LinearLayout screen=new LinearLayout(this);
        screen.setOrientation(LinearLayout.VERTICAL);
        screen.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        screen.setBackground(UiKit.screenBackground(this));
        assetsScroll=sc;
        screen.addView(sc,new LinearLayout.LayoutParams(-1,0,1f));
        LinearLayout bottom=NexaPrimaryNav.render(this);
        LinearLayout.LayoutParams np=UiKit.matchWrap(this);
        np.setMargins(UiKit.dp(this,12),0,UiKit.dp(this,12),UiKit.dp(this,9));
        screen.addView(bottom,np);
        setContentView(screen);
        assetsInitialized=true;
        openAssetsPage("overview");
        renderAssetTypes();
        render();
        updateMarketText();
    }
    private LinearLayout page(String key){
        LinearLayout panel=new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);panel.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        panel.setVisibility(View.GONE);
        assetsPages.put(key,panel);
        // Both the HTML concept and the native screen show one panel at a time.
        ((ViewGroup)assetsScroll.getChildAt(0)).addView(panel,UiKit.matchWrap(this,0,10));
        return panel;
    }
    private void moveTo(View child,LinearLayout dest,LinearLayout.LayoutParams lp){
        if(child.getParent() instanceof ViewGroup)((ViewGroup)child.getParent()).removeView(child);
        dest.addView(child,lp);
    }
    private LinearLayout.LayoutParams tileSecond(){
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,UiKit.dp(this,108),1f);
        lp.rightMargin=UiKit.dp(this,9);return lp;
    }
    private View assetShortcut(String title,String hint,String icon,String destination){
        LinearLayout tile=UiKit.cardLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);tile.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        tile.setPadding(UiKit.dp(this,12),UiKit.dp(this,12),UiKit.dp(this,12),UiKit.dp(this,9));
        tile.addView(new NexaOutlineIcon(this,icon,R03HomeUi.accent(this)),new LinearLayout.LayoutParams(UiKit.dp(this,25),UiKit.dp(this,25)));
        TextView name=UiKit.sectionTitle(this,title);name.setTextSize(14.5f);
        tile.addView(name,UiKit.matchWrap(this,5,0));
        TextView subtitle=UiKit.muted(this,hint);subtitle.setTextSize(10.5f);subtitle.setMaxLines(2);
        tile.addView(subtitle,UiKit.matchWrap(this,3,0));
        tile.setContentDescription(title+"؛ "+hint);
        tile.setClickable(true);tile.setFocusable(true);
        UiKit.touchFeedback(this,tile,UiKit.GOLD,16);
        tile.setOnClickListener(v->openAssetsPage(destination));
        return tile;
    }
    private void updateHoldingsModeStyle(){
        if(holdingsCardMode==null||holdingsListMode==null)return;
        
        
        R03LifeUi.tab(this,holdingsCardMode,groupedView);
        R03LifeUi.tab(this,holdingsListMode,!groupedView);
        holdingsCardMode.setContentDescription("نمای کارتی"+(groupedView?"، انتخاب‌شده":""));
        holdingsListMode.setContentDescription("نمای لیستی"+(!groupedView?"، انتخاب‌شده":""));
    }
    private void setGroupedAssets(boolean grouped){
        groupedView=grouped;
        getSharedPreferences("nexa_assets_ui",MODE_PRIVATE).edit().putBoolean("grouped_holdings",grouped).apply();
        updateHoldingsModeStyle();
        render();
    }
    ResumeRoutePolicy.Route captureExpiredRoute(){
        ResumeRoutePolicy.AssetTab t;
        switch(assetPage){
            case "holdings":t=ResumeRoutePolicy.AssetTab.HOLDINGS;break;
            case "history":t=ResumeRoutePolicy.AssetTab.HISTORY;break;
            case "reports":t=ResumeRoutePolicy.AssetTab.REPORTS;break;
            case "settings":t=ResumeRoutePolicy.AssetTab.SETTINGS;break;
            case "funds":t=ResumeRoutePolicy.AssetTab.CASH_FUNDS;break;
            case "receipts":t=ResumeRoutePolicy.AssetTab.RECEIPTS;break;
            case "market":t=ResumeRoutePolicy.AssetTab.MARKET;break;
            default:t=ResumeRoutePolicy.AssetTab.OVERVIEW;
        }
        return ResumeRoutePolicy.Route.assets(t,assetsScroll==null?0:Math.max(0,assetsScroll.getScrollY()));
    }
    void applyExpiredRoute(ResumeRoutePolicy.Route route,long token){
        NexaResumeCoordinator.diagnostic(this,"apply-assets ready="+assetsUiReady+" initialized="+assetsInitialized+" valid="+SecurityGate.matches(token));
        if(!assetsUiReady||!SecurityGate.matches(token)||route.page!=ResumeRoutePolicy.Page.ASSETS)return;
        String tab=route.tab==ResumeRoutePolicy.AssetTab.CASH_FUNDS?"funds":route.tab.name().toLowerCase(java.util.Locale.ROOT);
        openAssetsPage(tab);
        if(assetsScroll!=null)assetsScroll.post(()->{if(!isFinishing()&&SecurityGate.matches(token)&&tab.equals(assetPage))assetsScroll.scrollTo(0,route.scroll);});
    }
    private CashValueFundUi cashFundUi;
    private ReceiptLotUi receiptLotUi;
    private void receiptShortcut(LinearLayout panel,String label){
        Button btn=UiKit.secondaryButton(this,label);btn.setOnClickListener(v->openAssetsPage("receipts"));panel.addView(btn,UiKit.matchWrap(this,0,8));
    }
    private void openAssetsPage(String destination){
        if(!assetsInitialized)return;
        if(!assetsPages.containsKey(destination))destination="overview";
        receiptPageGeneration++;assetPage=destination;
        for(Map.Entry<String,LinearLayout> page:assetsPages.entrySet())
            page.getValue().setVisibility(page.getKey().equals(destination)?View.VISIBLE:View.GONE);
        String title="overview".equals(destination)?"دارایی‌های من":
            "funds".equals(destination)?"صندوق‌های مبلغی":
            "receipts".equals(destination)?"ثبت مطابق رسید":
            "holdings".equals(destination)?"سبد دارایی‌ها":
            "history".equals(destination)?"سوابق دارایی‌ها":
            "market".equals(destination)?"قیمت بازار":
            "reports".equals(destination)?"گزارش دارایی‌ها":"تنظیمات دارایی‌ها";
        if(assetScreenTitle!=null)assetScreenTitle.setText(title);
        if(gearButton!=null)gearButton.setVisibility("overview".equals(destination)?View.VISIBLE:View.GONE);
        if("funds".equals(destination)&&cashFundUi!=null)cashFundUi.render();
        if("receipts".equals(destination)&&receiptLotUi!=null)receiptLotUi.render();
        if("history".equals(destination))renderAssetHistory();
        if("market".equals(destination))updateMarketText();
        if(assetsScroll!=null)assetsScroll.post(()->assetsScroll.scrollTo(0,0));
    }
    private void renderAssetHistory(){
        if(assetHistoryRows==null)return;
        assetHistoryRows.removeAllViews();
        assetHistoryRows.addView(UiKit.sectionTitle(this,"فروش‌های ثبت‌شده با تاریخ واقعی"),UiKit.matchWrap(this,0,7));
        renderDatedUnitSales(assetHistoryRows,null);
        List<NexaStore.HistoryItem> events=new ArrayList<>();
        for(NexaStore.HistoryItem h:NexaStore.history(this))if("دارایی".equals(h.type))events.add(h);
        if(!events.isEmpty()){
            assetHistoryRows.addView(UiKit.sectionTitle(this,"رویدادهای اخیر (زمان ثبت)"),UiKit.matchWrap(this,0,7));
            int shown=0;
            for(NexaStore.HistoryItem event:events){
                if(shown++>=30)break;
                LinearLayout eventCard=UiKit.cardLayout(this);
                TextView eventLabel=UiKit.muted(this,event.text==null?"رویداد دارایی":event.text);
                eventLabel.setTextSize(13f);eventLabel.setMaxLines(3);
                eventCard.addView(eventLabel);
                eventCard.addView(UiKit.muted(this,PersianDateUtil.pretty(event.time)),UiKit.matchWrap(this,5,0));
                assetHistoryRows.addView(eventCard,UiKit.matchWrap(this,0,7));
            }
        }
        assetHistoryRows.addView(UiKit.sectionTitle(this,"خریدهای ثبت‌شده"),UiKit.matchWrap(this,14,8));
        List<NexaStore.AssetEntry> entries=new ArrayList<>(NexaStore.assets(this));
        java.util.Collections.sort(entries,(a,b)->Long.compare(b.buyDate,a.buyDate));
        if(entries.isEmpty()){
            assetHistoryRows.addView(UiKit.muted(this,"هنوز خریدی ثبت نشده است."));return;
        }
        for(NexaStore.AssetEntry x:entries){
            LinearLayout card=UiKit.cardLayout(this);
            card.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);card.setPadding(UiKit.dp(this,13),UiKit.dp(this,12),UiKit.dp(this,13),UiKit.dp(this,12));
            LinearLayout head=new LinearLayout(this);head.setGravity(Gravity.CENTER_VERTICAL);
            head.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            head.addView(new NexaOutlineIcon(this,AssetVisualPolicy.iconFor(x.type),R03HomeUi.accent(this)),
                new LinearLayout.LayoutParams(UiKit.dp(this,26),UiKit.dp(this,26)));
            TextView title=UiKit.sectionTitle(this,x.type+" • "+PersianDateUtil.pretty(x.buyDate));
            title.setTextSize(14f);title.setMaxLines(2);
            LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(0,-2,1f);
            tp.rightMargin=UiKit.dp(this,9);head.addView(title,tp);
            card.addView(head);
            card.addView(UiKit.muted(this,"باقی‌مانده: "+persian(AssetPurchaseMath.quantityText(x.amount))+" "+assetUnit(x.type)),UiKit.matchWrap(this,8,3));
            card.addView(UiKit.muted(this,"بهای خرید: "+money(cost(x),assetMoneyUnit(x))),UiKit.matchWrap(this,0,7));
            card.setClickable(true);card.setFocusable(true);
            card.setContentDescription("جزئیات خرید "+x.type);
            card.setOnClickListener(v->showAssetDetails(x));
            assetHistoryRows.addView(card,UiKit.matchWrap(this,0,9));
        }
    }
    @Override public void onBackPressed(){
        if(!"overview".equals(assetPage)){openAssetsPage("overview");return;}
        super.onBackPressed();
    }
    @Override protected void onSaveInstanceState(Bundle out){
        out.putString(STATE_PAGE,assetPage);
        out.putInt(STATE_FILTER,assetFilter);
        out.putInt(STATE_SCROLL,assetsScroll==null?0:assetsScroll.getScrollY());
        out.putStringArrayList(STATE_GROUPS,new java.util.ArrayList<>(expandedAssetGroups));
        java.util.ArrayList<String> openLots=new java.util.ArrayList<>(),closedLots=new java.util.ArrayList<>();
        for(Map.Entry<String,Boolean> state:purchaseExpansion.entrySet()){
            if(Boolean.TRUE.equals(state.getValue()))openLots.add(state.getKey());
            else closedLots.add(state.getKey());
        }
        out.putStringArrayList(STATE_PURCHASE_OPEN,openLots);
        out.putStringArrayList(STATE_PURCHASE_CLOSED,closedLots);
        super.onSaveInstanceState(out);
    }
    @Override protected void onResume(){
        super.onResume();
        receiptForeground=true;
        if(NexaStore.lockEnabled(this) && !SecurityGate.isUnlocked()){
            getWindow().getDecorView().setVisibility(View.INVISIBLE);
            if(assetsUiReady&&NexaApplication.resumeExpiredPage(this))return;
            requestAssetsUnlock();
            return;
        }
        if(!assetsUiReady)return;
        getWindow().getDecorView().setVisibility(View.VISIBLE);
        MarketDataHelper.addMarketListener(marketUiListener);
        marketListenerRegistered=true;
        if(list!=null){
        updateMarketText();
        // Application-wide scheduler fetches while the app is foregrounded on ANY page.
        // This Activity only renders the last trusted shared snapshot and offers manual refresh.
        render();
    }}
    @Override protected void onPause(){
        receiptForeground=false;
        if(receiptReview!=null){receiptReview.dismiss();receiptReview=null;}
        if(marketListenerRegistered){
            MarketDataHelper.removeMarketListener(marketUiListener);
            marketListenerRegistered=false;
        }
        super.onPause();
    }
    private List<String> assetTypeValues(){List<String> out=new ArrayList<>(standardTypes);for(String x:NexaStore.assetTypes(this))if(!out.contains(x))out.add(x);for(NexaStore.AssetEntry x:NexaStore.assets(this))if(!out.contains(x.type))out.add(x.type);return out;}
    private void renderAssetTypes(){
        if(typeManagerList==null)return;
        typeManagerList.removeAllViews();
        int columns=typeManagerList.getColumnCount();
        int available=getResources().getDisplayMetrics().widthPixels-UiKit.dp(this,72);
        int cellWidth=Math.max(UiKit.dp(this,90),available/columns-UiKit.dp(this,8));
        for(String t:assetTypeValues()){
            LinearLayout chip=new LinearLayout(this);
            chip.setOrientation(LinearLayout.VERTICAL);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(UiKit.dp(this,5),UiKit.dp(this,9),UiKit.dp(this,5),UiKit.dp(this,9));
            chip.setBackground(UiKit.field(this));
            chip.setMinimumHeight(UiKit.dp(this,78));
            chip.addView(new NexaOutlineIcon(this,AssetVisualPolicy.iconFor(t),R03HomeUi.accent(this)),
                new LinearLayout.LayoutParams(UiKit.dp(this,25),UiKit.dp(this,25)));
            TextView caption=UiKit.muted(this,t);
            caption.setTextSize(11.5f);caption.setGravity(Gravity.CENTER);
            caption.setSingleLine(false);caption.setMaxLines(3);
            chip.addView(caption,UiKit.matchWrap(this,6,0));
            GridLayout.LayoutParams lp=new GridLayout.LayoutParams();
            lp.width=cellWidth;lp.height=GridLayout.LayoutParams.WRAP_CONTENT;
            lp.setMargins(UiKit.dp(this,3),UiKit.dp(this,3),UiKit.dp(this,3),UiKit.dp(this,3));
            typeManagerList.addView(chip,lp);
        }
    }
    private void addAssetTypeDialog(){EditText entry=field("نام نوع دارایی جدید");R03PlannerUi.plannerDialog(this).setTitle("نوع دارایی جدید").setView(entry).setPositiveButton("افزودن",(d,w)->{String t=entry.getText().toString().trim();if(t.isEmpty())return;NexaStore.addAssetType(this,t);renderAssetTypes();}).setNegativeButton("انصراف",null).show();}

    private void refreshMarket(Button b){
        if(NexaStore.marketRefreshMode(this)==0){Toast.makeText(this,"دریافت اینترنتی خاموش است.",Toast.LENGTH_SHORT).show();return;}
        b.setEnabled(false);
        if(marketFeedback!=null)marketFeedback.setText("در حال دریافت نرخ‌های جدید…");
        MarketDataHelper.refresh(this,(ok,msg)->{b.setEnabled(true);
            if(marketFeedback!=null)marketFeedback.setText(msg);
            if(ok){updateOnlineAssets();checkPriceAlerts();render();}
            updateMarketText();});
    }

    private void showPriceAlertManager(){
        List<NexaStore.AssetEntry> data=NexaStore.assets(this);
        LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(UiKit.dp(this,18),UiKit.dp(this,8),UiKit.dp(this,18),UiKit.dp(this,8));
        int active=0;
        for(NexaStore.AssetEntry x:data){
            if(x.alertTarget<=0&&!x.alertAtBuy)continue;active++;
            double target=x.alertAtBuy?x.buyUnitPrice:x.alertTarget;
            String mode="up".equals(x.alertDirection)?"بالاتر از هدف":"down".equals(x.alertDirection)?"پایین‌تر از هدف":"exact".equals(x.alertDirection)?"دقیقاً هدف":"عبور از هدف";
            LinearLayout row=UiKit.cardLayout(this);
            row.addView(UiKit.sectionTitle(this,(x.name==null||x.name.trim().isEmpty()?x.type:x.name)));
            row.addView(UiKit.muted(this,mode+" • "+money(target)+"\nقیمت فعلی: "+money(x.currentUnitPrice)),UiKit.matchWrap(this,4,6));
            Button edit=UiKit.secondaryButton(this,"ویرایش هشدار");edit.setOnClickListener(v->{priceAlertDialog(x);});row.addView(edit);
            box.addView(row,UiKit.matchWrap(this,0,8));
        }
        if(active==0)box.addView(UiKit.muted(this,"هیچ هشدار قیمت فعالی وجود ندارد."),UiKit.matchWrap(this,8,8));
        ScrollView sc=new ScrollView(this);sc.addView(box);
        final boolean hasActiveAlerts = active > 0;
        AlertDialog dlg=R03PlannerUi.plannerDialog(this).setTitle("🔔 مدیریت هشدارهای قیمت").setView(sc).setPositiveButton("بستن",null)
            .setNeutralButton(hasActiveAlerts?"خاموش‌کردن همه":null,null).create();
        dlg.setOnShowListener(d->{if(hasActiveAlerts)dlg.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v->{List<NexaStore.AssetEntry> all=NexaStore.assets(this);for(NexaStore.AssetEntry x:all){x.alertTarget=0;x.alertAtBuy=false;x.alertTriggered=false;x.lastAlertObservedPrice=0;}if(!NexaStore.saveAssets(this,all)){Toast.makeText(this,"تغییر ذخیره نشد؛ صفحه را دوباره باز کنید.",Toast.LENGTH_LONG).show();return;}PriceMonitorReceiver.cancel(this);dlg.dismiss();render();Toast.makeText(this,"همه هشدارهای قیمت خاموش شدند.",Toast.LENGTH_SHORT).show();});});
        dlg.show();
    }

    private void showMarketHistory(){
        List<NexaStore.MarketHistoryPoint> all=new ArrayList<>(NexaStore.marketHistory(this));
        if(all.isEmpty()){
            Toast.makeText(this,"هنوز تاریخچه‌ای ثبت نشده؛ بعد از دریافت قیمت‌های جدید تاریخچه ساخته می‌شود.",Toast.LENGTH_LONG).show();
            return;
        }
        java.util.Collections.sort(all,(a,b)->Long.compare(a.time,b.time));
        String[] names={"دلار","یورو","طلای ۱۸ عیار","طلای ۲۴ عیار","اونس جهانی",
            "سکه امامی","سکه تمام بهار آزادی","نیم‌سکه بهار آزادی","ربع‌سکه بهار آزادی","سکه گرمی"};
        final int[] selectedAsset={0};
        final android.app.Dialog dialog=new android.app.Dialog(this);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        LinearLayout box=UiKit.cardLayout(this);
        box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        LinearLayout heading=new LinearLayout(this);
        heading.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        TextView label=UiKit.sectionTitle(this,"تاریخچه نرخ‌های بازار");
        label.setTextSize(17f);
        heading.addView(label,new LinearLayout.LayoutParams(0,-2,1f));
        Button close=UiKit.secondaryButton(this,"×");
        close.setTextSize(21f);
        close.setContentDescription("بستن تاریخچه نرخ‌های بازار");
        close.setOnClickListener(v->dialog.dismiss());
        heading.addView(close,new LinearLayout.LayoutParams(UiKit.dp(this,48),UiKit.dp(this,48)));
        box.addView(heading,UiKit.matchWrap(this,0,8));
        HorizontalScrollView choices=new HorizontalScrollView(this);
        choices.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        choices.setHorizontalScrollBarEnabled(false);
        LinearLayout chips=new LinearLayout(this);
        chips.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        choices.addView(chips);
        box.addView(choices,UiKit.matchWrap(this,0,10));
        Spinner range=picker(java.util.Arrays.asList("۲۴ ساعت","۷ روز","۳۰ روز","۹۰ روز","همه"));
        range.setSelection(1);
        box.addView(UiKit.fieldLabel(this,"بازه نمایش"),UiKit.matchWrap(this,0,3));
        box.addView(range,UiKit.matchWrap(this,0,9));
        TextView stats=financialLine("");
        box.addView(stats,UiKit.matchWrap(this,0,5));
        MarketHistoryView chart=new MarketHistoryView(this);
        box.addView(chart,new LinearLayout.LayoutParams(-1,UiKit.dp(this,245)));
        TextView selected=financialLine("نقطه‌ای روی نمودار را لمس کن تا نرخ و تاریخ آن نمایش داده شود.");
        selected.setTextColor(R03DocumentUi.tone(this,UiKit.GOLD));
        box.addView(selected,UiKit.matchWrap(this,6,0));
        chart.setOnPointSelectedListener((time,price)->selected.setText(
            "قیمت: "+PersianFinancialDisplay.amount2(price)+(selectedAsset[0]==4?" دلار":" ریال")+" • "+PersianDateUtil.pretty(time)));
        final Runnable[] redraw=new Runnable[1];
        redraw[0]=()->{
            long now=System.currentTimeMillis();int rp=range.getSelectedItemPosition();
            long day=24L*60*60*1000;
            long since=rp==0?now-day:rp==1?now-7*day:rp==2?now-30*day:rp==3?now-90*day:0;
            List<Double> vals=new ArrayList<>();List<Long> times=new ArrayList<>();
            double first=0,last=0,min=Double.MAX_VALUE,max=Double.NEGATIVE_INFINITY;
            for(NexaStore.MarketHistoryPoint point:all){
                if(point.time<since)continue;
                double v=marketHistoryValue(point,selectedAsset[0]);
                if(!Double.isFinite(v)||v<=0)continue;
                if(vals.isEmpty())first=v;
                last=v;min=Math.min(min,v);max=Math.max(max,v);
                vals.add(v);times.add(point.time);
            }
            boolean isOunce=selectedAsset[0]==4;
            if(!isOunce){for(int i=0;i<vals.size();i++)vals.set(i,AssetMoneyUnit.fromStored(vals.get(i),"ریال"));}
            chart.setPriceUnit(isOunce?"دلار آمریکا":"ریال");
            chart.setRangeDays(rp==0?1:rp==1?7:rp==2?30:rp==3?90:365);
            chart.setSeries(vals,times);
            selected.setText("برای مشاهده قیمت، تاریخ و ساعت دقیق روی نمودار لمس کن.");
            if(vals.isEmpty()){
                stats.setText("برای این بازه داده معتبری ثبت نشده است.");return;
            }
            double change=first>0?(last-first)/first*100d:0;
            String warning=min>0&&max/min>5d?"\nتفاوت زیاد مقیاس نرخ‌ها؛ واحد منبع را بررسی کن.":"";
            String unit=selectedAsset[0]==4?" دلار":" ریال";
            stats.setText("آخرین: "+PersianFinancialDisplay.amount2(selectedAsset[0]==4?last:last*10)+unit+
                "\nکمترین: "+PersianFinancialDisplay.amount2(selectedAsset[0]==4?min:min*10)+unit+"  •  بیشترین: "+PersianFinancialDisplay.amount2(selectedAsset[0]==4?max:max*10)+unit+
                "\nتغییر: "+persian(String.format(Locale.US,"%+.2f%%",change))+
                "  •  "+persian(String.valueOf(vals.size()))+" نقطه"+warning);
        };
        final Runnable[] renderChips=new Runnable[1];
        renderChips[0]=()->{
            chips.removeAllViews();
            for(int i=0;i<names.length;i++){
                final int index=i;boolean active=index==selectedAsset[0];
                LinearLayout chip=new LinearLayout(this);
                chip.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
                chip.setGravity(Gravity.CENTER_VERTICAL);
                chip.setPadding(UiKit.dp(this,10),0,UiKit.dp(this,10),0);
                chip.setBackground(UiKit.rounded(this,active?R03HomeUi.primaryFill(this):R03HomeUi.subColor(this),14));
                chip.setMinimumHeight(UiKit.dp(this,48));
                NexaOutlineIcon pictogram=new NexaOutlineIcon(this,AssetVisualPolicy.iconFor(names[i]),
                    active?R03HomeUi.primaryInk(this):R03HomeUi.accent(this));
                chip.addView(pictogram,new LinearLayout.LayoutParams(UiKit.dp(this,22),UiKit.dp(this,22)));
                TextView name=UiKit.muted(this,names[i]);
                name.setTextColor(active?R03HomeUi.primaryInk(this):R03HomeUi.text(this));
                name.setTextSize(12f);name.setSingleLine(true);
                LinearLayout.LayoutParams textLp=new LinearLayout.LayoutParams(-2,-2);
                textLp.rightMargin=UiKit.dp(this,6);
                chip.addView(name,textLp);
                chip.setClickable(true);chip.setFocusable(true);
                chip.setContentDescription("نمایش تاریخچه "+names[i]+(active?"، انتخاب‌شده":""));
                chip.setOnClickListener(v->{selectedAsset[0]=index;renderChips[0].run();redraw[0].run();});
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,UiKit.dp(this,48));
                lp.leftMargin=UiKit.dp(this,6);
                chips.addView(chip,lp);
            }
        };
        range.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){
            public void onNothingSelected(android.widget.AdapterView<?> parent){}
            public void onItemSelected(android.widget.AdapterView<?> parent,View view,int position,long id){redraw[0].run();}
        });
        renderChips[0].run();redraw[0].run();
        ScrollView scroll=new ScrollView(this);
        scroll.addView(box);
        dialog.setContentView(scroll);
        dialog.show();
        android.view.Window window=dialog.getWindow();
        if(window!=null){
            window.setBackgroundDrawableResource(android.R.color.transparent);
            window.setLayout((int)(getResources().getDisplayMetrics().widthPixels*0.93f),
                (int)(getResources().getDisplayMetrics().heightPixels*0.76f));
            window.setGravity(Gravity.CENTER);
        }
    }
    private double marketHistoryValue(NexaStore.MarketHistoryPoint p,int i){switch(i){case 0:return p.usd;case 1:return p.eur;case 2:return p.gold18;case 3:return p.gold24;case 4:return p.ounce;case 5:return p.emami;case 6:return p.bahar;case 7:return p.half;case 8:return p.quarter;default:return p.gerami;}}

    private void editForm(NexaStore.AssetEntry current){editForm(current,null,null);}
    private void editForm(NexaStore.AssetEntry current,String inheritedType,String inheritedGroup){
        if(current!=null&&NexaStore.assetHasSaleHistory(this,current.id)){
            Toast.makeText(this,"این خرید سابقهٔ فروش ثبت‌شده دارد؛ ویرایش خرید برای حفظ محاسبات و تاریخچه فعلاً غیرفعال است.",Toast.LENGTH_LONG).show();return;
        }
        if(NexaStore.lockEnabled(this)&&!SecurityGate.isUnlocked())return;
        LinearLayout box=UiKit.dialogPanel(this);
        LinearLayout purchaseHead=new LinearLayout(this);
        purchaseHead.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        purchaseHead.setGravity(Gravity.CENTER_VERTICAL);
        TextView formTitle=UiKit.title(this,current==null?"ثبت خرید":"ویرایش خرید");
        formTitle.setTextSize(18f);formTitle.setTextColor(R03DocumentUi.tone(this,UiKit.GOLD));
        purchaseHead.addView(formTitle,new LinearLayout.LayoutParams(-2,-2));
        LinearLayout scanReceipt=new LinearLayout(this);
        scanReceipt.setGravity(Gravity.CENTER);
        scanReceipt.setBackground(UiKit.rounded(this,R03HomeUi.subColor(this),12));
        scanReceipt.addView(new NexaOutlineIcon(this,"scan",R03HomeUi.accent(this)),
            new LinearLayout.LayoutParams(UiKit.dp(this,24),UiKit.dp(this,24)));
        scanReceipt.setContentDescription("خواندن رسید خرید از تصویر");
        scanReceipt.setFocusable(true);scanReceipt.setClickable(true);
        LinearLayout.LayoutParams scanLp=new LinearLayout.LayoutParams(UiKit.dp(this,48),UiKit.dp(this,48));
        scanLp.rightMargin=UiKit.dp(this,9);
        purchaseHead.addView(scanReceipt,scanLp);
        // OCR is a new-purchase action. Never blend a scanned receipt with an
        // existing lot's stored values while editing its historical record.
        if(current!=null)scanReceipt.setVisibility(View.GONE);
        box.addView(purchaseHead,UiKit.matchWrap(this,0,8));
        TextView stepIndicator=UiKit.muted(this,"مرحله ۱ از ۳ • مشخصات دارایی");
        stepIndicator.setTextColor(R03DocumentUi.tone(this,UiKit.GOLD));
        box.addView(stepIndicator,UiKit.matchWrap(this,0,11));
        LinearLayout stepSpec=new LinearLayout(this);stepSpec.setOrientation(LinearLayout.VERTICAL);
        LinearLayout stepMoney=new LinearLayout(this);stepMoney.setOrientation(LinearLayout.VERTICAL);
        LinearLayout stepExtras=new LinearLayout(this);stepExtras.setOrientation(LinearLayout.VERTICAL);
        final int[] formStage={0};
        List<String> types=assetTypeValues();
        Spinner type=picker(types);
        if(current!=null)type.setSelection(Math.max(0,types.indexOf(current.type)));
        else if(inheritedType!=null)type.setSelection(Math.max(0,types.indexOf(inheritedType)));
        final String[] selectedType={current!=null&&types.contains(current.type)?current.type:
            inheritedType!=null&&types.contains(inheritedType)?inheritedType:types.get(0)};
        EditText name=field("نام مجموعه یا فروشنده");
        if(current==null&&inheritedGroup!=null)name.setText(inheritedGroup);
        if(current==null&&pendingVoiceTitle!=null){name.setText(pendingVoiceTitle);pendingVoiceTitle=null;}
        final String[] sellerId={current==null?"":current.sellerId};
        Button sellerBtn=UiKit.secondaryButton(this,"انتخاب فروشنده از دفتر مشترک");
        NexaStore.ShoppingSeller oldSeller=current==null?null:NexaStore.sellerById(this,current.sellerId);
        if(oldSeller!=null)sellerBtn.setText("فروشنده: "+oldSeller.name);
        sellerBtn.setOnClickListener(v->pickSeller(sellerId,sellerBtn,name));

        Spinner entryMode=picker(java.util.Arrays.asList("مقدار را دارم — محاسبه مبلغ","مبلغ را دارم — محاسبه مقدار"));
        entryMode.setVisibility(View.GONE);
        final int[] chosenEntryMode={0};
        LinearLayout methodChoice=new LinearLayout(this);
        methodChoice.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        Button enterQuantity=UiKit.secondaryButton(this,"مقدار را دارم");
        Button enterAmount=UiKit.secondaryButton(this,"مبلغ را دارم");
        enterQuantity.setTextSize(12f);enterAmount.setTextSize(12f);
        enterQuantity.setOnClickListener(v->entryMode.setSelection(0));
        enterAmount.setOnClickListener(v->entryMode.setSelection(1));
        methodChoice.addView(enterQuantity,new LinearLayout.LayoutParams(0,UiKit.dp(this,48),1f));
        LinearLayout.LayoutParams otherMethod=new LinearLayout.LayoutParams(0,UiKit.dp(this,48),1f);
        otherMethod.rightMargin=UiKit.dp(this,8);
        methodChoice.addView(enterAmount,otherMethod);
        EditText amount=field("مثلاً 207.21465920");
        amount.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText paid=field("مبلغ پرداختی (ریال)");
        paid.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
        NumberFormatUtil.attachThousandsDecimal(paid);
        EditText buy=field("قیمت خرید هر واحد (ریال)");
        buy.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
        NumberFormatUtil.attachThousandsDecimal(buy);
        EditText fee=field("کارمزد پرداختی (ریال)");
        fee.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
        NumberFormatUtil.attachThousandsDecimal(fee);
        EditText quote=field("قیمت فعلی هر واحد (ریال)");
        quote.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
        NumberFormatUtil.attachThousandsDecimal(quote);
        CheckBox online=R03PlannerUi.plannerCheck(this);
        online.setText("به‌روزرسانی خودکار فقط برای دارایی‌های دارای نرخ معتبر");
        online.setTextColor(R03DocumentUi.tone(this,UiKit.TEXT));
        EditText alertTarget=field("قیمت هدف هشدار (ریال)");
        alertTarget.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
        NumberFormatUtil.attachThousandsDecimal(alertTarget);
        CheckBox alertBuy=R03PlannerUi.plannerCheck(this);
        alertBuy.setText("هشدار رسیدن به قیمت خرید");
        alertBuy.setTextColor(R03DocumentUi.tone(this,UiKit.TEXT));
        Spinner alertDirection=picker(java.util.Arrays.asList("هشدار در هر دو جهت","فقط عبور رو به بالا","فقط عبور رو به پایین"));
        EditText note=field("یادداشت خرید (اختیاری)");
        final long[] buyDate={current==null?System.currentTimeMillis():current.buyDate};
        final boolean[] receiptDateNeedsReview={false};
        Button date=UiKit.secondaryButton(this,"تاریخ خرید: "+PersianDateUtil.pretty(buyDate[0]));
        date.setOnClickListener(v->PersianDatePickerHelper.pickDateTime(this,buyDate[0],"تاریخ و ساعت خرید",ms->{
            buyDate[0]=ms;receiptDateNeedsReview[0]=false;
            date.setText("تاریخ خرید: "+PersianDateUtil.pretty(ms));
        }));
        TextView total=UiKit.sectionTitle(this,"بهای تمام‌شده: —");
        total.setTextColor(R03DocumentUi.tone(this,UiKit.GOLD));
        total.setTextSize(14f);
        TextView quantityPreview=UiKit.muted(this,"مقدار خالص محاسبه‌شده: —");
        quantityPreview.setTextColor(R03DocumentUi.tone(this,UiKit.TEAL));
        if(current!=null){
            name.setText(current.name);
            amount.setText(Double.isFinite(current.amount)?BigDecimal.valueOf(current.amount).stripTrailingZeros().toPlainString():"");
            buy.setText(moneyFormat.format(AssetMoneyUnit.fromStored(current.buyUnitPrice,"ریال")));
            quote.setText(current.currentUnitPrice>0?moneyFormat.format(AssetMoneyUnit.fromStored(current.currentUnitPrice,"ریال")):"");
            fee.setText(moneyFormat.format(AssetMoneyUnit.fromStored(current.fee,"ریال")));
            online.setChecked(current.autoPrice);
            alertTarget.setText(current.alertTarget>0?moneyFormat.format(AssetMoneyUnit.fromStored(current.alertTarget,"ریال")):"");
            alertBuy.setChecked(current.alertAtBuy);
            alertDirection.setSelection("up".equals(current.alertDirection)?1:("down".equals(current.alertDirection)?2:0));
            note.setText(current.note);
        }
        // Keep exact stored precision when the user only edits a note or group name.
        final String originalAmountText=amount.getText().toString();
        final String originalBuyText=buy.getText().toString();
        final String originalFeeText=fee.getText().toString();
        final String originalQuoteText=quote.getText().toString();
        final String originalAlertText=alertTarget.getText().toString();
        // Switch modes without mutating saved lots. Existing purchases start in precise-quantity mode.
        LinearLayout manualBox=new LinearLayout(this);manualBox.setOrientation(LinearLayout.VERTICAL);
        manualBox.addView(UiKit.formField(this,"مقدار خالص دریافتی (تا ۸ رقم اعشار)",amount));
        LinearLayout autoBox=new LinearLayout(this);autoBox.setOrientation(LinearLayout.VERTICAL);
        autoBox.addView(UiKit.formField(this,"مبلغ پرداختی، شامل کارمزد (ریال)",paid));
        autoBox.addView(quantityPreview,UiKit.matchWrap(this,5,0));

        final boolean[] changing={false};
        Runnable update=()->{
            if(changing[0])return;
            changing[0]=true;
            try{
                double p=num(buy.getText().toString()),f=num(fee.getText().toString());
                boolean auto=chosenEntryMode[0]==1;
                if(auto){
                    double paidRial=num(paid.getText().toString());
                    if(AssetPurchaseMath.valid(paidRial,p,f)){
                        double calculated=AssetPurchaseMath.netQuantity(paidRial,p,f);
                        String exact=AssetPurchaseMath.quantityText(calculated);
                        amount.setText(exact);
                        quantityPreview.setText("مقدار خالص محاسبه‌شده: "+exact+" واحد");
                        total.setText("کل پرداختی: "+persian(moneyFormat.format(paidRial))+" ریال");
                    }else{
                        amount.setText("");
                        quantityPreview.setText("مبلغ، نرخ و کارمزد معتبر وارد کن");
                        total.setText("کل پرداختی: —");
                    }
                }else{
                    double q=num(amount.getText().toString());
                    double cost=q*p+f;
                    total.setText("بهای تمام‌شده: "+(q>0&&p>0?persian(moneyFormat.format(cost)):"—")+" ریال");
                }
            }finally{changing[0]=false;}
        };
        TextWatcher calcWatcher=new TextWatcher(){
            public void beforeTextChanged(CharSequence a,int b,int c,int d){}
            public void onTextChanged(CharSequence a,int b,int c,int d){update.run();}
            public void afterTextChanged(Editable a){}
        };
        amount.addTextChangedListener(calcWatcher);
        buy.addTextChangedListener(calcWatcher);
        fee.addTextChangedListener(calcWatcher);
        paid.addTextChangedListener(calcWatcher);
        entryMode.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){
            public void onNothingSelected(android.widget.AdapterView<?> parent){}
            public void onItemSelected(android.widget.AdapterView<?> parent,View row,int pos,long id){
                chosenEntryMode[0]=pos;
                manualBox.setVisibility(pos==0?View.VISIBLE:View.GONE);
                autoBox.setVisibility(pos==1?View.VISIBLE:View.GONE);
                R03LifeUi.tab(AssetsActivity.this,enterQuantity,pos==0);
                R03LifeUi.tab(AssetsActivity.this,enterAmount,pos==1);
                
                
                update.run();
            }
        });
        autoBox.setVisibility(View.GONE);
        
        R03LifeUi.tab(this,enterQuantity,true);
        enterQuantity.setOnClickListener(v->{
            chosenEntryMode[0]=0;
            entryMode.setSelection(0);
            manualBox.setVisibility(View.VISIBLE);autoBox.setVisibility(View.GONE);
            
            R03LifeUi.tab(this,enterQuantity,true);
            R03LifeUi.tab(this,enterAmount,false);
            update.run();
        });
        enterAmount.setOnClickListener(v->{
            if(paid.getText().length()==0){
                double estimate=num(amount.getText().toString())*num(buy.getText().toString())+num(fee.getText().toString());
                if(estimate>0&&Double.isFinite(estimate))paid.setText(moneyFormat.format(estimate));
            }
            chosenEntryMode[0]=1;
            entryMode.setSelection(1);
            manualBox.setVisibility(View.GONE);autoBox.setVisibility(View.VISIBLE);
            
            R03LifeUi.tab(this,enterQuantity,false);
            R03LifeUi.tab(this,enterAmount,true);
            update.run();
        });
        stepSpec.addView(NexaAssetsUi.formHeading(this,"مشخصات خرید"));
        // A full-height searchable bottom sheet replaces the gigantic Spinner popup.
        Button typeButton=UiKit.secondaryButton(this,selectedType[0]+"  ▾");
        typeButton.setAllCaps(false);typeButton.setLayoutDirection(android.view.View.LAYOUT_DIRECTION_RTL);typeButton.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        typeButton.setMinHeight(UiKit.dp(this,52));
        typeButton.setBackgroundColor(android.graphics.Color.TRANSPARENT);
        LinearLayout assetSelection=new LinearLayout(this);assetSelection.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        assetSelection.setGravity(Gravity.CENTER_VERTICAL);
        assetSelection.setBackground(UiKit.field(this));
        LinearLayout iconPlace=new LinearLayout(this);iconPlace.setGravity(Gravity.CENTER);
        iconPlace.addView(new NexaOutlineIcon(this,AssetVisualPolicy.iconFor(selectedType[0]),R03HomeUi.accent(this)),
            new LinearLayout.LayoutParams(UiKit.dp(this,27),UiKit.dp(this,27)));
        assetSelection.addView(iconPlace,new LinearLayout.LayoutParams(UiKit.dp(this,47),UiKit.dp(this,52)));
        assetSelection.addView(typeButton,new LinearLayout.LayoutParams(0,UiKit.dp(this,52),1f));
        Runnable selectDialog=()->AssetSelectionSheet.show(this,types,
            selectedType[0],selected->{
                int index=types.indexOf(selected);
                if(index>=0){
                    selectedType[0]=selected;type.setSelection(index);typeButton.setText(selected+"  ▾");
                    iconPlace.removeAllViews();
                    iconPlace.addView(new NexaOutlineIcon(this,AssetVisualPolicy.iconFor(selected),R03HomeUi.accent(this)),
                        new LinearLayout.LayoutParams(UiKit.dp(this,27),UiKit.dp(this,27)));
                }
            });
        typeButton.setOnClickListener(v->selectDialog.run());
        iconPlace.setClickable(true);iconPlace.setOnClickListener(v->selectDialog.run());
        stepSpec.addView(UiKit.fieldLabel(this,"نوع دارایی"),UiKit.matchWrap(this,0,5));
        stepSpec.addView(assetSelection,new LinearLayout.LayoutParams(-1,UiKit.dp(this,52)));
        stepSpec.addView(UiKit.formField(this,"نام گروه / فروشنده",name),UiKit.matchWrap(this,13,6));
        stepMoney.addView(NexaAssetsUi.formHeading(this,"مقدار و قیمت"));
        TextView receiptState=UiKit.muted(this,"");
        receiptState.setVisibility(View.GONE);
        receiptState.setTextColor(R03DocumentUi.tone(this,UiKit.GOLD));
        receiptState.setTextSize(11.5f);
        stepMoney.addView(receiptState,UiKit.matchWrap(this,1,5));
        Button receiptDateShortcut=UiKit.secondaryButton(this,"تاریخ رسید را انتخاب کن");
        receiptDateShortcut.setVisibility(View.GONE);
        receiptDateShortcut.setOnClickListener(v->date.performClick());
        stepMoney.addView(receiptDateShortcut,UiKit.matchWrap(this,1,5));
        stepMoney.addView(UiKit.fieldLabel(this,"روش محاسبه"),UiKit.matchWrap(this,0,5));
        stepMoney.addView(methodChoice,UiKit.matchWrap(this,0,9));
        stepMoney.addView(entryMode,UiKit.matchWrap(this,0,0));
        stepMoney.addView(manualBox,UiKit.matchWrap(this,0,6));
        stepMoney.addView(autoBox,UiKit.matchWrap(this,0,6));
        stepMoney.addView(UiKit.formField(this,"قیمت خرید هر واحد (ریال)",buy),UiKit.matchWrap(this,0,6));
        stepMoney.addView(UiKit.formField(this,"کارمزد و هزینه پرداخت‌شده (ریال)",fee),UiKit.matchWrap(this,0,8));
        stepMoney.addView(total,UiKit.matchWrap(this,2,8));

        LinearLayout sellerFields=new LinearLayout(this);sellerFields.setOrientation(LinearLayout.VERTICAL);
        sellerFields.addView(sellerBtn,new LinearLayout.LayoutParams(-1,UiKit.dp(this,48)));
        stepExtras.addView(UiKit.formDisclosure(this,"انتخاب فروشنده از دفتر مشترک",sellerFields,
            current!=null&&current.sellerId!=null&&!current.sellerId.isEmpty()),UiKit.matchWrap(this,6,7));
        LinearLayout pricing=new LinearLayout(this);pricing.setOrientation(LinearLayout.VERTICAL);
        pricing.addView(UiKit.formField(this,"قیمت فعلی هر واحد (ریال)",quote),UiKit.matchWrap(this,0,6));
        pricing.addView(online,UiKit.matchWrap(this,0,6));
        pricing.addView(UiKit.formField(this,"قیمت هدف هشدار (ریال)",alertTarget),UiKit.matchWrap(this,0,6));
        pricing.addView(alertBuy,UiKit.matchWrap(this,0,6));
        pricing.addView(UiKit.formField(this,"جهت هشدار",alertDirection),UiKit.matchWrap(this,0,4));
        stepExtras.addView(UiKit.formDisclosure(this,"قیمت روز و هشدارها",pricing,
            current!=null&&(current.alertTarget>0||current.alertAtBuy||current.autoPrice)),UiKit.matchWrap(this,0,7));
        LinearLayout annotations=new LinearLayout(this);annotations.setOrientation(LinearLayout.VERTICAL);
        annotations.addView(date,new LinearLayout.LayoutParams(-1,UiKit.dp(this,48)));
        annotations.addView(UiKit.formField(this,"یادداشت",note),UiKit.matchWrap(this,6,0));
        stepExtras.addView(UiKit.formDisclosure(this,"تاریخ و توضیحات",annotations,
            current!=null),UiKit.matchWrap(this,0,7));
        update.run();
        TextView beforeSave=UiKit.muted(this,"مقادیر محاسبه‌شده و مبلغ نهایی را قبل از ذخیره بررسی کن.");
        stepExtras.addView(beforeSave,UiKit.matchWrap(this,8,9));
        Button previousStep=UiKit.secondaryButton(this,"→  مرحله قبل");
        final Runnable[] backStage={null};
        previousStep.setOnClickListener(v->{if(formStage[0]>0){formStage[0]--;backStage[0].run();}});
        box.addView(stepSpec,UiKit.matchWrap(this,0,8));
        box.addView(stepMoney,UiKit.matchWrap(this,0,8));
        box.addView(stepExtras,UiKit.matchWrap(this,0,8));
        box.addView(previousStep,new LinearLayout.LayoutParams(-1,UiKit.dp(this,48)));
        // The save button remains the dialog action; it is only enabled as Save at stage 3.
        final Runnable[] stageRedraw={null};
        stageRedraw[0]=()->{
            int stage=formStage[0];
            stepSpec.setVisibility(stage==0?View.VISIBLE:View.GONE);
            stepMoney.setVisibility(stage==1?View.VISIBLE:View.GONE);
            stepExtras.setVisibility(stage==2?View.VISIBLE:View.GONE);
            previousStep.setVisibility(stage>0?View.VISIBLE:View.GONE);
            stepIndicator.setText(stage==0?"مرحله ۱ از ۳ • مشخصات دارایی":
                stage==1?"مرحله ۲ از ۳ • مقدار و مبلغ":"مرحله ۳ از ۳ • جزئیات و تأیید");
            beforeSave.setText("دارایی: "+selectedType[0]+"\n"+
                "مقدار: "+AssetPurchaseMath.quantityText(num(amount.getText().toString()))+" "+assetUnit(selectedType[0])+"\n"+
                "مبلغ نهایی: "+total.getText());
        };
        Runnable updateFormStage=()->{stageRedraw[0].run();};
        backStage[0]=updateFormStage;
        updateFormStage.run();

        ScrollView sc=new ScrollView(this);
        sc.setFillViewport(false);
        sc.addView(box);
        AlertDialog saveDialog=R03PlannerUi.plannerDialog(this)
            .setView(sc).setPositiveButton("ذخیره",null).setNegativeButton("انصراف",null).create();
        backStage[0]=()->{
            updateFormStage.run();
            Button action=saveDialog.getButton(AlertDialog.BUTTON_POSITIVE);
            if(action!=null)action.setText(formStage[0]==2?"ذخیره":"بعدی");
            sc.post(()->sc.scrollTo(0,0));
        };
        final java.util.function.Consumer<AssetReceiptParser.Result> applyReceipt=(receipt)->{
            if(receipt==null)return;
            // The image replaces the draft purchase rather than mixing data from
            // multiple screenshots or a previously typed purchase.
            if(current==null){amount.setText("");buy.setText("");fee.setText("");paid.setText("");}
            if(!receipt.assetType.isEmpty()){
                if(!types.contains(receipt.assetType)){
                    types.add(receipt.assetType);
                    android.widget.ArrayAdapter<?> adapter=(android.widget.ArrayAdapter<?>)type.getAdapter();
                    if(adapter!=null)adapter.notifyDataSetChanged();
                }
                selectedType[0]=receipt.assetType;
                type.setSelection(Math.max(0,types.indexOf(receipt.assetType)));
                typeButton.setText(receipt.assetType+"  ▾");
                iconPlace.removeAllViews();
                iconPlace.addView(new NexaOutlineIcon(this,AssetVisualPolicy.iconFor(receipt.assetType),R03HomeUi.accent(this)),
                    new LinearLayout.LayoutParams(UiKit.dp(this,27),UiKit.dp(this,27)));
            }
            chosenEntryMode[0]=0;
            entryMode.setSelection(0);
            manualBox.setVisibility(View.VISIBLE);autoBox.setVisibility(View.GONE);
            
            R03LifeUi.tab(this,enterQuantity,true);
            R03LifeUi.tab(this,enterAmount,false);
            if(!receipt.unitPriceRial.isEmpty())buy.setText(receipt.unitPriceRial);
            if(!receipt.cashFeeRial.isEmpty())fee.setText(receipt.cashFeeRial);
            if(!receipt.netQuantity.isEmpty())amount.setText(receipt.netQuantity);
            if(!receipt.amountRial.isEmpty())paid.setText(receipt.amountRial);
            if(receipt.netQuantity.isEmpty()&&!receipt.amountRial.isEmpty())enterAmount.performClick();
            receiptDateNeedsReview[0]=!receipt.hasDate;
            receiptDateShortcut.setVisibility(receipt.hasDate?View.GONE:View.VISIBLE);
            if(receipt.hasDate){
                buyDate[0]=PersianDateUtil.toMillis(receipt.jalaliYear,receipt.jalaliMonth,receipt.jalaliDay,
                    receipt.hour,receipt.minute);
                date.setText("تاریخ خرید: "+PersianDateUtil.pretty(buyDate[0]));
            }else date.setText("تاریخ خرید: از تصویر خوانده نشد");
            if(!receipt.tracking.isEmpty() && !note.getText().toString().contains("کد رسید: "+receipt.tracking)){
                String previous=note.getText().toString().trim();
                note.setText((previous.isEmpty()?"":previous+" | ")+"کد رسید: "+receipt.tracking);
            }
            formStage[0]=1;
            backStage[0].run();
            receiptState.setVisibility(View.VISIBLE);
            receiptState.setMaxLines(2);
            receiptState.setText(receiptImportExplanation.isEmpty()?"اعداد رسید را بررسی کن.":
                receiptImportExplanation);
            receiptState.setTextColor(R03DocumentUi.tone(this,receiptImportTrustedCount>=3?UiKit.TEAL:UiKit.GOLD));
            update.run();
        };
        receiptFormCallback=applyReceipt;
        scanReceipt.setOnClickListener(v->{
            receiptExpectedAssetType=selectedType[0];
            chooseReceiptImage();
        });
        saveDialog.setOnDismissListener(d->{
            if(receiptFormCallback==applyReceipt){
                receiptFormCallback=null;receiptExpectedAssetType="";
            }
        });
        if(deferredReceiptResult!=null){
            AssetReceiptParser.Result pending=deferredReceiptResult;
            deferredReceiptResult=null;
            box.post(()->applyReceipt.accept(pending));
        }
        saveDialog.setOnShowListener(dd->{
            Button positive=saveDialog.getButton(AlertDialog.BUTTON_POSITIVE);
            positive.setTextColor(R03HomeUi.primaryInk(this));
            positive.setAllCaps(false);
            positive.setBackground(UiKit.rounded(this,R03HomeUi.primaryFill(this),10));
            positive.setMinHeight(UiKit.dp(this,48));
            positive.setPadding(UiKit.dp(this,15),0,UiKit.dp(this,15),0);
            Button negative=saveDialog.getButton(AlertDialog.BUTTON_NEGATIVE);
            negative.setTextColor(R03DocumentUi.tone(this,UiKit.MUTED));
            negative.setAllCaps(false);
            positive.setText("بعدی");
            positive.setOnClickListener(v->{
                if(formStage[0]<2){
                    if(formStage[0]==1){
                        double inputRate=num(buy.getText().toString());
                        double inputFee=num(fee.getText().toString());
                        double primary=num((chosenEntryMode[0]==1?paid:amount).getText().toString());
                        if(primary<=0||inputRate<=0||inputFee<0||
                            (chosenEntryMode[0]==1&&!AssetPurchaseMath.valid(primary,inputRate,inputFee))){
                            Toast.makeText(this,"مقدار، نرخ یا کارمزد واردشده معتبر نیست.",Toast.LENGTH_LONG).show();return;
                        }
                    }
                    formStage[0]++;
                    updateFormStage.run();
                    positive.setText(formStage[0]==2?"ذخیره":"بعدی");
                    sc.post(()->sc.scrollTo(0,0));
                    return;
                }
                double a=num(amount.getText().toString()),b=num(buy.getText().toString());
                double f=num(fee.getText().toString());
                if(current!=null && chosenEntryMode[0]==0){
                    if(amount.getText().toString().equals(originalAmountText))a=current.amount;
                    if(buy.getText().toString().equals(originalBuyText))
                        b=AssetMoneyUnit.fromStored(current.buyUnitPrice,"ریال");
                    if(fee.getText().toString().equals(originalFeeText))
                        f=AssetMoneyUnit.fromStored(current.fee,"ریال");
                }
                if(chosenEntryMode[0]==1&&!AssetPurchaseMath.valid(num(paid.getText().toString()),b,f)){
                    Toast.makeText(this,"مبلغ پرداختی باید بیشتر از کارمزد و قیمت واحد معتبر باشد.",Toast.LENGTH_LONG).show();return;
                }
                if(!Double.isFinite(a)||!Double.isFinite(b)||!Double.isFinite(f)||a<=0||b<=0||f<0){
                    Toast.makeText(this,"مقدار، قیمت خرید یا کارمزد معتبر نیست.",Toast.LENGTH_LONG).show();return;
                }
                if(current==null && receiptDateNeedsReview[0]){
                    Toast.makeText(this,"تاریخ واقعی رسید را انتخاب کن.",Toast.LENGTH_LONG).show();
                    date.performClick();return;
                }
                if(current!=null&&NexaStore.assetHasSaleHistory(this,current.id)){
                    Toast.makeText(this,"سابقهٔ فروش تغییر کرده است؛ خرید ویرایش نشد.",Toast.LENGTH_LONG).show();return;
                }
                NexaStore.AssetEntry x=current==null?new NexaStore.AssetEntry():current;
                x.type=selectedType[0];
                x.name=name.getText().toString().trim();
                if(x.name.isEmpty())x.name="بدون مجموعه";
                x.amount=a;
                double divisor=10.0; // Storage has historically used toman; UI labels are rial.
                x.buyUnitPrice=b/divisor;
                double explicitQuote=(current!=null && quote.getText().toString().equals(originalQuoteText))
                    ?current.currentUnitPrice:num(quote.getText().toString())/divisor;
                if(explicitQuote>0 && (current==null||Double.compare(explicitQuote,current.currentUnitPrice)!=0))
                    x.quoteUpdatedAt=System.currentTimeMillis();
                x.currentUnitPrice=explicitQuote;
                if(x.currentUnitPrice<=0){
                    x.currentUnitPrice=x.buyUnitPrice;
                    x.quoteUpdatedAt=0;
                    if(current==null){
                        List<NexaStore.AssetEntry> previous=new ArrayList<>();
                        long latestQuote=0;
                        for(NexaStore.AssetEntry old:NexaStore.assets(this)){
                            if(AssetGroupQuoteEngine.belongs(old,x.type)){
                                previous.add(old);
                                latestQuote=Math.max(latestQuote,old.quoteUpdatedAt);
                            }
                        }
                        double groupPrice=AssetGroupQuoteEngine.sharedQuote(previous);
                        if(latestQuote>0&&Double.isFinite(groupPrice)){
                            x.currentUnitPrice=groupPrice;x.quoteUpdatedAt=latestQuote;
                        }
                    }
                }
                x.fee=f/divisor;
                x.currency="ریال";
                x.autoPrice=online.isChecked();
                x.alertTarget=current!=null&&alertTarget.getText().toString().equals(originalAlertText)
                    ?current.alertTarget:AssetMoneyUnit.toStored(num(alertTarget.getText().toString()),"ریال");
                x.alertAtBuy=alertBuy.isChecked();
                x.alertDirection=alertDirection.getSelectedItemPosition()==1?"up":(alertDirection.getSelectedItemPosition()==2?"down":"both");
                x.alertTriggered=false;x.buyDate=buyDate[0];
                x.note=note.getText().toString().trim();x.sellerId=sellerId[0];
                if(x.autoPrice){applyMarketToAsset(x);x.quoteUpdatedAt=0;}
                if(!(current==null?NexaStore.addAsset(this,x):NexaStore.updateAsset(this,x))){Toast.makeText(this,"ذخیره خرید تأیید نشد؛ اطلاعات تغییر نکرد.",Toast.LENGTH_LONG).show();return;}
                NexaStore.addHistory(this,"دارایی",(current==null?"خرید جدید: ":"ویرایش خرید: ")+x.name);
                PriceMonitorReceiver.schedule(this);
                render();saveDialog.dismiss();
            });
        });
        saveDialog.show();
        android.view.Window window=saveDialog.getWindow();
        if(window!=null)window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
    }
    private void pickSeller(String[] out,Button btn,EditText name){
        DirectoryPicker.seller(this,s->{out[0]=s.id;btn.setText("فروشنده: "+s.name);name.setText(s.name);});
    }
    private void updateOnlineAssets(){AssetMarketEngine.updateOnlineAssets(this);}
    private void applyMarketToAsset(NexaStore.AssetEntry x){double v=AssetMarketEngine.marketPrice(this,x.type);if(v>0)x.currentUnitPrice=v;}
    private void updateMarketText(){
        if(marketStatus==null || marketRateContainer==null)return;
        marketRateContainer.removeAllViews();
        long last=NexaStore.iranMarketUpdated(this);
        if(last<=0){
            marketStatus.setText("هنوز نرخ معتبری ذخیره نشده است. از آیکون تازه‌سازی استفاده کن.");
            if(marketHeaderFreshness!=null)marketHeaderFreshness.setText("هنوز دریافت نشده");
            if(marketSource!=null)marketSource.setText("");
            return;
        }
        long age=Math.max(0L,System.currentTimeMillis()-last);
        String freshness=AssetRateFormatter.freshness(age);
        marketStatus.setText("آخرین دریافت: "+PersianDateUtil.pretty(last)+"  •  "+freshness);
        if(marketHeaderFreshness!=null)marketHeaderFreshness.setText("آخرین نرخ: "+PersianDateUtil.pretty(last)+" • "+freshness);
        AssetRatesPanel.addGroup(this,marketRateContainer,"ارزها",new String[]{"دلار","یورو"},
                new double[]{NexaStore.iranUsd(this),NexaStore.iranEur(this)});
        AssetRatesPanel.addGroup(this,marketRateContainer,"طلا و اونس جهانی",
                new String[]{"طلای ۱۸ عیار","طلای ۲۴ عیار","اونس جهانی (USD)"},
                new double[]{NexaStore.iranGold18(this),NexaStore.iranGold24(this),NexaStore.iranOunce(this)});
        AssetRatesPanel.addGroup(this,marketRateContainer,"سکه‌ها",
                new String[]{"امامی","بهار آزادی","نیم‌سکه","ربع‌سکه","سکه گرمی"},
                new double[]{NexaStore.iranEmami(this),NexaStore.iranBahar(this),
                        NexaStore.iranHalf(this),NexaStore.iranQuarter(this),NexaStore.iranGerami(this)});
        if(marketSource!=null){
            String provider=NexaStore.iranMarketSource(this);
            String sourceClock=MarketChangeStore.sourceDate(this);
            marketSource.setText("منبع: "+(provider==null||provider.trim().isEmpty()?"نامشخص":provider)
                +(sourceClock.isEmpty()?"":" • زمان نرخ منبع: "+sourceClock)
                +" • نرخ‌های داخلی: ریال، اونس: دلار آمریکا");
        }
    }
    private void checkPriceAlerts(){AssetMarketEngine.checkAlerts(this);}
    private double cost(NexaStore.AssetEntry x){return AssetFinanceEngine.openCost(x);}
    private double value(NexaStore.AssetEntry x){return AssetFinanceEngine.marketValue(x);}
    private String persian(String raw){return PersianFinancialDisplay.digits(raw);}
    /** Prices are stored internally in toman for legacy compatibility; each asset's entered currency is a UI unit only. */
    /** Currency selection considers every stored lot, not only currently filtered purchases. */
    private String groupMoneyUnit(String groupName){return "ریال";}
    private String assetMoneyUnit(NexaStore.AssetEntry x){return "ریال";}
    private String money(double value,String unit){
        return "\u2066"+PersianFinancialDisplay.amount2(AssetMoneyUnit.fromStored(value,unit))+"\u2069 "+unit;
    }
    private String signedMoney(double value,String unit){
        return "\u2066"+(value>0?"+":"")+PersianFinancialDisplay.amount2(AssetMoneyUnit.fromStored(value,unit))+"\u2069 "+unit;
    }
    private String money(double value){return money(value,"ریال");}
    private String signedMoney(double value){return signedMoney(value,"ریال");}
    private String percent(double gain,double basis){
        if(!Double.isFinite(gain)||!Double.isFinite(basis)||basis<=0)return "—";
        return "\u2066"+persian(String.format(Locale.US,"%+.2f%%",gain/basis*100d))+"\u2069";
    }
    private TextView financialLine(String content){
        TextView t=UiKit.muted(this,content);
        t.setTextSize(12.5f);t.setMaxLines(3);
        return t;
    }
    private void renderAssetFilters(){
        if(filterContainer==null)return;
        filterContainer.removeAllViews();
        HorizontalScrollView scroll=new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);scroll.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        LinearLayout row=new LinearLayout(this);row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        String[] labels={"همه","سودده","زیان‌ده","هشدار فعال"};
        for(int i=0;i<labels.length;i++){
            final int selected=i;TextView chip=NexaAssetsUi.filter(this,labels[i],assetFilter==i);
            chip.setOnClickListener(v->{if(assetFilter!=selected){assetFilter=selected;render();}});
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,-2);
            if(i>0)lp.leftMargin=UiKit.dp(this,7);row.addView(chip,lp);
        }
        scroll.addView(row);filterContainer.addView(scroll);
    }
    private void render(){
        // Recreating card Views must not collapse expanded groups or reset the reader's scroll.
        final int scrollY=deferredRestoreScroll>=0?deferredRestoreScroll:
            (assetsScroll==null?0:assetsScroll.getScrollY());
        deferredRestoreScroll=-1;
        final String pageAtRender=assetPage;
        renderAssetContent();
        if(assetsScroll!=null && pageAtRender.equals(assetPage)){
            assetsScroll.post(()->{
                if(pageAtRender.equals(assetPage))assetsScroll.scrollTo(0,scrollY);
            });
        }
    }
    private void renderAssetContent(){renderAssetTypes();if(list==null)return;
        if("history".equals(assetPage))renderAssetHistory();
        list.removeAllViews();List<NexaStore.AssetEntry> data=NexaStore.assets(this);
        if(holdingsCount!=null)holdingsCount.setText("");
        double initial=AssetFinanceEngine.totalOpenCost(data),now=AssetFinanceEngine.totalMarketValue(data);
        double realized=AssetFinanceEngine.totalRealized(data),profit=now-initial+realized;
        double lifetimeReturn=AssetFinanceEngine.totalReturnPercent(data);
        if(portfolioTotal!=null)portfolioTotal.setText(money(now));
        if(portfolioChange!=null){portfolioChange.setText("سود/زیان کل: "+(profit>=0?"+":"")+money(profit)+
                (Double.isFinite(lifetimeReturn)?"  •  بازده کل: "+persian(String.format(Locale.US,"%+.2f%%",lifetimeReturn)):""));
            portfolioChange.setTextColor(R03DocumentUi.tone(this,profit>=0?UiKit.GREEN:UiKit.RED));}
        if(metricContainer!=null){metricContainer.removeAllViews();
            metricContainer.addView(NexaAssetsUi.metrics(this,
                new String[]{"بهای خرید","سود/زیان باز","سود فروش‌ها"},
                new String[]{money(initial),(now-initial>=0?"+":"")+money(now-initial),signedMoney(realized)},
                new int[]{UiKit.GOLD,now-initial>=0?UiKit.GREEN:UiKit.RED,realized>=0?UiKit.GREEN:UiKit.RED}));}
        renderAssetFilters();
        summary.setText("خریدها: "+persian(String.valueOf(data.size()))+
            "  •  نوع دارایی: "+persian(String.valueOf(new LinkedHashSet<String>(){{for(NexaStore.AssetEntry a:data)add(a.type);}}.size()))+
            "  •  سود/زیان کل: "+(profit>=0?"+":"")+money(profit));
        summary.setMaxLines(3);
        if(data.isEmpty()){TextView e=UiKit.muted(this,"هنوز خریدی ثبت نشده. از دکمه ثبت دارایی شروع کن.");e.setGravity(Gravity.CENTER);list.addView(e,UiKit.matchWrap(this,15,0));return;}
        List<NexaStore.AssetEntry> visible=new ArrayList<>();
        for(NexaStore.AssetEntry x:data){
            if(AssetOverviewPolicy.matches(assetFilter,cost(x),value(x),x.alertTarget>0||x.alertAtBuy))visible.add(x);
        }
        if(visible.isEmpty()){TextView e=UiKit.muted(this,"موردی برای این فیلتر پیدا نشد؛ از فیلتر «همه» استفاده کن.");
            e.setGravity(Gravity.CENTER);list.addView(e,UiKit.matchWrap(this,15,0));return;}
        if(groupedView)renderPortfolioGroups(visible);
        else renderFlatAssets(visible);
    }

    /** Reusable 2-column financial row: RTL labels and an independently measured number.
     * Numbers never share a single TextView with Persian captions or a long sentence. */
    private LinearLayout moneyRow(String label, String amount, int tone){
        LinearLayout row=new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView key=UiKit.muted(this,label);
        key.setTextSize(11.5f);
        key.setMaxLines(2);
        LinearLayout.LayoutParams keyLp=new LinearLayout.LayoutParams(0,-2,0.39f);
        row.addView(key,keyLp);
        TextView value=UiKit.title(this,amount);
        value.setTextColor(R03DocumentUi.tone(this,tone));
        value.setTextSize(13.5f);
        value.setMaxLines(2);
        value.setLayoutDirection(android.view.View.LAYOUT_DIRECTION_LTR);value.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        value.setAutoSizeTextTypeUniformWithConfiguration(11,14,1,TextView.AUTO_SIZE_TEXT_TYPE_UNIFORM);
        LinearLayout.LayoutParams valueLp=new LinearLayout.LayoutParams(0,-2,0.61f);
        row.addView(value,valueLp);
        return row;
    }
    private String assetUnit(String type){return AssetSelectionSheet.unit(type);}
    private TextView footnote(String text){
        TextView view=UiKit.muted(this,text);
        view.setTextSize(11f);
        view.setMaxLines(3);
        return view;
    }

    // Only essentials are displayed initially. One action bar, not stacked 48dp-wide buttons.
    private void renderPortfolioGroups(List<NexaStore.AssetEntry> visible){
        java.util.Collections.sort(visible,(a,b)->Long.compare(b.buyDate,a.buyDate));
        Map<String,List<NexaStore.AssetEntry>> groups=new LinkedHashMap<>();
        for(NexaStore.AssetEntry x:visible){
            String name=x.type==null||x.type.trim().isEmpty()?"سایر دارایی‌ها":x.type.trim();
            List<NexaStore.AssetEntry> members=groups.get(name);
            if(members==null){members=new ArrayList<>();groups.put(name,members);}
            members.add(x);
        }
        for(Map.Entry<String,List<NexaStore.AssetEntry>> group:groups.entrySet()){
            final String groupName=group.getKey();
            List<NexaStore.AssetEntry> members=group.getValue();
            double market=0,openCost=0;
            for(NexaStore.AssetEntry x:members){market+=value(x);openCost+=cost(x);}
            double gain=market-openCost;
            final String displayUnit=groupMoneyUnit(groupName);
            LinearLayout card=UiKit.cardLayout(this);
            card.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            card.setPadding(UiKit.dp(this,12),UiKit.dp(this,13),UiKit.dp(this,12),UiKit.dp(this,13));
            android.graphics.drawable.GradientDrawable masterSurface=new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                new int[]{R03HomeUi.cardColor(this),R03HomeUi.cardColor(this),R03HomeUi.subColor(this)});
            masterSurface.setCornerRadius(UiKit.dp(this,22));
            masterSurface.setStroke(UiKit.dp(this,1),R03HomeUi.accent(this));
            card.setBackground(masterSurface);
            LinearLayout headline=new LinearLayout(this);
            headline.setGravity(Gravity.CENTER_VERTICAL);
            headline.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            NexaOutlineIcon icon=new NexaOutlineIcon(this,AssetVisualPolicy.iconFor(groupName),groupName.contains("نقره")?R03HomeUi.muted(this):R03HomeUi.accent(this));
            headline.addView(icon,new LinearLayout.LayoutParams(UiKit.dp(this,27),UiKit.dp(this,27)));
            LinearLayout heading=new LinearLayout(this);heading.setOrientation(LinearLayout.VERTICAL);
            TextView name=UiKit.sectionTitle(this,groupName);name.setTextSize(15.5f);name.setMaxLines(2);
            heading.addView(name);
            TextView count=footnote("خلاصه کل دارایی • "+persian(String.valueOf(members.size()))+" خرید ثبت‌شده");
            heading.addView(count,UiKit.matchWrap(this,1,0));
            LinearLayout.LayoutParams titleLp=new LinearLayout.LayoutParams(0,-2,1f);
            headline.addView(heading,titleLp);
            // The action belongs to the group header, not to a particular lot.
            Button addLot=UiKit.secondaryButton(this,"+");
            addLot.setTextSize(25f);addLot.setTextColor(R03DocumentUi.tone(this,UiKit.GREEN));
            addLot.setContentDescription("ثبت خرید جدید برای "+groupName);
            addLot.setOnClickListener(v->editForm(null,groupName,null));
            headline.addView(addLot,new LinearLayout.LayoutParams(UiKit.dp(this,48),UiKit.dp(this,48)));
            card.addView(headline);
            TextView marketLabel=footnote("ارزش روز کل دارایی");
            marketLabel.setTextColor(R03HomeUi.muted(this));
            card.addView(marketLabel,UiKit.matchWrap(this,13,1));
            TextView marketValue=UiKit.title(this,money(market,displayUnit));
            marketValue.setTextSize(20f);marketValue.setMaxLines(2);
            marketValue.setAutoSizeTextTypeUniformWithConfiguration(12,20,1,TextView.AUTO_SIZE_TEXT_TYPE_UNIFORM);
            card.addView(marketValue,UiKit.matchWrap(this,0,8));
            double totalQuantity=AssetGroupQuoteEngine.quantity(members);
            LinearLayout summaryMetrics=new LinearLayout(this);
            summaryMetrics.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            summaryMetrics.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout costTile=darkMetricTile("بهای تمام‌شده",money(openCost,displayUnit));
            summaryMetrics.addView(costTile,new LinearLayout.LayoutParams(0,-2,1f));
            LinearLayout qtyTile=darkMetricTile("موجودی خالص",persian(AssetPurchaseMath.quantityText(totalQuantity))+" "+assetUnit(groupName));
            LinearLayout.LayoutParams qtyTileLp=new LinearLayout.LayoutParams(0,-2,1f);
            qtyTileLp.rightMargin=UiKit.dp(this,8);
            summaryMetrics.addView(qtyTile,qtyTileLp);
            card.addView(summaryMetrics,UiKit.matchWrap(this,3,8));
            TextView profit=NexaAssetsUi.profitBadge(this,gain,
                "سود/زیان باز کل: "+signedMoney(gain,displayUnit)+"  ("+percent(gain,openCost)+")");
            profit.setMaxLines(3);
            profit.setTextSize(12f);
            card.addView(profit,UiKit.matchWrap(this,0,5));

            // Secondary metrics have no reason to occupy the first viewport.
            LinearLayout extras=new LinearLayout(this);
            extras.setOrientation(LinearLayout.VERTICAL);
            extras.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            extras.setVisibility(expandedAssetGroups.contains(groupName)?View.VISIBLE:View.GONE);
            double qty=totalQuantity;
            if(qty>0 && openCost>0)
                extras.addView(moneyRow("میانگین خرید",money(openCost/qty,displayUnit),UiKit.TEXT),UiKit.matchWrap(this,6,5));
            double shared=AssetGroupQuoteEngine.sharedQuote(members);
            extras.addView(moneyRow("نرخ ثبت‌شده",Double.isFinite(shared)?money(shared,displayUnit):"متفاوت / ثبت‌نشده",UiKit.TEXT),UiKit.matchWrap(this,0,5));
            boolean hasSales=false;
            for(NexaStore.AssetEntry x:members)if(x.soldAmount>0){hasSales=true;break;}
            if(hasSales){
                double realized=AssetFinanceEngine.totalRealized(members);
                double lifetime=gain+realized;
                extras.addView(moneyRow("سود فروش‌های قبلی",signedMoney(realized,displayUnit),realized>=0?UiKit.GREEN:UiKit.RED),UiKit.matchWrap(this,0,5));
                extras.addView(moneyRow("سود/زیان کل",signedMoney(lifetime,displayUnit)+" ("+percent(lifetime,AssetFinanceEngine.totalInvestedCost(members))+")",lifetime>=0?UiKit.GREEN:UiKit.RED),UiKit.matchWrap(this,0,6));
            }
            long updated=0;
            for(NexaStore.AssetEntry x:members)updated=Math.max(updated,x.quoteUpdatedAt);
            if(updated>0)extras.addView(footnote("آخرین نرخ دستی: "+PersianDateUtil.pretty(updated)),UiKit.matchWrap(this,2,7));
            else extras.addView(footnote("نرخ مستقل برای گروه ثبت نشده؛ قیمت خرید ممکن است مبنای نمایش باشد."),UiKit.matchWrap(this,2,7));

            // Second visual layer: a darker purchase section with a gold delimiter,
            // distinct from the group's headline/valuation. Uses the approved HTML palette.
            LinearLayout details=new LinearLayout(this);
            details.setOrientation(LinearLayout.VERTICAL);
            details.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            details.setPadding(UiKit.dp(this,11),UiKit.dp(this,0),UiKit.dp(this,11),UiKit.dp(this,12));
            android.graphics.drawable.GradientDrawable detailsSurface=UiKit.rounded(this,R03HomeUi.bg(this),17);
            detailsSurface.setStroke(UiKit.dp(this,1),R03HomeUi.border(this));
            details.setBackground(detailsSurface);
            details.setVisibility(expandedAssetGroups.contains(groupName)?View.VISIBLE:View.GONE);
            View goldDivider=new View(this);
            goldDivider.setBackgroundColor(R03HomeUi.border(this));
            details.addView(goldDivider,new LinearLayout.LayoutParams(-1,UiKit.dp(this,1)));
            LinearLayout detailHeader=new LinearLayout(this);
            detailHeader.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            detailHeader.setGravity(Gravity.CENTER_VERTICAL);
            View goldBar=new View(this);
            goldBar.setBackground(UiKit.rounded(this,R03HomeUi.accent(this),4));
            detailHeader.addView(goldBar,new LinearLayout.LayoutParams(UiKit.dp(this,4),UiKit.dp(this,35)));
            LinearLayout detailTitleStack=new LinearLayout(this);
            detailTitleStack.setOrientation(LinearLayout.VERTICAL);
            TextView detailTitle=UiKit.sectionTitle(this,"خریدهای این دارایی");
            detailTitle.setTextSize(14f);detailTitle.setTextColor(R03DocumentUi.tone(this,UiKit.TEXT));
            detailTitleStack.addView(detailTitle);
            TextView subTitle=footnote(persian(String.valueOf(members.size()))+" خرید مستقل از "+groupName);
            detailTitleStack.addView(subTitle,UiKit.matchWrap(this,1,0));
            LinearLayout.LayoutParams detailTitleLp=new LinearLayout.LayoutParams(0,-2,1f);
            detailTitleLp.rightMargin=UiKit.dp(this,9);
            detailHeader.addView(detailTitleStack,detailTitleLp);
            details.addView(detailHeader,UiKit.matchWrap(this,12,12));
            for(int i=0;i<members.size();i++){
                NexaStore.AssetEntry purchase=members.get(i);
                details.addView(purchaseTimelineRow(purchase,i),UiKit.matchWrap(this,i==0?0:5,7));
            }
            LinearLayout actions=new LinearLayout(this);
            actions.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            actions.setGravity(Gravity.CENTER_VERTICAL);
            Button price=UiKit.secondaryButton(this,"✎  ثبت نرخ روز");
            price.setTextSize(12f);price.setTextColor(R03DocumentUi.tone(this,UiKit.GOLD));
            price.setContentDescription("ثبت قیمت روز برای همه خریدهای "+groupName);
            price.setOnClickListener(v->editGroupMarketPrice(groupName,members));
            actions.addView(price,new LinearLayout.LayoutParams(0,UiKit.dp(this,48),0.47f));
            Button expand=UiKit.secondaryButton(this,"خریدها ("+persian(String.valueOf(members.size()))+")  ▾");
            expand.setTextSize(12f);
            expand.setContentDescription("نمایش جزئیات و خریدهای "+groupName);
            LinearLayout.LayoutParams expandLp=new LinearLayout.LayoutParams(0,UiKit.dp(this,48),0.53f);
            expandLp.rightMargin=UiKit.dp(this,7);
            actions.addView(expand,expandLp);
            expand.setText(expandedAssetGroups.contains(groupName)?"بستن  ▴":"خریدها ("+persian(String.valueOf(members.size()))+")  ▾");
            expand.setOnClickListener(v->{
                boolean show=details.getVisibility()!=View.VISIBLE;
                if(show)expandedAssetGroups.add(groupName);
                else expandedAssetGroups.remove(groupName);
                details.setVisibility(show?View.VISIBLE:View.GONE);
                extras.setVisibility(show?View.VISIBLE:View.GONE);
                expand.setText(show?"بستن  ▴":"خریدها ("+persian(String.valueOf(members.size()))+")  ▾");
            });
            card.addView(actions,UiKit.matchWrap(this,8,0));
            card.addView(extras);
            // Clear parent→child hierarchy; keep the purchase section subordinate.
            card.addView(details,UiKit.matchWrap(this,10,0));
            list.addView(card,UiKit.matchWrap(this,0,9));
        }
    }
    /** Third visual layer: navy-blue purchase ticket with its own heading and compact view. */
    private LinearLayout darkMetricTile(String title,String value){
        LinearLayout tile=new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        tile.setPadding(UiKit.dp(this,9),UiKit.dp(this,10),UiKit.dp(this,9),UiKit.dp(this,10));
        android.graphics.drawable.GradientDrawable background=UiKit.rounded(this,R03HomeUi.cardColor(this),12);
        background.setStroke(UiKit.dp(this,1),R03HomeUi.border(this));
        tile.setBackground(background);
        TextView caption=UiKit.muted(this,title);
        caption.setTextSize(10.5f);
        tile.addView(caption,UiKit.matchWrap(this,0,5));
        TextView amount=UiKit.title(this,value);
        amount.setTextSize(13f);amount.setMaxLines(2);
        amount.setAutoSizeTextTypeUniformWithConfiguration(10,13,1,TextView.AUTO_SIZE_TEXT_TYPE_UNIFORM);
        tile.addView(amount);
        return tile;
    }
    private LinearLayout purchaseTimelineRow(NexaStore.AssetEntry x,int position){
        LinearLayout row=new LinearLayout(this);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        row.setGravity(Gravity.TOP);
        LinearLayout rail=new LinearLayout(this);
        rail.setOrientation(LinearLayout.VERTICAL);
        rail.setGravity(Gravity.CENTER_HORIZONTAL);
        rail.setPadding(0,UiKit.dp(this,15),0,0);
        View dot=new View(this);
        android.graphics.drawable.GradientDrawable dotSurface=UiKit.rounded(this,R03HomeUi.accent(this),9);
        dotSurface.setStroke(UiKit.dp(this,2),R03HomeUi.border(this));
        dot.setBackground(dotSurface);
        rail.addView(dot,new LinearLayout.LayoutParams(UiKit.dp(this,12),UiKit.dp(this,12)));
        View line=new View(this);
        line.setBackgroundColor(R03HomeUi.border(this));
        LinearLayout.LayoutParams railLineLp=new LinearLayout.LayoutParams(UiKit.dp(this,1),UiKit.dp(this,48));
        railLineLp.topMargin=UiKit.dp(this,4);
        rail.addView(line,railLineLp);
        row.addView(rail,new LinearLayout.LayoutParams(UiKit.dp(this,16),-2));
        LinearLayout ticket=compactPurchaseCard(x,position);
        LinearLayout.LayoutParams ticketLp=new LinearLayout.LayoutParams(0,-2,1f);
        ticketLp.rightMargin=UiKit.dp(this,6);
        row.addView(ticket,ticketLp);
        return row;
    }
    private LinearLayout compactPurchaseCard(NexaStore.AssetEntry x){
        return compactPurchaseCard(x,-1);
    }
    private LinearLayout compactPurchaseCard(NexaStore.AssetEntry x,int position){
        double gain=AssetFinanceEngine.unrealizedProfit(x);
        LinearLayout card=NexaAssetsUi.purchaseCard(this,gain);
        android.graphics.drawable.GradientDrawable lotSurface=new android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
            new int[]{R03HomeUi.cardColor(this),R03HomeUi.subColor(this)});
        lotSurface.setCornerRadius(UiKit.dp(this,16));
        lotSurface.setStroke(UiKit.dp(this,1),R03HomeUi.border(this));
        card.setBackground(lotSurface);
        card.setPadding(UiKit.dp(this,11),UiKit.dp(this,11),UiKit.dp(this,11),UiKit.dp(this,12));
        final boolean defaultExpanded=position<=0;
        final boolean isExpanded=purchaseExpansion.containsKey(x.id)?Boolean.TRUE.equals(purchaseExpansion.get(x.id)):defaultExpanded;
        LinearLayout ticketHeader=new LinearLayout(this);
        ticketHeader.setGravity(Gravity.CENTER_VERTICAL);
        ticketHeader.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        TextView number=UiKit.title(this,position>=0?persian(String.valueOf(position+1)):"•");
        number.setGravity(Gravity.CENTER);
        number.setTextColor(R03DocumentUi.tone(this,UiKit.GOLD));
        number.setTextSize(13f);
        android.graphics.drawable.GradientDrawable numberBg=UiKit.rounded(this,R03HomeUi.subColor(this),9);
        numberBg.setStroke(UiKit.dp(this,1),R03HomeUi.border(this));
        number.setBackground(numberBg);
        ticketHeader.addView(number,new LinearLayout.LayoutParams(UiKit.dp(this,30),UiKit.dp(this,30)));
        LinearLayout ticketTitle=new LinearLayout(this);
        ticketTitle.setOrientation(LinearLayout.VERTICAL);
        TextView purchaseTitle=UiKit.title(this,position>=0?"خرید "+persian(String.valueOf(position+1)):x.type);
        purchaseTitle.setTextSize(13.5f);
        ticketTitle.addView(purchaseTitle);
        NexaStore.ShoppingSeller seller=NexaStore.sellerById(this,x.sellerId);
        String owner=seller!=null?seller.name:x.name;
        TextView purchaseDate=footnote(PersianDateUtil.pretty(x.buyDate)+
            (owner==null||owner.trim().isEmpty()?"":" • "+owner));
        purchaseDate.setTextSize(10f);
        purchaseDate.setMaxLines(2);
        ticketTitle.addView(purchaseDate,UiKit.matchWrap(this,1,0));
        LinearLayout.LayoutParams titleLp=new LinearLayout.LayoutParams(0,-2,1f);
        titleLp.rightMargin=UiKit.dp(this,8);
        ticketHeader.addView(ticketTitle,titleLp);
        Button collapse=UiKit.secondaryButton(this,isExpanded?"⌃":"⌄");
        collapse.setTextSize(16f);
        collapse.setContentDescription((isExpanded?"بستن جزئیات ":"نمایش جزئیات ")+(position>=0?"خرید "+persian(String.valueOf(position+1)):x.type));
        collapse.setBackground(UiKit.rounded(this,R03HomeUi.subColor(this),10));
        ticketHeader.addView(collapse,new LinearLayout.LayoutParams(UiKit.dp(this,48),UiKit.dp(this,48)));
        card.addView(ticketHeader,UiKit.matchWrap(this,0,9));
        View line=new View(this);
        line.setBackgroundColor(R03HomeUi.border(this));
        card.addView(line,new LinearLayout.LayoutParams(-1,UiKit.dp(this,1)));
        LinearLayout valueRow=new LinearLayout(this);
        valueRow.setGravity(Gravity.CENTER_VERTICAL);
        valueRow.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        LinearLayout valueStack=new LinearLayout(this);valueStack.setOrientation(LinearLayout.VERTICAL);
        TextView marketLabel=footnote("ارزش روز این خرید");
        marketLabel.setTextSize(10f);
        valueStack.addView(marketLabel);
        TextView valueLabel=UiKit.title(this,money(value(x),assetMoneyUnit(x)));
        valueLabel.setTextSize(16f);valueLabel.setMaxLines(2);
        valueLabel.setAutoSizeTextTypeUniformWithConfiguration(11,16,1,TextView.AUTO_SIZE_TEXT_TYPE_UNIFORM);
        valueStack.addView(valueLabel,UiKit.matchWrap(this,2,0));
        valueRow.addView(valueStack,new LinearLayout.LayoutParams(0,-2,0.64f));
        LinearLayout qtyStack=new LinearLayout(this);qtyStack.setOrientation(LinearLayout.VERTICAL);
        TextView qtyCaption=footnote("مقدار ثبت‌شده");qtyCaption.setTextSize(10f);
        qtyStack.addView(qtyCaption);
        TextView qty=UiKit.title(this,persian(AssetPurchaseMath.quantityText(x.amount))+" "+assetUnit(x.type));
        qty.setTextSize(11.5f);qty.setMaxLines(2);
        qty.setAutoSizeTextTypeUniformWithConfiguration(9,12,1,TextView.AUTO_SIZE_TEXT_TYPE_UNIFORM);
        qtyStack.addView(qty,UiKit.matchWrap(this,2,0));
        LinearLayout.LayoutParams qtyLp=new LinearLayout.LayoutParams(0,-2,0.36f);
        qtyLp.rightMargin=UiKit.dp(this,6);
        valueRow.addView(qtyStack,qtyLp);
        card.addView(valueRow,UiKit.matchWrap(this,10,2));
        LinearLayout detailBody=new LinearLayout(this);detailBody.setOrientation(LinearLayout.VERTICAL);
        detailBody.setVisibility(isExpanded?View.VISIBLE:View.GONE);
        detailBody.addView(moneyRow("بهای تمام‌شده",money(cost(x),assetMoneyUnit(x)),UiKit.TEXT),UiKit.matchWrap(this,5,5));
        TextView profit=NexaAssetsUi.profitBadge(this,gain,
            (gain>=0?"سود این خرید: ":"زیان این خرید: ")+signedMoney(gain,assetMoneyUnit(x))+" ("+percent(gain,cost(x))+")");
        profit.setTextSize(11f);profit.setMaxLines(3);
        detailBody.addView(profit,UiKit.matchWrap(this,4,9));
        LinearLayout actions=new LinearLayout(this);
        actions.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        Button edit=UiKit.secondaryButton(this,"جزئیات / ویرایش");
        edit.setTextSize(11.5f);edit.setOnClickListener(v->showAssetDetails(x));
        actions.addView(edit,new LinearLayout.LayoutParams(0,-2,1f));
        if(x.amount>0){
            Button sell=UiKit.secondaryButton(this,"فروش");sell.setTextSize(11.5f);
            sell.setOnClickListener(v->sellForm(x));
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(UiKit.dp(this,79),-2);
            lp.rightMargin=UiKit.dp(this,7);actions.addView(sell,lp);
        }
        detailBody.addView(actions,UiKit.matchWrap(this,1,0));
        card.addView(detailBody);
        collapse.setOnClickListener(v->{
            boolean show=detailBody.getVisibility()!=View.VISIBLE;
            purchaseExpansion.put(x.id,show);
            detailBody.setVisibility(show?View.VISIBLE:View.GONE);
            collapse.setText(show?"⌃":"⌄");
            collapse.setContentDescription((show?"بستن جزئیات ":"نمایش جزئیات ")+x.type);
        });
        ticketHeader.setOnClickListener(v->collapse.performClick());
        ticketHeader.setContentDescription("باز یا بسته کردن جزئیات خرید در "+x.type);
        return card;
    }
    // Default view: no nested accordions, no repeated totals or four-button toolbars.
    // Compact, scannable cards: the portfolio is a list of assets, not a stack of mini forms.
    private void renderFlatAssets(List<NexaStore.AssetEntry> visible){
        java.util.Collections.sort(visible,(a,b)->Long.compare(b.buyDate,a.buyDate));
        for(NexaStore.AssetEntry x:visible)list.addView(compactPurchaseCard(x),UiKit.matchWrap(this,0,8));
    }

    /** Shared compact purchase-details pattern: hero > key metrics > essentials > optional details. */
    private void showAssetDetails(NexaStore.AssetEntry x){
        LinearLayout content=UiKit.dialogPanel(this);
        double profit=value(x)-cost(x);
        String unit=assetMoneyUnit(x);
        LinearLayout heading=new LinearLayout(this);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        heading.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        heading.addView(new NexaOutlineIcon(this,AssetVisualPolicy.iconFor(x.type),R03HomeUi.accent(this)),
            new LinearLayout.LayoutParams(UiKit.dp(this,30),UiKit.dp(this,30)));
        LinearLayout titleCol=new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        titleCol.addView(UiKit.sectionTitle(this,x.type==null?"جزئیات خرید":x.type));
        TextView subtitle=footnote("خرید • "+PersianDateUtil.pretty(x.buyDate));
        titleCol.addView(subtitle,UiKit.matchWrap(this,2,0));
        LinearLayout.LayoutParams titleLp=new LinearLayout.LayoutParams(0,-2,1f);
        titleLp.rightMargin=UiKit.dp(this,10);
        heading.addView(titleCol,titleLp);
        content.addView(heading,UiKit.matchWrap(this,0,12));

        LinearLayout hero=NexaAssetsUi.hero(this);
        hero.addView(UiKit.muted(this,"ارزش روز این خرید"),UiKit.matchWrap(this,0,7));
        TextView todayValue=UiKit.title(this,money(value(x),unit));
        todayValue.setTextSize(23f);
        todayValue.setAutoSizeTextTypeUniformWithConfiguration(16,23,1,TextView.AUTO_SIZE_TEXT_TYPE_UNIFORM);
        hero.addView(todayValue,UiKit.matchWrap(this,0,8));
        TextView gain=UiKit.muted(this,(profit>=0?"سود: ":"زیان: ")+
            signedMoney(profit,unit)+"  ("+percent(profit,cost(x))+")");
        gain.setTextColor(R03DocumentUi.tone(this,profit>=0?UiKit.GREEN:UiKit.RED));
        gain.setTextSize(13f);
        hero.addView(gain);
        content.addView(hero,UiKit.matchWrap(this,0,10));

        LinearLayout metrics=new LinearLayout(this);
        metrics.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        LinearLayout.LayoutParams metricA=new LinearLayout.LayoutParams(0,-2,1f);
        metrics.addView(darkMetricTile("بهای خرید",money(cost(x),unit)),metricA);
        LinearLayout.LayoutParams metricB=new LinearLayout.LayoutParams(0,-2,1f);
        metricB.rightMargin=UiKit.dp(this,8);
        metrics.addView(darkMetricTile("موجودی خالص",persian(AssetPurchaseMath.quantityText(x.amount))+" "+assetUnit(x.type)),metricB);
        content.addView(metrics,UiKit.matchWrap(this,0,13));

        TextView section=UiKit.sectionTitle(this,"مشخصات معامله");
        section.setTextSize(14f);
        content.addView(section,UiKit.matchWrap(this,0,8));
        LinearLayout facts=new LinearLayout(this);facts.setOrientation(LinearLayout.VERTICAL);
        facts.setPadding(UiKit.dp(this,10),UiKit.dp(this,10),UiKit.dp(this,10),UiKit.dp(this,10));
        facts.setBackground(UiKit.rounded(this,R03HomeUi.subColor(this),14));
        facts.addView(detailFactRow("تاریخ خرید",PersianDateUtil.pretty(x.buyDate)),UiKit.matchWrap(this,0,7));
        facts.addView(detailFactRow("قیمت خرید هر واحد",money(x.buyUnitPrice,unit)),UiKit.matchWrap(this,0,7));
        facts.addView(detailFactRow("آخرین نرخ ثبت‌شده",money(x.currentUnitPrice,unit)),UiKit.matchWrap(this,0,0));
        content.addView(facts,UiKit.matchWrap(this,0,12));
        if(x.soldAmount>0||!x.saleMetadata.isEmpty()){
            content.addView(UiKit.sectionTitle(this,"سوابق فروش"),UiKit.matchWrap(this,0,5));
            renderDatedUnitSales(content,x.id);
        }

        LinearLayout more=new LinearLayout(this);more.setOrientation(LinearLayout.VERTICAL);
        more.addView(detailFactRow("کارمزد",money(x.fee,unit)),UiKit.matchWrap(this,4,6));
        more.addView(detailFactRow("مقدار خالص دقیق",persian(AssetPurchaseMath.quantityText(x.amount))+" "+assetUnit(x.type)),UiKit.matchWrap(this,0,6));
        more.addView(detailFactRow("بهای تمام‌شده باقیمانده",money(cost(x),unit)),UiKit.matchWrap(this,0,6));
        if(x.name!=null&&!x.name.trim().isEmpty())more.addView(detailFactRow("مجموعه",x.name),UiKit.matchWrap(this,0,6));
        if(x.soldAmount>0)more.addView(detailFactRow("مقدار فروخته‌شده",persian(AssetPurchaseMath.quantityText(x.soldAmount))),UiKit.matchWrap(this,0,6));
        if(x.realizedProfit!=0)more.addView(detailFactRow("سود تحقق‌یافته",money(x.realizedProfit,unit)),UiKit.matchWrap(this,0,6));
        if(x.alertTarget>0||x.alertAtBuy)more.addView(detailFactRow("هشدار قیمت","فعال"),UiKit.matchWrap(this,0,6));
        if(x.note!=null&&!x.note.trim().isEmpty())more.addView(detailFactRow("یادداشت",x.note),UiKit.matchWrap(this,0,6));
        content.addView(UiKit.formDisclosure(this,"جزئیات محاسبه و کارمزد",more,false),UiKit.matchWrap(this,0,14));

        LinearLayout actions=new LinearLayout(this);actions.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        Button edit=UiKit.primaryButton(this,"ویرایش خرید");
        Button alert=UiKit.secondaryButton(this,"هشدار قیمت");
        Button options=UiKit.secondaryButton(this,"⋯");
        LinearLayout.LayoutParams editLp=new LinearLayout.LayoutParams(0,UiKit.dp(this,48),1f);
        actions.addView(edit,editLp);
        LinearLayout.LayoutParams alertLp=new LinearLayout.LayoutParams(0,UiKit.dp(this,48),1f);
        alertLp.rightMargin=UiKit.dp(this,6);
        actions.addView(alert,alertLp);
        LinearLayout.LayoutParams optionsLp=new LinearLayout.LayoutParams(UiKit.dp(this,48),UiKit.dp(this,48));
        optionsLp.rightMargin=UiKit.dp(this,6);
        options.setContentDescription("گزینه‌های بیشتر خرید");
        actions.addView(options,optionsLp);
        content.addView(actions,UiKit.matchWrap(this,0,0));
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(false);
        scroll.addView(content);
        AlertDialog dialog=R03PlannerUi.plannerDialog(this).setTitle("جزئیات خرید")
            .setView(scroll).setNegativeButton("بستن",null).create();
        if(x.amount>0){
            Button sale=UiKit.secondaryButton(this,"ثبت فروش این خرید");
            sale.setOnClickListener(v->{dialog.dismiss();sellForm(x);});
            content.addView(sale,UiKit.matchWrap(this,8,0));
        }
        edit.setOnClickListener(v->{dialog.dismiss();editForm(x);});
        alert.setOnClickListener(v->{dialog.dismiss();priceAlertDialog(x);});
        options.setOnClickListener(v->R03PlannerUi.plannerDialog(this)
            .setItems(new String[]{"حذف این خرید"},(menu,selected)->{
                if(selected!=0)return;
                R03PlannerUi.plannerDialog(this).setTitle("حذف خرید؟")
                    .setMessage(x.type+" • "+PersianDateUtil.pretty(x.buyDate))
                    .setPositiveButton("حذف",(d,w)->{
                        if(NexaStore.assetHasSaleHistory(this,x.id)){
                            Toast.makeText(this,"برای حفظ تاریخچهٔ فروش، حذف این خرید امکان‌پذیر نیست.",Toast.LENGTH_LONG).show();return;
                        }
                        if(!NexaStore.removeAsset(this,x.id)){Toast.makeText(this,"حذف تأیید نشد؛ اطلاعات حفظ شد.",Toast.LENGTH_LONG).show();return;}PriceMonitorReceiver.schedule(this);
                        dialog.dismiss();render();
                    }).setNegativeButton("انصراف",null).show();
            }).show());
        dialog.show();
    }
    private LinearLayout detailFactRow(String label,String value){
        LinearLayout row=new LinearLayout(this);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView l=UiKit.muted(this,label);l.setTextSize(11.5f);
        row.addView(l,new LinearLayout.LayoutParams(0,-2,1f));
        TextView v=UiKit.title(this,value);v.setTextSize(12f);
        v.setMaxLines(3);v.setGravity(Gravity.END);
        row.addView(v,new LinearLayout.LayoutParams(0,-2,1.4f));
        return row;
    }

    private void priceAlertDialog(NexaStore.AssetEntry x){
        LinearLayout box=UiKit.dialogPanel(this);
        final String entryUnit=assetMoneyUnit(x);
        EditText target=field("قیمت هدف ("+entryUnit+")");target.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);NumberFormatUtil.attachThousandsDecimal(target);
        if(x.alertTarget>0)target.setText(moneyFormat.format(AssetMoneyUnit.fromStored(x.alertTarget,entryUnit)));
        Spinner mode=picker(java.util.Arrays.asList("بالاتر از قیمت هدف","پایین‌تر از قیمت هدف","دقیقاً قیمت هدف","عبور از قیمت هدف"));
        int pos="down".equals(x.alertDirection)?1:("exact".equals(x.alertDirection)?2:("both".equals(x.alertDirection)?3:0));mode.setSelection(pos);
        CheckBox atBuy=R03PlannerUi.plannerCheck(this);atBuy.setText("هدف = قیمت همین خرید ("+money(x.buyUnitPrice,entryUnit)+")");atBuy.setTextColor(R03DocumentUi.tone(this,UiKit.TEXT));atBuy.setChecked(x.alertAtBuy);
        LinearLayout heading=new LinearLayout(this);
        heading.setGravity(Gravity.CENTER_VERTICAL);heading.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        heading.addView(new NexaOutlineIcon(this,AssetVisualPolicy.iconFor(x.type),R03HomeUi.accent(this)),
                new LinearLayout.LayoutParams(UiKit.dp(this,30),UiKit.dp(this,30)));
        TextView assetName=UiKit.sectionTitle(this,x.type==null?"دارایی":x.type);
        assetName.setTextSize(16f);
        LinearLayout.LayoutParams assetNameLp=new LinearLayout.LayoutParams(0,-2,1f);
        assetNameLp.rightMargin=UiKit.dp(this,10);
        heading.addView(assetName,assetNameLp);
        box.addView(heading,UiKit.matchWrap(this,0,8));
        box.addView(UiKit.muted(this,"مبنای هشدار: خرید ثبت‌شده در "+PersianDateUtil.pretty(x.buyDate)),UiKit.matchWrap(this,0,9));
        box.addView(target,UiKit.matchWrap(this,0,8));box.addView(mode,UiKit.matchWrap(this,0,8));box.addView(atBuy,UiKit.matchWrap(this,0,4));
        AlertDialog dlg=R03PlannerUi.plannerDialog(this).setTitle("هشدار قیمت • "+x.type).setView(box)
            .setPositiveButton("ذخیره",null).setNeutralButton("خاموش کردن",null).setNegativeButton("انصراف",null).create();
        dlg.setOnShowListener(v->{
            dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(b->{double t=AssetMoneyUnit.toStored(num(target.getText().toString()),entryUnit);if(!atBuy.isChecked()&&t<=0){Toast.makeText(this,"قیمت هدف را وارد کن.",Toast.LENGTH_SHORT).show();return;}x.alertAtBuy=atBuy.isChecked();x.alertTarget=x.alertAtBuy?0:t;int m=mode.getSelectedItemPosition();x.alertDirection=m==0?"up":m==1?"down":m==2?"exact":"both";x.alertTriggered=false;x.lastAlertObservedPrice=x.currentUnitPrice;if(!NexaStore.updateAsset(this,x)){Toast.makeText(this,"تغییر ذخیره نشد؛ صفحه را دوباره باز کنید.",Toast.LENGTH_LONG).show();return;}PriceMonitorReceiver.schedule(this);dlg.dismiss();render();});
            dlg.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(b->{x.alertTarget=0;x.alertAtBuy=false;x.alertTriggered=false;x.lastAlertObservedPrice=0;if(!NexaStore.updateAsset(this,x)){Toast.makeText(this,"تغییر ذخیره نشد؛ صفحه را دوباره باز کنید.",Toast.LENGTH_LONG).show();return;}PriceMonitorReceiver.schedule(this);dlg.dismiss();render();});
        });dlg.show();
    }

    /** Manual NAV/quote is applied atomically to ALL purchases of the type, not just visible filters. */
    private void editGroupMarketPrice(String groupName,List<NexaStore.AssetEntry> displayed){
        List<NexaStore.AssetEntry> entries=new ArrayList<>();
        for(NexaStore.AssetEntry x:NexaStore.assets(this))if(AssetGroupQuoteEngine.belongs(x,groupName))entries.add(x);
        if(entries.isEmpty()){Toast.makeText(this,"خریدی برای این گروه ثبت نشده است.",Toast.LENGTH_SHORT).show();return;}
        final String quoteUnit=groupMoneyUnit(groupName);
        LinearLayout box=UiKit.dialogPanel(this);
        box.addView(UiKit.sectionTitle(this,"قیمت روز • "+groupName),UiKit.matchWrap(this,0,8));
        box.addView(financialLine("قیمت هر واحد را به «"+quoteUnit+"» وارد کن. همه خریدهای این گروه، حتی خریدهای مخفی‌شده با فیلتر، با همان نرخ ارزش‌گذاری می‌شوند. قیمت خرید و تاریخچه فروش تغییر نمی‌کنند."),UiKit.matchWrap(this,0,10));
        double old=AssetGroupQuoteEngine.sharedQuote(entries);
        box.addView(financialLine("نرخ فعلی گروه: "+(Double.isFinite(old)?money(old,quoteUnit):"نرخ یکسانی ثبت نشده")),UiKit.matchWrap(this,0,8));
        EditText price=field("قیمت روز هر واحد ("+quoteUnit+")");
        price.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
        NumberFormatUtil.attachThousandsDecimal(price);
        if(Double.isFinite(old))price.setText(moneyFormat.format(AssetMoneyUnit.fromStored(old,quoteUnit)));
        box.addView(price,UiKit.matchWrap(this,0,9));
        double totalCost=AssetFinanceEngine.totalOpenCost(entries);
        double quantity=AssetGroupQuoteEngine.quantity(entries);
        TextView preview=financialLine("قیمت را وارد کن تا ارزش روز و سود/زیان پیش از ثبت نمایش داده شود.");
        box.addView(preview,UiKit.matchWrap(this,0,3));
        TextWatcher watcher=new TextWatcher(){
            public void beforeTextChanged(CharSequence text,int start,int count,int after){}
            public void onTextChanged(CharSequence text,int start,int before,int count){
                double p=AssetMoneyUnit.toStored(num(text.toString()),quoteUnit);double market=quantity*p;
                if(!AssetGroupQuoteEngine.validQuote(p)||!Double.isFinite(market)){
                    preview.setText("قیمت روز معتبر وارد کن.");return;
                }
                double gain=market-totalCost;
                preview.setText("ارزش روز کل: "+money(market,quoteUnit)
                    +"\nسود/زیان باز گروه: "+(gain>=0?"+":"")+money(gain,quoteUnit)
                    +" ("+percent(gain,totalCost)+")"
                    +"\nتعداد خریدها: "+persian(String.valueOf(entries.size())));
                preview.setTextColor(R03DocumentUi.tone(AssetsActivity.this,gain>=0?UiKit.GREEN:UiKit.RED));
            }
            public void afterTextChanged(Editable text){}
        };
        price.addTextChangedListener(watcher);
        ScrollView scroll=new ScrollView(this);
        scroll.addView(box);
        AlertDialog dialog=R03PlannerUi.plannerDialog(this).setTitle("ثبت قیمت روز گروه")
            .setView(scroll).setPositiveButton("ثبت برای کل گروه",null)
            .setNegativeButton("انصراف",null).create();
        dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            double newQuote=AssetMoneyUnit.toStored(num(price.getText().toString()),quoteUnit);
            if(!AssetGroupQuoteEngine.validQuote(newQuote)){
                price.setError("قیمت باید مثبت و معتبر باشد.");return;
            }
            // Re-read persistent holdings; never overwrite a subset from the filtered display.
            List<NexaStore.AssetEntry> latest=NexaStore.assets(this);
            int changed=AssetGroupQuoteEngine.applyQuote(latest,groupName,newQuote,System.currentTimeMillis());
            if(changed<=0){
                Toast.makeText(this,"مقادیر خرید معتبر نیستند؛ هیچ تغییری ذخیره نشد.",Toast.LENGTH_LONG).show();return;
            }
            if(!NexaStore.saveAssets(this,latest)){Toast.makeText(this,"قیمت ذخیره نشد؛ دوباره تلاش کنید.",Toast.LENGTH_LONG).show();return;} // One write for all purchases.
            NexaStore.addHistory(this,"دارایی","ثبت قیمت روز "+groupName+" • "+money(newQuote,quoteUnit)
                +" • "+persian(String.valueOf(changed))+" خرید");
            PriceMonitorReceiver.schedule(this);
            render();dialog.dismiss();
            Toast.makeText(this,"قیمت روز تمام خریدهای گروه ثبت شد.",Toast.LENGTH_SHORT).show();
        }));
        dialog.show();
    }

    private void renderDatedUnitSales(LinearLayout panel,String onlyId){
        try{
            String raw=NexaStore.assetSalesRaw(this);AssetSaleHistory.validateAll(raw);
            org.json.JSONArray rows=AssetSaleHistory.array(raw);
            java.util.List<String[]> entries=new java.util.ArrayList<>();
            int legacy=0;
            for(int i=0;i<rows.length();i++){
                org.json.JSONObject row=rows.getJSONObject(i);NexaStore.AssetEntry lot=NexaStore.AssetEntry.from(row);
                if(onlyId!=null&&!onlyId.equals(lot.id))continue;
                AssetSaleHistory.History history=AssetSaleHistory.history(row);
                if(history==null){
                    if(lot.soldAmount>0||lot.saleProceeds!=0||lot.realizedProfit!=0)legacy++;
                }else{
                    if(history.legacyUndetailed())legacy++;
                    for(AssetSaleHistory.Event event:history.records)entries.add(new String[]{Long.toString(event.actual),lot.type+" • "+lot.name,
                        "مقدار: "+persian(AssetSaleInput.text(event.quantity))+" "+assetUnit(lot.type)+" • قیمت هر واحد: "+persian(AssetSaleInput.exactRial(event.price))+" ریال",
                        "مبلغ فروش: "+money(event.gross)+" • سود/زیان: "+money(event.profit)});
                }
            }
            if(legacy>0)panel.addView(UiKit.muted(this,"برای "+persian(Integer.toString(legacy))+" خرید، بخشی از فروش‌های قدیمی فقط به شکل مجموع ثبت شده است؛ تاریخ و مبلغ تک‌تک فروش‌ها نامعلوم است."),UiKit.matchWrap(this,0,8));
            entries.sort((a,b)->Long.compare(Long.parseLong(b[0]),Long.parseLong(a[0])));
            if(entries.isEmpty())panel.addView(UiKit.muted(this,"هنوز فروش دارای تاریخ واقعی ثبت نشده است."),UiKit.matchWrap(this,0,7));
            for(String[] entry:entries){
                LinearLayout card=UiKit.cardLayout(this);
                card.addView(UiKit.title(this,entry[1]));
                card.addView(UiKit.muted(this,"تاریخ واقعی فروش: "+PersianDateUtil.pretty(Long.parseLong(entry[0]))));
                card.addView(UiKit.muted(this,entry[2]));card.addView(UiKit.muted(this,entry[3]));
                panel.addView(card,UiKit.matchWrap(this,0,7));
            }
        }catch(Exception ex){panel.addView(UiKit.muted(this,"سابقهٔ فروش قابل بررسی نیست؛ اطلاعات فعلی تغییر نکرد."),UiKit.matchWrap(this,0,8));}
    }
    private void sellForm(NexaStore.AssetEntry selected){
        final long token=SecurityGate.token();
        if(NexaStore.lockEnabled(this)&&!SecurityGate.matches(token))return;
        final String raw;final NexaStore.AssetEntry x;
        try{raw=NexaStore.assetSalesRaw(this);x=AssetSaleHistory.lot(raw,selected.id);}
        catch(Exception ex){Toast.makeText(this,"خرید قابل بررسی نیست؛ فروش ثبت نشد.",Toast.LENGTH_LONG).show();return;}
        if(!Double.isFinite(x.amount)||x.amount<=0){Toast.makeText(this,"موجودی این خرید صفر یا نامعتبر است.",Toast.LENGTH_SHORT).show();return;}
        LinearLayout box=UiKit.dialogPanel(this);box.setOrientation(LinearLayout.VERTICAL);box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        box.addView(UiKit.muted(this,"موجودی قابل فروش: "+AssetSaleInput.text(x.amount)+" • قیمت خرید هر واحد: "+money(x.buyUnitPrice)),UiKit.matchWrap(this,0,6));
        EditText qty=field("مقدار فروش"),price=field("قیمت فروش هر واحد (ریال)");
        qty.setContentDescription("مقدار فروش");
        price.setContentDescription("قیمت فروش هر واحد (ریال)");
        for(EditText input:new EditText[]{qty,price}){
            input.setInputType(InputType.TYPE_CLASS_TEXT);
            input.setRawInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
        }
        if(Double.isFinite(x.currentUnitPrice)&&x.currentUnitPrice>0)price.setText(AssetSaleInput.exactRial(x.currentUnitPrice));
        box.addView(qty,UiKit.matchWrap(this,4,4));
        Button full=UiKit.secondaryButton(this,"فروش تمام موجودی");full.setOnClickListener(v->qty.setText(AssetSaleInput.text(x.amount)));box.addView(full,UiKit.matchWrap(this,0,5));
        box.addView(price,UiKit.matchWrap(this,4,4));
        final long[] date={System.currentTimeMillis()};
        Button dateButton=UiKit.secondaryButton(this,"تاریخ واقعی فروش: "+PersianDateUtil.pretty(date[0]));
        dateButton.setOnClickListener(v->PersianDatePickerHelper.pickDateTime(this,date[0],"تاریخ و ساعت واقعی فروش",ms->{date[0]=ms;dateButton.setText("تاریخ واقعی فروش: "+PersianDateUtil.pretty(ms));}));
        box.addView(dateButton,UiKit.matchWrap(this,4,6));
        box.addView(UiKit.muted(this,"تاریخ واقعی فروش را انتخاب کنید؛ حتی اگر معامله مربوط به روزهای قبل باشد. فروش قطعی قابل حذف یا ویرایش نیست."),UiKit.matchWrap(this,0,6));
        ScrollView scroll=new ScrollView(this);scroll.addView(box);
        AlertDialog dialog=R03PlannerUi.plannerDialog(this).setTitle("ثبت فروش • "+x.type).setView(scroll).setPositiveButton("بررسی فروش",null).setNegativeButton("انصراف",null).create();
        final boolean[] reviewing={false};
        dialog.setOnShowListener(dd->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            if(reviewing[0]||(NexaStore.lockEnabled(this)&&!SecurityGate.matches(token)))return;
            final AssetSaleHistory.Plan plan;
            try{plan=AssetSaleHistory.plan(raw,x.id,qty.getText().toString(),price.getText().toString(),date[0],System.currentTimeMillis());}
            catch(Exception ex){Toast.makeText(this,"مقدار یا قیمت فروش معتبر نیست؛ تاریخ باید از خرید تا امروز باشد. عدد را بدون جداکنندهٔ هزارگان و با دقت مجاز وارد کنید.",Toast.LENGTH_LONG).show();return;}
            reviewing[0]=true;
            AlertDialog confirm=R03PlannerUi.plannerDialog(this).setTitle("تأیید فروش")
                .setMessage("تاریخ واقعی: "+PersianDateUtil.pretty(plan.date)+"\nمقدار: "+persian(AssetSaleInput.text(plan.quantity))+" "+assetUnit(x.type)+"\nقیمت هر واحد: "+persian(AssetSaleInput.exactRial(plan.price))+" ریال"+"\nمبلغ فروش: "+money(plan.gross)+"\nسود/زیان: "+money(plan.profit)+"\nباقی‌مانده: "+persian(AssetSaleInput.text(plan.remaining)))
                .setNegativeButton("بازگشت",null).setPositiveButton("ثبت قطعی فروش",null).create();
            final boolean[] committing={false};
            confirm.setOnShowListener(d->confirm.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(w->{
                if(committing[0])return;committing[0]=true;
                if(NexaStore.commitAssetSale(this,plan,token)){confirm.dismiss();dialog.dismiss();render();}
                else {confirm.dismiss();dialog.dismiss();Toast.makeText(this,"فروش ثبت نشد؛ خرید یا نشست تغییر کرده است. دوباره بررسی کنید.",Toast.LENGTH_LONG).show();render();}
            }));
            confirm.setOnDismissListener(d->reviewing[0]=false);confirm.show();
        }));dialog.show();
    }
    private double num(String raw){try{String s=raw.trim().replace(",","").replace("٬","").replace("٫",".");
        StringBuilder result=new StringBuilder();for(int i=0;i<s.length();i++){char ch=s.charAt(i);
            if(ch>='۰'&&ch<='۹')ch=(char)('0'+ch-'۰');if(ch>='٠'&&ch<='٩')ch=(char)('0'+ch-'٠');result.append(ch);}
        return Double.parseDouble(result.toString());}catch(Exception e){return 0;}}
}
