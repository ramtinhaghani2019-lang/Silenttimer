package com.example.silenttimer;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.role.RoleManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.os.Build;
import android.os.Bundle;
import android.provider.ContactsContract;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

public class AllowedCallsActivity extends Activity {
    private static final int PICK_CONTACT = 5501;
    private static final int REQ_CONTACTS = 5502;
    private static final int REQ_CALL_SCREENING_ROLE = 5503;

    private LinearLayout listContainer;
    private LinearLayout overviewHost;
    private Switch enabledSwitch;
    private TextView countText;
    private TextView roleStatus;
    private TextView fullScreenStatus;
    private Button fullScreenButton,roleButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        R03OrbitHomeUi.applyWindow(this);
        buildUi();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshList();
        refreshRoleStatus();
        refreshFullScreenStatus();
    }

    private void buildUi() {
        LinearLayout screen = new LinearLayout(this);
        screen.setOrientation(LinearLayout.VERTICAL);
        screen.setBackgroundColor(R03OrbitHomeUi.bg(this));
        screen.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setPadding(
                UiKit.dp(this, 14),
                UiKit.dp(this, 18),
                UiKit.dp(this, 14),
                UiKit.dp(this, 18)
        );
        scroll.addView(root);

        LinearLayout header = R03OrbitInternalUi.header(this, "تماس‌های مجاز و اضطراری", v -> finish());
        root.addView(header, UiKit.matchWrap(this, 0, 7));
        root.addView(R03OrbitInternalUi.note(this,"مدیریت تماس‌های ضروری در حالت سکوت"),UiKit.matchWrap(this,0,14));

        overviewHost=new LinearLayout(this);
        overviewHost.setOrientation(LinearLayout.VERTICAL);
        root.addView(overviewHost,UiKit.matchWrap(this,0,14));

        LinearLayout masterCard = R03OrbitInternalUi.panel(this);
        root.addView(masterCard, UiKit.matchWrap(this, 0, 14));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        masterCard.addView(top);

        TextView masterTitle = R03OrbitInternalUi.heading(this, "زنگ خوردن تماس‌های مجاز");
        LinearLayout.LayoutParams mt =
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        top.addView(masterTitle, mt);

        enabledSwitch = R03OrbitInternalUi.toggle(this);
        enabledSwitch.setChecked(AppPrefs.isAllowedCallsEnabled(this));
        enabledSwitch.setText(enabledSwitch.isChecked() ? "روشن" : "خاموش");
        top.addView(enabledSwitch);

        masterCard.addView(
                R03OrbitInternalUi.note(this, "در حالت سکوت یا لرزش فقط شماره‌های این لیست می‌توانند با صدا زنگ بخورند."),
                UiKit.matchWrap(this, 8, 0)
        );

        enabledSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            AppPrefs.setAllowedCallsEnabled(this, isChecked);
            enabledSwitch.setText(isChecked ? "روشن" : "خاموش");
            refreshOverview();
        });

        LinearLayout missedCard = R03OrbitInternalUi.panel(this);
        root.addView(missedCard, UiKit.matchWrap(this, 0, 14));
        missedCard.addView(R03OrbitInternalUi.heading(this, "اعلان تماس از دست‌رفته"));
        missedCard.addView(
                R03OrbitInternalUi.note(this, "نکسا تماس پاسخ‌داده‌نشده را با اعلان واضح روی صفحه قفل نشان می‌دهد."),
                UiKit.matchWrap(this, 5, 10)
        );

        Switch missedEnabled = R03OrbitInternalUi.toggle(this);
        missedEnabled.setText("نمایش اعلان تماس از دست‌رفته");
        missedEnabled.setChecked(AppPrefs.isMissedCallGuardEnabled(this));
        missedEnabled.setOnCheckedChangeListener((buttonView, isChecked) -> {
            AppPrefs.setMissedCallGuardEnabled(this, isChecked);
            refreshOverview();
        });
        missedCard.addView(missedEnabled, UiKit.matchWrap(this, 0, 6));

        Switch showName = R03OrbitInternalUi.toggle(this);
        showName.setText("نمایش نام مخاطب");
        showName.setChecked(AppPrefs.isMissedCallShowName(this));
        showName.setOnCheckedChangeListener((buttonView, isChecked) ->
                AppPrefs.setMissedCallShowName(this, isChecked));
        missedCard.addView(showName, UiKit.matchWrap(this, 0, 4));

        Switch showNumber = R03OrbitInternalUi.toggle(this);
        showNumber.setText("نمایش شماره تماس");
        showNumber.setChecked(AppPrefs.isMissedCallShowNumber(this));
        showNumber.setOnCheckedChangeListener((buttonView, isChecked) ->
                AppPrefs.setMissedCallShowNumber(this, isChecked));
        missedCard.addView(showNumber, UiKit.matchWrap(this, 0, 4));

        Switch showTime = R03OrbitInternalUi.toggle(this);
        showTime.setText("نمایش زمان تماس");
        showTime.setChecked(AppPrefs.isMissedCallShowTime(this));
        showTime.setOnCheckedChangeListener((buttonView, isChecked) ->
                AppPrefs.setMissedCallShowTime(this, isChecked));
        missedCard.addView(showTime);

        LinearLayout fullScreenCard = R03OrbitInternalUi.panel(this);
        root.addView(fullScreenCard, UiKit.matchWrap(this, 0, 14));
        fullScreenCard.addView(R03OrbitInternalUi.heading(this, "نمایش روی صفحه قفل"));
        fullScreenStatus = R03OrbitInternalUi.note(this, "");
        fullScreenCard.addView(fullScreenStatus, UiKit.matchWrap(this, 5, 10));
        fullScreenButton = R03OrbitInternalUi.button(this, "اجازه نمایش تمام‌صفحه", true);
        fullScreenButton.setOnClickListener(v -> openFullScreenPermission());
        fullScreenCard.addView(fullScreenButton);

        LinearLayout roleCard = R03OrbitInternalUi.panel(this);
        root.addView(roleCard, UiKit.matchWrap(this, 0, 14));
        roleCard.addView(R03OrbitInternalUi.heading(this, "دسترسی تماس هوشمند"));

        roleStatus = R03OrbitInternalUi.note(this, "");
        roleCard.addView(roleStatus, UiKit.matchWrap(this, 5, 12));

        roleButton = R03OrbitInternalUi.button(this, "فعال‌سازی تماس هوشمند", true);
        roleButton.setOnClickListener(v -> requestCallScreeningRole());
        roleCard.addView(roleButton);

        LinearLayout addCard = R03OrbitInternalUi.panel(this);
        root.addView(addCard, UiKit.matchWrap(this, 0, 14));
        addCard.addView(R03OrbitInternalUi.heading(this, "افزودن شماره"));
        addCard.addView(
                R03OrbitInternalUi.note(this, "مخاطب را مستقیم از دفتر تلفن انتخاب کن یا دستی وارد کن."),
                UiKit.matchWrap(this, 5, 12)
        );

        Button pick = R03OrbitInternalUi.button(this, "انتخاب از دفتر تلفن", true);
        pick.setOnClickListener(v -> pickContact());
        LinearLayout addActions=new LinearLayout(this);
        addActions.setOrientation(HomeUi.shouldStack(this) ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        addActions.addView(pick,HomeUi.shouldStack(this) ? UiKit.matchWrap(this,0,8) : new LinearLayout.LayoutParams(0,-2,1f));
        Button manual = R03OrbitInternalUi.button(this, "افزودن دستی", false);
        manual.setOnClickListener(v -> showManualDialog());
        LinearLayout.LayoutParams manualLp=HomeUi.shouldStack(this) ? UiKit.matchWrap(this) : new LinearLayout.LayoutParams(0,-2,1f);
        if(!HomeUi.shouldStack(this))manualLp.setMargins(UiKit.dp(this,8),0,0,0);
        addActions.addView(manual,manualLp);
        addCard.addView(addActions);

        LinearLayout listCard = R03OrbitInternalUi.panel(this);
        root.addView(listCard, UiKit.matchWrap(this, 0, 14));

        LinearLayout listHead = new LinearLayout(this);
        listHead.setOrientation(LinearLayout.HORIZONTAL);
        listHead.setGravity(Gravity.CENTER_VERTICAL);
        listCard.addView(listHead);

        TextView listTitle = R03OrbitInternalUi.heading(this, "شماره‌های ذخیره‌شده");
        LinearLayout.LayoutParams ltp =
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        listHead.addView(listTitle, ltp);

        countText = R03OrbitInternalUi.note(this, "");
        listHead.addView(countText);

        listContainer = new LinearLayout(this);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        listCard.addView(listContainer, UiKit.matchWrap(this, 12, 0));

        root.addView(
                R03OrbitInternalUi.note(this, "بعد از پایان تماس، گوشی به حالت سکوت یا لرزش قبلی برمی‌گردد."),
                UiKit.matchWrap(this, 0, 12)
        );

        screen.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
        ));

        LinearLayout bottom = NexaPrimaryNav.render(this);
        LinearLayout.LayoutParams bottomLp = UiKit.matchWrap(this);
        bottomLp.setMargins(
                UiKit.dp(this, 16),
                0,
                UiKit.dp(this, 16),
                UiKit.dp(this, 12)
        );
        screen.addView(bottom, bottomLp);

        setContentView(screen);
        refreshList();
        refreshRoleStatus();
        refreshFullScreenStatus();
    }

    private void openFullScreenPermission() {
        if (Build.VERSION.SDK_INT < 34) {
            Toast.makeText(this, "روی این نسخه اندروید نیاز به مجوز جداگانه نیست.", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            Intent intent = new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT);
            intent.setData(android.net.Uri.parse("package:" + getPackageName()));
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, "تنظیم نمایش تمام‌صفحه در این دستگاه پیدا نشد.", Toast.LENGTH_SHORT).show();
        }
    }

    private void refreshFullScreenStatus() {
        if (fullScreenStatus == null) return;
        boolean allowed = true;
        if (Build.VERSION.SDK_INT >= 34) {
            android.app.NotificationManager nm = (android.app.NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            allowed = nm != null && nm.canUseFullScreenIntent();
        }
        if(fullScreenButton!=null)fullScreenButton.setText(fullScreenActionLabel(allowed,Build.VERSION.SDK_INT>=34));
        fullScreenStatus.setTextColor(allowed ? R03HomeUi.positive(this) : R03HomeUi.negative(this));
        fullScreenStatus.setText(Build.VERSION.SDK_INT<34
                ? "در این نسخهٔ اندروید برای نمایش تمام‌صفحه نیاز به مجوز جداگانه نیست."
                : allowed ? "✓ نمایش تمام‌صفحه مجاز است؛ نکسا می‌تواند کارت تماس ازدست‌رفته را روی قفل باز کند."
                : "برای نمایش واضح روی صفحهٔ قفل، اجازهٔ نمایش تمام‌صفحه را برای نکسا فعال کن.");
    }

    private void requestCallScreeningRole() {
        if (Build.VERSION.SDK_INT < 29) {
            Toast.makeText(this, "این قابلیت به اندروید ۱۰ یا جدیدتر نیاز دارد.", Toast.LENGTH_SHORT).show();
            return;
        }

        RoleManager rm = getSystemService(RoleManager.class);

        if (!rm.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)) {
            Toast.makeText(this, "تماس هوشمند روی این دستگاه در دسترس نیست.", Toast.LENGTH_SHORT).show();
            return;
        }

        if (rm.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)) {
            Toast.makeText(this, "دسترسی تماس هوشمند فعال است.", Toast.LENGTH_SHORT).show();
            return;
        }

        startActivityForResult(
                rm.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING),
                REQ_CALL_SCREENING_ROLE
        );
    }

    private void refreshRoleStatus() {
        if (roleStatus == null) return;

        if (Build.VERSION.SDK_INT >= 29) {
            RoleManager rm = getSystemService(RoleManager.class);
            boolean available = rm.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING);
            boolean active = available && rm.isRoleHeld(RoleManager.ROLE_CALL_SCREENING);

            if(roleButton!=null)roleButton.setText(roleActionLabel(active,available));
            roleStatus.setTextColor(active?R03HomeUi.positive(this):R03OrbitHomeUi.noteColor(this));
            roleStatus.setText(
                    !available
                            ? "تماس هوشمند روی این دستگاه در دسترس نیست."
                            : active ? "✓ فعال است؛ شماره‌های مجاز قبل از شروع زنگ تشخیص داده می‌شوند."
                            : "برای عملکرد مطمئن شماره‌های مجاز، این دسترسی را یک‌بار فعال کن."
            );
        } else {
            if(roleButton!=null)roleButton.setText(roleActionLabel(false,false));
            roleStatus.setText("روی این نسخه اندروید از روش قدیمی تماس استفاده می‌شود.");
        }
    }

    static String fullScreenActionLabel(boolean allowed,boolean separatePermission){
        if(!separatePermission)return "نمایش وضعیت مجوز";
        return allowed?"بررسی مجوز نمایش تمام‌صفحه":"اجازه نمایش تمام‌صفحه";
    }
    static String roleActionLabel(boolean active,boolean supported){
        if(!supported)return "نمایش وضعیت تماس هوشمند";
        return active?"بررسی دسترسی تماس هوشمند":"فعال‌سازی تماس هوشمند";
    }

    private void pickContact() {
        Intent i = new Intent(
                Intent.ACTION_PICK,
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI
        );
        startActivityForResult(i, PICK_CONTACT);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == PICK_CONTACT &&
                resultCode == RESULT_OK &&
                data != null &&
                data.getData() != null) {

            Cursor cursor = null;

            try {
                cursor = getContentResolver().query(
                        data.getData(),
                        new String[]{
                                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                                ContactsContract.CommonDataKinds.Phone.NUMBER
                        },
                        null,
                        null,
                        null
                );

                if (cursor != null && cursor.moveToFirst()) {
                    String name = cursor.getString(0);
                    String number = cursor.getString(1);

                    AppPrefs.addAllowedContact(this, name, number);
                    refreshList();

                    Toast.makeText(this, "مخاطب اضافه شد.", Toast.LENGTH_SHORT).show();
                }
            } finally {
                if (cursor != null) cursor.close();
            }
        }

        if (requestCode == REQ_CALL_SCREENING_ROLE) {
            refreshRoleStatus();

            if (checkSelfPermission(Manifest.permission.READ_CONTACTS)
                    != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(
                        new String[]{Manifest.permission.READ_CONTACTS},
                        REQ_CONTACTS
                );
            }
        }
    }

    private void showManualDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(
                UiKit.dp(this, 18),
                UiKit.dp(this, 8),
                UiKit.dp(this, 18),
                0
        );

        EditText name = UiKit.styleField(this, new EditText(this), "نام مخاطب");
        name.setSingleLine(true);
        name.setTextColor(R03OrbitHomeUi.titleColor(this));
        name.setHintTextColor(R03OrbitHomeUi.noteColor(this));
        name.setBackground(R03OrbitInternalUi.surface(this,R03OrbitHomeUi.panelColor(this),R03OrbitHomeUi.panelColor(this),R03OrbitHomeUi.border(this),13));
        box.addView(R03OrbitInternalUi.note(this,"نام مخاطب"));
        box.addView(name);

        EditText number = UiKit.styleField(this, new EditText(this), "شماره تماس");
        number.setInputType(InputType.TYPE_CLASS_PHONE);
        number.setSingleLine(true);
        number.setTextColor(R03OrbitHomeUi.titleColor(this));
        number.setHintTextColor(R03OrbitHomeUi.noteColor(this));
        number.setBackground(R03OrbitInternalUi.surface(this,R03OrbitHomeUi.panelColor(this),R03OrbitHomeUi.panelColor(this),R03OrbitHomeUi.border(this),13));
        box.addView(R03OrbitInternalUi.note(this,"شماره تماس"));
        box.addView(number);

        NexaOwnerQaPilotCapture.alert(this)
                .setTitle("افزودن شماره")
                .setView(box)
                .setPositiveButton("افزودن", (dialog, which) -> {
                    String n = number.getText().toString().trim();
                    if (!n.isEmpty()) {
                        AppPrefs.addAllowedContact(this, name.getText().toString(), n);
                        refreshList();
                    }
                })
                .setNegativeButton("انصراف", null)
                .show();
    }

    private void refreshOverview() {
        if (overviewHost == null) return;
        overviewHost.removeAllViews();
        int contacts=AppPrefs.getAllowedContacts(this).size();
        LinearLayout metrics=R03OrbitInternalUi.summary(this,contacts,
                AppPrefs.isAllowedCallsEnabled(this),AppPrefs.isMissedCallGuardEnabled(this));
        overviewHost.addView(metrics);
    }

    private void refreshList() {
        if (listContainer == null) return;

        listContainer.removeAllViews();

        List<AppPrefs.ContactEntry> list = AppPrefs.getAllowedContacts(this);
        countText.setText(R03HomeUi.faDigits(String.valueOf(list.size())) + " مخاطب");
        refreshOverview();

        if (list.isEmpty()) {
            listContainer.addView(R03OrbitInternalUi.empty(this));
            return;
        }

        for (int i = 0; i < list.size(); i++) {
            AppPrefs.ContactEntry entry = list.get(i);

            LinearLayout row=R03OrbitInternalUi.contact(this,entry.name,entry.number);

            final int index = i;

            Button remove = R03OrbitInternalUi.button(this, "حذف", false);
            remove.setMinWidth(UiKit.dp(this, 70));
            remove.setOnClickListener(v -> {
                AppPrefs.removeAllowedContact(this, index);
                refreshList();
            });
            row.addView(remove);

            listContainer.addView(
                    row,
                    UiKit.matchWrap(this, i == 0 ? 0 : 8, 0)
            );
        }
    }
}
