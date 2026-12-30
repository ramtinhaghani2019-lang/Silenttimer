"""Guard direct ledger registration without changing the existing accounting contract."""
from pathlib import Path
from hashlib import sha256
p=Path(__file__).resolve().parents[1]
src=p/'app/src/main/java/com/example/silenttimer'
s=(src/'LedgerActivity.java').read_text()
q=(src/'QuickAddActivity.java').read_text()
assert 'EXTRA_REGISTER_ENTRY="nexa.register_ledger_entry"' in s
assert 'else if(getIntent().getBooleanExtra(EXTRA_REGISTER_ENTRY,false))' in s
assert 'EXTRA_OPEN_PARTY_ID' in s and 'showParty(p); // Navigational read only' in s
assert 'else if("ledger".equals(quick)&&cls==LedgerActivity.class)intent.putExtra(LedgerActivity.EXTRA_REGISTER_ENTRY,true)' in q
assert 'register.setOnClickListener(v->registrationPartyDialog())' in s
block=s[s.index('    private void registerAgainst('):s.index('    private void editParty(NexaStore.LedgerParty old){')]
assert 'if(id.equals(party.id)){editEntry(party,null,()->{});return;}' in block
assert 'setNegativeButton("انصراف",null).create()' in block
assert 'chooser.dismiss();editParty(null,created->registerAgainst(created.id))' in block
assert 'NexaStore.upsertLedgerParty' not in block and 'NexaStore.addLedgerEntry' not in block
# One attached adapter, only changed rows notified; visible row identity, not mutable position.
assert block.count('parties.setAdapter(')==1
assert 'if(!sameRegistrationRows(matches,next))' in block
assert 'partyAdapter.setNotifyOnChange(false);partyAdapter.clear();partyAdapter.addAll(next)' in block
assert 'row.setTag(item==null?null:item.id)' in block and 'Object bound=view.getTag()' in block
assert 'String selectedId=(String)bound' in block and 'selectedId.equals(match.id)' in block
assert 'matches.get(position).id' not in block
assert 'Objects.equals(a.id,b.id)' in block and 'registrationPartyLabel(a).equals(registrationPartyLabel(b))' in block
party=s[s.index('    private void editParty(NexaStore.LedgerParty old,'):s.index('    private void deleteParty(')]
assert 'afterCreate==null?"ذخیره":"ساخت و ادامه"' in party
assert party.index('existing.name.equalsIgnoreCase(n)')<party.index('NexaStore.upsertLedgerParty(this,person)')
assert 'if(afterCreate!=null)afterCreate.accept(person)' in party
from verify_315_reviewed_source import baseline312
legacy=baseline312('LedgerActivity',s)
assert sha256(legacy[legacy.index('    private void editEntry('):].encode()).hexdigest()=='49168b8ff9ab69ce6c4cadcd896dd1d87823b50a58ad4a47d1d43e12a5d90f1e'
assert 'NexaStore.addLedgerEntry(this,x)' in s and 'LinkedReminderHelper.upsert(this,"ledger:"+x.id' in s
assert 'exportLedger(' in s and 'NexaPrimaryNav.render(this)' in s
print('PASS: explicit guided ledger registration; exact existing transaction and linked reminder write path')
