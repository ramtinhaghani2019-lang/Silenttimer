"""Offline signing for Nexa Pilot. Requires JDK 17+, Android SDK build tools and Python 3.9+."""
import argparse, getpass, hashlib, os, re, shutil, subprocess, tempfile
from pathlib import Path

PACKAGE = 'com.example.silenttimer.pilot'
ALIAS = 'nexa-pilot'

def require(condition, message):
    if not condition:
        raise SystemExit(message)

def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()

def run(*args, env=None, binary=False):
    out = subprocess.run([str(x) for x in args], stdout=subprocess.PIPE, check=True, env=env).stdout
    return out if binary else out.decode('utf-8', 'replace')

def android(name):
    sdk = os.getenv('ANDROID_HOME') or os.getenv('ANDROID_SDK_ROOT')
    if sdk:
        folders = [p for p in (Path(sdk)/'build-tools').glob('*') if re.fullmatch(r'\d+\.\d+\.\d+', p.name)]
        for folder in sorted(folders, key=lambda p: tuple(map(int,p.name.split('.'))), reverse=True):
            path = shutil.which(name,path=str(folder))
            if path:
                return path
    path=shutil.which(name)
    require(path, 'Android SDK tool missing: '+name)
    return path

def identity(apk):
    text=run(android('aapt'),'dump','badging',apk)
    m=re.search(r"^package: name='([^']+)' versionCode='(\d+)'",text)
    require(m and m[1]==PACKAGE and 'application-debuggable' not in text,'Wrong package or debuggable APK')
    return int(m[2])

def verify(apk,pin):
    version=identity(apk)
    text=run(android('apksigner'),'verify','--verbose','--print-certs',apk)
    certs=re.findall(r'(?im)^(?:Signer #\d+|V\d+(?:\.\d+)? Signer:) certificate SHA-256 digest: ([a-f0-9]{64})\s*$',text)
    require({v.lower() for v in certs}=={pin}, 'Pilot certificate mismatch')
    return version

def main():
    p=argparse.ArgumentParser()
    p.add_argument('command',choices=['init','sign'])
    p.add_argument('--home',type=Path,default=Path.home()/'.nexa-pilot')
    p.add_argument('--apk',type=Path)
    p.add_argument('--previous',type=Path)
    p.add_argument('--first',action='store_true')
    p.add_argument('--sha256')
    p.add_argument('--out',type=Path)
    args=p.parse_args()
    folder=args.home.resolve()
    key=folder/'pilot.p12'
    cert=folder/'pilot.sha256'
    initialize=args.command=='init'
    if initialize:
        require(not folder.exists(),'Refusing to overwrite an existing key directory')
    else:
        require(key.is_file() and cert.is_file(),'Missing Pilot key or certificate pin. Restore the original key directory.')
        require(args.apk and args.out and args.sha256,'Need --apk --sha256 --out')
        require(not args.out.exists() and args.out.suffix=='.apk','Choose a new .apk path')
        require(sha(args.apk)==args.sha256.lower(),'Input file digest mismatch')
        version=identity(args.apk)
        require(bool(args.previous)!=args.first,'Choose --first once, then provide --previous')
        pin=cert.read_text().strip()
        if args.previous:
            require(version>verify(args.previous,pin),'Version must increase')
    password=os.getenv('NEXA_PILOT_PASSWORD') or getpass.getpass('Pilot keystore password: ')
    require(len(password)>=14,'Use at least 14 characters')
    env=dict(os.environ,NEXA_PILOT_PASSWORD=password)
    if initialize:
        if not os.getenv('NEXA_PILOT_PASSWORD'):
            require(password==getpass.getpass('Repeat password: '),'Password mismatch')
        folder.mkdir(mode=0o700)
        run('keytool','-genkeypair','-keystore',key,'-storetype','PKCS12','-alias',ALIAS,
            '-storepass:env','NEXA_PILOT_PASSWORD','-keypass:env','NEXA_PILOT_PASSWORD',
            '-keyalg','RSA','-keysize','3072','-validity','10000','-dname','CN=Nexa Pilot Test Only',env=env)
        key.chmod(0o600)
    der=run('keytool','-exportcert','-keystore',key,'-alias',ALIAS,'-storepass:env','NEXA_PILOT_PASSWORD',env=env,binary=True)
    fingerprint=hashlib.sha256(der).hexdigest()
    if initialize:
        cert.write_text(fingerprint+'\n')
        print('Pilot certificate SHA-256',fingerprint)
        return
    require(fingerprint==pin,'Wrong key for this Pilot installation')
    with tempfile.TemporaryDirectory(dir=args.out.resolve().parent) as temp:
        temp=Path(temp)
        original=temp/'unsigned.apk'
        shutil.copyfile(args.apk,original)
        require(sha(original)==args.sha256.lower() and identity(original)==version,'Input changed')
        signed=temp/'pilot.apk'
        run(android('apksigner'),'sign','--ks',key,'--ks-key-alias',ALIAS,'--ks-pass','env:NEXA_PILOT_PASSWORD',
            '--key-pass','env:NEXA_PILOT_PASSWORD','--out',signed,original,env=env)
        require(verify(signed,pin)==version,'Signed version mismatch')
        with args.out.open('xb') as dest, signed.open('rb') as src:
            shutil.copyfileobj(src,dest)
        print(PACKAGE,version,'cert',pin,'APK SHA-256',sha(args.out))

if __name__=='__main__':
    main()
