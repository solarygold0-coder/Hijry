"""Build and sign the Google Play App Bundle with the existing project key."""
from pathlib import Path
import os,subprocess
root=Path(__file__).resolve().parent
java_home=os.environ.get('JAVA_HOME')
jarsigner=Path(java_home)/'bin'/('jarsigner.exe' if os.name=='nt' else 'jarsigner') if java_home else 'jarsigner'
def run(*args):subprocess.run([str(x) for x in args],cwd=root,check=True)
run(root/('gradlew.bat' if os.name=='nt' else 'gradlew'),'bundleRelease','testReleaseUnitTest','lintRelease')
out=root/'Hijri-5.88.aab'
from bundle_packaging import prepare_bundle
prepare_bundle(root/'app/build/outputs/bundle/release/app-release.aab',out)
run(jarsigner,'-keystore',root/'signing/hijri-release.jks','-storepass:file',root/'signing/password.txt',
    '-keypass:file',root/'signing/password.txt','-sigalg','SHA256withRSA','-digestalg','SHA-256',out,'hijri')
run(jarsigner,'-verify',out)
print(out)
