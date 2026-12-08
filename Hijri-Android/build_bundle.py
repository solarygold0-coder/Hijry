"""Build and sign the Google Play App Bundle with the existing project key."""
from pathlib import Path
import os,re,subprocess
root=Path(__file__).resolve().parent
java_home=os.environ.get('JAVA_HOME')
jarsigner=Path(java_home)/'bin'/('jarsigner.exe' if os.name=='nt' else 'jarsigner') if java_home else 'jarsigner'
def run(*args):subprocess.run([str(x) for x in args],cwd=root,check=True)
run(root/('gradlew.bat' if os.name=='nt' else 'gradlew'),'bundleRelease','testReleaseUnitTest','lintRelease')
version=re.search(r'versionName\s*=\s*"([^"]+)"',(root/'app/build.gradle.kts').read_text(encoding='utf-8')).group(1)
out=root/f'Hijri-{version}.aab'
keystore=Path(os.environ.get('HIJRI_KEYSTORE') or root/'signing/hijri-release.jks')
password=Path(os.environ.get('HIJRI_KEYSTORE_PASSWORD_FILE') or root/'signing/password.txt')
from bundle_packaging import prepare_bundle
prepare_bundle(root/'app/build/outputs/bundle/release/app-release.aab',out)
run(jarsigner,'-keystore',keystore,'-storepass:file',password,
    '-keypass:file',password,'-sigalg','SHA256withRSA','-digestalg','SHA-256',out,'hijri')
run(jarsigner,'-verify',out)
print(out)
