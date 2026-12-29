package com.example.silenttimer;

import android.app.*;import android.os.*;import android.view.*;import android.widget.*;
import android.Manifest;import android.content.Context;import android.content.pm.PackageManager;
import android.location.Location;import android.location.LocationListener;import android.location.LocationManager;
import java.text.SimpleDateFormat;import java.util.*;

public class WeatherActivity extends Activity{
    LinearLayout root,card,places,hazards; int requestSequence=0; EditText city; TextView status; Switch alerts;
    private static final int REQUEST_WEATHER_LOCATION=4391;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private LocationManager locationManager;
    private LocationListener locationListener;
    private Runnable locationTimeout;
    private Button position;
    private boolean locationPermissionPending,locationRequestActive,locationFixAccepted,foreground;
    private WeatherRepository.Data shownData; private boolean shownCache; private TextView weatherDetails,weatherSource;
    private final Runnable weatherClock=new Runnable(){@Override public void run(){
        if(!foreground)return;
        if(shownData!=null){renderHazards(shownData);updateObservedDetails();}
        ui.postDelayed(this,60000L);
    }};
    public void onCreate(Bundle b){super.onCreate(b);UiKit.applyWindow(this);ScrollView sc=new ScrollView(this);root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(UiKit.dp(this,16),UiKit.dp(this,18),UiKit.dp(this,16),UiKit.dp(this,28));root.setGravity(Gravity.START);root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);sc.addView(root);sc.setBackground(UiKit.screenBackground(this));setContentView(sc);
        Button back=UiKit.backButton(this);back.setOnClickListener(v->finish());root.addView(back,new LinearLayout.LayoutParams(UiKit.dp(this,48),UiKit.dp(this,48)));root.addView(UiKit.title(this,"هواشناسی هوشمند"));root.addView(UiKit.muted(this,"شهر یا محله دلخواه • پیش‌بینی ساعتی • هشدار بارش و باد"),UiKit.matchWrap(this,4,8));root.addView(UiKit.featureHero(this,"weather","وضعیت آسمان","پیش‌بینی محلی و هشدار هوشمند بارش"),UiKit.matchWrap(this,0,14));
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);city=UiKit.styleField(this,new EditText(this),"شهر یا محله را وارد کنید");city.setSingleLine(true);city.setText(WeatherRepository.savedCity(this));row.addView(city,new LinearLayout.LayoutParams(0,-2,1));Button go=UiKit.primaryButton(this,"بروزرسانی");go.setOnClickListener(v->refresh());LinearLayout.LayoutParams gp=new LinearLayout.LayoutParams(UiKit.dp(this,120),-2);gp.setMargins(UiKit.dp(this,8),0,0,0);row.addView(go,gp);root.addView(row);
        position=UiKit.secondaryButton(this,"موقعیت فعلی من");position.setTag("nexa_weather_current_location");position.setContentDescription("پیش‌بینی موقعیت فعلی من");position.setMinHeight(UiKit.dp(this,48));position.setOnClickListener(v->requestCurrentLocation());
        root.addView(position,UiKit.matchWrap(this,5,3));
        TextView locationNote=UiKit.muted(this,"اختیاری • فقط با لمس این دکمه، موقعیت تقریبی برای دریافت پیش‌بینی به سرویس هواشناسی فرستاده می‌شود؛ ذخیره یا هشدار موقعیت پس‌زمینه ندارد.");
        root.addView(locationNote,UiKit.matchWrap(this,0,8));
        city.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int st,int count,int after){}
            public void onTextChanged(CharSequence s,int st,int before,int count){if(locationRequestActive||locationPermissionPending){cancelLocationRequest();if(status!=null)status.setText("شهر دستی را وارد کرده‌اید؛ برای دریافت پیش‌بینی بروزرسانی را بزنید.");}}
            public void afterTextChanged(android.text.Editable e){}
        });
        LinearLayout ph=new LinearLayout(this);ph.setGravity(Gravity.CENTER_VERTICAL);ph.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);ph.addView(UiKit.sectionTitle(this,"مکان‌های من"),new LinearLayout.LayoutParams(0,-2,1));Button add=UiKit.secondaryButton(this,"+ ذخیره");add.setOnClickListener(v->{String q=city.getText().toString().trim();if(q.isEmpty()){Toast.makeText(this,"اول شهر یا محله را وارد کنید",Toast.LENGTH_SHORT).show();return;}WeatherRepository.addPlace(this,q);renderPlaces();});ph.addView(add);root.addView(ph,UiKit.matchWrap(this,10,4));places=new LinearLayout(this);places.setOrientation(LinearLayout.VERTICAL);root.addView(places);renderPlaces();
        LinearLayout alertCard=UiKit.colorfulCardLayout(this,4);LinearLayout ah=new LinearLayout(this);ah.setGravity(Gravity.CENTER_VERTICAL);ah.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);TextView at=UiKit.sectionTitle(this,"☔ هشدار آب‌وهوا");ah.addView(at,new LinearLayout.LayoutParams(0,-2,1));alerts=R03TimeUi.styledSwitch(this);alerts.setMinWidth(UiKit.dp(this,48));alerts.setMinimumWidth(UiKit.dp(this,48));alerts.setChecked(WeatherAlertReceiver.isEnabled(this));alerts.setContentDescription("هشدار آب‌وهوا");ah.addView(alerts);alertCard.addView(ah);alertCard.addView(UiKit.muted(this,"برای مکان ذخیره‌شده، باران و برف را در پس‌زمینه بررسی می‌کند. هشدارهای ساعتی باد شدید و تگرگ نیز در صفحه مشخص می‌شوند."));alerts.setOnCheckedChangeListener((x,on)->{WeatherAlertReceiver.setEnabled(this,on);if(on){WeatherRepository.saveCityOnly(this,city.getText().toString().trim());WeatherAlertReceiver.schedule(this);}else WeatherAlertReceiver.cancel(this);});root.addView(alertCard,UiKit.matchWrap(this,4,10));
        status=UiKit.muted(this,"");root.addView(status,UiKit.matchWrap(this,8,8));hazards=new LinearLayout(this);hazards.setOrientation(LinearLayout.VERTICAL);root.addView(hazards,UiKit.matchWrap(this,2,8));card=UiKit.colorfulCardLayout(this,2);root.addView(card,UiKit.matchWrap(this,4,8));WeatherRepository.Data d=WeatherRepository.cached(this);if(WeatherRepository.matchesCity(d,city.getText().toString()) && WeatherRepository.usableCache(d,System.currentTimeMillis())){show(d,true);if(System.currentTimeMillis()-d.updatedAt>WeatherRepository.FRESH_MS||WeatherRepository.needsDatedRefresh(d))refresh();}else if(!city.getText().toString().trim().isEmpty())refresh();}
    void renderPlaces(){if(places==null)return;places.removeAllViews();for(String p:WeatherRepository.savedPlaces(this)){LinearLayout r=new LinearLayout(this);r.setGravity(Gravity.CENTER_VERTICAL);r.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);Button b=UiKit.secondaryButton(this,p);b.setOnClickListener(v->{city.setText(p);refresh();});r.addView(b,new LinearLayout.LayoutParams(0,-2,1));Button del=UiKit.secondaryButton(this,"×");del.setContentDescription("حذف مکان "+p);del.setOnClickListener(v->{WeatherRepository.removePlace(this,p);renderPlaces();});r.addView(del,new LinearLayout.LayoutParams(UiKit.dp(this,56),-2));places.addView(r,UiKit.matchWrap(this,2,2));}}
    void refresh(){cancelLocationRequest();String q=city.getText().toString().trim();if(q.isEmpty()){status.setText("نام شهر یا محله را وارد کنید");return;}WeatherRepository.saveCityOnly(this,q);shownData=null;card.removeAllViews();hazards.removeAllViews();status.setText("در حال دریافت اطلاعات…");final int sequence=++requestSequence;WeatherRepository.fetch(this,q,(d,e)->{if(sequence!=requestSequence||isFinishing()||isDestroyed()||!q.equals(city.getText().toString().trim()))return;if(d!=null){WeatherRepository.saveIfCurrentCity(this,d);show(d,false);status.setText("بروزرسانی شد");if(alerts.isChecked())WeatherAlertReceiver.schedule(this);}else{WeatherRepository.Data old=WeatherRepository.cached(this);if(WeatherRepository.matchesCity(old,q)&&WeatherRepository.usableCache(old,System.currentTimeMillis())){show(old,true);status.setText("دریافت آنلاین ناموفق بود؛ آخرین اطلاعات معتبر همین مکان نمایش داده می‌شود");}else status.setText("دریافت آب‌وهوا ناموفق بود"+(e==null?"":" • "+e));}});}
    @Override protected void onStart(){super.onStart();foreground=true;ui.removeCallbacks(weatherClock);ui.post(weatherClock);}
    @Override protected void onStop(){foreground=false;ui.removeCallbacks(weatherClock);if(locationRequestActive||locationPermissionPending){cancelLocationRequest();if(status!=null)status.setText("درخواست موقعیت متوقف شد. در صورت نیاز دوباره دکمه را بزنید.");}super.onStop();}
    @Override protected void onDestroy(){cancelLocationRequest();ui.removeCallbacks(weatherClock);super.onDestroy();}
    boolean locationPermissionGranted(){return checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)==PackageManager.PERMISSION_GRANTED;}
    void requestCurrentLocation(){
        if(!foreground||isFinishing()||isDestroyed()||locationRequestActive||locationPermissionPending)return;
        if(!locationPermissionGranted()){
            locationPermissionPending=true;position.setEnabled(false);
            requestPermissions(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION},REQUEST_WEATHER_LOCATION);
            return;
        }
        beginLocationRequest();
    }
    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] grants){
        super.onRequestPermissionsResult(code,permissions,grants);
        if(code!=REQUEST_WEATHER_LOCATION||!locationPermissionPending)return;
        handleLocationPermissionResult(grants.length>0&&grants[0]==PackageManager.PERMISSION_GRANTED);
    }
    void handleLocationPermissionResult(boolean granted){
        locationPermissionPending=false;position.setEnabled(true);
        if(granted&&locationPermissionGranted()){
            if(foreground&&!isFinishing()&&!isDestroyed())beginLocationRequest();
        }else status.setText("دسترسی موقعیت داده نشد؛ همچنان می‌توانید شهر یا محله را دستی وارد کنید.");
    }
    private void beginLocationRequest(){
        if(!foreground||!locationPermissionGranted()||locationRequestActive)return;
        locationRequestActive=true;locationFixAccepted=false;position.setEnabled(false);final int sequence=++requestSequence;
        status.setText("در حال یافتن موقعیت تقریبی…");
        try{
            locationManager=(LocationManager)getSystemService(Context.LOCATION_SERVICE);
            if(locationManager==null){failLocation(sequence,"موقعیت در دسترس نیست؛ شهر را دستی وارد کنید.");return;}
            // NETWORK_PROVIDER is coarse. On newer systems fused is also available with coarse permission.
            String provider=null;
            for(String candidate:new String[]{LocationManager.NETWORK_PROVIDER,"fused"}){
                try{if(locationManager.isProviderEnabled(candidate)){provider=candidate;break;}}catch(RuntimeException ignored){}
            }
            if(provider==null){failLocation(sequence,"موقعیت در دسترس نیست؛ می‌توانید شهر را دستی وارد کنید.");return;}
            // The grant may disappear between the user's tap and either protected API call.
            if(checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)!=PackageManager.PERMISSION_GRANTED){
                failLocation(sequence,"دسترسی موقعیت در دسترس نیست؛ شهر را دستی وارد کنید.");return;
            }
            Location cached=locationManager.getLastKnownLocation(provider);
            if(usableLocation(cached)){acceptLocation(sequence,cached);return;}
            locationListener=new LocationListener(){
                @Override public void onLocationChanged(Location location){if(usableLocation(location))acceptLocation(sequence,location);}
                @Override public void onProviderDisabled(String provider){failLocation(sequence,"موقعیت در دسترس نیست؛ شهر را دستی وارد کنید.");}
                @Override public void onProviderEnabled(String provider){}
                @Override public void onStatusChanged(String provider,int status,Bundle extras){}
            };
            // Only while the page is in the foreground; remove immediately on fix/timeout/leave.
            if(checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)!=PackageManager.PERMISSION_GRANTED){
                failLocation(sequence,"دسترسی موقعیت در دسترس نیست؛ شهر را دستی وارد کنید.");return;
            }
            locationManager.requestLocationUpdates(provider,0L,0f,locationListener,Looper.getMainLooper());
            locationTimeout=()->failLocation(sequence,"موقعیت در زمان مقرر یافت نشد؛ دوباره تلاش کنید یا شهر را دستی وارد کنید.");
            ui.postDelayed(locationTimeout,15000L);
        }catch(SecurityException revoked){
            failLocation(sequence,"دسترسی موقعیت در دسترس نیست؛ شهر را دستی وارد کنید.");
        }catch(RuntimeException unavailable){
            failLocation(sequence,"سرویس موقعیت در دسترس نیست؛ شهر را دستی وارد کنید.");
        }
    }
    private boolean usableLocation(Location fix){
        return fix!=null&&WeatherLocationPolicy.usable(fix.getLatitude(),fix.getLongitude(),fix.getElapsedRealtimeNanos()/1000000L,SystemClock.elapsedRealtime());
    }
    private void acceptLocation(int sequence,Location fix){
        if(!locationRequestActive||locationFixAccepted||sequence!=requestSequence||!foreground||isFinishing()||isDestroyed())return;
        if(!locationPermissionGranted()){failLocation(sequence,"دسترسی موقعیت در دسترس نیست؛ شهر را دستی وارد کنید.");return;}
        locationFixAccepted=true;removeLocationListener();
        final double lat=WeatherLocationPolicy.approximate(fix.getLatitude()),lon=WeatherLocationPolicy.approximate(fix.getLongitude());
        status.setText("در حال دریافت پیش‌بینی موقعیت فعلی…");
        WeatherRepository.fetchApproximateLocation(lat,lon,(d,error)->{
            if(!locationRequestActive||sequence!=requestSequence||!foreground||isFinishing()||isDestroyed())return;
            locationRequestActive=false;locationFixAccepted=false;position.setEnabled(true);
            if(d!=null&&locationPermissionGranted()){
                show(d,false);status.setText("موقعیت فعلی • فقط برای این نوبت؛ مکان ذخیره‌شده و هشدارها تغییر نکردند.");
            }else status.setText("دریافت پیش‌بینی موقعیت فعلی ناموفق بود؛ انتخاب دستی شهر همچنان ممکن است.");
        });
    }
    private void failLocation(int sequence,String message){
        if(!locationRequestActive||sequence!=requestSequence)return;
        cancelLocationRequest();if(status!=null)status.setText(message);
    }
    private void removeLocationListener(){
        if(locationTimeout!=null){ui.removeCallbacks(locationTimeout);locationTimeout=null;}
        if(locationManager!=null&&locationListener!=null){try{locationManager.removeUpdates(locationListener);}catch(RuntimeException ignored){}}
        locationListener=null;locationManager=null;
    }
    void cancelLocationRequest(){
        if(locationRequestActive||locationPermissionPending)requestSequence++;
        removeLocationListener();locationRequestActive=false;locationPermissionPending=false;locationFixAccepted=false;
        if(position!=null)position.setEnabled(true);
    }
    void show(WeatherRepository.Data d,boolean cache){
        shownData=d;shownCache=cache;renderHazards(d);card.removeAllViews();
        card.addView(UiKit.sectionTitle(this,"☁  "+d.city+" • "+d.summary));
        card.addView(UiKit.title(this,fmt(d.temp)+"°C"),UiKit.matchWrap(this,8,4));
        weatherDetails=UiKit.muted(this,"");card.addView(weatherDetails,UiKit.matchWrap(this,2,8));
        weatherSource=UiKit.muted(this,"");card.addView(weatherSource);
        updateObservedDetails();
    }
    private void updateObservedDetails(){
        if(shownData==null||weatherDetails==null||weatherSource==null)return;
        WeatherRepository.Data d=shownData;long now=System.currentTimeMillis();
        String x="دمای حسی: "+fmt(d.feels)+"°  •  رطوبت: "+fmt(d.humidity)+"٪\nباد: "+fmt(d.wind)+" km/h";
        if(WeatherRepository.dailyForToday(d,now)){
            x+="\nکمینه / بیشینه امروز: "+fmt(d.min)+"° / "+fmt(d.max)+"°";
            if(d.dailyHourlyConflict)x+="\nاحتمال بارش روزانه با مقادیر ساعتی منبع سازگار نیست؛ پیش‌بینی قطعی نیست.";
            else x+="\nبیشترین احتمال ساعتی بارش امروز: "+d.precip+"٪";
        }
        if(!x.contentEquals(weatherDetails.getText()))weatherDetails.setText(x);
        String age=new SimpleDateFormat("HH:mm • yyyy/MM/dd",Locale.getDefault()).format(new Date(d.updatedAt));
        boolean stale=!WeatherHourlyPolicy.fresh(d.updatedAt,now);
        String source="منبع: "+d.source+" • "+(stale?"اطلاعات قدیمی":shownCache?"ذخیره معتبر":"آنلاین")+"\nآخرین بروزرسانی (ساعت گوشی): "+age;
        if(!source.contentEquals(weatherSource.getText()))weatherSource.setText(source);
    }
    void renderHazards(WeatherRepository.Data d){
        hazards.removeAllViews();hazards.addView(UiKit.sectionTitle(this,"هشدارهای ساعات آینده"));
        long now=System.currentTimeMillis();
        WeatherHourlyPolicy.Window window=WeatherRepository.futureWindow(d,now);
        if(!WeatherHourlyPolicy.fresh(d.updatedAt,now)){
            hazards.addView(UiKit.muted(this,"پیش‌بینی ساعتی قدیمی است؛ برای اطلاع از ساعات آینده بروزرسانی کنید."));return;
        }
        if(WeatherHourlyPolicy.zone(d.timezone)==null||!WeatherHourlyPolicy.currentObservation(d.observedAt,d.updatedAt)){
            hazards.addView(UiKit.muted(this,"پیش‌بینی ساعتی معتبر برای این مکان در دسترس نیست."));return;
        }
        hazards.addView(UiKit.muted(this,"بازه‌های یک‌ساعته با پایان در ۳۶ ساعت آینده • زمان محلی: "+d.timezone));
        hazards.addView(UiKit.muted(this,"درصدها احتمال مجموع بارش بیش از ۰٫۱ میلی‌متر در کل بازه‌اند؛ نه احتمال نوع خاص، شدت یا بخش باقی‌مانده. زمان‌ها: از آغاز تا پایان."));
        if(window.alerts.isEmpty()){
            hazards.addView(UiKit.muted(this,window.complete?"در بازه‌های بررسی‌شده تا ۳۶ ساعت آینده، هشدار قابل‌توجهی در پیش‌بینی دیده نشد.":"داده‌های ساعتی کامل نیست؛ نمی‌توان نبود هشدار را تأیید کرد."));
            return;
        }
        if(!window.complete)hazards.addView(UiKit.muted(this,"بخشی از داده‌های ساعتی ناقص است؛ فقط موارد قابل بررسی نمایش داده می‌شوند."));
        int shown=0;for(WeatherHourlyPolicy.Alert h:window.alerts){
            if(shown++>=10)break;
            String icon,label,detail;int color;
            if("snow".equals(h.type)){icon="❄️";label="پیش‌بینی برف";color=UiKit.BLUE;detail=WeatherHourlyPolicy.precipitationProbabilityLabel(h.probability);}
            else if("hail".equals(h.type)){icon="🧊";label="پیش‌بینی تگرگ";color=UiKit.INDIGO;detail=WeatherHourlyPolicy.precipitationProbabilityLabel(h.probability);}
            else if("wind".equals(h.type)){icon="💨";label="باد شدید";color=UiKit.ORANGE;detail="بیشینه تندباد در کل بازه: "+fmt(h.value)+" km/h";}
            else{icon="🌧";label="پیش‌بینی باران";color=UiKit.CYAN;detail=WeatherHourlyPolicy.precipitationProbabilityLabel(h.probability);}
            String time=WeatherHourlyPolicy.intervalLabelAt(h.at,d.timezone);
            if(WeatherHourlyPolicy.intervalInProgress(h.at,now))label+=" • بازه در جریان";
            TextView t=UiKit.muted(this,icon+"  "+label);t.setTextColor(R03PlannerUi.plannerTone(this,color));t.setTextSize(15);
            hazards.addView(t,UiKit.matchWrap(this,5,0));
            TextView metric=UiKit.muted(this,detail);metric.setTextSize(13);hazards.addView(metric,UiKit.matchWrap(this,0,0));
            TextView date=UiKit.muted(this,time);date.setTextDirection(View.TEXT_DIRECTION_LTR);date.setGravity(Gravity.RIGHT);date.setTextSize(12);
            hazards.addView(date,UiKit.matchWrap(this,0,3));
        }
        if(window.alerts.size()>10)hazards.addView(UiKit.muted(this,"۱۰ هشدار نخست نمایش داده شده‌اند."));
    }
    String fmt(double x){if(!Double.isFinite(x))return "نامشخص";return Math.abs(x-Math.rint(x))<.05?String.valueOf((int)Math.rint(x)):String.format(Locale.getDefault(),"%.1f",x);}
}
