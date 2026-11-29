import java.nio.file.*;import org.objectweb.asm.*;import org.objectweb.asm.tree.*;
public class PatchTabletQol {
 public static void main(String[]args)throws Exception{var f=Path.of(args[0]);var c=new ClassNode();new ClassReader(Files.readAllBytes(f)).accept(c,0);String helper="com/artem/dryline/client/QolTabletPage";int count=0;
 for(var m:c.methods){
 if(c.name.endsWith("QolClient")&&m.name.equals("settings")){m.instructions.clear();m.tryCatchBlocks.clear();if(m.localVariables!=null)m.localVariables.clear();m.instructions.add(new VarInsnNode(Opcodes.ALOAD,0));m.instructions.add(new MethodInsnNode(Opcodes.INVOKESTATIC,helper,"entry","(Ljava/lang/Object;)V",false));m.instructions.add(new InsnNode(Opcodes.RETURN));count++;}
 if(c.name.endsWith("OperationsScreen")){
  if(m.name.equals("arrangeSettings")||m.name.equals("settingsPage")){
   var b=new InsnList();var go=new LabelNode();b.add(new VarInsnNode(Opcodes.ALOAD,0));if(m.name.equals("settingsPage"))b.add(new VarInsnNode(Opcodes.ALOAD,1));b.add(new MethodInsnNode(Opcodes.INVOKESTATIC,helper,m.name.equals("settingsPage")?"display":"arrange",m.name.equals("settingsPage")?"(Ljava/lang/Object;Lnet/minecraft/client/gui/GuiGraphics;)Z":"(Ljava/lang/Object;)Z",false));b.add(new JumpInsnNode(Opcodes.IFEQ,go));b.add(new InsnNode(Opcodes.RETURN));b.add(go);b.add(new FrameNode(Opcodes.F_SAME,0,null,0,null));m.instructions.insert(b);count++;
  }
  if(m.name.equals("switchSection")){var b=new InsnList();b.add(new VarInsnNode(Opcodes.ALOAD,0));b.add(new MethodInsnNode(Opcodes.INVOKESTATIC,helper,"reset","(Ljava/lang/Object;)V",false));m.instructions.insert(b);count++;}
  if(m.name.equals("tick")){for(var i:m.instructions.toArray())if(i.getOpcode()==Opcodes.RETURN){var b=new InsnList();b.add(new VarInsnNode(Opcodes.ALOAD,0));b.add(new MethodInsnNode(Opcodes.INVOKESTATIC,helper,"tick","(Ljava/lang/Object;)V",false));m.instructions.insertBefore(i,b);}count++;}
  if(m.name.equals("keyPressed")){var b=new InsnList();var go=new LabelNode();b.add(new VarInsnNode(Opcodes.ALOAD,0));b.add(new VarInsnNode(Opcodes.ILOAD,1));b.add(new MethodInsnNode(Opcodes.INVOKESTATIC,helper,"key","(Ljava/lang/Object;I)Z",false));b.add(new JumpInsnNode(Opcodes.IFEQ,go));b.add(new InsnNode(Opcodes.ICONST_1));b.add(new InsnNode(Opcodes.IRETURN));b.add(go);b.add(new FrameNode(Opcodes.F_SAME,0,null,0,null));m.instructions.insert(b);count++;}
 }
 }if(count!=(c.name.endsWith("QolClient")?1:5))throw new AssertionError("tablet hooks "+count);var w=new ClassWriter(ClassWriter.COMPUTE_MAXS);c.accept(w);Files.write(f,w.toByteArray());
 }
}
