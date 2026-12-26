"""Bill direct focus and stale confirmation; exact original edit/record contract."""
from pathlib import Path
from hashlib import sha256
p=Path(__file__).resolve().parents[1]
src=p/'app/src/main/java/com/example/silenttimer'
s=(src/'BillsActivity.java').read_text()
today=(src/'TodayActivity.java').read_text()
timeline=(src/'TimelineActivity.java').read_text()
assert 'EXTRA_FOCUS_BILL_ID="nexa.focus_bill_id"' in s
assert 'list.post(()->openPendingBillActions(focus))' in s
assert 'if(x!=null&&!x.paid){showBillActions(x);return;}' in s
assert 'item.billId!=null&&!item.done' in today
assert 'putExtra(BillsActivity.EXTRA_FOCUS_BILL_ID,item.billId)' in today
assert 'putExtra(BillsActivity.EXTRA_FOCUS_BILL_ID,x.id)' in timeline
assert 'if(!samePendingPayment(bill,snapshot)){paymentChanged();return;}' in s
confirm=s[s.index('    private void confirmPayment('):s.index('    private void showBillActions(')]
assert 'NexaStore.BillItem current=currentBill(snapshot.id)' in confirm
assert 'if(!samePendingPayment(snapshot,current)){paymentChanged();return;}' in confirm
assert confirm.index('if(!samePendingPayment(snapshot,current))')<confirm.index('markPaid(current)')
assert 'if(x.paid){' in s and 'if(key.equals(reminder.sourceKey))' in s and 'LinkedReminderHelper.remove(this,key);break;' in s
assert 'HorizontalScrollView' not in s and 'billFilterColumns' in s and 'button.setSelected(active)' in s
assert 'BillListPolicy.compare(' in s and 'BillListPolicy.matches(' in s and 'BillListPolicy.summarize(' in s
assert sha256(s[s.index('    private void editDialog('):s.index('    private void schedule(')].encode()).hexdigest()=='7a13234cbd0ed0d176737e2d0b628c68c6fa08ab4f333173c9565e55a80575a4'
assert sha256(s[s.index('    private void markPaid('):s.index('    private void pickSeller(')].encode()).hexdigest()=='840b881268f59440b9b9c19c2f328317fa5b297599a82fbae15eb044c78eb3a6'
print('PASS: exact existing bill edit and mark-paid behavior; guarded stale confirmation, paid reminder cleanup and direct actions')
