from pathlib import Path
import subprocess,zipfile,hashlib
w=Path('/tmp/bodycraft-ads149');w.mkdir(exist_ok=True);j=Path('/tmp/bodycraft-runtime/java21/bin');base=Path('/Users/serfed/.openclaw/workspace/research/bodycraft-renaissance-20261129/ads148/bodycraft-neoforge-1.21.1-1.4.8.jar');assert hashlib.sha256(base.read_bytes()).hexdigest()=='27bda2acd73940e042663e2b01141eb18252a3550aea2732e524a693962aebeb';cp=Path('/tmp/bodycraft-runtime/compile-classpath.txt').read_text().strip()+':'+str(base);asm='/tmp/bodycraft-tools/asm.jar:/tmp/bodycraft-tools/asm-tree.jar'
subprocess.run([str(j/'javac'),'--release','21','-proc:none','-cp',cp,'-d',str(w/'classes'),*['patches/unified-deep-line/qol/com/artem/dryline/client/'+n+'.java' for n in ['AdsAlignment','GunPivot']]],check=True)
subprocess.run([str(j/'javac'),'-cp',asm,'-d',str(w/'classes'),str(Path(__file__).parent/'Patch149.java')],check=True)
with zipfile.ZipFile(base) as z:
 p=w/'BodyMotion.class';p.write_bytes(z.read('com/artem/dryline/client/BodyMotion.class'));subprocess.run([str(j/'java'),'-cp',str(w/'classes')+':'+asm,'Patch149',str(p)],check=True)
 changes={str(f.relative_to(w/'classes')):f.read_bytes() for f in (w/'classes/com').rglob('*.class')};changes['com/artem/dryline/client/BodyMotion.class']=p.read_bytes()
 out=w/'bodycraft-neoforge-1.21.1-1.5.jar'
 with zipfile.ZipFile(out,'w',zipfile.ZIP_DEFLATED,compresslevel=9) as dst:
  for n in sorted(set(z.namelist())|set(changes)):
   data=changes[n] if n in changes else z.read(n)
   if n=='META-INF/neoforge.mods.toml':data=data.replace(b'version="1.4.8"',b'version="1.5"')
   dst.writestr(n,data)
 print(hashlib.sha256(out.read_bytes()).hexdigest())
