package com.artem.dryline.client;

import com.artem.pocketfpv.client.FpvClient;
import com.tacz.guns.api.event.common.GunFireEvent;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.api.item.IGun;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Small render-only bodycam impulse, outside the weapon/camera free-aim deadzone. */
public final class ShotCameraKick {
 private static final double RATE=1.0/.045, IMPULSE=Math.E*RATE;
 private static LocalPlayer subject;
 private static ResourceLocation gun;
 private static long started;
 private static double pitch,pitchVelocity,yaw,yawVelocity,roll,rollVelocity;
 private static int side=1;
 private static boolean registered;
 private ShotCameraKick(){}
 public static void init(){
  if(registered)return;registered=true;
  NeoForge.EVENT_BUS.addListener(ShotCameraKick::fire);
  NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,ShotCameraKick::apply);
 }
 private static boolean valid(Minecraft mc){
  return mc.player!=null&&mc.player.isAlive()&&!mc.player.isSpectator()&&mc.screen==null&&mc.options.getCameraType().isFirstPerson()&&!FpvClient.isPiloting()&&!CameraTransition.isActive();
 }
 private static void clear(){subject=null;gun=null;started=0;pitch=pitchVelocity=yaw=yawVelocity=roll=rollVelocity=0;}
 private static double displacement(double x,double v,double t){return (x+(v+RATE*x)*t)*Math.exp(-RATE*t);}
 private static double velocity(double x,double v,double t){return (v-RATE*(v+RATE*x)*t)*Math.exp(-RATE*t);}
 private static void fire(GunFireEvent e){
  var mc=Minecraft.getInstance();if(!e.getLogicalSide().isClient()||e.getShooter()!=mc.player||!valid(mc)||!LineClient.hasArenaHud())return;
  var igun=IGun.getIGunOrNull(e.getGunItemStack());if(igun==null)return;
  var id=igun.getGunId(e.getGunItemStack());long now=System.nanoTime();
  if(subject!=mc.player||!id.equals(gun)||started==0||(now-started)*1e-9>.8)clear();
  else {
   double t=Math.max(0,(now-started)*1e-9);
   double np=displacement(pitch,pitchVelocity,t),ny=displacement(yaw,yawVelocity,t),nr=displacement(roll,rollVelocity,t);
   pitchVelocity=velocity(pitch,pitchVelocity,t);yawVelocity=velocity(yaw,yawVelocity,t);rollVelocity=velocity(roll,rollVelocity,t);pitch=np;yaw=ny;roll=nr;
  }
  subject=mc.player;gun=id;started=now;side=-side;
  float ads=IClientPlayerGunOperator.fromLocalPlayer(mc.player).getClientAimingProgress(1);
  double scale=1-.35*Math.max(0,Math.min(1,ads));
  pitchVelocity+=.45*IMPULSE*scale;yawVelocity+=.08*IMPULSE*scale*side;rollVelocity+=.15*IMPULSE*scale*side;
 }
 public static void apply(ViewportEvent.ComputeCameraAngles e){
  var mc=Minecraft.getInstance();if(subject==null)return;
  var igun=mc.player==null?null:IGun.getIGunOrNull(mc.player.getMainHandItem());
  if(!valid(mc)||subject!=mc.player||igun==null||!gun.equals(igun.getGunId(mc.player.getMainHandItem()))||ReloadMotion.active()||e.getCamera().getEntity()!=mc.player){clear();return;}
  double t=Math.max(0,(System.nanoTime()-started)*1e-9);if(t>.8){clear();return;}
  e.setPitch(e.getPitch()-(float)Math.clamp(displacement(pitch,pitchVelocity,t),-1,1));
  e.setYaw(e.getYaw()+(float)Math.clamp(displacement(yaw,yawVelocity,t),-.25,.25));
  e.setRoll(e.getRoll()+(float)Math.clamp(displacement(roll,rollVelocity,t),-.35,.35));
 }
}
