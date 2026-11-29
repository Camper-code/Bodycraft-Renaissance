package com.tacz.guns.client.renderer.scope;
import com.tacz.guns.api.DefaultAssets;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.api.client.other.KeepingItemRenderer;
import com.tacz.guns.client.event.CameraSetupEvent;
import com.tacz.guns.config.client.RenderConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.minecraft.util.Mth;
/** One CPU world submission; the lens samples the independently rasterized geometry layer 1:1. */
public final class SinglePassOptics {
 private static java.lang.reflect.Field shaderField;
 public static boolean enabled=true; // local QA switch; defaults on, not a game option
 public static long worldFovCalls,lensDraws;
 public static float lastMagnification=1;
 private static boolean ready(){
  if(!enabled||!com.artem.dryline.client.GeometryOptics.available()||!RenderConfig.EXPERIMENTAL_SCOPE_LENS.get())return false;
  try{if(shaderField==null){shaderField=ScopeLensRenderer.class.getDeclaredField("shader");shaderField.setAccessible(true);}return shaderField.get(null)!=null;}catch(ReflectiveOperationException e){return false;}
 }
 private static boolean optical(ItemStack stack){
  var gun=IGun.getIGunOrNull(stack);if(gun==null)return false;
  var id=gun.getAttachmentId(stack,AttachmentType.SCOPE);
  if(DefaultAssets.isEmptyAttachmentId(id))id=gun.getBuiltInAttachmentId(stack,AttachmentType.SCOPE);
  return TimelessAPI.getClientAttachmentIndex(id).map(index->index.isScope()).orElse(false);
 }
 public static boolean keepWorldFov(ViewportEvent.ComputeFov event){
  var mc=Minecraft.getInstance();
  if(!event.usedConfiguredFov()||mc.player==null||event.getCamera().getEntity()!=mc.player||!mc.options.getCameraType().isFirstPerson()||!ready())return false;
  var held=KeepingItemRenderer.getRenderer().getCurrentItem();if(!optical(held))return false;
  CameraSetupEvent.WORLD_FOV_DYNAMICS.update((float)event.getFOV());worldFovCalls++;return true;
 }
 public static float magnification(){
  var mc=Minecraft.getInstance();if(mc.player==null||!ready())return 1;
  var held=KeepingItemRenderer.getRenderer().getCurrentItem();var gun=IGun.getIGunOrNull(held);
  if(gun==null||!optical(held))return 1;
  float zoom=gun.getAimingZoom(held);if(!Float.isFinite(zoom))return 1;
  float partial=mc.getTimer().getGameTimeDeltaPartialTick(false);
  float progress=IClientPlayerGunOperator.fromLocalPlayer(mc.player).getClientAimingProgress(partial);
  return Mth.lerp((float)Mth.smoothstep(Mth.clamp(progress,0,1)),1,Math.max(zoom,1));
 }
 public static void upload(ShaderInstance shader){com.artem.dryline.client.GeometryOptics.lens(shader);lastMagnification=com.artem.dryline.client.GeometryOptics.currentMagnification();lensDraws++;}
}
