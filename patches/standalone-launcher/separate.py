#!/usr/bin/env python3
"""M1 migration: separate Renaissance, preserve live saves, restore upstream coexistence.
Run on owner's M1 only after game closes; backups are kept and hashes are checked.
"""
from pathlib import Path
import hashlib,json,plistlib,shutil,subprocess,uuid,datetime,os,signal,time
home=Path.home();support=home/'Library/Application Support';root=support/'minecraft'
old=support/'BODYCRAFT';orig=root/'instances/BodyCraft-NeoForge';ren=root/'instances/Renaissance-1.21.1'
app=Path('/Applications/BODYCRAFT Launcher.app');newapp=Path('/Applications/Bodycraft Renaissance.app')
backup=old/'backups'/('pre-separate-'+datetime.datetime.now().strftime('%Y%m%d-%H%M%S'))
def sha(p):return hashlib.sha256(p.read_bytes()).hexdigest()
def saves(p):return {str(f.relative_to(p)):sha(f) for f in (p/'saves').rglob('*') if f.is_file()}
# Native install has its own running-game guard too. Do not terminate owner's game.
process=subprocess.check_output(['ps','-axo','command='],text=True)
if any('java' in s and ('BootstrapLauncher' in s or 'net.minecraft.client.main.Main' in s) for s in process.splitlines()):raise SystemExit('Save and close Minecraft first')
if ren.exists() or newapp.exists():raise SystemExit('Standalone target exists; inspect instead of overwriting')
# Stop only the old launcher before its paths/feed are migrated. A stale GUI
# retains the Renaissance feed in RAM and could otherwise update the original.
for line in subprocess.check_output(['ps','-axo','pid=,command='],text=True).splitlines():
    pid,_,command=line.strip().partition(' ')
    if command.strip()==str(app/'Contents/MacOS/BodyCraftLauncher'):os.kill(int(pid),signal.SIGTERM)
time.sleep(1)
assert sha(app/'Contents/MacOS/BodyCraftLauncher')=='25f80c50965b7400f26c8aabd8329850eb13fcfe8c9c78103234805bc9b3bccf'
backup.mkdir(parents=True);before=saves(orig)
shutil.copytree(orig,backup/'current-instance');shutil.copytree(app,backup/'current-launcher.app');shutil.copytree(old/'app',backup/'launcher-data')
shutil.copy2(root/'launcher_profiles.json',backup/'launcher_profiles.json')
(backup/'saves-before.json').write_text(json.dumps(before,indent=2))
shutil.copytree(orig,ren);shutil.copytree(app,newapp)
binary=newapp/'Contents/MacOS/BodyCraftLauncher';data=binary.read_bytes()
assert data.count(b'BodyCraft-NeoForge')==2
# Same-length Go string-pool replacements: never relocate or truncate embedded assets.
updated=data.replace(b'BodyCraft-NeoForge',b'Renaissance-1.21.1').replace(b'BODYCRAFT',b'RenaCraft')
# Wails has a second app identity besides Info.plist. Isolate its single-instance IPC.
assert len(b'com.bodycraft.launcher')==len(b'com.campstudio.renaiss')
assert updated.count(b'com.bodycraft.launcher')>=2
updated=updated.replace(b'com.bodycraft.launcher',b'com.campstudio.renaiss')
assert len(updated)==len(data);assert updated.count(b'\x89PNG\r\n\x1a\n')==data.count(b'\x89PNG\r\n\x1a\n')
binary.write_bytes(updated)
p=newapp/'Contents/Info.plist';info=plistlib.loads(p.read_bytes());info.update(CFBundleName='Bodycraft Renaissance',CFBundleDisplayName='Bodycraft Renaissance',CFBundleIdentifier='com.campstudio.renaiss');p.write_bytes(plistlib.dumps(info))
shutil.copy2('/tmp/renaissance-AppIcon.icns',newapp/'Contents/Resources/AppIcon.icns')
subprocess.run(['codesign','--force','--deep','--identifier','com.campstudio.renaiss','--sign','-',str(newapp)],check=True);subprocess.run(['codesign','--verify','--deep','--strict',str(newapp)],check=True)
newdata=support/'RenaCraft/app';newdata.mkdir(parents=True,exist_ok=True)
settings=json.loads((old/'app/settings.json').read_text());settings['updateFeed']='https://github.com/Camper-code/Bodycraft-Renaissance/releases/latest/download/bodycraft-update.json?renaissance=1.4.4';(newdata/'settings.json').write_text(json.dumps(settings,indent=2))
marker=json.loads((ren/'dry-line-install.json').read_text());oldid=marker['profile'];newid=uuid.uuid4().hex;marker['profile']=newid;(ren/'dry-line-install.json').write_text(json.dumps(marker,indent=2))
p=root/'launcher_profiles.json';profiles=json.loads(p.read_text());profile=dict(profiles['profiles'][oldid]);profile.update(name='Bodycraft Renaissance',gameDir=str(ren));profiles['profiles'][newid]=profile;profiles['profiles'][oldid]['name']='BODYCRAFT — 1.4.1';p.write_text(json.dumps(profiles,indent=2))
# Restore only original launcher/game metadata and mod. Keep all current saves/configs.
base=old/'backups/pre-renaissance2-20261129/instance'
for f in (orig/'mods').glob('bodycraft-*.jar'):shutil.move(f,backup/f.name)
for f in (base/'mods').glob('bodycraft-*.jar'):shutil.copy2(f,orig/'mods'/f.name)
for name in ['mods-lock.json','dry-line-install.json']:shutil.copy2(base/name,orig/name)
originalapp=old/'backups/green-tablet-r3-20261129/BODYCRAFT Launcher.app'
assert sha(originalapp/'Contents/MacOS/BodyCraftLauncher')=='57264ceb87b7446bfcfc1a038a9a61b1fdbbbba40b966f0ee7aabc9210ecc409'
# App was backed up above; replace it with the exact upstream binary/resources.
subprocess.run(['ditto',str(originalapp),str(app)],check=True)
for name in ['settings.json','changelogs.json']:shutil.copy2(old/'app/backup-20261129-renaissance-feed'/name,old/'app'/name)
assert saves(orig)==before and saves(ren)==before
receipt={'backup':str(backup),'originalInstance':str(orig),'renaissanceInstance':str(ren),'originalProfile':oldid,'renaissanceProfile':newid,'savesPreserved':len(before),'standaloneBinarySha256':sha(binary),'upstreamBinarySha256':sha(app/'Contents/MacOS/BodyCraftLauncher')}
(backup/'separation.json').write_text(json.dumps(receipt,indent=2));print(json.dumps(receipt,indent=2))
