"""Package the verified numeric single-surface optics release; never ship QA addons."""
from pathlib import Path
import argparse,subprocess,json,zipfile,hashlib
p=argparse.ArgumentParser();p.add_argument('--base-pack',required=True,type=Path);p.add_argument('--built',required=True,type=Path);p.add_argument('--out',required=True,type=Path);p.add_argument('--version',default='1.5.2');a=p.parse_args();src=Path(__file__).resolve().parent
subprocess.run(['python3',str(src.parent/'unified-deep-line/release.py'),str(a.base_pack),str(a.built/f'bodycraft-neoforge-1.21.1-{a.version}.jar'),str(a.out),'--version',a.version,'--notes-file',str(src/'NOTES.md'),'--notes-uk-file',str(src/'NOTES-uk.md')],check=True)
pack=a.out/f'BodyCraft-Renaissance-{a.version}-NeoForge-1.21.1.zip';tmp=pack.with_suffix('.tmp');tacz=a.built/'tacz-neoforge-1.21.1-1.2.0-hotfix.jar';sha=lambda b:hashlib.sha256(b).hexdigest()
with zipfile.ZipFile(pack) as z:
 lock=json.loads(z.read('BodyCraft/mods-lock.json'));entry=next(e for e in lock if e['file']==tacz.name);entry['sha256']=sha(tacz.read_bytes());entry.pop('url',None);entry.pop('download',None)
 changes={'BodyCraft/mods-lock.json':json.dumps(lock,indent=2).encode(),'BodyCraft/mods/'+tacz.name:tacz.read_bytes()}
 with zipfile.ZipFile(tmp,'w',zipfile.ZIP_DEFLATED,compresslevel=9) as dst:
  for n in sorted(set(z.namelist())|set(changes)):
   info=zipfile.ZipInfo(n,(2026,11,29,0,0,0));info.compress_type=zipfile.ZIP_DEFLATED;dst.writestr(info,changes[n] if n in changes else z.read(n))
tmp.replace(pack)
with zipfile.ZipFile(pack) as z:
 assert z.testzip() is None
 for e in lock:
  n='BodyCraft/mods/'+e['file']
  if n in z.namelist():assert sha(z.read(n))==e['sha256'],n
 assert not any('qa.jar' in n for n in z.namelist())
m=json.loads((a.out/'bodycraft-update.json').read_text());m['pack'].update(size=pack.stat().st_size,sha256=sha(pack.read_bytes()));(a.out/'bodycraft-update.json').write_text(json.dumps(m,indent=2,ensure_ascii=False)+'\n');print(json.dumps(m['pack'],indent=2))
