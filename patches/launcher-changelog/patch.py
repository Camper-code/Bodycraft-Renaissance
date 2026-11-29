#!/usr/bin/env python3
"""Reversibly point the existing 2.0.8 launcher's changelog API at Renaissance.

The official updateFeed setting does not change the hardcoded historical-release
API. GitHub's numeric repository endpoint has exactly the same byte length, so
both universal-binary slices can be patched without moving Mach-O/Go data.
Back up the complete app and changelogs.json before applying; then re-sign ad hoc.
"""
import argparse, colorsys, hashlib, pathlib, re, subprocess

EXPECTED = '57264ceb87b7446bfcfc1a038a9a61b1fdbbbba40b966f0ee7aabc9210ecc409'
OLD = b'https://api.github.com/repos/MrStiv2/BODYCRAFT/releases?per_page=100'
NEW = b'https://api.github.com/repositories/1476491127/releases?per_page=100'

def main():
    p=argparse.ArgumentParser();p.add_argument('app',type=pathlib.Path);a=p.parse_args()
    binary=a.app/'Contents/MacOS/BodyCraftLauncher';data=binary.read_bytes()
    if hashlib.sha256(data).hexdigest()!=EXPECTED:raise SystemExit('Not the verified original launcher 2.0.8; refusing patch')
    assert len(OLD)==len(NEW) and data.count(OLD)==2
    # Embedded HTML is a fixed-length Go embed string: compact indentation to
    # make room, then pad back to the exact original byte length. No relocation.
    header=data.find(b'<header class="topbar"')
    start=data.rfind(b'<!doctype html>',0,header)
    end=data.find(b'</html>',header)+len(b'</html>')
    html=data[start:end]
    assert start>0 and b'\0' not in html and data.count(html)==2
    css=b'<style>.ren-mark img{filter:hue-rotate(105deg)}.ren-mark{display:inline-flex;flex-direction:column;align-items:center;gap:2px;max-width:100%}.ren-sub{font:9px sans-serif;letter-spacing:.2em;color:#8edaab}.wordmark .ren-sub{font-size:16px}.gi-label .ren-sub{font-size:6px}</style>'
    changed=html.replace(b'</head>',css+b'</head>')
    def subtitle(m):return b'<span class="ren-mark">'+m[0]+b'<small class="ren-sub">RENAISSANCE</small></span>'
    changed,count=re.subn(rb'<img\b[^>]*alt="BODYCRAFT"[^>]*>',subtitle,changed)
    assert count==6
    changed=changed.replace(b'<title>BODYCRAFT Launcher</title>',b'<title>BODYCRAFT Renaissance</title>')
    changed=re.sub(rb'\n[ \t]+',b'\n',changed)
    assert len(changed)<=len(html)
    changed+=b' '*(len(html)-len(changed))
    css_start=data.rfind(b':root {',0,data.find(b'--bg: #'))
    css_end=next(i for i in range(css_start,len(data)) if data[i]<9 or (13<data[i]<32) or data[i]==127)
    css_end=data.rfind(b'}',css_start,css_end)+1
    original_css=data[css_start:css_end]
    assert data.count(original_css)==2
    def rgb_green(r,g,b):
        if r<=g or r<=b:return r,g,b
        _,sat,value=colorsys.rgb_to_hsv(r/255,g/255,b/255)
        return tuple(round(x*255) for x in colorsys.hsv_to_rgb(140/360,sat,value))
    def hex_green(m):
        value=m[0]
        if value.lower()==b'#ff3b46':return value # Camera REC dot: deliberately red.
        r,g,b=(int(value[i:i+2],16) for i in (1,3,5))
        return ('#%02x%02x%02x'%rgb_green(r,g,b)).encode()
    green_css=re.sub(rb'#[0-9a-fA-F]{6}\b',hex_green,original_css)
    def rgba_green(m):
        r,g,b=map(int,m.groups()[:3]);r,g,b=rgb_green(r,g,b)
        return ('rgba(%d,%d,%d,%s)'%(r,g,b,m[4].decode())).encode()
    green_css=re.sub(rb'rgba\(\s*(\d+),\s*(\d+),\s*(\d+),\s*([.\d]+)\)',rgba_green,green_css)
    green_css=re.sub(rb'\n[ \t]+',b'\n',green_css)
    assert len(green_css)<=len(original_css)
    green_css+=b' '*(len(original_css)-len(green_css))
    assert b'background: #ff3b46' in green_css # Both REC dot colour and glow remain red.
    binary.write_bytes(data.replace(OLD,NEW).replace(html,changed).replace(original_css,green_css))
    subprocess.run(['/usr/bin/codesign','--force','--deep','--sign','-',str(a.app)],check=True)
    subprocess.run(['/usr/bin/codesign','--verify','--deep','--strict',str(a.app)],check=True)
    final=binary.read_bytes()
    assert OLD not in final and final.count(NEW)==2
    # Embedded assets follow CSS directly: never pad over a PNG signature.
    assert final.count(b'\x89PNG\r\n\x1a\n')==data.count(b'\x89PNG\r\n\x1a\n')
    print('Both launcher slices: Renaissance release history + subtitle; signature verified')
    print('Patched SHA256:',hashlib.sha256(final).hexdigest())

if __name__=='__main__':main()
