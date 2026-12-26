"""User-authorized task-navigation revision, preserving the old identities and business methods."""
from pathlib import Path
import hashlib,re
j=Path(__file__).resolve().parents[1]/'app/src/main/java/com/example/silenttimer'
get=lambda x:(j/(x+'.java')).read_text()
sha=lambda x:hashlib.sha256(x.encode()).hexdigest()
nav=get('NexaPrimaryNav');catalog=get('NexaTaskCatalog');old=get('ModulesCatalog');quick=get('QuickAddActivity')
assert re.findall(r'([A-Z]+)\("[^"]+","[^"]+",(\w+Activity)\.class\)',nav)==[('HOME','MainActivity'),('TODAY','TodayActivity'),('ADD','QuickAddActivity'),('FINANCE','PersonalFinanceActivity'),('ALL','ModulesActivity')]
routes=set(re.findall(r'new Item\([^\n]*?,(\w+Activity)\.class\)',old))
assert len(routes)==23 and routes==set(re.findall(r'if\(c==(\w+Activity)\.class\)',catalog))
assert 'FeatureSearch.matches(entry.title' in catalog and 'entry.source.aliases' in catalog
assert 'NexaTaskCatalog.filter(query,group)' in get('ModulesActivity')
assert 'startActivity(new Intent(this,item.destination))' in get('ModulesActivity')
assert 'ModuleRecentPolicy.opened(' in get('ModulesActivity')
assert 'R03OrbitHomeUi.bottomNav(this)' in get('MainActivity')
assert 'NexaPrimaryNav.render(c,NexaPrimaryNav.Tab.HOME)' in get('R03OrbitHomeUi')
for n in ('AllowedCallsActivity','SmartSilentActivity','AssetsActivity','LedgerActivity','BatteryGuardActivity','TodayActivity','TimelineActivity','QuickAddActivity','ModulesActivity','PersonalFinanceActivity'):
 s=get(n)
 assert 'NexaPrimaryNav.render(this)' in s,n
 for marker in ('R03HomeUi.bottomNav(this','UiKit.referenceBottomNav(this','R03OrbitInternalUi.bottomNav(','R03EverydayUi.referenceBottomNav(this'):
  assert marker not in s,(n,marker)
assert 'new Intent(this,TimelineActivity.class)' in get('TodayActivity')
assert 'screen.addView(quickAdd,1,quickParams)' not in get('MainActivity')
ids=re.findall(r'new Item\("([^"]+)"',quick)
assert len(ids)==len(set(ids))==14 and set(ids)=={"voice","occasion","reminder","medicine","shopping","todo","bills","assets","case","docs","homecare","vehicle","personal_finance","ledger"}
assert 'intent.putExtra("quick_add",quick)' in quick and 'intent.putExtra("quick_add",true)' in quick
assert 'nexa_direct_medicine_form' in quick and 'cls==MedicineActivity.class' in quick
assert 'new Item("vehicle","vehicle","وسیله نقلیه جدید","ثبت خودرو؛ سرویس و سوخت از دفترچه خودرو",GarageActivity.class,"bool",3)' in quick
assert 'if(name!=null && !name.trim().isEmpty())medicineDialog(null,name.trim());' in get('MedicineActivity')
assert 'else if(getIntent().getBooleanExtra("nexa_direct_medicine_form",false))medicineDialog(null);' in get('MedicineActivity')
f=get('PersonalFinanceActivity');m=get('MedicineActivity')
assert sha(f[f.index('    private void applySearchTarget()'):f.index('    /** One explicit prerequisite')])=='2ce0d6b3158e11bfa493f765f92da12dd1d5d65cc51f7bb54400073f5e21a01d'
assert sha(f[f.index('        LinearLayout f=form();List<PersonalFinance.Named> accounts='):])=='ae2e27d7722747c65b8d1e3042a9adc70951b280a1f6c8a535e64dcb9fa9f07c'
assert sha(m[m.index('    private void medicineDialog(NexaStore.Medicine existing)'):])=='d1b439fd324d6409c401f5d326427c7957a116ca950d5ba134fd6ee44736be8b'
assert 'FLAG_SECURE' in f
assert f.index('button(root,"＋ ثبت درآمد یا هزینه"')<f.index('title(root,"تراکنش‌های ماه")')<f.index('title(ac,"حساب‌ها • گردش همین ماه")')
assert all(x not in nav for x in ('getSharedPreferences','AppPrefs.','NexaStore.','SecurityGate.','FLAG_ACTIVITY_CLEAR_TASK','finish()'))
print('PASS: 23 task destinations, 14 registration routes and 5 consistent tabs; exact finance and medication behavior preserved')
