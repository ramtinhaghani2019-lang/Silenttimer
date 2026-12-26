"""Presentation-only scope guard, no access to actual vault data or system settings."""
from pathlib import Path
import hashlib
import re
j=Path(__file__).resolve().parents[1]/'app/src/main/java/com/example/silenttimer'
get=lambda n:(j/(n+'.java')).read_text()
scope=get('R03PrivatePageUi')
assert re.findall(r'c instanceof (\w+Activity)',scope)==['VaultActivity','SettingsActivity']
assert 'R03PrivatePageUi.enabled(c)' in get('R03PlannerUi')
for forbidden in ['SecurityGate','VaultCrypto','NexaStore','AppPrefs','getSharedPreferences','setDark(','setOnClickListener','startActivity','setChecked(']:
    assert forbidden not in scope, forbidden

# Canonicalize ONLY the known presentation-only edits before checking the
# unchanged Build 279 baseline. All actual listeners, auth, session checks,
# settings paths, flags, labels, consent, data actions and inputs remain exact.
def normalize(name,s):
    s=s.replace('R03PlannerUi.plannerDialog('+name+'.this)',
                'new '+('AlertDialog' if name=='VaultActivity' else 'android.app.AlertDialog')+'.Builder(this)')
    s=s.replace('R03HomeUi.text('+name+'.this)','UiKit.TEXT')
    s=s.replace('R03HomeUi.cardColor('+name+'.this)','UiKit.CARD_2')
    if name=='VaultActivity':
        s=s.replace('R03PrivatePageUi.vaultGroup(this,"vault_group_','UiKit.collapsible(this,"vault_group_')
        s=re.sub(r'UiKit.dp\(this,4[0248]\),UiKit.dp\(this,4[0248]\)', 'FIXED_VISUAL_TARGET',s)
    else:
        s=s.replace('R03PrivatePageUi.settingsRow(this,emoji,label,sectionHint(title))','UiKit.settingsDirectoryRow(this,emoji,label,sectionHint(title))')
        s=s.replace('R03PrivatePageUi.styledSwitch(this)','UiKit.styledSwitch(this)')
        s=s.replace('R03HomeUi.positive(SettingsActivity.this)','UiKit.TEAL')
        s=s.replace('.setBackground(R03PageUi.card(this))','.setBackground(UiKit.accentCard(this))')
        s=s.replace('R03PrivatePageUi.tone(SettingsActivity.this,warn?UiKit.GOLD:UiKit.TEAL)','warn?UiKit.GOLD:UiKit.TEAL')
        s=s.replace('R03PrivatePageUi.tone(SettingsActivity.this,color)','color')
    return hashlib.sha256(s.encode()).hexdigest()
expected={'VaultActivity':'202869f65569a52c793b28c2c45ec89ba1fa44c59e58b519beef3bcfdd1278c3','SettingsActivity':'6b2afd9e6e9442340b76aa19f232d2e93f0ea74960492ffa7092638423fc1f6e'}
for name,h in expected.items():assert normalize(name,get(name))==h,name
print('PASS: two scoped presentation-only pages, normalized exact original behavioral source')
