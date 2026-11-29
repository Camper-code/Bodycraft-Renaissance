"""Build true geometry optics from the tested 1.5.0 body and original TaCZ jars."""
from pathlib import Path
import argparse, hashlib, json, subprocess, zipfile
p=argparse.ArgumentParser()
for name in ('body-base','tacz-base','classpath','java-home','asm','asm-tree','mixinextras','out'):
    p.add_argument('--'+name,required=True,type=Path)
a=p.parse_args();src=Path(__file__).resolve().parent;out=a.out.resolve();out.mkdir(parents=True,exist_ok=True)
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
compile([*(src/'geometry').glob('*.java'),src.parent/'unified-deep-line/qol/com/artem/dryline/client/GunPivot.java'],classes,cp)
compile([src/n for n in ('PatchOptics.java','PatchGrade.java','PatchThermal.java')],tools,asm)
changes={str(f.relative_to(classes)):f.read_bytes() for f in classes.rglob('*.class')}
changes['renaissance.geometry.mixins.json']=json.dumps({'plugin':'net.campstudio.renaissance.optics.GeometryMixinPlugin','required':True,'minVersion':'0.8','package':'net.campstudio.renaissance.optics','compatibilityLevel':'JAVA_21','client':['ProgramLinkMixin','WorldProjectionMixin','VeilProjectionMixin'],'injectors':{'defaultRequire':1}}).encode()
with zipfile.ZipFile(a.body_base) as z:
    patch(z,'com/artem/dryline/client/mixin/FieldLightingMixin.class','PatchGrade',changes)
    changes['META-INF/neoforge.mods.toml']=z.read('META-INF/neoforge.mods.toml').replace(b'version="1.5.0"',b'version="1.5.1"')+b'\n[[mixins]]\nconfig="renaissance.geometry.mixins.json"\n'
body=out/'bodycraft-neoforge-1.21.1-1.5.1.jar';writejar(a.body_base,body,changes)
compile([src/'SinglePassOptics.java'],tc,str(body)+':'+cp)
changes={str(f.relative_to(tc)):f.read_bytes() for f in tc.rglob('*.class')}
with zipfile.ZipFile(a.tacz_base) as z:
    for n in ('com/tacz/guns/client/event/CameraSetupEvent.class','com/tacz/guns/client/renderer/scope/ScopeLensRenderer.class'):
        patch(z,n,'PatchOptics',changes)
    patch(z,'com/tacz/guns/client/renderer/scope/ScopeThermalRenderer.class','PatchThermal',changes)
    name='assets/tacz/shaders/core/scope_lens.fsh';s=z.read(name).decode();s=s.replace('uniform sampler2D Sampler2;','uniform sampler2D Sampler2;\nuniform sampler2D Sampler3;\nuniform int GeometryReady;')
    old='''vec3 scene = vec3(
        texture(Sampler0, clampUv(sampleUv - split)).r,
        texture(Sampler0, clampUv(sampleUv)).g,
        texture(Sampler0, clampUv(sampleUv + split)).b
    );'''
    # Preserve original source whitespace / CRLF while replacing exactly one sampling expression.
    s=s.replace('\r\n','\n');assert s.count(old)==1,'lens shader sampling changed'
    new='''vec2 imageUv = GeometryReady != 0 ? vec2(0.5) + sampleUv - LensCenter : sampleUv;
    vec3 scene;
    if (GeometryReady != 0) {
        scene = vec3(texture(Sampler3, clampUv(imageUv - split)).r,
                     texture(Sampler3, clampUv(imageUv)).g,
                     texture(Sampler3, clampUv(imageUv + split)).b);
    } else {
        scene = vec3(texture(Sampler0, clampUv(imageUv - split)).r,
                     texture(Sampler0, clampUv(imageUv)).g,
                     texture(Sampler0, clampUv(imageUv + split)).b);
    }'''
    s=s.replace(old,new).replace('texture(Sampler1, clampUv(sampleUv))','texture(Sampler1, clampUv(imageUv))');changes[name]=s.encode()
    name='assets/tacz/shaders/core/scope_lens.json';d=json.loads(z.read(name));d['samplers'].append({'name':'Sampler3'});d['uniforms'].append({'name':'GeometryReady','type':'int','count':1,'values':[0]});changes[name]=json.dumps(d,indent=2).encode()
tacz=out/'tacz-neoforge-1.21.1-1.2.0-hotfix.jar';writejar(a.tacz_base,tacz,changes)
print(json.dumps({p.name:hashlib.sha256(p.read_bytes()).hexdigest() for p in [body,tacz]},indent=2))
