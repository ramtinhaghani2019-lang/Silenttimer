"""Presentation-only scope guard, no access to actual vault data or system settings."""
from pathlib import Path
from verify_310_reviewed_source import baseline309
import hashlib
import re
j=Path(__file__).resolve().parents[1]/'app/src/main/java/com/example/silenttimer'
get=lambda n:baseline309(n,(j/(n+'.java')).read_text())
scope=get('R03PrivatePageUi')
assert re.findall(r'c instanceof (\w+Activity)',scope)==['VaultActivity','SettingsActivity','AppearanceActivity']
assert 'R03PrivatePageUi.enabled(c)' in get('R03PlannerUi')
for forbidden in ['SecurityGate','VaultCrypto','NexaStore','AppPrefs','getSharedPreferences','setDark(','setOnClickListener','startActivity','setChecked(']:
    assert forbidden not in scope, forbidden

# Canonicalize ONLY the known presentation-only edits before checking the
# unchanged Build 279 baseline. All actual listeners, auth, session checks,
# settings paths, flags, labels, consent, data actions and inputs remain exact.
def normalize(name,s):
    # Build294 adds an expressly reviewed, data-only recovery entry. Check the
    # entire exact new method, then reverse only that method and two exact
    # labels so all pre-existing security/settings listeners remain guarded.
    if name=='SettingsActivity':
        # Reverse only the exact Stage308 appearance route/label/return cue additions.
        for changed,original in [["    private TextView settingsSearchSummary, settingsNoResults;\n    private int appearanceIndex=-1, appearanceDirectorySignature=-1;","    private TextView settingsSearchSummary, settingsNoResults;"],["        if(title.contains(\"ظاهر و چیدمان\"))return \"سبک، روشن و تیره، قالب و زمان‌بندی صفحه اصلی\";\n        if(title.contains(AlertInbox.TITLE))","        if(title.contains(AlertInbox.TITLE))"],["            if(i==appearanceIndex)continue;\n            boolean active=expand&&i==index;","            boolean active=expand&&i==index;"],["            if(i!=appearanceIndex)settingsArrows.get(i).setText(expandedSettings.get(i).getVisibility()==View.VISIBLE?\"⌃\":\"⌄\");","            settingsArrows.get(i).setText(expandedSettings.get(i).getVisibility()==View.VISIBLE?\"⌃\":\"⌄\");"],["    private void buildUi(){appearanceIndex=-1;appearanceDirectorySignature=R03Appearance.signature(this);expandedSettings.clear();","    private void buildUi(){expandedSettings.clear();"],["        // Appearance is one direct child page, without rebuilding other settings panels.\n        addCollapsibleSettingsSection(root,new LinearLayout(this),\"🎨 ظاهر و چیدمان\");\n        appearanceIndex=settingsRows.size()-1;\n        settingsArrows.get(appearanceIndex).setText(\"›\");\n        settingsRows.get(appearanceIndex).setContentDescription(\"باز کردن ظاهر و چیدمان\");\n        settingsRows.get(appearanceIndex).setOnClickListener(v->{\n            if(!isFinishing()&&(!NexaStore.pinConfigured(this)||SecurityGate.isUnlocked()))startActivity(new Intent(this,AppearanceActivity.class));\n        });\n        // Compact master settings: no decorative hero.","        // Compact master settings: no decorative hero."],["pendingVaultPassword=\"\";finish();return;}if(appearanceDirectorySignature>=0&&appearanceDirectorySignature!=R03Appearance.signature(this)){appearanceDirectorySignature=R03Appearance.signature(this);Toast.makeText(this,\"ظاهر جدید اعمال شد؛ برای تازه شدن رنگ این فهرست، تنظیمات را دوباره باز کنید.\",Toast.LENGTH_LONG).show();}refreshStatuses();if(setupInProgress","pendingVaultPassword=\"\";finish();return;}refreshStatuses();if(setupInProgress"]]:
            assert s.count(changed)==1
            s=s.replace(changed,original)
        assert hashlib.sha256(s.encode()).hexdigest()=='75f3f569ae04f889c935d1e4e4fc85ceab12f18869b5835c84ae353edb1226ff'
        i=s.index('    private void showOptionalBiometricSetup(){');k=s.index('    @Override public void onRequestPermissionsResult(',i)
        assert hashlib.sha256(s[i:k].encode()).hexdigest()=='7d56e33b94c378e2b8e9919d1ea77defd46176fdd27137957cc30c8169cd5de7'
        s=s[:i]+s[k:]
        assert s.count('\n    private TextView biometricSetupStatus;')==1
        s=s.replace('\n    private TextView biometricSetupStatus;','')
        assert s.count('\n        biometricSetupStatus=status("اثر انگشت (اختیاری)");checklist.addView(biometricSetupStatus,UiKit.matchWrap(this,0,6));\n        Button biometricSettings=UiKit.secondaryButton(this,"بررسی اثر انگشت در امنیت نکسا");biometricSettings.setOnClickListener(v->startActivity(new Intent(this,SecurityActivity.class)));checklist.addView(biometricSettings,UiKit.matchWrap(this,4,0));')==1
        s=s.replace('\n        biometricSetupStatus=status("اثر انگشت (اختیاری)");checklist.addView(biometricSetupStatus,UiKit.matchWrap(this,0,6));\n        Button biometricSettings=UiKit.secondaryButton(this,"بررسی اثر انگشت در امنیت نکسا");biometricSettings.setOnClickListener(v->startActivity(new Intent(this,SecurityActivity.class)));checklist.addView(biometricSettings,UiKit.matchWrap(this,4,0));','')
        assert s.count('if(biometricSetupStatus!=null)biometricSetupStatus.setText(BiometricSetupStatus.label(this));')==1
        s=s.replace('if(biometricSetupStatus!=null)biometricSetupStatus.setText(BiometricSetupStatus.label(this));','')
        assert s.count('showOptionalBiometricSetup();}')==1
        s=s.replace('showOptionalBiometricSetup();}','if(autoFirstRunSetup)handler.postDelayed(this::finish,700);}')
        assert s.count(' اثر انگشت هم یک گزینهٔ اختیاری در پایان راه\u200cاندازی است.')==1
        s=s.replace(' اثر انگشت هم یک گزینهٔ اختیاری در پایان راه\u200cاندازی است.','')
        start=s.index('    private void askCheckPassword(')
        end=s.index('    private void photoOptions()',start)
        assert hashlib.sha256(s[start:end].encode()).hexdigest()=='9dafe233221520c810e20f2366dd10e2f001c0be3d31cd191ec60e016d567730'
        s=s[:start]+'    private void askCheckPassword(int kind,Uri file,long token){\n        if(!"content".equals(file.getScheme())||!SecurityGate.matches(token))return;\n        int epoch=++transferEpoch;\n        EditText pass=backupPasswordField("گذرواژه فایل");\n        pass.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);\n        android.app.AlertDialog d=R03PlannerUi.plannerDialog(SettingsActivity.this)\n            .setTitle("بررسی "+BACKUP_TYPES[kind])\n            .setMessage("فایل رمزگذاری\u200cشده را بدون جایگزینی اطلاعات بررسی می\u200cکنیم. تا پایان در این صفحه بمان.")\n            .setView(pass).setNegativeButton("انصراف",null)\n            .setPositiveButton("بررسی",(dialog,which)->{\n                if(!transferActive(token,epoch)||!hubReady())return;\n                String password=pass.getText().toString();pass.setText("");\n                checkingBackup=true;\n                checkStatus(kind,"در حال بررسی فایل…",UiKit.GOLD);\n                new Thread(()->{\n                    String detail=null;\n                    try{\n                        if(kind==BackupHealth.PHOTOS){\n                            try(java.io.InputStream in=getContentResolver().openInputStream(file)){\n                                detail=BackupHealth.check(this,kind,null,in,password,token);\n                            }\n                        }else detail=BackupHealth.check(this,kind,readBackup(file),null,password,token);\n                    }catch(Exception ignored){}\n                    String checked=detail;\n                    runOnUiThread(()->{\n                        checkingBackup=false;\n                        if(isDestroyed()||isFinishing())return;\n                        if(!transferActive(token,epoch)){\n                            checkStatus(kind,"بررسی متوقف شد. فایل را دوباره انتخاب کن.",UiKit.GOLD);return;\n                        }\n                        String time=android.text.format.DateFormat.getTimeFormat(this).format(new java.util.Date());\n                        String result=checked==null?"تأیید نشد • نوع فایل، گذرواژه و کامل بودن فایل را بررسی کن.":"خواندن و بررسی موفق • "+checked;\n                        checkStatus(kind,time+"  ·  "+result,checked==null?UiKit.RED:UiKit.TEAL);\n                        Toast.makeText(this,BACKUP_TYPES[kind]+" • "+result,Toast.LENGTH_LONG).show();\n                    });\n                },"NexaBackupCheck").start();\n            }).create();\n        d.setOnDismissListener(x->{pass.setText("");if(transferDialog==x)transferDialog=null;});\n        showTransfer(d);\n    }\n'+s[end:]
        assert s.count('Button inspect=UiKit.primaryButton(this,kind==BackupHealth.GENERAL?"مقایسه با اطلاعات فعلی":"بررسی سلامت فایل");')==1 and s.count('inspect.setContentDescription(kind==BackupHealth.GENERAL?"مقایسه پشتیبان عمومی با اطلاعات فعلی":"بررسی سلامت فایل "+BACKUP_TYPES[i]);')==1
        s=s.replace('Button inspect=UiKit.primaryButton(this,kind==BackupHealth.GENERAL?"مقایسه با اطلاعات فعلی":"بررسی سلامت فایل");','Button inspect=UiKit.primaryButton(this,"بررسی سلامت فایل");').replace('inspect.setContentDescription(kind==BackupHealth.GENERAL?"مقایسه پشتیبان عمومی با اطلاعات فعلی":"بررسی سلامت فایل "+BACKUP_TYPES[i]);','inspect.setContentDescription("بررسی سلامت فایل "+BACKUP_TYPES[i]);')
    s=s.replace('R03PlannerUi.plannerDialog('+name+'.this)',
                'new '+('AlertDialog' if name=='VaultActivity' else 'android.app.AlertDialog')+'.Builder(this)')
    s=s.replace('R03HomeUi.text('+name+'.this)','UiKit.TEXT')
    s=s.replace('R03HomeUi.cardColor('+name+'.this)','UiKit.CARD_2')
    if name=='VaultActivity':
        s=s.replace('R03PrivatePageUi.vaultGroup(this,"vault_group_','UiKit.collapsible(this,"vault_group_')
        s=re.sub(r'UiKit.dp\(this,4[0248]\),UiKit.dp\(this,4[0248]\)', 'FIXED_VISUAL_TARGET',s)
    else:
        s=s.replace('R03PrivatePageUi.settingsRow(this,emoji,label,sectionHint(title))','UiKit.settingsDirectoryRow(this,emoji,label,sectionHint(title))')
        s=s.replace('R03PrivatePageUi.styledSwitch(this)','UiKit.styledSwitch(this)')
        s=s.replace('R03HomeUi.positive(SettingsActivity.this)','UiKit.TEAL')
        s=s.replace('.setBackground(R03PageUi.card(this))','.setBackground(UiKit.accentCard(this))')
        s=s.replace('R03PrivatePageUi.tone(SettingsActivity.this,warn?UiKit.GOLD:UiKit.TEAL)','warn?UiKit.GOLD:UiKit.TEAL')
        s=s.replace('R03PrivatePageUi.tone(SettingsActivity.this,color)','color')
    return hashlib.sha256(s.encode()).hexdigest()
expected={'VaultActivity':'202869f65569a52c793b28c2c45ec89ba1fa44c59e58b519beef3bcfdd1278c3','SettingsActivity':'6b2afd9e6e9442340b76aa19f232d2e93f0ea74960492ffa7092638423fc1f6e'}
for name,h in expected.items():assert normalize(name,get(name))==h,name
print('PASS: two scoped presentation-only pages, normalized exact original behavioral source')
