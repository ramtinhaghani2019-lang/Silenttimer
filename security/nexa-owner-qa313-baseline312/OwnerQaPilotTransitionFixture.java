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
    private static final String[] KEYS={"pin_secure","recovery_code_secure","vault","reminders","assets","cash_value_funds_v1","receipt_unit_lots_v1","personal_finance_rial_v1","shopping_receipts","lock_enabled","bio_enabled"};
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
        int v=version();assertEquals(expected(),v);assertTrue(v==309||v==311||v==312);assertFalse(qaFlag());assertFalse(snapshotFile().exists());
        Context c=c();assertTrue(NexaStore.setPin(c,PIN));assertTrue(NexaStore.setRecoveryCode(c,"SYNTHETIC-OWNER-QA-RECOVERY"));
        assertTrue(p().edit().putBoolean("lock_enabled",true).putBoolean("bio_enabled",false).commit());SecurityGate.unlock(c);
        NexaStore.VaultEntry e=new NexaStore.VaultEntry();e.id="owner-qa-vault";e.title="synthetic vault";e.type="سایر";e.usernameEncrypted=VaultCrypto.encryptStrict("fixture-user");e.secretEncrypted=VaultCrypto.encryptStrict("fixture-secret");e.noteEncrypted=VaultCrypto.encryptStrict("fixture-note");
        assertTrue(NexaStore.replaceVault(c,Collections.singletonList(e)));
        NexaStore.Reminder reminder=new NexaStore.Reminder();reminder.id="owner-qa-reminder";reminder.title="synthetic reminder";reminder.active=false;NexaStore.saveReminders(c,Collections.singletonList(reminder));
        String annual="[{\"id\":\"owner-qa-annual\",\"calendar\":\"gregorian\",\"year\":2025,\"month\":2,\"day\":14}]";
        assertTrue(c.getSharedPreferences("nexa_annual_occasions",0).edit().putString("items",annual).commit());
        NexaStore.AssetEntry lot=new NexaStore.AssetEntry();lot.id="owner-qa-asset";lot.name="synthetic asset";lot.amount=5;lot.buyUnitPrice=100;lot.fee=5;lot.buyDate=1700000000000L;
        assertTrue(p().edit().putString("assets",new JSONArray().put(lot.json()).toString()).commit());
        if(v>=311){
            // Exact stable existing native sale entry point (reflection avoids linking 310-only class on 309).
            Class<?> type=Class.forName("com.example.silenttimer.AssetSaleHistory");
            java.lang.reflect.Method plan=type.getDeclaredMethod("plan",String.class,String.class,String.class,String.class,long.class,long.class);plan.setAccessible(true);
            Object result=plan.invoke(null,p().getString("assets",null),lot.id,"2","1500",1700000001000L,1700000002000L);
            java.lang.reflect.Method commit=NexaStore.class.getDeclaredMethod("commitAssetSale",Context.class,result.getClass(),long.class);commit.setAccessible(true);assertEquals(Boolean.TRUE,commit.invoke(null,c,result,SecurityGate.token()));
            String fund="[{\"v\":1,\"id\":\"10000000-0000-0000-0000-000000000001\",\"name\":\"fixture fund\",\"events\":[{\"id\":\"10000000-0000-0000-0000-000000000002\",\"kind\":\"CONTRIBUTION\",\"time\":\"1700000000000\",\"amountRial\":\"1003\",\"valueRial\":\"1201\"}]}]";
            java.lang.reflect.Method replace=NexaStore.class.getDeclaredMethod("replaceCashFunds",Context.class,String.class,String.class,long.class);replace.setAccessible(true);
            assertEquals(Boolean.TRUE,replace.invoke(null,c,p().getString("cash_value_funds_v1",null),fund,SecurityGate.token()));
        }
        if(v==312){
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
            if(result[0]!=null){Activity focused=result[0];i().waitForIdleSync();boolean[] ok={false};i().runOnMainSync(()->ok[0]=!focused.isFinishing()&&!focused.isDestroyed()&&focused.hasWindowFocus()&&focused.getWindow().getDecorView().isShown()&&ActivityLifecycleMonitorRegistry.getInstance().getLifecycleStageOf(focused)==Stage.RESUMED);if(ok[0])return focused;}
            SystemClock.sleep(70);
        }AssertionError failure=new AssertionError("Actual native focused "+cls.getSimpleName()+" unavailable");
        attachFocusDiagnostic(failure,cls);throw failure;
    }
    /** Synthetic failure-only metadata, never input, text, screenshots, settings or retries. */
    private void attachFocusDiagnostic(AssertionError original,Class<? extends Activity> wanted){
        String[] states={""};
        try{
            i().runOnMainSync(()->{
                StringBuilder b=new StringBuilder();int count=0;
                for(Stage stage:Stage.values())if(stage!=Stage.DESTROYED)
                    for(Activity a:ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(stage)){
                        if(count++>=32)continue;
                        View v=a.getWindow()==null?null:a.getWindow().getDecorView();
                        b.append(a.getClass().getSimpleName()).append(" stage=").append(stage)
                            .append(" focus=").append(a.hasWindowFocus()).append(" shown=").append(v!=null&&v.isShown())
                            .append(" finishing=").append(a.isFinishing()).append(" destroyed=").append(a.isDestroyed())
                            .append(" secure=").append(a.getWindow()!=null&&(a.getWindow().getAttributes().flags&WindowManager.LayoutParams.FLAG_SECURE)!=0).append(';');
                    }
                states[0]=b.toString();
            });
        }catch(RuntimeException|AssertionError unavailable){states[0]="lifecycleMetadata="+unavailable.getClass().getSimpleName();}
        java.util.concurrent.FutureTask<String> task=new java.util.concurrent.FutureTask<>(()->windowMetadata());
        Thread reader=new Thread(task,"NexaOwnerQaSyntheticFocusMetadata");reader.setDaemon(true);reader.start();
        String window="unavailable";
        try{window=task.get(6,java.util.concurrent.TimeUnit.SECONDS);}
        catch(Exception unavailable){task.cancel(true);window="windowMetadata="+unavailable.getClass().getSimpleName();}
        // Original failure remains primary. Print only safe metadata to CI console.
        String message="NEXA_OWNER_QA_FOCUS_DIAGNOSTIC wanted="+wanted.getSimpleName()+"; "+states[0]+"; "+window
                +"; unlocked="+SecurityGate.isUnlocked()+"; authentication="+SecurityGate.isAuthenticationInProgress();
        System.out.println(message);original.addSuppressed(new AssertionError(message));
    }
    private static String safeIdentifier(CharSequence value){
        return value!=null&&value.length()<=160&&value.toString().matches("[A-Za-z0-9._:/$-]+")?value.toString():"none";
    }
    private String windowMetadata(){
        StringBuilder b=new StringBuilder();
        UiAutomation automation=i().getUiAutomation();
        android.view.accessibility.AccessibilityNodeInfo active=automation.getRootInActiveWindow();
        if(active!=null){
            try{b.append("activePackage=").append(safeIdentifier(active.getPackageName())).append(";activeClass=").append(safeIdentifier(active.getClassName()));
                android.view.accessibility.AccessibilityWindowInfo w=active.getWindow();
                if(w!=null)try{b.append(";activeType=").append(w.getType()).append(";activeFocused=").append(w.isFocused());}finally{w.recycle();}
            }finally{active.recycle();}
        }else b.append("activePackage=unavailable");
        List<android.view.accessibility.AccessibilityWindowInfo> windows=automation.getWindows();int count=0;
        if(windows!=null)for(android.view.accessibility.AccessibilityWindowInfo w:windows){
            try{if(count++>=16)continue;
                b.append(";windowType=").append(w.getType()).append(",focused=").append(w.isFocused()).append(",active=").append(w.isActive());
                android.view.accessibility.AccessibilityNodeInfo node=w.getRoot();
                if(node!=null)try{b.append(",package=").append(safeIdentifier(node.getPackageName())).append(",class=").append(safeIdentifier(node.getClassName()));}finally{node.recycle();}
            }finally{w.recycle();}
        }
        // Selected native focused window identity/type/owner UID, no raw window title.
        java.util.regex.Pattern idPattern=java.util.regex.Pattern.compile("Window\\{([0-9a-f]+)\\s+u[0-9]+\\s+([^}]+)\\}");
        java.util.regex.Pattern component=java.util.regex.Pattern.compile("((?:android|com\\.[A-Za-z0-9_.]+)/(?:[A-Za-z0-9_.$]+))");
        java.util.regex.Pattern owner=java.util.regex.Pattern.compile("mOwnerUid=([0-9]+)");
        java.util.regex.Pattern type=java.util.regex.Pattern.compile("\\bty=([A-Za-z0-9_-]+)");
        Map<String,String> owners=new HashMap<>(),types=new HashMap<>();String focus="none",focusComponent="none",current="none";
        try(android.os.ParcelFileDescriptor.AutoCloseInputStream input=new android.os.ParcelFileDescriptor.AutoCloseInputStream(automation.executeShellCommand("dumpsys -t 4 window"));
            BufferedReader reader=new BufferedReader(new InputStreamReader(input,StandardCharsets.UTF_8))){
            String line;int lines=0,chars=0;
            while(lines++<8192&&chars<300000&&(line=reader.readLine())!=null){
                chars+=line.length();String t=line.trim();
                java.util.regex.Matcher m=idPattern.matcher(t);
                if(t.startsWith("Window #"))current=m.find()?m.group(1):"none";
                if(!"none".equals(current)){
                    java.util.regex.Matcher o=owner.matcher(t),ty=type.matcher(t);
                    if(o.find())owners.putIfAbsent(current,o.group(1));if(ty.find())types.putIfAbsent(current,ty.group(1));
                }
                if(t.startsWith("mCurrentFocus=")&&m.find()){
                    focus=m.group(1);java.util.regex.Matcher c=component.matcher(m.group(2));focusComponent=c.find()?c.group(1):"none";
                }
            }
        }catch(Exception unavailable){b.append(";dumpsysStatus=").append(unavailable.getClass().getSimpleName());}
        return b.append(";focusComponent=").append(focusComponent).append(";focusOwnerUid=").append(owners.getOrDefault(focus,"none")).append(";focusType=").append(types.getOrDefault(focus,"none")).toString();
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
        long end=SystemClock.elapsedRealtime()+5000;boolean[] lost={false};
        while(SystemClock.elapsedRealtime()<end){i().runOnMainSync(()->lost[0]=!a.hasWindowFocus()&&ActivityLifecycleMonitorRegistry.getInstance().getLifecycleStageOf(a)!=Stage.RESUMED);if(lost[0])break;SystemClock.sleep(100);}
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
        int v=version();assertEquals(expected(),v);boolean qa=v==313;assertTrue(v==312||v==313||v==314);assertEquals(qa,qaFlag());
        assertFalse("fresh process auth locked",SecurityGate.isUnlocked());verifySnapshot();
        try{
        login(start(UnlockActivity.class));
        Activity assets=start(AssetsActivity.class);flag(assets,true);
        tap(assets,"ثبت و سوابق خرید مطابق رسید",false);tap(assets,"＋ ثبت خرید مطابق رسید",false);
        requireView(assets,"ثبت خرید مطابق رسید",false,TextView.class);requireView(assets,"مقدار دقیق واحد",false,TextView.class);View amountLabel=requireView(assets,"مبلغ مطابق گزینه بالا (ریال)",false,TextView.class);reveal(amountLabel);
        if(qa&&Build.VERSION.SDK_INT>=33){
            tap(assets,"آزمایشی QA • شروع تست تصویر این صفحه",false);waitFlag(assets,false);
            requireView(assets,"⚠ ضبط/تصویر مجاز • پایان تست",false,Button.class);reveal(amountLabel);
            // Real inline receipt form visible, not the OCR photo Dialog.
            screenshotMarker(assets,true);
            assertRecentsRevokesCapture(assets);
            assets=start(AssetsActivity.class);flag(assets,true);
        }else{flag(assets,true);screenshotMarker(assets,false);}
        Activity security=start(SecurityActivity.class);flag(assets,true);flag(security,true);screenshotMarker(security,false);finish(security);
        Activity vault;
        i().startActivitySync(new Intent(c(),VaultActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        Activity unlock=current(UnlockActivity.class);flag(unlock,true);submitPin(unlock,PIN);vault=current(VaultActivity.class);flag(vault,true);screenshotMarker(vault,false);finish(vault);
        // Return to the still-existing actual Assets after real Vault close; no duplicate launch or fallback.
        Activity again=current(AssetsActivity.class);assertSame("Return to exact prior Assets instance after closing Vault",assets,again);
        assertTrue("Authenticated return from real Vault close",SecurityGate.isUnlocked());flag(again,true);
        if(qa&&Build.VERSION.SDK_INT>=33){
            requireView(again,"آزمایشی QA • شروع تست تصویر این صفحه",false,Button.class);
            tap(again,"آزمایشی QA • شروع تست تصویر این صفحه",false);waitFlag(again,false);
            SecurityGate.lock();waitFlag(again,true);assertFalse(SecurityGate.isUnlocked());
        }else SecurityGate.lock();
        finish(again);verifySnapshot();
        }finally{SecurityGate.lock();}
    }
}
