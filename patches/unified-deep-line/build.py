#!/usr/bin/env python3
"""Build a hash-pinned, reproducible patch; no Minecraft/NeoForge recompilation needed."""
import argparse, hashlib, json, os, pathlib, shutil, subprocess, urllib.request, zipfile

ROOT = pathlib.Path(__file__).resolve().parent
BASE_SHA = 'cdc906d20402e6101fc8bb7051b1d100a19e107b868814d05a523a01815fc5b0'
TOOLS = {
    'asm': '03d99a74ad1ee5c71334ef67437f4ef4fe3488caa7c96d8645abc73c8e2017d4',
    'asm-tree': '42178f3775c9c63f9e5e1446747d29b4eca4d91bd6e75e5c43cfa372a47d38c6',
}
def sha(p): return hashlib.sha256(p.read_bytes()).hexdigest()
def run(*cmd): subprocess.run([str(v) for v in cmd], check=True)

def main():
    p = argparse.ArgumentParser()
    p.add_argument('baseline', type=pathlib.Path)
    p.add_argument('--out', type=pathlib.Path, required=True)
    p.add_argument('--work', type=pathlib.Path, default=pathlib.Path('/tmp/bodycraft-unified-build'))
    p.add_argument('--green-tablet', action='store_true')
    p.add_argument('--version', default='1.4.4')
    p.add_argument('--game-classpath', type=pathlib.Path, required=True, help='Mapped NeoForge 21.1.267 runtime classpath text file')
    a = p.parse_args()
    if sha(a.baseline) != BASE_SHA: raise SystemExit('Wrong baseline jar; refusing to patch')
    java_home = pathlib.Path(os.environ.get('JAVA_HOME', '/opt/homebrew/opt/openjdk'))
    java, javac = java_home/'bin/java', java_home/'bin/javac'
    cache, classes, stage = a.work/'tools', a.work/'classes', a.work/'stage'
    if stage.exists(): shutil.rmtree(stage)
    for d in (cache, classes, stage): d.mkdir(parents=True, exist_ok=True)
    for name, expected in TOOLS.items():
        path = cache/f'{name}.jar'
        if not path.exists(): urllib.request.urlretrieve(f'https://repo.maven.apache.org/maven2/org/ow2/asm/{name}/9.9/{name}-9.9.jar', path)
        if sha(path) != expected: raise SystemExit(f'Invalid build dependency: {name}')
    cp = os.pathsep.join(str(cache/f'{name}.jar') for name in TOOLS)
    run(javac, '--release', '21', '-cp', cp, '-d', classes, *sorted((ROOT/'src').rglob('*.java')))
    run(javac, '--release', '21', '-proc:none', '-cp', a.game_classpath.read_text().strip(), '-d', classes, *sorted((ROOT/'qol').rglob('*.java')))
    with zipfile.ZipFile(a.baseline) as z:
        for name in ('com/artem/dryline/DeepLine.class', 'com/artem/dryline/Match.class', 'com/artem/dryline/DeepOperation.class', 'com/artem/dryline/client/OperationsScreen.class'):
            path = stage/name
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(z.read(name))
        if a.green_tablet:
            for name in z.namelist():
                if name.startswith('com/artem/dryline/client/') and name.endswith('.class'):
                    file=pathlib.Path(name).name
                    if any(file==v+'.class' or file.startswith(v+'$') for v in ('ChangelogFeed', 'TabletScreen', 'TabletDevice', 'TabletHands', 'TabletHousing', 'LineScreen', 'MenuTheme', 'Logo', 'OperationsScreen', 'LineClient', 'DeepLineClient', 'DeepLineMap', 'ChangelogPanel', 'ChangelogNotes', 'MatchRecords', 'BodyMotion', 'WeaponMuzzle', 'RangeHelp', 'PlateHud', 'DressingClient', 'TeammateFrames', 'TabletNotices', 'TabletGlass', 'ButtonThemeMixin', 'ScreenThemeMixin', 'SplashThemeMixin', 'WorldLoadingThemeMixin', 'PauseScreenMixin', 'ConnectScreenMixin')):
                        dest=stage/name;dest.parent.mkdir(parents=True,exist_ok=True);dest.write_bytes(z.read(name))
    run(java, '-cp', str(classes)+os.pathsep+cp, 'Patch', stage, 'green' if a.green_tablet else 'original')
    changes = {str(f.relative_to(stage)): f.read_bytes() for f in stage.rglob('*.class')}
    for f in classes.rglob('*.class'):
        if not str(f.relative_to(classes)).startswith(('net/', 'com/')): continue
        if f.name=='GreenTheme.class' and not a.green_tablet: continue
        changes[str(f.relative_to(classes))] = f.read_bytes()
    with zipfile.ZipFile(a.baseline) as z:
        for name in z.namelist():
            if name.startswith('assets/dry_line/lang/') and name.endswith('.json'):
                d = json.loads(z.read(name))
                # Baseline ships en_us only. Do not fabricate partial localizations.
                if name.endswith('/en_us.json'):
                    d['dry_line.ui.operation_tab'] = 'Mission'
                    d['dry_line.ui.deep_line_rule'] = 'Six sector types. One co-op Deep Line.'
                    d['dry_line.ui.mode_deep_line_card'] = 'Procedural sectors: trenches, rooms, high-rise, bunker, metro and favela. Reach the boss finale.'
                    d['dry_line.ui.operation_random_sectors'] = 'Deep Line'
                    for base, title in ((110, 'Bunker'), (120, 'Metro'), (130, 'Favela')):
                        for offset in range(3): d[f'dry_line.deep_line.style.{base+offset}'] = title
                    changes[name] = (json.dumps(d, ensure_ascii=False, indent=2)+'\n').encode()
        meta = z.read('META-INF/neoforge.mods.toml').decode()
        changes['META-INF/neoforge.mods.toml'] = (meta.replace('version="1.4.1"', f'version="{a.version}"') + f'\n[[mods]]\nmodId="renaissance_qol"\nversion="{a.version}"\ndisplayName="Renaissance Quality of Life"\n').encode()
        if a.green_tablet:
            for name in ('assets/dry_line/shaders/core/tablet_surface.fsh','assets/dry_line/shaders/program/tablet.fsh'):
                changes[name]=z.read(name).replace(b'vec3(0.75, 0.45, 0.51)',b'vec3(0.45, 0.75, 0.54)')
        a.out.parent.mkdir(parents=True, exist_ok=True)
        with zipfile.ZipFile(a.out, 'w', zipfile.ZIP_DEFLATED, compresslevel=9) as out:
            for name in sorted(set(z.namelist()) | set(changes)):
                data = changes[name] if name in changes else z.read(name)
                info = zipfile.ZipInfo(name, (2026, 11, 29, 0, 0, 0))
                info.compress_type = zipfile.ZIP_DEFLATED
                out.writestr(info, data)
    receipt = {'baselineSha256': BASE_SHA, 'sha256': sha(a.out), 'changedEntries': sorted(changes), 'runtimeVerified': False}
    a.out.with_suffix('.json').write_text(json.dumps(receipt, indent=2)+'\n')
    print(json.dumps(receipt, indent=2))

if __name__ == '__main__': main()
