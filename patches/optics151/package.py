from pathlib import Path
import subprocess,zipfile,json,hashlib
import argparse
args=argparse.ArgumentParser()
args.add_argument('--base-pack',required=True,type=Path)
args.add_argument('--built',required=True,type=Path)
args.add_argument('--out',required=True,type=Path)
a=args.parse_args();w=a.built;out=a.out;out.mkdir(parents=True,exist_ok=True)
src=Path(__file__).resolve().parent
(w/'NOTES.md').write_bytes((src/'NOTES.md').read_bytes());(w/'NOTES-uk.md').write_bytes((src/'NOTES-uk.md').read_bytes())
subprocess.run(['python3',str(src.parent/'unified-deep-line/release.py'),str(a.base_pack),str(w/'bodycraft-neoforge-1.21.1-1.5.1.jar'),str(out),'--version','1.5.1','--notes-file',str(w/'NOTES.md'),'--notes-uk-file',str(w/'NOTES-uk.md')],check=True)
p=out/'BodyCraft-Renaissance-1.5.1-NeoForge-1.21.1.zip';tmp=out/'with-optics.zip';tacz=w/'tacz-neoforge-1.21.1-1.2.0-hotfix.jar';sha=hashlib.sha256(tacz.read_bytes()).hexdigest()
with zipfile.ZipFile(p) as z:
 lock=json.loads(z.read('BodyCraft/mods-lock.json'));e=next(e for e in lock if e['file']==tacz.name);e['sha256']=sha;e.pop('url',None);e.pop('download',None)
 changes={'BodyCraft/mods-lock.json':json.dumps(lock,indent=2).encode(),'BodyCraft/mods/'+tacz.name:tacz.read_bytes()}
 with zipfile.ZipFile(tmp,'w',zipfile.ZIP_DEFLATED,compresslevel=9) as dst:
  for n in sorted(set(z.namelist())|set(changes)):
   info=zipfile.ZipInfo(n,(2026,11,29,0,0,0));info.compress_type=zipfile.ZIP_DEFLATED;dst.writestr(info,changes[n] if n in changes else z.read(n))
tmp.replace(p);m=json.loads((out/'bodycraft-update.json').read_text());m['pack'].update(size=p.stat().st_size,sha256=hashlib.sha256(p.read_bytes()).hexdigest());(out/'bodycraft-update.json').write_text(json.dumps(m,indent=2,ensure_ascii=False)+'\n')
with zipfile.ZipFile(p) as z:
 assert z.testzip() is None
 lock=json.loads(z.read('BodyCraft/mods-lock.json'))
 for e in lock:
  n='BodyCraft/mods/'+e['file']
  if n in z.namelist():assert hashlib.sha256(z.read(n)).hexdigest()==e['sha256'],n
 assert not any('qa.jar' in n for n in z.namelist())
print(json.dumps({'bodyJar':hashlib.sha256((w/'bodycraft-neoforge-1.21.1-1.5.1.jar').read_bytes()).hexdigest(),'taczJar':sha,'pack':m['pack']},indent=2))
