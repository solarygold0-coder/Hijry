"""Build, test and sign the release APK with the existing project key.

The signed APK is refused unless its certificate matches the one users already have
installed, so an APK that cannot install as an update is never produced.
Signing material defaults to signing/ and can be overridden for CI with
HIJRI_KEYSTORE and HIJRI_KEYSTORE_PASSWORD_FILE.
"""
from pathlib import Path
import os,re,subprocess
root=Path(__file__).resolve().parent
# SHA-256 of the certificate that signs the published app (com.taqwim.ummalqura).
RELEASE_CERT_SHA256='f8c03bca35c39d3f25c4ca48b9e3590e831f4400af341fe603a567637f36a686'
sdk=Path(os.environ.get('ANDROID_HOME') or os.environ.get('ANDROID_SDK_ROOT') or '')
bt=sdk/'build-tools/36.1.0'
if not bt.is_dir():raise SystemExit('Set ANDROID_HOME and install Android SDK 36 / Build Tools 36.1.0')
keystore=Path(os.environ.get('HIJRI_KEYSTORE') or root/'signing/hijri-release.jks')
password=Path(os.environ.get('HIJRI_KEYSTORE_PASSWORD_FILE') or root/'signing/password.txt')
version=re.search(r'versionName\s*=\s*"([^"]+)"',(root/'app/build.gradle.kts').read_text(encoding='utf-8')).group(1)
out=root/f'Hijri-{version}.apk'
def tool(name):return bt/(name+('.bat' if os.name=='nt' and name=='apksigner' else '.exe' if os.name=='nt' else ''))
def run(*args,**kw):return subprocess.run([str(x) for x in args],cwd=root,check=True,**kw)
run(root/('gradlew.bat' if os.name=='nt' else 'gradlew'),'assembleRelease','testReleaseUnitTest','lintRelease')
run(tool('zipalign'),'-f','-P','16','4',root/'app/build/outputs/apk/release/app-release-unsigned.apk',root/'Hijri-aligned.apk')
run(tool('apksigner'),'sign','--ks',keystore,'--ks-key-alias','hijri','--ks-pass','file:'+str(password),'--v1-signing-enabled','true','--out',out,root/'Hijri-aligned.apk')
(root/'Hijri-aligned.apk').unlink()
report=run(tool('apksigner'),'verify','--verbose','--print-certs',out,capture_output=True,text=True).stdout
print(report)
digests=set(re.findall(r'certificate SHA-256 digest:\s*([0-9a-f]{64})',report))
if digests!={RELEASE_CERT_SHA256}:
    out.unlink()
    raise SystemExit(f'Wrong signing key: {sorted(digests)} does not match the published app. The APK was deleted.')
run(tool('zipalign'),'-c','-P','16','4',out)
print(out)
