import java.nio.file.*;import org.objectweb.asm.*;import org.objectweb.asm.tree.*;
public class PatchHandlingLight {
 public static void main(String[] args)throws Exception{
 Path f=Path.of(args[0]);var c=new ClassNode();new ClassReader(Files.readAllBytes(f)).accept(c,0);int count=0;
 if(c.name.endsWith("BodyMotion")){
 for(var m:c.methods)if(m.name.equals("followWeapon"))for(var i:m.instructions.toArray())if(i instanceof LdcInsnNode l&&l.cst instanceof Float v){if(v==1.7f){l.cst=.85f;count++;}if(v==1.1f){l.cst=.55f;count++;}}
 if(count!=2)throw new AssertionError("ADS constants "+count);
 }else if(c.name.endsWith("FieldLamps")){
 for(var m:c.methods)if(m.name.equals("artificial")){
 var b=new InsnList();var go=new LabelNode();b.add(new VarInsnNode(Opcodes.ALOAD,0));b.add(new FieldInsnNode(Opcodes.GETSTATIC,"net/minecraft/world/level/block/Blocks","SHROOMLIGHT","Lnet/minecraft/world/level/block/Block;"));b.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL,"net/minecraft/world/level/block/state/BlockState","is","(Lnet/minecraft/world/level/block/Block;)Z",false));b.add(new JumpInsnNode(Opcodes.IFEQ,go));b.add(new InsnNode(Opcodes.ICONST_1));b.add(new InsnNode(Opcodes.IRETURN));b.add(go);b.add(new FrameNode(Opcodes.F_SAME,0,null,0,null));m.instructions.insert(b);count++;
 }if(count!=1)throw new AssertionError("artificial hooks "+count);
 }else if(c.name.endsWith("QolClient")){
 for(var m:c.methods)if(m.name.equals("minimap"))for(var i:m.instructions.toArray())if(i instanceof MethodInsnNode call&&call.name.equals("setPixelRGBA")){
 var b=new InsnList();b.add(new VarInsnNode(Opcodes.ILOAD,19));b.add(new MethodInsnNode(Opcodes.INVOKESTATIC,"net/campstudio/renaissance/MapMarkers","miniColor","(II)I",false));m.instructions.insertBefore(i,b);count++;
 }if(count!=1)throw new AssertionError("mini pixels "+count);
 }else throw new AssertionError(c.name);
 var w=new ClassWriter(ClassWriter.COMPUTE_MAXS);c.accept(w);Files.write(f,w.toByteArray());
 }
}
