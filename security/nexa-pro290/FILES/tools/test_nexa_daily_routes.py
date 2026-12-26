"""Direct read-only agenda routing; exact existing shopping/todo operations."""
from pathlib import Path
from hashlib import sha256
p=Path(__file__).resolve().parents[1]
src=p/'app/src/main/java/com/example/silenttimer'
s=(src/'NexaListActivity.java').read_text()
today=(src/'TodayActivity.java').read_text()
timeline=(src/'TimelineActivity.java').read_text()
docs=(src/'DocsActivity.java').read_text()
assert 'EXTRA_FOCUS_TODO_ID="nexa.focus_todo_id"' in s
assert 'getIntent().removeExtra(EXTRA_FOCUS_TODO_ID);selectedTab=1' in s
assert 'if(matched!=1){focusedTodoId=null;pendingTodoScroll=false;}' in s
assert 'if(focusedTodoId.equals(x.id)&&x.done)' in s
assert 'actions.setVisibility(focused?View.VISIBLE:View.GONE)' in s
assert 'c.setSelected(focused)' in s and 'c.requestRectangleOnScreen' in s
assert 'putExtra(NexaListActivity.EXTRA_FOCUS_TODO_ID,item.todoId)' in today
assert 'putExtra(NexaListActivity.EXTRA_FOCUS_TODO_ID,x.id)' in timeline
assert 'putExtra("nexa.search.document_id",item.documentId)' in today
assert 'putExtra("nexa.search.document_id",x.id)' in timeline
assert 'matches==1?searchDocumentId:null' in docs and 'focusId.equals(x.id)' in docs
assert sha256(s[s.index('    private void addShoppingListDialog('):s.index('    private void render(){')].encode()).hexdigest()=='2a7f0aa8ce80d07838bbf69830f0a2496460b2e0673cf8ee06353e85a103f199'
assert sha256(s[s.index('        for(NexaStore.TodoItem x:todos){'):s.index('            final boolean focused=focusId!=null')].encode()).hexdigest()=='0f0ce72bd5d9eb660eaa4223a0f5b2fd010e45c69c485242952b569cb0eecdd7'
print('PASS: exact existing list edit/export/receipt/todo actions and read-only identity focus')
