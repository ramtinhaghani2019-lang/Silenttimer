from pathlib import Path
src=Path(__file__).resolve().parents[1]/'app/src/main/java/com/example/silenttimer'
get=lambda n:(src/(n+'.java')).read_text()
names=('AssetsActivity','CaseActivity','MedicineActivity','FileCenterActivity')
helper=get('R03DocumentUi')
assert all('c instanceof '+n in helper for n in names)
assert helper.count('c instanceof ')==4 and 'setDark(' not in helper
assert 'R03DocumentUi.enabled(c)' in get('R03LifeUi')
for n in names:
 s=get(n)
 assert 'UiKit.applyWindow(this)' in s and 'UiKit.screenBackground(this)' in s
 assert 'new AlertDialog.Builder(this)' not in s and 'R03PlannerUi.plannerDialog(this)' in s
 assert 'new ArrayAdapter<>' not in s and 'new ArrayAdapter<String>' not in s
 assert 'setTextColor(UiKit.' not in s
for a in ('showAssetDetails(x)','sellForm(x)','editForm(x)','NexaStore.removeAsset(this,x.id)','PriceMonitorReceiver.schedule(this)','MarketDataHelper.refresh(this,','NexaStore.saveAssets(this,'):
 assert a in get('AssetsActivity'),a
assert 'R03LifeUi.tab(AssetsActivity.this,enterQuantity,pos==0)' in get('AssetsActivity')
assert 'R03LifeUi.adapter(AssetsActivity.this,' in get('AssetsActivity')
for a in ('NexaStore.addCase(', 'NexaStore.updateCase(', 'NexaStore.removeCase(', 'LinkedReminderHelper.upsert(', 'LinkedReminderHelper.remove('):
 assert a in get('CaseActivity'),a
assert 'MedicineScheduler.cancel' in get('MedicineActivity')
assert 'setPositiveButton("ادامه"' in get('FileCenterActivity') and 'setTitle("تأیید نهایی")' in get('FileCenterActivity')
assert 'AttachmentStore.isOwnedPath(this,r.localPath)' in get('FileCenterActivity')
assert 'if(c instanceof FileCenterActivity)' in get('NexaArchiveUi') # history untouched
assert 'times.get(i)-times.get(i-1)>48L*60*60*1000' in get('MarketHistoryView')
print('PASS: four scoped document pages, typed adapters, receipt/chart and action contracts')
