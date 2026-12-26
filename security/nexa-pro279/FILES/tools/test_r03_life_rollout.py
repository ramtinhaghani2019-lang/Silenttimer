from pathlib import Path
src=Path(__file__).resolve().parents[1]/'app/src/main/java/com/example/silenttimer'
get=lambda n:(src/(n+'.java')).read_text()
names=('NexaListActivity','HomeCareActivity','VehicleActivity','GarageActivity','AnnualOccasionsActivity','OccasionEditActivity')
helper=get('R03LifeUi')
assert all('c instanceof '+n in helper for n in names)
assert helper.count('c instanceof ')==len(names)
docs=('AssetsActivity','CaseActivity','MedicineActivity','FileCenterActivity')
doc_helper=get('R03DocumentUi')
assert '||R03DocumentUi.enabled(c);' in helper
assert doc_helper.count('c instanceof ')==len(docs)
assert all('c instanceof '+n in doc_helper for n in docs)
assert len(set(names+docs))==10

assert 'setDark(' not in helper and 'getSharedPreferences' not in helper
for n in names:
 s=get(n)
 assert 'UiKit.applyWindow(this)' in s and 'UiKit.screenBackground(this)' in s
 assert 'new AlertDialog.Builder(this)' not in s
 assert 'new ArrayAdapter<>' not in s and 'new ArrayAdapter<String>' not in s
 assert 'R03PlannerUi.plannerDialog(this)' in s
 assert 'setTextColor(UiKit.' not in s
assert 'NexaStore.updateShoppingItem(this,x)' in get('NexaListActivity')
assert 'LinkedReminderHelper.upsert(this,"shopping:' in get('NexaListActivity')
assert 'R03LifeUi.tab(this,shoppingTabButton,tab==0)' in get('NexaListActivity')
assert 'R03LifeUi.adapter(NexaListActivity.this,' in get('NexaListActivity')
assert 'R03PlannerUi.plannerTone(c,tones[i])' in get('NexaGarageUi')
assert 'R03LifeUi.enabled(c)' in get('R03PlannerUi')
print('PASS: six scoped life pages, nested typed adapters, existing shopping action paths')
