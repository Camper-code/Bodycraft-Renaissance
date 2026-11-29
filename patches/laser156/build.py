"""Pinned 1.5.5 -> 1.5.6: bore laser, unified markers, light, ADS, map and reload continuity."""
from pathlib import Path
import argparse,hashlib,json,subprocess,zipfile
p=argparse.ArgumentParser();p.add_argument('--base',required=True,type=Path);p.add_argument('--out',required=True,type=Path);a=p.parse_args();a.out.mkdir(parents=True,exist_ok=True)
src=Path(__file__).resolve().parent;java=Path('/tmp/bodycraft-runtime/java21/bin');sha=lambda b:hashlib.sha256(b).hexdigest();body=a.base/'bodycraft-neoforge-1.21.1-1.5.5.jar'
assert sha(body.read_bytes())=='074ed491519906d72de69491731537da2673abe4af973f09857582a785a84fc7'
cp=str(body)+':'+str(Path('/tmp/bodycraft-recoil154/built-final/tacz-neoforge-1.21.1-1.2.0-hotfix.jar'))+':'+Path('/tmp/bodycraft-runtime/compile-classpath.txt').read_text().strip()
subprocess.run([java/'javac','--release','21','-proc:none','-cp',cp,'-d',a.out/'classes',src/'LaserDots.java',src/'HitmarkerPolicy.java',src/'MapMarkers.java',src/'GunPivot.java',src/'WorldHits.java',src/'WorldHitMarkers.java',src/'QolTabletPage.java'],check=True)
name='com/artem/dryline/client/LaserDots.class'
changes={name:(a.out/'classes'/name).read_bytes(), 'com/artem/dryline/client/HitmarkerPolicy.class':(a.out/'classes/com/artem/dryline/client/HitmarkerPolicy.class').read_bytes()}
asm='/tmp/bodycraft-tools/asm.jar:/tmp/bodycraft-tools/asm-tree.jar'
subprocess.run([java/'javac','--release','21','-cp',asm,'-d',a.out/'tools',src/'PatchHandlingLight.java',src/'PatchWorldHits.java',src/'PatchTabletQol.java'],check=True)
changes['com/artem/dryline/client/GunPivot.class']=(a.out/'classes/com/artem/dryline/client/GunPivot.class').read_bytes()
changes['net/campstudio/renaissance/MapMarkers.class']=(a.out/'classes/net/campstudio/renaissance/MapMarkers.class').read_bytes()
with zipfile.ZipFile(body) as z:
 for name in ['com/artem/dryline/client/BodyMotion.class','com/artem/dryline/client/FieldLamps.class','com/artem/dryline/client/QolClient.class']:
  f=a.out/Path(name).name;f.write_bytes(z.read(name));subprocess.run([java/'java','-cp',str(a.out/'tools')+':'+asm,'PatchHandlingLight',f],check=True);changes[name]=f.read_bytes()
for path in (a.out/'classes').rglob('*.class'):
 n=str(path.relative_to(a.out/'classes'))
 if '/WorldHits' in n or '/WorldHitMarkers' in n or '/QolTabletPage' in n:changes[n]=path.read_bytes()
with zipfile.ZipFile(body) as z:
 for name in ['net/campstudio/renaissance/QolMod.class','com/artem/dryline/client/QolClient.class']:
  f=a.out/Path(name).name;f.write_bytes(changes.get(name,z.read(name)));subprocess.run([java/'java','-cp',str(a.out/'tools')+':'+asm,'PatchWorldHits',f],check=True);changes[name]=f.read_bytes()
with zipfile.ZipFile(body) as z:
 for name in ['com/artem/dryline/client/OperationsScreen.class','com/artem/dryline/client/QolClient.class']:
  f=a.out/Path(name).name;f.write_bytes(changes.get(name,z.read(name)));subprocess.run([java/'java','-cp',str(a.out/'tools')+':'+asm,'PatchTabletQol',f],check=True);changes[name]=f.read_bytes()
with zipfile.ZipFile(body) as z:
 meta=z.read('META-INF/neoforge.mods.toml');assert meta.count(b'version="1.5.5"')==2;changes['META-INF/neoforge.mods.toml']=meta.replace(b'version="1.5.5"',b'version="1.5.6"')
 target=a.out/'bodycraft-neoforge-1.21.1-1.5.6.jar'
 with zipfile.ZipFile(target,'w',zipfile.ZIP_DEFLATED,compresslevel=9) as dst:
  for n in sorted(set(z.namelist())|set(changes)):
   info=zipfile.ZipInfo(n,(2026,11,29,0,0,0));info.compress_type=zipfile.ZIP_DEFLATED;dst.writestr(info,changes[n] if n in changes else z.read(n))
 with zipfile.ZipFile(target) as out:
  changed=[n for n in out.namelist() if n not in z.namelist() or out.read(n)!=z.read(n)]
  assert set(changed)==set(changes)
  assert all(n.startswith(('net/campstudio/renaissance/WorldHits','com/artem/dryline/client/WorldHitMarkers','net/campstudio/renaissance/QolMod','com/artem/dryline/client/QolTabletPage')) or n.startswith('com/artem/dryline/client/LaserDots') or n=='META-INF/neoforge.mods.toml' or n in ['com/artem/dryline/client/HitmarkerPolicy.class','com/artem/dryline/client/BodyMotion.class','com/artem/dryline/client/FieldLamps.class','com/artem/dryline/client/QolClient.class','net/campstudio/renaissance/MapMarkers.class','com/artem/dryline/client/GunPivot.class','com/artem/dryline/client/OperationsScreen.class'] for n in changed)
 result={'sha256':sha(target.read_bytes()),'changedEntries':changed}
(a.out/'build.json').write_text(json.dumps(result,indent=2));print(json.dumps(result,indent=2))

tacz=Path('/tmp/bodycraft-recoil154/built-final/tacz-neoforge-1.21.1-1.2.0-hotfix.jar')
assert sha(tacz.read_bytes())=='2c89c38ca9628de6169606fb46da354a76193a339a27786b6627343890c9358a'
asm='/tmp/bodycraft-tools/asm.jar:/tmp/bodycraft-tools/asm-tree.jar'
subprocess.run([java/'javac','--release','21','-cp',asm,'-d',a.out/'tools',src/'PatchHitmarkers.java'],check=True)
name='com/tacz/guns/client/event/RenderCrosshairEvent.class';f=a.out/'RenderCrosshairEvent.class'
with zipfile.ZipFile(tacz) as z:f.write_bytes(z.read(name))
subprocess.run([java/'java','-cp',str(a.out/'tools')+':'+asm,'PatchHitmarkers',f],check=True)
bulletName='com/tacz/guns/entity/EntityKineticBullet.class';bulletFile=a.out/'EntityKineticBullet.class'
with zipfile.ZipFile(tacz) as z:bulletFile.write_bytes(z.read(bulletName))
subprocess.run([java/'java','-cp',str(a.out/'tools')+':'+asm,'PatchWorldHits',bulletFile],check=True)
taczChanges={name:f.read_bytes(),bulletName:bulletFile.read_bytes()}
with zipfile.ZipFile(tacz) as z,zipfile.ZipFile(a.out/tacz.name,'w',zipfile.ZIP_DEFLATED,compresslevel=9) as dst:
 for n in sorted(z.namelist()):
  info=zipfile.ZipInfo(n,(2026,11,29,0,0,0));info.compress_type=zipfile.ZIP_DEFLATED;dst.writestr(info,taczChanges.get(n,z.read(n)))
with zipfile.ZipFile(tacz) as z,zipfile.ZipFile(a.out/tacz.name) as dst:
 assert set(n for n in dst.namelist() if dst.read(n)!=z.read(n))==set(taczChanges)
result['taczSha256']=sha((a.out/tacz.name).read_bytes());result['taczChangedEntries']=list(taczChanges)
(a.out/'build.json').write_text(json.dumps(result,indent=2));print(json.dumps(result,indent=2))
