"""Run an older NeoKey and the candidate in separate JVMs against the same on-disk fixture.

Build tests/run.sh independently in both checkouts first. This test does not simulate
Android's installer, SharedPreferences framework, or the Android SQLite wrapper.
"""
from pathlib import Path
import argparse
import hashlib
import os
import re
import xml.etree.ElementTree as ET
import subprocess
from tempfile import TemporaryDirectory

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('baseline', type=Path)
args = parser.parse_args()
current = Path(__file__).resolve().parents[2]
baseline = args.baseline.resolve()
harness = current / 'tests/com/hark/neokey/UpgradeDiskHarness.java'


def classpath(root):
    classes = root / 'build/test'
    if not (classes / 'com/hark/neokey/ClipRepoTest.class').is_file():
        raise SystemExit(f'Run tests/run.sh first: {root}')
    return os.pathsep.join(str(p) for p in [classes] + sorted((root / 'tools').glob('*.jar')))


def hashes(root):
    return {p.relative_to(root): hashlib.sha256(p.read_bytes()).hexdigest()
            for p in root.rglob('*') if p.is_file()}


def preferences_contract(repo):
    package = ET.parse(repo / 'AndroidManifest.xml').getroot().attrib['package']
    base = repo / 'src/com/hark/neokey'
    theme = (base / 'Theme.java').read_text(encoding='utf-8')
    prefs = re.search(r'\bString PREFS\s*=\s*"([^"]+)"', theme).group(1)
    service = (base / 'NeoKeyService.java').read_text(encoding='utf-8')
    # Static code check of persisted key names, read methods (types) and defaults.
    entries = {}
    for key in ('autocorrect', 'glide', 'ar_punct', 'quickcmd', 'quickcmds'):
        shapes = set(re.findall(r'\b(getBoolean|getString)\("' + key + r'",\s*(false|true|"")\)', service))
        if shapes:
            entries[key] = shapes
    return package, prefs, entries


old_package, old_store, before_keys = preferences_contract(baseline)
new_package, new_store, after_keys = preferences_contract(current)
if old_package != new_package or old_store != new_store or not before_keys:
    raise SystemExit('Package/settings-store identity drift')
for key, shapes in before_keys.items():
    if not shapes.issubset(after_keys.get(key, set())):
        raise SystemExit(f'Stored setting read contract drift: {key}')
print(f'Settings source contract: unchanged app ID, preference store and {len(before_keys)} sampled key/type/defaults', flush=True)


with TemporaryDirectory(prefix='neokey-upgrade-') as tmp:
    root = Path(tmp)
    bytecode, data = root / 'harness', root / 'data'
    bytecode.mkdir()
    before, after = classpath(baseline), classpath(current)
    subprocess.run(['javac', '-encoding', 'UTF-8', '-cp', before, '-d', str(bytecode), str(harness)], check=True)
    subprocess.run(['java', '-cp', str(bytecode) + os.pathsep + before,
                    'com.hark.neokey.UpgradeDiskHarness', 'seed', str(data)], cwd=baseline, check=True)
    seeded = hashes(data)
    subprocess.run(['java', '-cp', str(bytecode) + os.pathsep + after,
                    'com.hark.neokey.UpgradeDiskHarness', 'verify', str(data)], cwd=current, check=True)
    if hashes(data) != seeded:
        raise SystemExit('Candidate changed persisted fixture bytes when reopening read-only')
    print('Upgrade disk preservation: byte-identical SQLite and learned files after candidate reopen')
