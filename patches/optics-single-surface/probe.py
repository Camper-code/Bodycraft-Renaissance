"""Run the literal vertex-only architecture on the actual OpenGL driver.
No runtime jar, owner's instance or release is modified.
"""
from pathlib import Path
import argparse, subprocess
p=argparse.ArgumentParser()
p.add_argument('--java-home',type=Path,required=True)
p.add_argument('--classpath',type=Path,required=True)
p.add_argument('--natives',type=Path,required=True)
p.add_argument('--out',type=Path,required=True)
a=p.parse_args();src=Path(__file__).resolve().parent;a.out.mkdir(parents=True,exist_ok=True)
# Probe needs only these three matching LWJGL 3.3.3 modules. Game CP contains mixed versions.
modules=('lwjgl','lwjgl-glfw','lwjgl-opengl')
cp=':'.join(x for x in a.classpath.read_text().strip().split(':')
            if any(f'/org/lwjgl/{m}/3.3.3/' in x for m in modules)
            and ('natives-' not in Path(x).name or 'natives-macos-arm64' in Path(x).name))
subprocess.run([str(a.java_home/'bin/javac'),'--release','21','-proc:none','-cp',cp,'-d',str(a.out),str(src/'SingleSurfaceProof.java')],check=True)
subprocess.run([str(a.java_home/'bin/java'),'-XstartOnFirstThread','-cp',str(a.out)+':'+cp,'SingleSurfaceProof',str(src),str(a.out)],check=True)
