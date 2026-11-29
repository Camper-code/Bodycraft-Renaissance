import org.objectweb.asm.*;import org.objectweb.asm.tree.*;import java.nio.file.*;
/** Capture existing CPU-projected mask vertices, without an extra draw/readback. */
public final class PatchApertureGeometry {
 public static void main(String[] args)throws Exception {
  Path p=Path.of(args[0]);ClassNode c=new ClassNode();new ClassReader(Files.readAllBytes(p)).accept(c,0);int count=0;
  for(var m:c.methods){
   if(c.name.endsWith("$Bounds")&&m.name.equals("<init>"))for(var i:m.instructions.toArray())if(i.getOpcode()==Opcodes.RETURN){var x=new InsnList();x.add(new VarInsnNode(Opcodes.ALOAD,0));x.add(new MethodInsnNode(Opcodes.INVOKESTATIC,"com/artem/dryline/client/GeometryOptics","beginBounds","(Ljava/lang/Object;)V",false));m.instructions.insertBefore(i,x);count++;}
   if(c.name.endsWith("$Bounds")&&m.name.equals("addVertex"))for(var i:m.instructions.toArray())if(i instanceof VarInsnNode v&&v.getOpcode()==Opcodes.FSTORE&&v.var==5){var x=new InsnList();x.add(new VarInsnNode(Opcodes.ALOAD,0));x.add(new VarInsnNode(Opcodes.FLOAD,4));x.add(new VarInsnNode(Opcodes.FLOAD,5));x.add(new MethodInsnNode(Opcodes.INVOKESTATIC,"com/artem/dryline/client/GeometryOptics","recordBounds","(Ljava/lang/Object;FF)V",false));m.instructions.insert(i,x);count++;}
   if(c.name.endsWith("$Lens")&&m.name.equals("<init>"))for(var i:m.instructions.toArray())if(i.getOpcode()==Opcodes.RETURN){var x=new InsnList();x.add(new VarInsnNode(Opcodes.ALOAD,0));x.add(new VarInsnNode(Opcodes.ALOAD,6));x.add(new MethodInsnNode(Opcodes.INVOKESTATIC,"com/artem/dryline/client/GeometryOptics","linkBounds","(Ljava/lang/Object;Ljava/lang/Object;)V",false));m.instructions.insertBefore(i,x);count++;}
  }
  int expected=c.name.endsWith("$Bounds")?2:1;if(count!=expected)throw new AssertionError(c.name+" hooks="+count);
  ClassWriter w=new ClassWriter(ClassWriter.COMPUTE_MAXS);c.accept(w);Files.write(p,w.toByteArray());
 }
}
