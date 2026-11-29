package com.artem.dryline.client;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
/** Retain the original gun/camera angular lag in ADS (owner 41626). */
public final class AdsAlignment {
 public static void align(Quaternionf correction,float ads,boolean reload){/* Original correction retained. */}
 public static Vec3 direction(float pitch,float yaw,LivingEntity entity,float tick,float cameraPitch,float cameraYaw){
  return Vec3.directionFromRotation(pitch,yaw);
 }
}
