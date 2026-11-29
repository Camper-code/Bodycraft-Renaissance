"""Pinned 1.5.4 -> 1.5.5: change only LaserDots and version metadata."""
from pathlib import Path
import argparse,hashlib,json,subprocess,zipfile
p=argparse.ArgumentParser();p.add_argument('--base',required=True,type=Path);p.add_argument('--out',required=True,type=Path);a=p.parse_args();a.out.mkdir(parents=True,exist_ok=True)
src=Path(__file__).resolve().parent;java=Path('/tmp/bodycraft-runtime/java21/bin');sha=lambda b:hashlib.sha256(b).hexdigest();body=a.base/'bodycraft-neoforge-1.21.1-1.5.4.jar'
assert sha(body.read_bytes())=='ad0d8bc9c6790dfe91e267b30f429682cea5fe7bd5d782b7d2a2695adbd9f38f'
cp=str(body)+':'+str(a.base/'tacz-neoforge-1.21.1-1.2.0-hotfix.jar')+':'+Path('/tmp/bodycraft-runtime/compile-classpath.txt').read_text().strip()
subprocess.run([java/'javac','--release','21','-proc:none','-cp',cp,'-d',a.out/'classes',src/'LaserDots.java'],check=True)
name='com/artem/dryline/client/LaserDots.class'
changes={name:(a.out/'classes'/name).read_bytes()}
with zipfile.ZipFile(body) as z:
 meta=z.read('META-INF/neoforge.mods.toml');assert meta.count(b'version="1.5.4"')==2;changes['META-INF/neoforge.mods.toml']=meta.replace(b'version="1.5.4"',b'version="1.5.5"')
 target=a.out/'bodycraft-neoforge-1.21.1-1.5.5.jar'
 with zipfile.ZipFile(target,'w',zipfile.ZIP_DEFLATED,compresslevel=9) as dst:
  for n in sorted(set(z.namelist())|set(changes)):
   info=zipfile.ZipInfo(n,(2026,11,29,0,0,0));info.compress_type=zipfile.ZIP_DEFLATED;dst.writestr(info,changes[n] if n in changes else z.read(n))
 with zipfile.ZipFile(target) as out:
  changed=[n for n in out.namelist() if n not in z.namelist() or out.read(n)!=z.read(n)]
  assert set(changed)==set(changes)
  assert all(n.startswith('com/artem/dryline/client/LaserDots') or n=='META-INF/neoforge.mods.toml' for n in changed)
 result={'sha256':sha(target.read_bytes()),'changedEntries':changed}
(a.out/'build.json').write_text(json.dumps(result,indent=2));print(json.dumps(result,indent=2))
