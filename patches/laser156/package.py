"""Package final156 body+TaCZ against verified155; preserve all other payloads."""
from pathlib import Path
import argparse,subprocess,zipfile,hashlib,json,os
p=argparse.ArgumentParser();p.add_argument('--previous',type=Path,required=True);p.add_argument('--built',type=Path,required=True);p.add_argument('--out',type=Path,required=True);a=p.parse_args();src=Path(__file__).resolve().parent
sha=lambda b:hashlib.sha256(b).hexdigest()
assert sha(a.previous.read_bytes())=='6d18c0fb687924eaefb3ea14f102402986a4244a76151b6def8e711dff91ba7b'
subprocess.run(['python3',str(src.parent/'unified-deep-line/release.py'),str(a.previous),str(a.built/'bodycraft-neoforge-1.21.1-1.5.6.jar'),str(a.out),'--version','1.5.6','--notes-file',str(src/'NOTES.md'),'--notes-uk-file',str(src/'NOTES-uk.md')],check=True,capture_output=True)
pack=a.out/'BodyCraft-Renaissance-1.5.6-NeoForge-1.21.1.zip';temp=pack.with_suffix('.pending');tacz=a.built/'tacz-neoforge-1.21.1-1.2.0-hotfix.jar';build=json.loads((a.built/'build.json').read_text());assert sha(tacz.read_bytes())==build['taczSha256']
with zipfile.ZipFile(pack) as z:
 lock=json.loads(z.read('BodyCraft/mods-lock.json'));entry=next(e for e in lock if e['file']==tacz.name);entry['sha256']=sha(tacz.read_bytes());changes={'BodyCraft/mods/'+tacz.name:tacz.read_bytes(),'BodyCraft/mods-lock.json':(json.dumps(lock,indent=2)+'\n').encode()}
 with zipfile.ZipFile(temp,'w',zipfile.ZIP_DEFLATED,compresslevel=9) as dst:
  for n in sorted(z.namelist()):
   info=zipfile.ZipInfo(n,(2026,11,29,0,0,0));info.compress_type=zipfile.ZIP_DEFLATED;dst.writestr(info,changes.get(n,z.read(n)))
os.replace(temp,pack);manifest=json.loads((a.out/'bodycraft-update.json').read_text());manifest['pack'].update(size=pack.stat().st_size,sha256=sha(pack.read_bytes()));(a.out/'bodycraft-update.json').write_text(json.dumps(manifest,ensure_ascii=False,indent=2)+'\n')
with zipfile.ZipFile(a.previous) as prev,zipfile.ZipFile(pack) as z:
 assert z.testzip() is None
 expected={'BodyCraft/mods-lock.json','BodyCraft/RENAISSANCE.md','BodyCraft/README.md','BodyCraft/mods/'+tacz.name,'BodyCraft/mods/bodycraft-neoforge-1.21.1-1.5.6.jar'}
 changed={n for n in z.namelist() if n not in prev.namelist() or z.read(n)!=prev.read(n)};assert changed==expected,changed
 assert set(prev.namelist())-set(z.namelist())=={'BodyCraft/mods/bodycraft-neoforge-1.21.1-1.5.5.jar'}
 for e in lock:
  key='BodyCraft/mods/'+e['file']
  if key in z.namelist():assert sha(z.read(key))==e['sha256']
  else:assert e in json.loads(prev.read('BodyCraft/mods-lock.json'))
 assert not any('renaissance-qa' in n or 'laser156.mixins' in n for n in z.namelist())
print(json.dumps(manifest['pack'],indent=2))
