package com.example.silenttimer;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.Toast;

public class EmergencyActivity extends Activity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        R03OrbitHomeUi.applyWindow(this);
        build();
    }

    private void build() {
        ScrollView sc=new ScrollView(this);
        LinearLayout root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(UiKit.dp(this,20),UiKit.dp(this,18),UiKit.dp(this,20),UiKit.dp(this,30));
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setBackgroundColor(R03OrbitHomeUi.bg(this));
        sc.setFillViewport(true);sc.addView(root);

        root.addView(R03OrbitInternalUi.header(this,"کارت اضطراری",v->finish()),UiKit.matchWrap(this,0,7));
        root.addView(R03OrbitInternalUi.note(this,"کارت اضطراری اختیاری برای صفحه قفل"),UiKit.matchWrap(this,0,14));
        root.addView(R03OrbitFocusUi.metrics(this,"وضعیت کارت",new String[]{"کارت اضطراری","مخاطب اول","مخاطب دوم"},new String[]{NexaStore.emergencyEnabled(this)?"فعال":"غیرفعال",!NexaStore.emergencyPhone1(this).trim().isEmpty()?"ثبت‌شده":"خالی",!NexaStore.emergencyPhone2(this).trim().isEmpty()?"ثبت‌شده":"خالی"}),UiKit.matchWrap(this,0,14));

        LinearLayout card=R03OrbitInternalUi.panel(this);
        card.addView(R03OrbitInternalUi.heading(this,"اطلاعات اضطراری"));
        card.addView(R03OrbitInternalUi.note(this,"فقط اطلاعاتی را وارد کن که با نمایش روی صفحه قفل مشکلی نداری. اطلاعات حساس پزشکی یا بانکی وارد نکن."),UiKit.matchWrap(this,6,12));

        Switch enabled=R03OrbitInternalUi.toggle(this);
        enabled.setText("نمایش کارت اضطراری روی صفحه قفل");
        enabled.setTextColor(R03OrbitHomeUi.titleColor(this));
        enabled.setChecked(NexaStore.emergencyEnabled(this));
        card.addView(enabled);

        EditText name=field("نام نمایشی");
        name.setText(NexaStore.emergencyName(this));
        EditText label1=field("عنوان مخاطب ۱؛ مثلاً مادر");
        label1.setText(NexaStore.emergencyLabel1(this));
        EditText phone1=field("شماره تماس اضطراری ۱");
        phone1.setInputType(InputType.TYPE_CLASS_PHONE);
        phone1.setText(NexaStore.emergencyPhone1(this));
        EditText label2=field("عنوان مخاطب ۲؛ مثلاً پدر");
        label2.setText(NexaStore.emergencyLabel2(this));
        EditText phone2=field("شماره تماس اضطراری ۲");
        phone2.setInputType(InputType.TYPE_CLASS_PHONE);
        phone2.setText(NexaStore.emergencyPhone2(this));
        EditText note=field("یادداشت کوتاه عمومی");
        note.setText(NexaStore.emergencyNote(this));

        card.addView(R03OrbitInternalUi.heading(this,"هویت نمایشی"),UiKit.matchWrap(this,12,0));
        card.addView(R03OrbitFocusUi.fieldLabel(this,"نامی که روی کارت نمایش داده می‌شود"));
        card.addView(name,UiKit.matchWrap(this,0,7));

        card.addView(R03OrbitInternalUi.heading(this,"مخاطب اضطراری اول"),UiKit.matchWrap(this,8,0));
        card.addView(R03OrbitFocusUi.fieldLabel(this,"عنوان مخاطب اول"));
        card.addView(label1,UiKit.matchWrap(this,0,6));
        card.addView(R03OrbitFocusUi.fieldLabel(this,"شماره تماس اول"));
        card.addView(phone1,UiKit.matchWrap(this,0,7));

        card.addView(R03OrbitInternalUi.heading(this,"مخاطب اضطراری دوم"),UiKit.matchWrap(this,8,0));
        card.addView(R03OrbitFocusUi.fieldLabel(this,"عنوان مخاطب دوم"));
        card.addView(label2,UiKit.matchWrap(this,0,6));
        card.addView(R03OrbitFocusUi.fieldLabel(this,"شماره تماس دوم"));
        card.addView(phone2,UiKit.matchWrap(this,0,7));

        card.addView(R03OrbitInternalUi.heading(this,"یادداشت عمومی"),UiKit.matchWrap(this,8,0));
        card.addView(R03OrbitFocusUi.fieldLabel(this,"یادداشت کوتاه برای نمایش روی صفحه قفل"));
        card.addView(note,UiKit.matchWrap(this,0,12));

        Button save=R03OrbitInternalUi.button(this,"ذخیره کارت اضطراری",true);
        save.setOnClickListener(v->{
            String p1 = phone1.getText().toString().trim();
            String p2 = phone2.getText().toString().trim();
            if (enabled.isChecked() && p1.isEmpty() && p2.isEmpty()) {
                Toast.makeText(this,"برای فعال‌کردن کارت، حداقل یک شماره اضطراری وارد کن.",Toast.LENGTH_LONG).show();
                return;
            }
            NexaStore.setEmergencyEnabled(this,enabled.isChecked());
            NexaStore.setEmergencyName(this,name.getText().toString().trim());
            NexaStore.setEmergencyLabel1(this,label1.getText().toString().trim());
            NexaStore.setEmergencyPhone1(this,p1);
            NexaStore.setEmergencyLabel2(this,label2.getText().toString().trim());
            NexaStore.setEmergencyPhone2(this,p2);
            NexaStore.setEmergencyNote(this,note.getText().toString().trim());
            EmergencyCardManager.refresh(this);
            Toast.makeText(this,"کارت اضطراری ذخیره شد.",Toast.LENGTH_SHORT).show();
            // Re-render so quick-call labels/numbers immediately reflect the saved data.
            build();
        });
        card.addView(save);

        root.addView(card,UiKit.matchWrap(this,0,12));

        LinearLayout quick=R03OrbitInternalUi.panel(this);
        quick.addView(R03OrbitInternalUi.heading(this,"تماس سریع"));
        quick.addView(R03OrbitInternalUi.note(this,"برای تماس، شماره‌گیر گوشی باز می‌شود؛ تماس بدون تأیید شما برقرار نمی‌شود."),UiKit.matchWrap(this,5,8));
        Button call1=R03OrbitFocusUi.secondary(this,"تماس با "+NexaStore.emergencyLabel1(this));
        call1.setOnClickListener(v->dial(NexaStore.emergencyPhone1(this)));
        call1.setEnabled(!NexaStore.emergencyPhone1(this).trim().isEmpty());
        quick.addView(call1,UiKit.matchWrap(this,10,6));
        Button call2=R03OrbitFocusUi.secondary(this,"تماس با "+NexaStore.emergencyLabel2(this));
        call2.setOnClickListener(v->dial(NexaStore.emergencyPhone2(this)));
        call2.setEnabled(!NexaStore.emergencyPhone2(this).trim().isEmpty());
        quick.addView(call2);
        root.addView(quick);

        R03FocusWindowInsets.protect(this,sc);
        setContentView(sc);
    }

    private EditText field(String hint) {
        return R03OrbitFocusUi.field(this,new EditText(this),hint);
    }

    private void dial(String number) {
        if(number==null||number.trim().isEmpty())return;
        startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:"+Uri.encode(number.trim()))));
    }
}
