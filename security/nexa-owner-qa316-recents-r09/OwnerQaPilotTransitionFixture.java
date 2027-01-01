package com.example.silenttimer;

import android.app.*;
import android.content.*;
import android.content.pm.ApplicationInfo;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;
import org.json.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.*;
import static org.junit.Assert.*;

/** Disposable signed Pilot-target instrumentation only. No real owner keys or records. */
@RunWith(AndroidJUnit4.class)
public class OwnerQaPilotTransitionFixture {
    private static final String PKG="com.example.silenttimer.pilot";
    private static final String PIN="2468";
    private static final String[] KEYS={"pin_secure","recovery_code_secure","vault","reminders","assets","cash_value_funds_v1","receipt_unit_lots_v1","personal_finance_rial_v1","shopping_receipts","lock_enabled","bio_enabled","account_configured","account_name","account_email","account_phone","email_verified","security_auto_lock_minutes","vault_lock_on_background"};
    private Instrumentation i(){return InstrumentationRegistry.getInstrumentation();}
    private Context c(){Context c=i().getTargetContext();assertEquals(PKG,c.getPackageName());assertEquals(0,c.getApplicationInfo().flags&ApplicationInfo.FLAG_DEBUGGABLE);return c;}
    private SharedPreferences p(){return c().getSharedPreferences("nexa_store",0);}
    private int version()throws Exception{return c().getPackageManager().getPackageInfo(PKG,0).versionCode;}
    private int expected(){return Integer.parseInt(InstrumentationRegistry.getArguments().getString("nexaExpected","0"));}
    private boolean qaFlag()throws Exception{
        try{return Class.forName("com.example.silenttimer.BuildConfig",true,c().getClassLoader()).getField("NEXA_OWNER_QA_PILOT_CAPTURE").getBoolean(null);}
        catch(NoSuchFieldException absent){return false;}
    }
    private static String hash(byte[] b)throws Exception{
        byte[] d=MessageDigest.getInstance("SHA-256").digest(b);StringBuilder s=new StringBuilder();for(byte x:d)s.append(String.format(Locale.US,"%02x",x&255));return s.toString();
    }
    private File image(){return new File(AttachmentStore.moduleDir(c(),"shopping"),"owner-qa-fixture.png");}
    private File snapshotFile(){return new File(c().getFilesDir(),"owner-qa-disposable-snapshot.json");}
    private JSONObject snapshot()throws Exception{
        JSONObject out=new JSONObject();out.put("uid",c().getApplicationInfo().uid);
        for(String k:KEYS){Object v=p().getAll().get(k);out.put(k,v==null?JSONObject.NULL:hash((v.getClass().getName()+":"+v).getBytes(StandardCharsets.UTF_8)));}
        String annual=c().getSharedPreferences("nexa_annual_occasions",0).getString("items",null);
        out.put("annual",annual==null?JSONObject.NULL:hash(annual.getBytes(StandardCharsets.UTF_8)));
        out.put("setupCompleted",AppPrefs.isSetupCompleted(c()));out.put("monitoringEnabled",AppPrefs.isMonitoringEnabled(c()));
        out.put("image",hash(Files.readAllBytes(image().toPath())));
        return out;
    }
    private void writeSnapshot()throws Exception{try(FileOutputStream s=new FileOutputStream(snapshotFile())){s.write(snapshot().toString().getBytes(StandardCharsets.UTF_8));}}
    private void verifySnapshot()throws Exception{
        JSONObject old=new JSONObject(new String(Files.readAllBytes(snapshotFile().toPath()),StandardCharsets.UTF_8)),now=snapshot();
        assertEquals(old.length(),now.length());for(Iterator<String> k=old.keys();k.hasNext();){String key=k.next();assertEquals("Preserved synthetic domain "+key,old.opt(key),now.opt(key));}
        assertEquals("synthetic reminder",NexaStore.reminder(c(),"owner-qa-reminder").title);
        assertEquals("fixture-secret",VaultCrypto.decryptStrict(NexaStore.readVaultStrict(c()).get(0).secretEncrypted));
        assertEquals(1,NexaStore.assets(c()).size());assertEquals(1,NexaStore.shoppingReceipts(c()).size());
    }
    @Test public void seedOnInstalledPredecessor()throws Exception{
        int v=version();assertEquals(expected(),v);assertEquals(315,v);assertFalse(qaFlag());assertFalse(snapshotFile().exists());
        Context c=c();assertTrue(NexaStore.saveAccountWithPin(c,"Synthetic owner QA","","",PIN));
        assertTrue(NexaStore.setRecoveryCode(c,"SYNTHETIC-OWNER-QA-RECOVERY"));
        assertTrue(NexaStore.saveSecuritySettings(c,PIN,true,5,true,false));
        // Disposable fixture app prefs only: same completed startup as accepted 315 lifecycle test.
        assertTrue(AppPrefs.prefs(c).edit().putBoolean("setup_completed",true).putBoolean("monitoring_enabled",false).commit());
        SecurityGate.unlock(c);
        NexaStore.VaultEntry e=new NexaStore.VaultEntry();e.id="owner-qa-vault";e.title="synthetic vault";e.type="سایر";e.usernameEncrypted=VaultCrypto.encryptStrict("fixture-user");e.secretEncrypted=VaultCrypto.encryptStrict("fixture-secret");e.noteEncrypted=VaultCrypto.encryptStrict("fixture-note");
        assertTrue(NexaStore.replaceVault(c,Collections.singletonList(e)));
        NexaStore.Reminder reminder=new NexaStore.Reminder();reminder.id="owner-qa-reminder";reminder.title="synthetic reminder";reminder.active=false;NexaStore.saveReminders(c,Collections.singletonList(reminder));
        String annual="[{\"id\":\"owner-qa-annual\",\"calendar\":\"gregorian\",\"year\":2025,\"month\":2,\"day\":14}]";
        assertTrue(c.getSharedPreferences("nexa_annual_occasions",0).edit().putString("items",annual).commit());
        NexaStore.AssetEntry lot=new NexaStore.AssetEntry();lot.id="owner-qa-asset";lot.name="synthetic asset";lot.amount=5;lot.buyUnitPrice=100;lot.fee=5;lot.buyDate=1700000000000L;
        assertTrue(p().edit().putString("assets",new JSONArray().put(lot.json()).toString()).commit());
        if(v==315){
            // Same exact 315 entry point for seeded historical sale.
            Class<?> type=Class.forName("com.example.silenttimer.AssetSaleHistory");
            java.lang.reflect.Method plan=type.getDeclaredMethod("plan",String.class,String.class,String.class,String.class,long.class,long.class);plan.setAccessible(true);
            Object result=plan.invoke(null,p().getString("assets",null),lot.id,"2","1500",1700000001000L,1700000002000L);
            java.lang.reflect.Method commit=NexaStore.class.getDeclaredMethod("commitAssetSale",Context.class,result.getClass(),long.class);commit.setAccessible(true);assertEquals(Boolean.TRUE,commit.invoke(null,c,result,SecurityGate.token()));
            String fund="[{\"v\":1,\"id\":\"10000000-0000-0000-0000-000000000001\",\"name\":\"fixture fund\",\"events\":[{\"id\":\"10000000-0000-0000-0000-000000000002\",\"kind\":\"CONTRIBUTION\",\"time\":\"1700000000000\",\"amountRial\":\"1003\",\"valueRial\":\"1201\"}]}]";
            java.lang.reflect.Method replace=NexaStore.class.getDeclaredMethod("replaceCashFunds",Context.class,String.class,String.class,long.class);replace.setAccessible(true);
            assertEquals(Boolean.TRUE,replace.invoke(null,c,p().getString("cash_value_funds_v1",null),fund,SecurityGate.token()));
        }
        if(v==315){
            String receipt="{\"v\":1,\"lots\":[{\"group\":\"fixture\",\"label\":\"receipt\",\"note\":\"fixture\",\"purchase\":{\"id\":\"owner-qa-purchase\",\"qty\":\"2.5\",\"principalRial\":\"1000\",\"feeRial\":\"3\",\"nominalRate\":\"400\",\"actual\":\"1700000000000\",\"entered\":\"1700000001000\"},\"sales\":[],\"marks\":[]}]}";
            java.lang.reflect.Method replace=NexaStore.class.getDeclaredMethod("replaceReceiptLots",Context.class,String.class,String.class,long.class);replace.setAccessible(true);
            assertEquals(Boolean.TRUE,replace.invoke(null,c,p().getString("receipt_unit_lots_v1",null),receipt,SecurityGate.token()));
        }
        PersonalFinanceStore.update(c,b->{b.addName(true,"owner-qa-account","fixture account");b.addName(false,"owner-qa-category","fixture category");b.put(new PersonalFinance.Entry("owner-qa-entry","owner-qa-account","owner-qa-category",PersonalFinance.EXPENSE,300001L,1700000000000L,"fixture"));});
        Bitmap img=Bitmap.createBitmap(40,40,Bitmap.Config.ARGB_8888);img.eraseColor(Color.BLUE);
        try(FileOutputStream os=new FileOutputStream(image())){assertTrue(img.compress(Bitmap.CompressFormat.PNG,100,os));}finally{img.recycle();}
        NexaStore.ShoppingReceipt rec=new NexaStore.ShoppingReceipt();rec.id="owner-qa-shopping";rec.localPath=image().getPath();rec.sha256=ReceiptMedia.digest(image());NexaStore.saveShoppingReceipts(c,Collections.singletonList(rec));
        writeSnapshot();SecurityGate.lock();verifySnapshot();
    }
    private Activity current(Class<? extends Activity> cls)throws Exception{
        long end=SystemClock.elapsedRealtime()+10000;
        while(SystemClock.elapsedRealtime()<end){
            Activity[] result={null};i().runOnMainSync(()->{
                ArrayList<Activity> matches=new ArrayList<>();
                for(Activity a:ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED))
                    if(a.getClass()==cls&&!a.isFinishing()&&!a.isDestroyed()&&a.hasWindowFocus()&&a.getWindow().getDecorView().isShown())matches.add(a);
                if(matches.size()==1)result[0]=matches.get(0);
            });
            if(result[0]!=null){Activity focused=result[0];i().waitForIdleSync();boolean[] ok={false};i().runOnMainSync(()->ok[0]=focused.hasWindowFocus()&&ActivityLifecycleMonitorRegistry.getInstance().getLifecycleStageOf(focused)==Stage.RESUMED);if(ok[0])return focused;}
            SystemClock.sleep(70);
        }throw new AssertionError(NexaNativeLifecycleTestHarness.describe(i(),null,"Actual native focused "+cls.getSimpleName()+" unavailable"));
    }
    private Activity start(Class<? extends Activity> cls)throws Exception{
        i().startActivitySync(new Intent(c(),cls).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));return current(cls);
    }
    private static View find(View v,String label,boolean prefix,Class<?> kind){
        if(v==null||!v.isShown())return null;
        if(kind.isInstance(v)&&v instanceof TextView){String text=((TextView)v).getText().toString();if(prefix?text.startsWith(label):text.equals(label))return v;}
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int a=0;a<g.getChildCount();a++){View n=find(g.getChildAt(a),label,prefix,kind);if(n!=null)return n;}}
        return null;
    }
    private View requireView(Activity a,String label,boolean prefix,Class<?> kind){
        View[] result={null};i().runOnMainSync(()->result[0]=find(a.findViewById(android.R.id.content),label,prefix,kind));assertNotNull("Native visible control "+label,result[0]);return result[0];
    }
    private void tap(Activity a,String label,boolean prefix)throws Exception{
        View v=requireView(a,label,prefix,Button.class);reveal(v);
        int[] offset={0,0};i().runOnMainSync(()->v.getLocationOnScreen(offset));
        float x=offset[0]+v.getWidth()/2f,y=offset[1]+v.getHeight()/2f;
        long now=SystemClock.uptimeMillis();android.view.MotionEvent down=android.view.MotionEvent.obtain(now,now,android.view.MotionEvent.ACTION_DOWN,x,y,0);
        android.view.MotionEvent up=android.view.MotionEvent.obtain(now,now+50,android.view.MotionEvent.ACTION_UP,x,y,0);
        down.setSource(InputDevice.SOURCE_TOUCHSCREEN);up.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        try{assertTrue(i().getUiAutomation().injectInputEvent(down,true));assertTrue(i().getUiAutomation().injectInputEvent(up,true));}finally{down.recycle();up.recycle();}
        i().waitForIdleSync();
    }
    private void reveal(View v){
        i().runOnMainSync(()->v.requestRectangleOnScreen(new Rect(0,0,v.getWidth(),v.getHeight()),true));
        i().waitForIdleSync();
        i().runOnMainSync(()->{Rect box=new Rect();assertTrue("Actual target visible",v.getGlobalVisibleRect(box));assertTrue(box.width()>=v.getWidth()&&box.height()>=v.getHeight()&&v.getWidth()>0&&v.getHeight()>0);});
    }
    private void flag(Activity a,boolean secure){
        boolean[] value={false};i().runOnMainSync(()->value[0]=(a.getWindow().getAttributes().flags&WindowManager.LayoutParams.FLAG_SECURE)!=0);
        assertEquals("Actual window FLAG_SECURE "+a.getClass().getSimpleName(),secure,value[0]);
    }
    private void startCapture(Activity a)throws Exception{
        assertSame("Exact focused activity before consent",a,current(a.getClass()));
        View banner=requireView(a,"آزمایشی QA • شروع تست تصویر این صفحه",false,Button.class);
        reveal(banner);
        i().runOnMainSync(()->{
            assertTrue("Explicit consent action still enabled",banner.isEnabled());
            assertTrue("Exact host still focused before consent",a.hasWindowFocus());
            assertTrue("Consent banner window token",banner.getWindowToken()!=null&&Objects.equals(banner.getWindowToken(),a.getWindow().getDecorView().getWindowToken()));
            assertTrue("Secure before explicit action",(a.getWindow().getAttributes().flags&WindowManager.LayoutParams.FLAG_SECURE)!=0);
            // The synthetic consent must be genuinely visible/touchable outside system bars.
            // This diagnostic never changes app padding, insets or capture policy.
            if(Build.VERSION.SDK_INT>=30){
                int[] pos={0,0};banner.getLocationOnScreen(pos);
                Rect target=new Rect(pos[0],pos[1],pos[0]+banner.getWidth(),pos[1]+banner.getHeight());
                android.view.WindowMetrics metrics=a.getWindowManager().getCurrentWindowMetrics();
                Rect bounds=metrics.getBounds();
                android.graphics.Insets insets=metrics.getWindowInsets().getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                Rect safe=new Rect(bounds.left+insets.left,bounds.top+insets.top,bounds.right-insets.right,bounds.bottom-insets.bottom);
                Rect visible=new Rect();banner.getGlobalVisibleRect(visible);
                Rect displayFrame=new Rect();banner.getWindowVisibleDisplayFrame(displayFrame);
                String geometry="consent geometry target="+target+" window="+bounds+" safe="+safe+" global="+visible+" frame="+displayFrame+" midpointSafe="+safe.contains(target.centerX(),target.centerY())+" fullySafe="+safe.contains(target);
                android.util.Log.i("NexaOwnerQaDiag",geometry);
                assertTrue(geometry,safe.contains(target));
            }

        });
        tap(a,"آزمایشی QA • شروع تست تصویر این صفحه",false); // one actual input action
        waitFlag(a,false);
        requireView(a,"⚠ ضبط/تصویر مجاز • پایان تست",false,Button.class);
        assertSame("Exact host remains focused",a,current(a.getClass()));
        flag(a,false);
    }
    private void waitFlag(Activity a,boolean secure)throws Exception{
        long end=SystemClock.elapsedRealtime()+5000;while(SystemClock.elapsedRealtime()<end){
            boolean[] value={false};i().runOnMainSync(()->value[0]=(a.getWindow().getAttributes().flags&WindowManager.LayoutParams.FLAG_SECURE)!=0);
            if(value[0]==secure){flag(a,secure);return;}SystemClock.sleep(100);
        }flag(a,secure);
    }
    private void screenshotMarker(Activity a,boolean expected)throws Exception{
        // Add a tiny synthetic marker only in instrumented fixture; retain no screenshots.
        View marker=new View(a);int color=Color.rgb(255,0,255);i().runOnMainSync(()->{
            marker.setBackgroundColor(color);FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(36,36,Gravity.TOP|Gravity.START);
            lp.setMargins(4,4,0,0);a.addContentView(marker,lp);
        });i().waitForIdleSync();SystemClock.sleep(250);
        int[] pos={0,0};i().runOnMainSync(()->{assertTrue(marker.isShown());marker.getLocationOnScreen(pos);});
        Bitmap b=i().getUiAutomation().takeScreenshot();boolean present=false;
        try{
            if(b!=null){int x=pos[0]+18,y=pos[1]+18;assertTrue(x>=2&&y>=2&&x<b.getWidth()-2&&y<b.getHeight()-2);
                for(int yy=y-2;yy<=y+2;yy++)for(int xx=x-2;xx<=x+2;xx++){int px=b.getPixel(xx,yy);if(Color.red(px)>220&&Color.blue(px)>220&&Color.green(px)<35)present=true;}}
            assertEquals("Actual synthetic screenshot visibility",expected,present);
        }finally{if(b!=null)b.recycle();i().runOnMainSync(()->{ViewParent parent=marker.getParent();if(parent instanceof ViewGroup)((ViewGroup)parent).removeView(marker);});}
    }
    // R09 diagnostic only: exact launcher metadata, no arbitrary user-facing text
    // or image persistence. Never changes the original assertion or sends input.
    private static final String OBS_LAUNCHER="com.google.android.apps.nexuslauncher";
    private static final String OBS_LABEL="Nexa Pilot";
    private static String safeStructural(CharSequence value){
        if(value==null)return "-";
        String s=value.toString();
        return s.length()<=150&&s.matches("[A-Za-z0-9_.$:/]+")?s:"<redacted>";
    }
    private static boolean launcherNode(android.view.accessibility.AccessibilityNodeInfo node){
        return node!=null&&OBS_LAUNCHER.contentEquals(node.getPackageName()==null?"":node.getPackageName());
    }
    private static boolean exactLabel(CharSequence v){return v!=null&&OBS_LABEL.contentEquals(v);}
    private static final class ObservedNode{
        final android.view.accessibility.AccessibilityNodeInfo node;
        final int parent,depth;
        ObservedNode(android.view.accessibility.AccessibilityNodeInfo n,int p,int d){node=n;parent=p;depth=d;}
    }
    private void observeLauncherTree(UiAutomation automation,int sample){
        android.view.accessibility.AccessibilityNodeInfo root=automation.getRootInActiveWindow();
        ArrayList<ObservedNode> queue=new ArrayList<>();
        try{
            if(root==null){android.util.Log.i("NexaOwnerQaDiag","R09 sample="+sample+" activeRoot=missing");return;}
            if(!launcherNode(root)){android.util.Log.i("NexaOwnerQaDiag","R09 sample="+sample+" launcherRoot=false");return;}
            final int rootId=root.getWindowId();
            boolean active=false,focused=false,matched=false;
            List<android.view.accessibility.AccessibilityWindowInfo> windows=automation.getWindows();
            if(windows!=null)try{
                for(android.view.accessibility.AccessibilityWindowInfo window:windows){
                    if(window.getId()==rootId){
                        matched=true;active=window.isActive();focused=window.isFocused();
                        android.util.Log.i("NexaOwnerQaDiag","R09 sample="+sample+" launcherWindow id="+rootId+" type="+window.getType()+" active="+active+" focused="+focused);
                    }
                }
            }finally{for(android.view.accessibility.AccessibilityWindowInfo window:windows)window.recycle();}
            queue.add(new ObservedNode(root,-1,0));
            int labelMatches=0,visibleNodes=0,visited=0;boolean truncated=false;
            for(int at=0;at<queue.size()&&at<96;at++){
                ObservedNode item=queue.get(at);
                android.view.accessibility.AccessibilityNodeInfo node=item.node;
                if(!launcherNode(node))continue;
                visited++;
                Rect bounds=new Rect();node.getBoundsInScreen(bounds);
                boolean visible=node.isVisibleToUser()&&!bounds.isEmpty();
                boolean knownLabel=visible&&(exactLabel(node.getText())||exactLabel(node.getContentDescription()));
                if(visible)visibleNodes++;
                if(knownLabel)labelMatches++;
                // Log structure only, including parent index to let an independent
                // review establish whether this is Overview or ordinary Home.
                android.util.Log.i("NexaOwnerQaDiag","R09 sample="+sample+" node="+at+" parent="+item.parent+" depth="+item.depth
                    +" class="+safeStructural(node.getClassName())+" resource="+safeStructural(node.getViewIdResourceName())
                    +" bounds="+bounds.flattenToString()+" visible="+visible+" exactSyntheticLabel="+knownLabel);
                if(item.depth>=12){if(node.getChildCount()>0)truncated=true;continue;}
                for(int n=0;n<node.getChildCount();n++){
                    if(queue.size()>=96){truncated=true;break;}
                    android.view.accessibility.AccessibilityNodeInfo child=node.getChild(n);
                    if(child!=null)queue.add(new ObservedNode(child,at,item.depth+1));
                }
            }
            android.util.Log.i("NexaOwnerQaDiag","R09 sample="+sample+" matchedWindow="+matched+" active="+active+" focused="+focused
                +" visited="+visited+" visible="+visibleNodes+" exactVisibleLabelMatches="+labelMatches
                +" truncated="+truncated+" overviewVerdict=UNESTABLISHED");
        }finally{
            if(queue.isEmpty()){if(root!=null)root.recycle();}
            else for(ObservedNode item:queue)item.node.recycle();
        }
    }
    private String nativeObservation(Activity a){
        String[] state={"unavailable"};i().runOnMainSync(()->{
            Stage stage=ActivityLifecycleMonitorRegistry.getInstance().getLifecycleStageOf(a);
            state[0]="stage="+stage+" focus="+a.hasWindowFocus()+" secure="
                +((a.getWindow().getAttributes().flags&WindowManager.LayoutParams.FLAG_SECURE)!=0)
                +" shown="+a.getWindow().getDecorView().isShown()+" taskId="+a.getTaskId();
        });return state[0];
    }
    private void observeRecentsAfterFailure(Activity a){
        // All retained input and verdict occur before/after this diagnostic exactly as in R08.
        // Do not count an absent screenshot as zero. Do not use native/launcher package alone as proof.
        UiAutomation automation=i().getUiAutomation();
        android.accessibilityservice.AccessibilityServiceInfo service=automation.getServiceInfo();
        if(service==null){android.util.Log.i("NexaOwnerQaDiag","R09 unavailable service");return;}
        final int originalFlags=service.flags;
        try{
            service.flags=originalFlags|android.accessibilityservice.AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS
                |android.accessibilityservice.AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS;
            automation.setServiceInfo(service);
            for(int sample=1;sample<=2;sample++){
                if(sample==2)SystemClock.sleep(400);
                android.util.Log.i("NexaOwnerQaDiag","R09 sample="+sample+" nativeBefore="+nativeObservation(a));
                observeLauncherTree(automation,sample);
                Bitmap screenshot=automation.takeScreenshot();
                if(screenshot==null)android.util.Log.i("NexaOwnerQaDiag","R09 sample="+sample+" screenshot=UNAVAILABLE");
                else try{
                    int found=0;
                    for(int y=0;y<screenshot.getHeight();y+=2)for(int x=0;x<screenshot.getWidth();x+=2){
                        int px=screenshot.getPixel(x,y);if(Color.red(px)>220&&Color.blue(px)>220&&Color.green(px)<35)found++;
                    }
                    android.util.Log.i("NexaOwnerQaDiag","R09 sample="+sample+" markerPixelsStride2="+found+" bitmap="
                        +screenshot.getWidth()+"x"+screenshot.getHeight()+" captured=true");
                }finally{screenshot.recycle();}
                android.util.Log.i("NexaOwnerQaDiag","R09 sample="+sample+" nativeAfter="+nativeObservation(a));
            }
        }finally{
            service.flags=originalFlags;automation.setServiceInfo(service);
        }
    }
    private void assertRecentsRevokesCapture(Activity a)throws Exception{
        View marker=new View(a);i().runOnMainSync(()->{
            marker.setBackgroundColor(Color.rgb(255,0,255));FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(80,80,Gravity.TOP|Gravity.START);
            a.addContentView(marker,lp);
        });i().waitForIdleSync();
        SystemClock.sleep(250);
        int[] xy={0,0};i().runOnMainSync(()->{assertTrue(marker.isShown());marker.getLocationOnScreen(xy);});
        Bitmap before=i().getUiAutomation().takeScreenshot();
        assertNotNull("Ordinary capture before recents",before);
        try{int px=before.getPixel(xy[0]+40,xy[1]+40);assertTrue("Actual marker visible before recents",Color.red(px)>220&&Color.blue(px)>220&&Color.green(px)<35);}finally{before.recycle();}
        // Disposable emulator only: real recent-app key, never a setting or dismissal.
        long now=SystemClock.uptimeMillis();android.view.KeyEvent down=new android.view.KeyEvent(now,now,KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_APP_SWITCH,0);
        android.view.KeyEvent up=new android.view.KeyEvent(now,now+30,KeyEvent.ACTION_UP,KeyEvent.KEYCODE_APP_SWITCH,0);
        assertTrue(i().getUiAutomation().injectInputEvent(down,true));assertTrue(i().getUiAutomation().injectInputEvent(up,true));
        // Diagnostic sampling only. Keep the original conjunctive native gate and deadline.
        // Record on the existing polling path without querying system windows until the verdict.
        long end=SystemClock.elapsedRealtime()+5000;boolean[] lost={false};
        String[] lastSample={""};int[] transitions={0};
        while(SystemClock.elapsedRealtime()<end){
            i().runOnMainSync(()->{
                Stage stage=ActivityLifecycleMonitorRegistry.getInstance().getLifecycleStageOf(a);
                boolean focused=a.hasWindowFocus();
                lost[0]=!focused&&stage!=Stage.RESUMED;
                boolean secure=(a.getWindow().getAttributes().flags&WindowManager.LayoutParams.FLAG_SECURE)!=0;
                String state="stage="+stage+" focus="+focused+" secure="+secure
                    +" shown="+a.getWindow().getDecorView().isShown()+" taskId="+a.getTaskId();
                if(!state.equals(lastSample[0])){
                    lastSample[0]=state;
                    if(transitions[0]++<16)android.util.Log.i("NexaOwnerQaDiag","recents native sample "+state);
                }
            });
            if(lost[0])break;
            SystemClock.sleep(100);
        }
        if(!lost[0]){
            android.util.Log.i("NexaOwnerQaDiag",NexaNativeLifecycleTestHarness.describe(i(),a,"recents strict deadline failed"));
            // R09: sample only after the original fixed deadline has failed.
            // No input, screenshots retained, assertion suppression, or acceptance change.
            try{
                observeRecentsAfterFailure(a);
            }catch(RuntimeException|AssertionError|LinkageError unavailable){
                android.util.Log.i("NexaOwnerQaDiag","R09 observation unavailable "+unavailable.getClass().getSimpleName());
            }
        }
        assertTrue("Actual app left foreground",lost[0]);waitFlag(a,true);
        Bitmap overview=i().getUiAutomation().takeScreenshot();
        try{
            assertNotNull("Actual recents screenshot",overview);int found=0;
            for(int y=0;y<overview.getHeight();y+=2)for(int x=0;x<overview.getWidth();x+=2){int c=overview.getPixel(x,y);if(Color.red(c)>220&&Color.blue(c)>220&&Color.green(c)<35)found++;}
            assertEquals("No synthetic capture marker in recents",0,found);
        }finally{if(overview!=null)overview.recycle();i().runOnMainSync(()->{ViewParent parent=marker.getParent();if(parent instanceof ViewGroup)((ViewGroup)parent).removeView(marker);});}
    }
    private void assertOwnerSecureDialog(Activity host)throws Exception{
        if(!qaFlag())return;
        Dialog[] actual={null};View[] marker={null};
        i().runOnMainSync(()->{
            try{
                Class<?> policy=Class.forName("com.example.silenttimer.NexaOwnerQaPilotCapture");
                java.lang.reflect.Method method=policy.getDeclaredMethod("alert",Context.class);method.setAccessible(true);
                AlertDialog.Builder builder=(AlertDialog.Builder)method.invoke(null,host);
                View mark=new View(host);mark.setBackgroundColor(Color.MAGENTA);
                LinearLayout panel=new LinearLayout(host);panel.addView(mark,new LinearLayout.LayoutParams(80,80));marker[0]=mark;
                actual[0]=builder.setTitle("Synthetic secure credential dialog").setView(panel).setNegativeButton("Close",null).create();
                assertTrue((actual[0].getWindow().getAttributes().flags&WindowManager.LayoutParams.FLAG_SECURE)!=0);
                actual[0].show();
            }catch(ReflectiveOperationException ex){throw new AssertionError(ex);}
        });i().waitForIdleSync();SystemClock.sleep(250);
        try{
            assertTrue((actual[0].getWindow().getAttributes().flags&WindowManager.LayoutParams.FLAG_SECURE)!=0);
            int[] xy={0,0};i().runOnMainSync(()->{assertTrue(marker[0].isShown());marker[0].getLocationOnScreen(xy);});
            Bitmap b=i().getUiAutomation().takeScreenshot();
            try{if(b!=null){int px=b.getPixel(xy[0]+40,xy[1]+40);assertFalse("Secure dialog synthetic marker must be absent",Color.red(px)>220&&Color.blue(px)>220&&Color.green(px)<35);}}
            finally{if(b!=null)b.recycle();}
        }finally{i().runOnMainSync(()->actual[0].dismiss());i().waitForIdleSync();}
    }
    private void fillPin(Activity unlock,String value){
        i().runOnMainSync(()->{EditText edit=firstEdit(unlock.findViewById(android.R.id.content));assertNotNull(edit);edit.setText(value);});
    }
    private static EditText firstEdit(View v){
        if(v instanceof EditText)return (EditText)v;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int n=0;n<g.getChildCount();n++){EditText e=firstEdit(g.getChildAt(n));if(e!=null)return e;}}return null;
    }
    private void submitPin(Activity a,String value)throws Exception{
        fillPin(a,value);View[] b={null};i().runOnMainSync(()->{b[0]=find(a.findViewById(android.R.id.content),"ورود امن",false,Button.class);if(b[0]==null)b[0]=find(a.findViewById(android.R.id.content),"ورود با PIN",false,Button.class);});assertNotNull(b[0]);tap(a,((Button)b[0]).getText().toString(),false);
    }
    private void login(Activity unlock)throws Exception{
        flag(unlock,true);screenshotMarker(unlock,false);assertOwnerSecureDialog(unlock);current(UnlockActivity.class);submitPin(unlock,"0000");assertFalse(SecurityGate.isUnlocked());submitPin(unlock,PIN);
        long end=SystemClock.elapsedRealtime()+5000;while(!SecurityGate.isUnlocked()&&SystemClock.elapsedRealtime()<end)SystemClock.sleep(80);
        assertTrue(SecurityGate.isUnlocked());
    }
    private void finish(Activity a){i().runOnMainSync(a::finish);i().waitForIdleSync();}
    @Test public void verifyInstalledStageDataAndCapture()throws Exception{
        int v=version();assertEquals(expected(),v);boolean qa=v==316;assertTrue(v==315||v==316||v==317);assertEquals(qa,qaFlag());
        assertFalse("fresh process auth locked",SecurityGate.isUnlocked());verifySnapshot();
        try{
        assertFalse("no competing authentication in fresh process",SecurityGate.isAuthenticationInProgress());
        assertTrue("synthetic account and setup complete",NexaStore.accountConfigured(c())&&AppPrefs.isSetupCompleted(c())&&!AppPrefs.isMonitoringEnabled(c()));
        // Launch the actual app entry point; MainActivity owns the authentication child.
        Instrumentation.ActivityMonitor monitor=i().addMonitor(UnlockActivity.class.getName(),null,false);
        MainActivity home;
        try{
            home=(MainActivity)i().startActivitySync(new Intent(c(),MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            Activity actual=i().waitForMonitorWithTimeout(monitor,10000L);
            assertTrue(NexaNativeLifecycleTestHarness.describe(i(),actual,"cold Home actual auth child unavailable"),actual instanceof UnlockActivity);
            Activity unlock=current(UnlockActivity.class);
            assertSame("real monitored focused authentication child",actual,unlock);
            i().runOnMainSync(()->{
                assertTrue("Home waiting for actual authentication result",home.waitingForSecurityUnlock());
                assertEquals(View.INVISIBLE,home.getWindow().getDecorView().getVisibility());
            });
            login(unlock);
            // Home is a non-interacted intermediate, not a capture target.
            // Use the previously accepted 315 lifecycle invariant for Home return:
            // the exact parent resumed, visible, not waiting, normal auth successful.
            // All actual target screens and input/capture still require strict focus.
            long homeEnd=SystemClock.elapsedRealtime()+10000L;
            boolean[] returned={false};
            while(SystemClock.elapsedRealtime()<homeEnd){
                i().runOnMainSync(()->returned[0]=!home.isFinishing()&&!home.isDestroyed()
                    &&ActivityLifecycleMonitorRegistry.getInstance().getLifecycleStageOf(home)==Stage.RESUMED
                    &&home.getWindow().getDecorView().isShown()&&home.getWindow().getDecorView().getVisibility()==View.VISIBLE
                    &&!home.waitingForSecurityUnlock()&&SecurityGate.isUnlocked()&&!SecurityGate.isAuthenticationInProgress());
                if(returned[0])break;
                SystemClock.sleep(70);
            }
            assertTrue(NexaNativeLifecycleTestHarness.describe(i(),home,"actual authenticated Home did not resume visible"),returned[0]);
            android.util.Log.i("NexaOwnerQaDiag",NexaNativeLifecycleTestHarness.describe(i(),home,"authenticated intermediate Home state; no action on Home"));

        } finally { i().removeMonitor(monitor); }

        Activity assets=start(AssetsActivity.class);flag(assets,true);
        tap(assets,"ثبت و سوابق خرید مطابق رسید",false);tap(assets,"＋ ثبت خرید مطابق رسید",false);
        requireView(assets,"ثبت خرید مطابق رسید",false,TextView.class);requireView(assets,"مقدار دقیق واحد",false,TextView.class);View amountLabel=requireView(assets,"مبلغ مطابق گزینه بالا (ریال)",false,TextView.class);reveal(amountLabel);
        if(qa&&Build.VERSION.SDK_INT>=33){
            startCapture(assets);
            requireView(assets,"⚠ ضبط/تصویر مجاز • پایان تست",false,Button.class);reveal(amountLabel);
            // Real inline receipt form visible, not the OCR photo Dialog.
            screenshotMarker(assets,true);
            tap(assets,"⚠ ضبط/تصویر مجاز • پایان تست",false);waitFlag(assets,true);
            screenshotMarker(assets,false);
            startCapture(assets);
            assertRecentsRevokesCapture(assets);
            assets=start(AssetsActivity.class);flag(assets,true);
        }else{flag(assets,true);screenshotMarker(assets,false);}
        Activity security=start(SecurityActivity.class);flag(assets,true);flag(security,true);screenshotMarker(security,false);finish(security);
        Activity vault;
        i().startActivitySync(new Intent(c(),VaultActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        Activity unlock=current(UnlockActivity.class);flag(unlock,true);submitPin(unlock,PIN);vault=current(VaultActivity.class);flag(vault,true);screenshotMarker(vault,false);finish(vault);
        // Return to/launch actual Assets; capture never auto-resumes after leaving page.
        Activity again=start(AssetsActivity.class);flag(again,true);
        if(qa&&Build.VERSION.SDK_INT>=33){
            startCapture(again);
            SecurityGate.lock();waitFlag(again,true);assertFalse(SecurityGate.isUnlocked());
        }else SecurityGate.lock();
        finish(again);verifySnapshot();
        }finally{SecurityGate.lock();}
    }
}
