"""Narrow, pinned 1.5.3→1.5.4 recoil update. Keep all optics bytes unchanged."""
from pathlib import Path
import argparse,hashlib,subprocess,zipfile,json
p=argparse.ArgumentParser();p.add_argument('--base',type=Path,required=True);p.add_argument('--out',type=Path,required=True);a=p.parse_args();a.out.mkdir(parents=True,exist_ok=True)
src=Path(__file__).resolve().parent;java=Path('/tmp/bodycraft-runtime/java21/bin');asm='/tmp/bodycraft-tools/asm.jar:/tmp/bodycraft-tools/asm-tree.jar'
body=a.base/'bodycraft-neoforge-1.21.1-1.5.3.jar';tacz=a.base/'tacz-neoforge-1.21.1-1.2.0-hotfix.jar'
sha=lambda b:hashlib.sha256(b).hexdigest()
assert sha(body.read_bytes())=='5fb7da59ad71b2764947e13d7a2e1dcdd345c74b8da32bde13ec288de6166cec'
assert sha(tacz.read_bytes())=='087d61a1c941f0e053ae38f55c2009237b98a49f38cfcadc6247bf3352416e89'
subprocess.run([java/'javac','--release','21','-cp',asm,'-d',str(a.out/'tools'),str(src/'PatchRecoil.java')],check=True)
def write(base,out,changes):
 with zipfile.ZipFile(base) as z,zipfile.ZipFile(out,'w',zipfile.ZIP_DEFLATED,compresslevel=9) as dst:
  for n in sorted(set(z.namelist())|set(changes)):
   info=zipfile.ZipInfo(n,(2026,11,29,0,0,0));info.compress_type=zipfile.ZIP_DEFLATED;dst.writestr(info,changes[n] if n in changes else z.read(n))
 with zipfile.ZipFile(base) as z,zipfile.ZipFile(out) as z2:
  changed=[n for n in z2.namelist() if n not in z.namelist() or z.read(n)!=z2.read(n)];assert set(changed)==set(changes),(changed,changes.keys())
 return {'sha256':sha(out.read_bytes()),'changedEntries':changed}
cp=str(body)+':'+str(tacz)+':'+Path('/tmp/bodycraft-runtime/compile-classpath.txt').read_text().strip()
subprocess.run([java/'javac','--release','21','-proc:none','-cp',cp,'-d',str(a.out/'classes'),str(src/'ShotCameraKick.java')],check=True)
bodyChanges={'com/artem/dryline/client/ShotCameraKick.class':(a.out/'classes/com/artem/dryline/client/ShotCameraKick.class').read_bytes()}
with zipfile.ZipFile(body) as z:
 for name in ['com/artem/dryline/BarrelAim.class','com/artem/dryline/client/QolClient.class']:
  f=a.out/Path(name).name;f.write_bytes(z.read(name));subprocess.run([java/'java','-cp',str(a.out/'tools')+':'+asm,'PatchRecoil',str(f)],check=True);bodyChanges[name]=f.read_bytes()
 meta=z.read('META-INF/neoforge.mods.toml');assert meta.count(b'version="1.5.3"')==2
 bodyChanges['META-INF/neoforge.mods.toml']=meta.replace(b'version="1.5.3"',b'version="1.5.4"');info=write(body,a.out/'bodycraft-neoforge-1.21.1-1.5.4.jar',bodyChanges)
name='com/tacz/guns/client/event/CameraSetupEvent.class';file=a.out/'CameraSetupEvent.class'
with zipfile.ZipFile(tacz) as z:file.write_bytes(z.read(name))
subprocess.run([java/'java','-cp',str(a.out/'tools')+':'+asm,'PatchRecoil',str(file)],check=True)
result={'body':info,'tacz':write(tacz,a.out/tacz.name,{name:file.read_bytes()})}
(a.out/'build.json').write_text(json.dumps(result,indent=2));print(json.dumps(result,indent=2))
