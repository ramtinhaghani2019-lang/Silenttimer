"""Visual-only login guard: exact authentication and account-save boundaries."""
from pathlib import Path
import hashlib
r=Path(__file__).resolve().parents[1]/'app/src/main/java/com/example/silenttimer'
u=(r/'UnlockActivity.java').read_text();a=(r/'AccountSetupActivity.java').read_text();h=(r/'R03OrbitLoginUi.java').read_text()
i=u.index('    private boolean live()')
assert hashlib.sha256(u[i:].encode()).hexdigest()=='a80815f83a70b17a1262f4edcede34e5990585d9b5406c0855b23d200967813f'
i=a.index('save.setOnClickListener');j=a.index('});card.addView(save);',i)+3
assert hashlib.sha256(a[i:j].encode()).hexdigest()=='450a50e7ab0661fafe15f4e652f60e49fa9ec0f7ca90c19e55f30d1d0f94f86f'
for token in ['FLAG_SECURE','SecurityGate.beginAuthentication()','this::biometric,220','pin.setSaveEnabled(false)','InputType.TYPE_NUMBER_VARIATION_PASSWORD','NexaStore.verifyPin(this,pin.getText().toString())','v->forgotPin()','v->recoveryCode()','v->deviceCredential()','R03Appearance.isOrbit(this)']:
    assert token in u, token
assert 'SOFT_INPUT_ADJUST_RESIZE' in h
for token in ['getSharedPreferences','R03Appearance.choose','setDark(','setOnClickListener','NexaStore','SecurityGate','AuthAttemptLimiter']:
    assert token not in h,token
print('PASS: exact auth and account callbacks, secure PIN and read-only appearance.')
