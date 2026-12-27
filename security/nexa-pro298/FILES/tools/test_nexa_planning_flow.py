"""Source-level guard for the native Today/Timeline workflow patch."""
from pathlib import Path
from hashlib import sha256
p=Path(__file__).resolve().parents[1]
src=p/'app/src/main/java/com/example/silenttimer'
today=(src/'TodayActivity.java').read_text()
tim=(src/'TimelineActivity.java').read_text()
assert 'current!=null&&current.active&&!current.done&&current.sourceKey.isEmpty()' in today
assert 'putExtra("edit_id",current.id)' in today
assert 'return new Intent(this,item.page)' in today
assert 'startActivity(itemIntent(upcoming))' in today and 'startActivity(itemIntent(i))' in today
assert 'if(!r.sourceKey.isEmpty())continue' in today
assert 'AgendaDuePolicy.includeReminder(r.active,r.done)' in tim
assert 'e.completed=r.done' in tim and 'return !e.completed&&' in tim
assert '(!e.completed&&e.time>now?future:past).add(e)' in tim
assert 'e.completed?"انجام‌شده"' in tim
assert 'summaryStats.removeAllViews()' in tim and 'refreshSummary(now)' in tim
resume=tim[tim.index('    @Override protected void onResume()'):];resume=resume[:resume.index('\n    }')+6]
assert sha256(resume.encode()).hexdigest()=='343a51237eb53161eaff33857b208170fcc179177e3e4f635f97f37339ae6cd9'
assert 'HorizontalScrollView' not in tim and 'renderChoiceRows' in tim and 'filterColumns' in tim
assert 'CATEGORY_KEYS={"all","reminder","medicine","bill","case","todo","doc","home","vehicle","history"}' in tim
assert 'WINDOW_KEYS={"all","today","7d","overdue"}' in tim
assert 'if("overdue".equals(window))return isActionable(e)&&e.time>0&&e.time<now;' in tim
assert 'NexaPrimaryNav.render(this)' in today and 'NexaPrimaryNav.render(this)' in tim
assert 'ReminderScheduler.' not in today and 'ReminderScheduler.' not in tim
assert 'NexaStore.saveReminders' not in today and 'NexaStore.saveReminders' not in tim
assert sha256(today[today.index('    @Override protected void onCreate(Bundle state)'):today.index('    private void add(List<Item>')].encode()).hexdigest()=='183e1f6d436971ee6fc69525f85aacf90a80d1b16e02823fdb799895bb08701a'
assert sha256(tim[tim.index('    private static final class HistoryRow'):tim.index('    private void addEvent(')].encode()).hexdigest()=='f39416f8b29433197b639b47e1aed7b7bb9aba59597672896b459db5c9ad3419'
print('PASS: exact existing agenda state and history rendering; refreshed summary, completed status, accessible filters and guarded direct editor')
