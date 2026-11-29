#!/usr/bin/env python3
"""Preview: vanilla block illumination, original camera exposure/flicker, no additive lamp pools/halos."""
from pathlib import Path
import argparse,hashlib,json,zipfile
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
 p=argparse.ArgumentParser();p.add_argument('baseline',type=Path);p.add_argument('--out',type=Path,required=True);a=p.parse_args()
 assert hashlib.sha256(a.baseline.read_bytes()).hexdigest()==BASE
 with zipfile.ZipFile(a.baseline) as z:
  before=z.read(KEY).decode();after=shader(before);a.out.parent.mkdir(parents=True,exist_ok=True)
  with zipfile.ZipFile(a.out,'w',zipfile.ZIP_DEFLATED,compresslevel=9) as out:
   for name in z.namelist():out.writestr(z.getinfo(name),after.encode() if name==KEY else z.read(name))
  pack=a.out.parent/'qa-resourcepack';(pack/KEY).parent.mkdir(parents=True,exist_ok=True);(pack/KEY).write_text(after)
  (pack/'pack.mcmeta').write_text(json.dumps({'pack':{'pack_format':34,'description':'Renaissance vanilla block light preview'}}))
 with zipfile.ZipFile(a.baseline) as b,zipfile.ZipFile(a.out) as z:
  changed=[n for n in b.namelist() if b.read(n)!=z.read(n)];assert changed==[KEY]
 receipt={'baseline':BASE,'candidate':hashlib.sha256(a.out.read_bytes()).hexdigest(),'changed':changed,'exposureCodeIdentical':True,'flickerGainsAndVanillaLightUnchanged':True,'installed':False}
 a.out.with_suffix('.json').write_text(json.dumps(receipt,indent=2));print(json.dumps(receipt,indent=2))
