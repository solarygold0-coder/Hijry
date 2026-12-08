from pathlib import Path
import os,subprocess
root=Path(__file__).resolve().parent
sdk=Path(os.environ.get('ANDROID_HOME') or os.environ.get('ANDROID_SDK_ROOT') or '')
bt=sdk/'build-tools/36.1.0'
if not bt.is_dir():raise SystemExit('Set ANDROID_HOME and install Android SDK 36 / Build Tools 36.1.0')
def run(*args):subprocess.run([str(x) for x in args],cwd=root,check=True)
run(root/('gradlew.bat' if os.name=='nt' else 'gradlew'),'assembleRelease','testReleaseUnitTest','lintRelease')
run(bt/('zipalign.exe' if os.name=='nt' else 'zipalign'),'-f','-P','16','4',root/'app/build/outputs/apk/release/app-release-unsigned.apk',root/'Hijri-aligned.apk')
run(bt/('apksigner.bat' if os.name=='nt' else 'apksigner'),'sign','--ks',root/'signing/hijri-release.jks','--ks-key-alias','hijri','--ks-pass','file:'+str(root/'signing/password.txt'),'--v1-signing-enabled','true','--out',root/'Hijri-5.88.apk',root/'Hijri-aligned.apk')
run(bt/('apksigner.bat' if os.name=='nt' else 'apksigner'),'verify','--verbose',root/'Hijri-5.88.apk')
(root/'Hijri-aligned.apk').unlink()
