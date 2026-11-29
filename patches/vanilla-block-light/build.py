#!/usr/bin/env python3
"""Preview: vanilla block illumination, original camera exposure/flicker, no additive lamp pools/halos."""
from pathlib import Path
import argparse,hashlib,json,zipfile,subprocess,os
BASE='2f0d2ee0f5e8f12fefe63ed46738271f8f4b11a1e1d05f4f23a288a94d2e760b'
KEY='assets/dry_line/shaders/program/field_grade.fsh'
def shader(original):
    # Exposure still uses lampLift and the original time-varying gains. Remove
    # only additive surface lighting and flame halo; keep beams/FPV untouched.
    assert original.count('        pool += amount * tint;') == 1
    assert original.count('    float depth = length(viewPosition);') == 1
    edited=original.replace('        pool += amount * tint;', '        if (flare) pool += amount * tint; // Block lamps use vanilla illumination only.')
    edited=edited.replace('    float depth = length(viewPosition);', '    if (!flare) return; // No additive block-lamp halo; exposure lift remains.\n    float depth = length(viewPosition);')
    assert edited!=original
    assert original.split('float sensorNoise')[1]==edited.split('float sensorNoise')[1]
    return edited
if __name__=='__main__':
 p=argparse.ArgumentParser();p.add_argument('baseline',type=Path);p.add_argument('--out',type=Path,required=True);p.add_argument('--strong-flicker',action='store_true');p.add_argument('--game-classpath',type=Path);a=p.parse_args()
 assert hashlib.sha256(a.baseline.read_bytes()).hexdigest()==BASE
 changes={}
 if a.strong_flicker:
  assert a.game_classpath, '--game-classpath required for vanilla lightmap mixin'
  classes=a.out.parent/'lightmap-classes';classes.mkdir(parents=True,exist_ok=True)
  javac=Path(os.environ.get('JAVA_HOME','/tmp/bodycraft-runtime/java21'))/'bin/javac'
  subprocess.run([str(javac),'--release','21','-proc:none','-cp',a.game_classpath.read_text().strip(),'-d',str(classes),*map(str,(Path(__file__).parent/'src').rglob('*.java'))],check=True)
  changes={str(f.relative_to(classes)):f.read_bytes() for f in classes.rglob('*.class')}
 with zipfile.ZipFile(a.baseline) as z:
  before=z.read(KEY).decode();after=shader(before);changes[KEY]=after.encode()
  if a.strong_flicker:
   config=json.loads(z.read('dry_line.client.mixins.json'));config['client'].append('VanillaBlockLightMixin');changes['dry_line.client.mixins.json']=json.dumps(config,indent=2).encode()
  a.out.parent.mkdir(parents=True,exist_ok=True)
  with zipfile.ZipFile(a.out,'w',zipfile.ZIP_DEFLATED,compresslevel=9) as out:
   for name in sorted(set(z.namelist())|set(changes)):
    info=z.getinfo(name) if name in z.namelist() else zipfile.ZipInfo(name,(2026,11,29,0,0,0))
    out.writestr(info,changes[name] if name in changes else z.read(name))
  pack=a.out.parent/'qa-resourcepack';(pack/KEY).parent.mkdir(parents=True,exist_ok=True);(pack/KEY).write_text(after)
  (pack/'pack.mcmeta').write_text(json.dumps({'pack':{'pack_format':34,'description':'Renaissance vanilla block light preview'}}))
 with zipfile.ZipFile(a.baseline) as b,zipfile.ZipFile(a.out) as z:
  changed=[n for n in z.namelist() if n not in b.namelist() or b.read(n)!=z.read(n)];assert sorted(changed)==sorted(changes)
 receipt={'baseline':BASE,'candidate':hashlib.sha256(a.out.read_bytes()).hexdigest(),'changed':changed,'exposureCodeIdentical':True,'originalExposureFlickerGainsUnchanged':True,'vanillaLightmapStrongerNearOnly':a.strong_flicker,'installed':False}
 a.out.with_suffix('.json').write_text(json.dumps(receipt,indent=2));print(json.dumps(receipt,indent=2))
