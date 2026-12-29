"""Reviewed new persistence-result guards; no assertion of actual notification delivery."""
from pathlib import Path
p=Path(__file__).resolve().parents[1]/'app/src/main/java/com/example/silenttimer'
ui=(p/'AssetsActivity.java').read_text()
assert ui.count('if(!NexaStore.saveAssets(this,all))')==1
assert ui.count('if(!NexaStore.updateAsset(this,x))')==2
assert ui.count('if(!NexaStore.saveAssets(this,latest))')==1
for source,side in [('if(!NexaStore.saveAssets(this,all))','PriceMonitorReceiver.cancel(this)'),('if(!NexaStore.updateAsset(this,x))','PriceMonitorReceiver.schedule(this)'),('if(!NexaStore.saveAssets(this,latest))','NexaStore.addHistory(this,')]:
    starts=[i for i in range(len(ui)) if ui.startswith(source,i)]
    for i in starts:
        end=ui.index(side,i);assert '.show();return;}' in ui[i:end]
m=(p/'AssetMarketEngine.java').read_text()
assert m.count('PriceAlertNotifier.show(')==1
assert 'notifications.add(()->PriceAlertNotifier.show(' in m
assert m.count('if(changed&&NexaStore.saveAssets(c,data))for(Runnable notify:notifications)notify.run();')==1
assert 'boolean cooldown=now-x.alertLastNotifiedAt>=30*60_000L;' in m
print('PASS: rejected stale asset write cannot cancel/schedule alerts, fabricate quote history/success, or emit notification.')
