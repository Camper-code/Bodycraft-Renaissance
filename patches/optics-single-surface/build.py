"""Build isolated single-surface vertex optics EXPERIMENT. Not a release recipe."""
from pathlib import Path
import argparse, hashlib, json, subprocess, zipfile
p=argparse.ArgumentParser()
for name in ('body-base','tacz-base','classpath','java-home','asm','asm-tree','mixinextras','out'):
    p.add_argument('--'+name,required=True,type=Path)
a=p.parse_args();src=Path(__file__).resolve().parent;out=a.out.resolve();out.mkdir(parents=True,exist_ok=True)
stable=src.parent/'optics151'
assert hashlib.sha256(a.body_base.read_bytes()).hexdigest()=='2cebe7ded4e3900f1c4f420f0dc3caade3da68a7a0a91d8fd0988905e47f8d4f','unexpected body base'
assert hashlib.sha256(a.tacz_base.read_bytes()).hexdigest()=='f07dc9cab8c3baa27bbbb740e38c30512cae38972d5d4792a3c0d21bc82ad601','unexpected TaCZ base'
cp=':'.join([str(a.body_base),str(a.tacz_base),str(a.asm),str(a.asm_tree),str(a.mixinextras),a.classpath.read_text().strip()]);asm=str(a.asm)+':'+str(a.asm_tree)
classes=out/'classes';tools=out/'tools';tc=out/'tacz-classes'
def run(*args):subprocess.run([str(x) for x in args],check=True)
def compile(files,dest,classpath):run(a.java_home/'bin/javac','--release','21','-proc:none','-cp',classpath,'-d',dest,*files)
def writejar(base,dest,changes):
    with zipfile.ZipFile(base) as z,zipfile.ZipFile(dest,'w',zipfile.ZIP_DEFLATED,compresslevel=9) as o:
        for n in sorted(set(z.namelist())|set(changes)):
            info=zipfile.ZipInfo(n,(2026,11,29,0,0,0));info.compress_type=zipfile.ZIP_DEFLATED;o.writestr(info,changes[n] if n in changes else z.read(n))
def patch(z,name,program,changes):
    f=out/Path(name).name;f.write_bytes(z.read(name));run(a.java_home/'bin/java','-cp',str(tools)+':'+asm+':'+cp,program,f);changes[name]=f.read_bytes()
compile([src/'GeometryOptics.java',src/'LensClipShader.java',src/'GeometryMixinPlugin.java',*[f for f in (stable/'geometry').glob('*.java') if f.name not in ('GeometryOptics.java','GeometryMixinPlugin.java')],src.parent/'unified-deep-line/qol/com/artem/dryline/client/GunPivot.java'],classes,cp)
compile([stable/n for n in ('PatchOptics.java','PatchGrade.java')]+[src/'PatchBounds.java'],tools,asm)
changes={str(f.relative_to(classes)):f.read_bytes() for f in classes.rglob('*.class')}
changes['renaissance.geometry.mixins.json']=json.dumps({'plugin':'net.campstudio.renaissance.optics.GeometryMixinPlugin','required':True,'minVersion':'0.8','package':'net.campstudio.renaissance.optics','compatibilityLevel':'JAVA_21','client':['ProgramLinkMixin','WorldProjectionMixin','VeilProjectionMixin'],'injectors':{'defaultRequire':1}}).encode()
with zipfile.ZipFile(a.body_base) as z:
    patch(z,'com/artem/dryline/client/mixin/FieldLightingMixin.class','PatchGrade',changes)
    changes['META-INF/neoforge.mods.toml']=z.read('META-INF/neoforge.mods.toml').replace(b'version="1.5.0"',b'version="1.5.2-vertex-experiment"')+b'\n[[mixins]]\nconfig="renaissance.geometry.mixins.json"\n'
body=out/'bodycraft-neoforge-1.21.1-1.5.2-vertex-experiment.jar';writejar(a.body_base,body,changes)
compile([stable/'SinglePassOptics.java'],tc,str(body)+':'+cp)
changes={str(f.relative_to(tc)):f.read_bytes() for f in tc.rglob('*.class')}
with zipfile.ZipFile(a.tacz_base) as z:
    for n in ('com/tacz/guns/client/event/CameraSetupEvent.class','com/tacz/guns/client/renderer/scope/ScopeLensRenderer.class'):
        patch(z,n,'PatchOptics',changes)
    # Thermal vertices use the same warp with the original world projection/depth.
    name='com/tacz/guns/client/renderer/scope/ScopeLensRenderer.class'
    f=out/'ScopeLensRenderer.class';f.write_bytes(changes[name]);run(a.java_home/'bin/java','-cp',str(tools)+':'+asm,'PatchBounds',f);changes[name]=f.read_bytes()
    # The original ocular shader is retained: tint, stencil, thermal, reticle.
    # It samples the SAME already geometry-warped frame at its original coordinates.
    # There is no screen-space magnification, Sampler3, array texture or second image.
    # Opaque edge vignette conceals the deliberately narrowed fragment boundary.
    name='assets/tacz/shaders/core/scope_lens.fsh';text=z.read(name).decode().replace('\r\n','\n')
    text=text.replace('uniform sampler2D Sampler2;', 'uniform sampler2D Sampler2;\nuniform int FitActive;\nuniform vec2 FitCenter;\nuniform vec2 FitRadius;')
    old='fragColor = vec4(color * (1.0 - edge), 1.0);';assert text.count(old)==1
    text=text.replace(old, 'float fit = FitActive != 0 ? 1.0 - smoothstep(0.77, 0.82, length((uv - FitCenter) / max(FitRadius, vec2(0.00001)))) : 1.0;\n    fragColor = vec4(color * (1.0 - edge) * fit, 1.0);')
    changes[name]=text.encode()
    name='assets/tacz/shaders/core/scope_lens.json';desc=json.loads(z.read(name));desc['uniforms'] += [{'name':'FitActive','type':'int','count':1,'values':[0]}, {'name':'FitCenter','type':'float','count':2,'values':[0.5,0.5]}, {'name':'FitRadius','type':'float','count':2,'values':[0.1,0.1]}];changes[name]=json.dumps(desc,indent=2).encode()
tacz=out/'tacz-neoforge-1.21.1-1.2.0-hotfix.jar';writejar(a.tacz_base,tacz,changes)
print(json.dumps({p.name:hashlib.sha256(p.read_bytes()).hexdigest() for p in [body,tacz]},indent=2))
