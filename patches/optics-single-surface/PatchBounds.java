import org.objectweb.asm.*;import org.objectweb.asm.tree.*;import java.nio.file.*;
public class PatchBounds {
 public static void main(String[] args)throws Exception {
  Path p=Path.of(args[0]);ClassNode c=new ClassNode();new ClassReader(Files.readAllBytes(p)).accept(c,0);int n=0;
  for(var m:c.methods)if(m.name.equals("drawLens")){
   var ins=new InsnList();ins.add(new VarInsnNode(Opcodes.ALOAD,0));ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC,"com/artem/dryline/client/GeometryOptics","captureLens","(Ljava/lang/Object;)V",false));ins.add(new VarInsnNode(Opcodes.ALOAD,3));ins.add(new VarInsnNode(Opcodes.ILOAD,1));ins.add(new VarInsnNode(Opcodes.ILOAD,2));ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC,"com/artem/dryline/client/GeometryOptics","captureContour","(Ljava/lang/Object;II)V",false));m.instructions.insert(ins);n++;
  }
  for(var m:c.methods)if(m.name.equals("buildSurface")){
   var ins=new InsnList();
   var normal=new LabelNode();ins.add(new VarInsnNode(Opcodes.ALOAD,0));ins.add(new VarInsnNode(Opcodes.ALOAD,1));ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC,"com/artem/dryline/client/GeometryOptics","fullSurface","(Lcom/mojang/blaze3d/vertex/ByteBufferBuilder;Lorg/joml/Matrix4f;)Lcom/mojang/blaze3d/vertex/MeshData;",false));ins.add(new InsnNode(Opcodes.DUP));ins.add(new JumpInsnNode(Opcodes.IFNULL,normal));ins.add(new InsnNode(Opcodes.ARETURN));ins.add(normal);ins.add(new FrameNode(Opcodes.F_SAME1,0,null,1,new Object[]{"com/mojang/blaze3d/vertex/MeshData"}));ins.add(new InsnNode(Opcodes.POP));
   ins.add(new VarInsnNode(Opcodes.ALOAD,1));ins.add(new VarInsnNode(Opcodes.FLOAD,2));ins.add(new VarInsnNode(Opcodes.FLOAD,3));ins.add(new VarInsnNode(Opcodes.FLOAD,4));ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC,"com/artem/dryline/client/GeometryOptics","captureSurface","(Lorg/joml/Matrix4f;FFF)V",false));m.instructions.insert(ins);n++;
  }
  if(n!=2)throw new AssertionError("lens hook count "+n);ClassWriter w=new ClassWriter(ClassWriter.COMPUTE_MAXS);c.accept(w);Files.write(p,w.toByteArray());
 }
}
