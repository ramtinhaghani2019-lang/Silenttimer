from pathlib import Path
src=Path(__file__).resolve().parents[1]/'app/src/main/java/com/example/silenttimer'
get=lambda n:(src/(n+'.java')).read_text()
assert 'c instanceof LedgerActivity||c instanceof BillsActivity' in get('R03FinanceUi')
assert 'return c instanceof PersonalFinanceActivity||c instanceof SearchActivity||c instanceof SecurityActivity||plannerEnabled(c)||R03FinanceUi.enabled(c)||R03LifeUi.enabled(c)||R03TimeUi.enabled(c)||R03EverydayUi.enabled(c)||R03PrivatePageUi.enabled(c);' in get('R03PlannerUi')
assert 'setDark(' not in get('R03FinanceUi')
ledger=get('LedgerActivity'); bills=get('BillsActivity')
assert 'NexaStore.ledgerBalance(this,p.id)' in ledger and 'LedgerPresentation.positiveAmount' in ledger
assert 'R03FinanceUi.kind(this,x.kind)' in ledger
assert 'R03PlannerUi.plannerDialog(this)' in ledger and 'R03PlannerUi.plannerDialog(this)' in bills
assert 'R03PlannerUi.plannerAdapter(this,android.R.layout.simple_spinner_dropdown_item' in bills
assert 'R03HomeUi.panel(this,false)' in ledger
assert 'R03HomeUi.primaryFill(this):R03HomeUi.subColor(this)' in bills
cat=get('ReminderEditActivity').split('private void refreshCategory(){',1)[1].split('private void',1)[0]
assert 'R03PlannerUi.plannerAdapter(ReminderEditActivity.this,' in cat
assert '@Override public View' not in cat and 'UiKit.palette(this)' not in cat
assert 'category.setAdapter(a)' in cat
print('PASS: Ledger/Bills scoped R03 and typed reminder adapter regression')
