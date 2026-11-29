import org.objectweb.asm.*;import org.objectweb.asm.tree.*;import java.nio.file.*;
public class PatchOptics{public static void main(String[] a)throws Exception{Path p=Path.of(a[0]);ClassNode c=new ClassNode();new ClassReader(Files.readAllBytes(p)).accept(c,0);int n=0;
if(c.name.endsWith("ScopeLensRenderer")){
 MethodNode template=null;for(var method:c.methods)if(method.name.equals("beginFrame"))template=method;
 if(template==null)throw new AssertionError("missing lens reset");
 MethodNode clear=new MethodNode(Opcodes.ACC_PRIVATE|Opcodes.ACC_STATIC,"renaissance$clearLensCaptures","()V",null,null);template.accept(clear);
 for(var i:clear.instructions.toArray())if(i instanceof MethodInsnNode call&&call.owner.endsWith("ScopeThermalRenderer")&&call.name.equals("beginFrame"))clear.instructions.remove(i);
 c.methods.add(clear);
 for(var method:c.methods)if(method.name.equals("render"))for(var i:method.instructions.toArray())if(i instanceof MethodInsnNode call&&call.owner.equals(c.name)&&call.name.equals("beginFrame"))call.name="renaissance$clearLensCaptures";
}
for(var m:c.methods){
 if(m.name.equals("applyScopeMagnification")){var ins=new InsnList();var normal=new LabelNode();ins.add(new VarInsnNode(Opcodes.ALOAD,0));ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC,"com/tacz/guns/client/renderer/scope/SinglePassOptics","keepWorldFov","(Lnet/neoforged/neoforge/client/event/ViewportEvent$ComputeFov;)Z",false));ins.add(new JumpInsnNode(Opcodes.IFEQ,normal));ins.add(new InsnNode(Opcodes.RETURN));ins.add(normal);ins.add(new FrameNode(Opcodes.F_SAME,0,null,0,null));m.instructions.insert(ins);n++;}
 if(m.name.equals("drawLens")){for(var i:m.instructions.toArray())if(i instanceof FieldInsnNode f&&f.getOpcode()==Opcodes.GETSTATIC&&f.name.equals("shader")&&i.getNext() instanceof LdcInsnNode l&&l.cst.equals("ScreenSize")){var ins=new InsnList();ins.add(new FieldInsnNode(Opcodes.GETSTATIC,c.name,"shader","Lnet/minecraft/client/renderer/ShaderInstance;"));ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC,"com/tacz/guns/client/renderer/scope/SinglePassOptics","upload","(Lnet/minecraft/client/renderer/ShaderInstance;)V",false));m.instructions.insertBefore(i,ins);n++;}}
}if(n!=1)throw new AssertionError(c.name+" "+n);ClassWriter w=new ClassWriter(ClassWriter.COMPUTE_MAXS);c.accept(w);Files.write(p,w.toByteArray());}}
