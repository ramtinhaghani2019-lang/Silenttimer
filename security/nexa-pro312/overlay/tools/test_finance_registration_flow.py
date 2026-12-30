"""Verify the explicit prerequisite flow and exact preserved transaction/auth paths."""
from pathlib import Path
p=Path(__file__).resolve().parents[1]
from verify_312_reviewed_source import baseline311
s=baseline311('PersonalFinanceActivity',(p/'app/src/main/java/com/example/silenttimer/PersonalFinanceActivity.java').read_text())
setup=s[s.index('    private void registrationSetup()'):s.index('    private void transaction(')]
assert 'setNegativeButton("انصراف",null).setPositiveButton("ساخت و ادامه",null)' in setup
assert setup.count('PersonalFinanceStore.update(')==1
assert setup.index('PersonalFinance.name(a.getText()')<setup.index('PersonalFinance.name(c.getText()')<setup.index('PersonalFinanceStore.update(')
assert setup.index('if(!exportAuthorized(token))')<setup.index('PersonalFinanceStore.update(')
assert 'b.accounts.isEmpty()!=needAccount||b.categories.isEmpty()!=needCategory' in setup
assert 'if(needAccount)b.addName(true' in setup and 'if(needCategory)b.addName(false' in setup
assert 'd.dismiss();render();' in setup and 'if(book!=null)transaction(null);' in setup
assert 'FinanceReminderController' not in setup and '.put(' not in setup
assert 'if(old==null)registrationSetup();' in s
assert 'FLAG_SECURE' in s
test=(p/'app/src/androidTest/java/com/example/silenttimer/FinanceRegistrationFlowTest.java').read_text()
assert test.count('@Test public void')==4
print('PASS: guided first registration, one explicit atomic definition save, exact existing transaction path')
