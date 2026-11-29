package com.artem.dryline.client;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
/** While ADS is held, retain TaCZ's camera-relative sight alignment. No forced ADS input. */
public final class AdsAlignment {
 private static final Quaternionf IDENTITY=new Quaternionf();
 public static void align(Quaternionf correction,float ads,boolean reload){
  if(!reload&&ads>0)correction.slerp(IDENTITY,(float)Mth.smoothstep(Mth.clamp(ads,0f,1f)));
 }
 public static Vec3 direction(float pitch,float yaw,LivingEntity entity,float tick,float cameraPitch,float cameraYaw){
  var player=Minecraft.getInstance().player;
  if(entity==player&&!ReloadMotion.active()){
   float ads=IClientPlayerGunOperator.fromLocalPlayer(player).getClientAimingProgress(tick);
   float blend=(float)Mth.smoothstep(Mth.clamp(ads,0f,1f));
   pitch=Mth.lerp(blend,pitch,cameraPitch);yaw=Mth.rotLerp(blend,yaw,cameraYaw);
  }
  return Vec3.directionFromRotation(pitch,yaw);
 }
}
