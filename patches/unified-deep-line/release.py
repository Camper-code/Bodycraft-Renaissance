#!/usr/bin/env python3
"""Build a numeric-version update pack from a previous verified Renaissance pack."""
import argparse,hashlib,json,pathlib,zipfile,re
p=argparse.ArgumentParser();p.add_argument('previous',type=pathlib.Path);p.add_argument('jar',type=pathlib.Path);p.add_argument('out',type=pathlib.Path);p.add_argument('--version',default='1.4.4');p.add_argument('--notes-file',type=pathlib.Path);p.add_argument('--notes-uk-file',type=pathlib.Path);a=p.parse_args()
version=a.version
if not re.fullmatch(r'(?:0|[1-9][0-9]{0,8})(?:\.(?:0|[1-9][0-9]{0,8})){2}',version):p.error('Native launcher requires exactly three numeric version components, e.g. 1.5.0')
name=f'BodyCraft-Renaissance-{version}-NeoForge-1.21.1.zip';a.out.mkdir(parents=True,exist_ok=True)
notes='''# Bodycraft Renaissance 1.4.4 — Quality of Life

- Host-controlled Quality of Life: hitmarker, red enemy frames with the same visibility/projection rules as friendly frames, heading-up minimap, unvisited-room outlines, and exit-direction arrow. Guests receive the host settings and cannot change them; settings persist with the world.
- The minimap is transparent and contour-based, without a frame, in the lower-left corner. It stacks above armor and drone-preview HUD; unexplored geometry stays hidden.
- Map crates are bright white with a one-map-pixel surround; open/closed doors are turquoise. Stairs use the ordinary floor ink rather than a bright height highlight.
- RENAISSANCE logo subtitle no longer waits for Minecraft fonts. Loading-screen underline has its own gap.
- Includes the green palette/hover fix and the six independent procedural Deep Line sectors. Camera REC remains red; enemy frames deliberately use red.

Use a separate Renaissance instance/profile alongside original BODYCRAFT. All co-op players must update. Existing saves/settings are preserved. Original BODYCRAFT by MrStiv2 / Artem; original credits retained.
'''
if a.notes_file: notes=a.notes_file.read_text()
jarname=f'bodycraft-neoforge-1.21.1-{version}.jar';jardata=a.jar.read_bytes();jarsha=hashlib.sha256(jardata).hexdigest()
with zipfile.ZipFile(a.previous) as z:
 assert z.testzip() is None
 lock=json.loads(z.read('BodyCraft/mods-lock.json'))
 oldjar=[e for e in lock if e['file'].startswith('bodycraft-')];assert len(oldjar)==1;old=oldjar[0]['file'];oldjar[0].update(file=jarname,sha256=jarsha)
 changes={'BodyCraft/mods-lock.json':(json.dumps(lock,indent=2)+'\n').encode(),'BodyCraft/RENAISSANCE.md':notes.encode(),'BodyCraft/README.md':(notes+'\n---\n\n').encode()+z.read('BodyCraft/README.md'),'BodyCraft/mods/'+jarname:jardata}
 with zipfile.ZipFile(a.out/name,'w',zipfile.ZIP_DEFLATED,compresslevel=9) as out:
  for key in sorted(set(z.namelist())|set(changes)):
   if key=='BodyCraft/mods/'+old:continue
   info=zipfile.ZipInfo(key,(2026,11,29,0,0,0));info.compress_type=zipfile.ZIP_DEFLATED
   out.writestr(info,changes[key] if key in changes else z.read(key))
pack=a.out/name;manifest={'schema':1,'version':version,'minecraft':'1.21.1','neoforge':'21.1.267','pack':{'url':f'https://github.com/Camper-code/Bodycraft-Renaissance/releases/download/v{version}/{name}','size':pack.stat().st_size,'sha256':hashlib.sha256(pack.read_bytes()).hexdigest()},'changelog':{'en':notes,'uk':'## Renaissance 1.4.4 — Quality of Life\n\nП’ять налаштувань хоста: хітмаркер, червоні рамки ворогів, мінімапа за напрямком погляду, невідвідані кімнати та стрілка виходу. На сервері діють налаштування хоста. Мінімапа прозора, контурна, знизу ліворуч; стак із бронею й дроном. Білі скрині з обводкою 1 px, бірюзові двері, без світлого маркування сходів. Виправлено шрифт і відступ підзаголовка завантаження. Renaissance використовує окрему збірку й профіль, не замінюючи оригінал.'}}
if a.notes_uk_file: manifest['changelog']['uk']=a.notes_uk_file.read_text()
(a.out/'bodycraft-update.json').write_text(json.dumps(manifest,ensure_ascii=False,indent=2)+'\n');(a.out/'NOTES.md').write_text(notes)
with zipfile.ZipFile(pack) as z:
 assert z.testzip() is None and hashlib.sha256(z.read('BodyCraft/mods/'+jarname)).hexdigest()==jarsha
 assert not any('renaissance-qa' in n for n in z.namelist())
print(json.dumps({'jarSha256':jarsha,'pack':manifest['pack']},indent=2))
