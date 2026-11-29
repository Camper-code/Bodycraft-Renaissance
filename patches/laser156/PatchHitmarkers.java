import java.nio.file.*;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
public final class PatchHitmarkers {
 public static void main(String[] args)throws Exception {
  var f=Path.of(args[0]);var n=new ClassNode();new ClassReader(Files.readAllBytes(f)).accept(n,0);int count=0;
  for(var m:n.methods)if(m.name.equals("renderHitMarker")||m.name.equals("markHitTimestamp")||m.name.equals("markHeadShotTimestamp")||m.name.equals("markKillTimestamp")){
   var b=new InsnList();var go=new LabelNode();b.add(new MethodInsnNode(Opcodes.INVOKESTATIC,"com/artem/dryline/client/HitmarkerPolicy","suppressed","()Z",false));b.add(new JumpInsnNode(Opcodes.IFEQ,go));b.add(new MethodInsnNode(Opcodes.INVOKESTATIC,n.name,"resetTimestamps","()V",false));b.add(new InsnNode(Opcodes.RETURN));b.add(go);b.add(new FrameNode(Opcodes.F_SAME,0,null,0,null));m.instructions.insert(b);count++;
  }
  if(count!=4)throw new AssertionError("marker gates "+count);
  var w=new ClassWriter(ClassWriter.COMPUTE_MAXS);n.accept(w);Files.write(f,w.toByteArray());
 }
}
