from pathlib import Path
from xml.etree import ElementTree as E
b=Path(__file__).resolve().parents[1]
a=b/'app/src/main'; j=a/'java/com/example/silenttimer'
read=lambda name:(j/(name+'.java')).read_text()
assert 'versionCode 269' in (b/'app/build.gradle').read_text()
assert 'ACTION_MARKET_UPDATED' not in read('MarketDataHelper') and 'registerReceiver(market' not in read('AssetsActivity')
assert 'MarketDataHelper.removeMarketListener(marketUiListener)' in read('AssetsActivity')
assert 'getNoBackupFilesDir' in read('RestoreJournal') and 'AES/GCM/NoPadding' in read('RestoreJournal') and 'getFD().sync()' in read('RestoreJournal') and 'Os.rename' in read('RestoreJournal') and 'Os.fsync' in read('RestoreJournal')
s=read('NexaStore'); assert s.index('RestoreJournal.prepare(c,old)')<s.index('replacePortablePrefs(stores.get(i),i,next.get(i))')<s.index('RestoreJournal.complete(c)')
assert 'RestoreJournal.recover(this)' in read('NexaApplication')
assert 'navigationBarDividerColor' not in (a/'res/values/styles.xml').read_text()
assert 'navigationBarDividerColor' in (a/'res/values-v27/styles.xml').read_text()
assert E.parse(a/'AndroidManifest.xml').find('uses-feature').get('{http://schemas.android.com/apk/res/android}required')=='false'
print('PASS: transaction ordering, durable encrypted journal, process-only market callbacks, API26 resources, optional telephony')
