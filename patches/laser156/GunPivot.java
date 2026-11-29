package com.artem.dryline.client;
import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import net.minecraft.util.Mth;
import com.tacz.guns.client.model.BedrockGunModel;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.joml.*;
import java.util.List;
/** Measure receiver/muzzle midpoint in pre-model space, not the player's torso. */
public final class GunPivot {
 private static final Matrix4f inverseHead=new Matrix4f();
 private static final Vector3f center=new Vector3f();
 private static ResourceLocation gun;
 private static boolean sampled,awaiting;
 public static void rotate(PoseStack pose,Quaternionf rotation,float x,float y,float z,LocalPlayer player){
  var held=player.getMainHandItem();var item=IGun.getIGunOrNull(held);
  var id=item==null?null:item.getGunId(held);
  if(!java.util.Objects.equals(gun,id)){gun=id;sampled=false;}
  float reloadWeight=Mth.clamp(BodyMotion.reloadPoseWeight(),0f,1f);
  boolean reload=reloadWeight>0;
  float normalWeight=1f-reloadWeight;
  float ads=(float)Mth.smoothstep(Mth.clamp(IClientPlayerGunOperator.fromLocalPlayer(player).getClientAimingProgress(1f),0f,1f));
  pose.translate(-.08f*(1f-ads)*normalWeight,.12f*(1f-ads)*normalWeight,-.35f*(1f-ads)*normalWeight);
  if(sampled){
   float local=localFraction(rotation)*(1f-ads)*normalWeight;
   // Same total angular orientation; excess rotation is carried by the torso.
   pose.rotateAround(new Quaternionf().slerp(rotation,1f-local),x,y,z);
   pose.rotateAround(new Quaternionf().slerp(rotation,local),center.x,center.y,center.z);
  }else pose.rotateAround(rotation,x,y,z);
  inverseHead.set(pose.last().pose()).invert();awaiting=!reload&&player==Minecraft.getInstance().player;
 }
 public static float localFraction(Quaternionf rotation){
  float angle=2f*(float)java.lang.Math.acos(Mth.clamp(java.lang.Math.abs(rotation.w),0f,1f));
  float start=(float)java.lang.Math.toRadians(4),tail=(float)java.lang.Math.toRadians(4.0/3.0);
  if(angle<=start)return 1f;
  float local=start+tail*(float)-java.lang.Math.expm1(-(angle-start)/tail);
  return Mth.clamp(local/angle,0f,1f);
 }
 private static Vector3f anchor(PoseStack pose,List<BedrockPart> path){
  if(path==null||path.isEmpty())return null;
  pose.pushPose();try{for(var part:path)part.translateAndRotateAndScale(pose);return inverseHead.transformPosition(pose.last().pose().getTranslation(new Vector3f()));}finally{pose.popPose();}
 }
 public static void capture(LocalPlayer player,ItemStack stack,PoseStack pose,BedrockGunModel model){
  if(!awaiting||player!=Minecraft.getInstance().player)return;awaiting=false;
  var item=IGun.getIGunOrNull(stack);if(item==null||!item.getGunId(stack).equals(gun))return;
  Vector3f rear=anchor(pose,model.getIronSightPath()),front=anchor(pose,model.getMuzzleFlashPosPath());
  if(rear==null||front==null)return;
  rear.add(front).mul(.5f);
  if(rear.isFinite()&&rear.lengthSquared()<65536){center.set(rear);sampled=true;}
 }
}
