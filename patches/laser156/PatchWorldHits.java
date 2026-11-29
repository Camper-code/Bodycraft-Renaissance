import java.nio.file.*;import org.objectweb.asm.*;import org.objectweb.asm.tree.*;
public class PatchWorldHits {
 public static void main(String[] args)throws Exception{var f=Path.of(args[0]);var c=new ClassNode();new ClassReader(Files.readAllBytes(f)).accept(c,0);int count=0;
 if(c.name.endsWith("EntityKineticBullet")){
 for(var m:c.methods)if(m.name.equals("onHitEntity")){
 var b=new InsnList();b.add(new VarInsnNode(Opcodes.ALOAD,0));b.add(new VarInsnNode(Opcodes.ALOAD,1));b.add(new MethodInsnNode(Opcodes.INVOKESTATIC,"net/campstudio/renaissance/WorldHits","begin","(Lcom/tacz/guns/entity/EntityKineticBullet;Lcom/tacz/guns/util/TacHitResult;)V",false));m.instructions.insert(b);
 for(var i:m.instructions.toArray())if(i.getOpcode()==Opcodes.RETURN){var end=new InsnList();end.add(new VarInsnNode(Opcodes.ALOAD,0));end.add(new VarInsnNode(Opcodes.ALOAD,1));end.add(new MethodInsnNode(Opcodes.INVOKESTATIC,"net/campstudio/renaissance/WorldHits","end","(Lcom/tacz/guns/entity/EntityKineticBullet;Lcom/tacz/guns/util/TacHitResult;)V",false));m.instructions.insertBefore(i,end);}count++;
 }if(count!=1)throw new AssertionError("collision methods "+count);
 }else if(c.name.endsWith("QolMod")){
 for(var m:c.methods)if(m.name.equals("register"))for(var i:m.instructions.toArray())if(i.getOpcode()==Opcodes.RETURN){var b=new InsnList();b.add(new VarInsnNode(Opcodes.ALOAD,1));b.add(new MethodInsnNode(Opcodes.INVOKESTATIC,"net/campstudio/renaissance/WorldHits","register","(Lnet/neoforged/neoforge/network/event/RegisterPayloadHandlersEvent;)V",false));m.instructions.insertBefore(i,b);count++;}if(count!=1)throw new AssertionError("payload registration "+count);
 }else if(c.name.endsWith("QolClient")){
 for(var m:c.methods){if(m.name.equals("init"))for(var i:m.instructions.toArray())if(i.getOpcode()==Opcodes.RETURN){m.instructions.insertBefore(i,new MethodInsnNode(Opcodes.INVOKESTATIC,"com/artem/dryline/client/WorldHitMarkers","init","()V",false));count++;}
 if(m.name.equals("hit")){var b=new InsnList();var go=new LabelNode();b.add(new MethodInsnNode(Opcodes.INVOKESTATIC,"com/artem/dryline/client/LineClient","hasArenaHud","()Z",false));b.add(new JumpInsnNode(Opcodes.IFEQ,go));b.add(new InsnNode(Opcodes.RETURN));b.add(go);b.add(new FrameNode(Opcodes.F_SAME,0,null,0,null));m.instructions.insert(b);count++;}
 if(m.name.equals("receive"))for(var i:m.instructions.toArray())if(i.getOpcode()==Opcodes.RETURN){m.instructions.insertBefore(i,new MethodInsnNode(Opcodes.INVOKESTATIC,"com/artem/dryline/client/WorldHitMarkers","clear","()V",false));count++;}}
 if(count!=3)throw new AssertionError("client hooks "+count);
 }else throw new AssertionError(c.name);
 var w=new ClassWriter(ClassWriter.COMPUTE_MAXS);c.accept(w);Files.write(f,w.toByteArray());
 }
}
