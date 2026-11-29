#!/usr/bin/env python3
"""Encode real timestamped framebuffer PNGs. Only add labels outside original frame."""
import argparse,csv,json,hashlib,subprocess
from pathlib import Path
from PIL import Image,ImageDraw,ImageFont
p=argparse.ArgumentParser();p.add_argument('capture',type=Path);p.add_argument('--out',type=Path,required=True);a=p.parse_args();a.out.mkdir(parents=True,exist_ok=True)
font=ImageFont.truetype('/System/Library/Fonts/Supplemental/Arial.ttf',27);small=ImageFont.truetype('/System/Library/Fonts/Supplemental/Arial.ttf',21)
receipt={}
for kind,title in [('before','ДО — ванільне світло, попередня яскравість'),('after','ПІСЛЯ — яскравіше, швидке дрібне мерехтіння')]:
 rows=list(csv.reader((a.capture/f'{kind}-times.csv').open()));assert len({tuple(r[2:6]) for r in rows})==1
 lines=['ffconcat version 1.0']
 for i,row in enumerate(rows):
  dt=(int(rows[i+1][1])-int(row[1]))/1e9 if i<len(rows)-1 else .05
  lines.extend([f"file '{a.capture/kind/(str(i).zfill(5)+'.png')}'",f'duration {dt:.9f}'])
 lines.append(f"file '{a.capture/kind/(str(len(rows)-1).zfill(5)+'.png')}'")
 concat=a.capture/f'{kind}.ffconcat';concat.write_text('\n'.join(lines)+'\n')
 banner=Image.new('RGB',(1280,90),'#101811');d=ImageDraw.Draw(banner);d.text((25,10),title,font=font,fill='#b9f1bf');d.text((25,48),'Дальність світла та налаштування експозиції — без змін',font=small,fill='white');banner.save(a.capture/f'{kind}-header.png')
 out=a.out/f'renaissance-near-light-{kind}.mp4'
 subprocess.run(['ffmpeg','-hide_banner','-loglevel','error','-y','-safe','0','-f','concat','-i',str(concat),'-i',str(a.capture/f'{kind}-header.png'),'-filter_complex','[0:v]pad=1280:810:0:90:black[main];[main][1:v]overlay=0:0,format=yuv420p[v]','-map','[v]','-r','30','-c:v','libx264','-preset','medium','-crf','18','-movflags','+faststart',str(out)],check=True)
 subprocess.run(['ffmpeg','-v','error','-i',str(out),'-f','null','-'],check=True)
 probe=json.loads(subprocess.check_output(['ffprobe','-v','error','-show_format','-of','json',str(out)]))
 receipt[kind]={'frames':len(rows),'duration':probe['format']['duration'],'sha256':hashlib.sha256(out.read_bytes()).hexdigest(),'decodePassed':True,'file':str(out)}
 (a.out/f'{kind}-times.csv').write_bytes((a.capture/f'{kind}-times.csv').read_bytes())
 subprocess.run(['ffmpeg','-loglevel','error','-y','-ss','3','-i',str(out),'-frames:v','1',str(a.out/f'{kind}-proof.png')],check=True)
(a.out/'video-receipt.json').write_text(json.dumps(receipt,indent=2));print(json.dumps(receipt,indent=2))
