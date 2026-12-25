from pathlib import Path
base=Path(__file__).resolve().parents[1]
src=base/'app/src/main/java/com/example/silenttimer'
h=(src/'HistoryActivity.java').read_text()
assert 'FocusHistoryPolicy.kind(h.type,h.text)' in h
assert 'history_focus' in h and 'focusMode.setContentDescription' in h
assert 'HistoryScopePolicy.MONTH' in h and 'HorizontalScrollView filterScroll' in h
assert 'حداکثر ۳۰۰' in h and 'نه مدت تمرکز' in h
assert 'for(int i=0;i<last;i++)' in h and h.count('visibleLimit+=60')==2
assert h.count('NexaStore.clearHistory(this)')==1 and 'setPositiveButton("پاک کردن"' in h
assert 'NexaStore.addHistory' not in h
print('PASS: history local focus filter and grouped row bound, old deletion confirmation')
