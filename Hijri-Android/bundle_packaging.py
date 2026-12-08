"""Keep private R8 identifier mappings out of distributed AAB files; preserve ZIP metadata."""
from pathlib import Path
import zipfile

def prepare_bundle(source: Path,destination: Path):
    with zipfile.ZipFile(source) as src,zipfile.ZipFile(destination,'w') as dst:
        for info in src.infolist():
            if info.filename.startswith('BUNDLE-METADATA/com.android.tools.build.obfuscation/'):
                continue
            dst.writestr(info,src.read(info.filename))
