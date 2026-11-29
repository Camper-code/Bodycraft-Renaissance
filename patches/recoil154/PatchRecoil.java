import java.nio.file.*;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
/** Scale native per-shot spline amplitudes, not timing, aim/attachment modifiers or animation. */
public final class PatchRecoil {
 public static void main(String[] args)throws Exception {
  var file=Path.of(args[0]);var node=new ClassNode();new ClassReader(Files.readAllBytes(file)).accept(node,0);
  if(node.name.equals("com/artem/dryline/BarrelAim")){
   int count=0;for(var m:node.methods)if(m.name.equals("spread"))for(var i:m.instructions.toArray())if(i.getOpcode()==Opcodes.FRETURN){var ins=new InsnList();ins.add(new LdcInsnNode(.85f));ins.add(new InsnNode(Opcodes.FMUL));m.instructions.insertBefore(i,ins);count++;}
   if(count!=2)throw new AssertionError("spread returns "+count);write(file,node);return;
  }
  if(node.name.equals("com/artem/dryline/client/QolClient")){
   int count=0;for(var m:node.methods)if(m.name.equals("init"))for(var i:m.instructions.toArray())if(i.getOpcode()==Opcodes.RETURN){m.instructions.insertBefore(i,new MethodInsnNode(Opcodes.INVOKESTATIC,"com/artem/dryline/client/ShotCameraKick","init","()V",false));count++;}
   if(count!=1)throw new AssertionError("client init returns "+count);write(file,node);return;
  }
  if(!node.name.equals("com/tacz/guns/client/event/CameraSetupEvent"))throw new AssertionError(node.name);
  int pitch=0,yaw=0;
  for(var method:node.methods)if(method.name.equals("initialCameraRecoil"))
   for(var instruction:method.instructions.toArray())if(instruction instanceof MethodInsnNode call && call.owner.equals("com/tacz/guns/resource/pojo/data/gun/GunRecoil") && call.desc.equals("(F)Lorg/apache/commons/math3/analysis/polynomials/PolynomialSplineFunction;")) {
    if(call.name.equals("genPitchSplineFunction"))pitch++;
    else if(call.name.equals("genYawSplineFunction"))yaw++;
    else continue;
    var scale=new InsnList();scale.add(new LdcInsnNode(1.4f));scale.add(new InsnNode(Opcodes.FMUL));method.instructions.insertBefore(call,scale);
   }
  if(pitch!=1||yaw!=1)throw new AssertionError("Unexpected recoil hooks: "+pitch+"/"+yaw);
  write(file,node);
 }
 private static void write(Path file,ClassNode node)throws Exception{var writer=new ClassWriter(ClassWriter.COMPUTE_MAXS);node.accept(writer);Files.write(file,writer.toByteArray());}
}
