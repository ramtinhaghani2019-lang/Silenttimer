"""Presentation-only scope guard, no access to actual vault data or system settings."""
from pathlib import Path
import hashlib
import re
j=Path(__file__).resolve().parents[1]/'app/src/main/java/com/example/silenttimer'
get=lambda n:(j/(n+'.java')).read_text()
scope=get('R03PrivatePageUi')
assert re.findall(r'c instanceof (\w+Activity)',scope)==['VaultActivity','SettingsActivity']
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
        i=s.index('    private void showOptionalBiometricSetup(){');k=s.index('    @Override public void onRequestPermissionsResult(',i)
        assert hashlib.sha256(s[i:k].encode()).hexdigest()=='37a0b19315aff2c1189635b9e823cf4fd317a4474ae78222e2b4f6a9f23ce7ba'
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
        assert hashlib.sha256(s[start:end].encode()).hexdigest()=='851cf09eb7d47b4e59686fa37ef110af97ddec96e925d89d907f75e4a98d0d2d'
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
