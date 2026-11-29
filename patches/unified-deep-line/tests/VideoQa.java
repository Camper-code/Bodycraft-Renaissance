package net.campstudio.renaissance.qa;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Records actual framebuffer frames; never included in distributed game. */
public final class VideoQa {
 static int phase,ticks,frame;
 static long next,last,start;
 static volatile boolean reloaded;
 static final AtomicInteger pending=new AtomicInteger();
 static final ExecutorService writer=Executors.newFixedThreadPool(2,r->{Thread t=new Thread(r,"LightingCapture");t.setDaemon(true);return t;});
 static final List<String> times=new ArrayList<>();
 static final Path ROOT=Path.of(System.getProperty("renaissance.qa.video.root","/tmp/bodycraft-light-video"));
 static Class<?> lighting,lamps;
 static void client(Minecraft mc)throws Exception{
  if(phase==0){
   lighting=Class.forName("com.artem.dryline.client.FieldLighting");lamps=Class.forName("com.artem.dryline.client.FieldLamps");
   if(Boolean.getBoolean("renaissance.qa.video.strong"))System.setProperty("renaissance.light.qa.disable","true");
   LightingQa.scene=1;mc.getWindow().setWindowed(640,360);phase=1;
  }
  mc.setScreen(null);mc.options.hideGui=true;mc.player.setYRot(0);mc.player.setXRot(0);
  ((ModConfigSpec.DoubleValue)RuntimeQa.get(lighting,"GRADE")).set(.75);
  RuntimeQa.set(lamps,"enabled",true);((Set<?>)RuntimeQa.get(lighting,"ENABLED")).clear();
  if(phase==1&&LightingQa.scene==2&&++ticks>100){begin(2);}
  if(phase==3&&pending.get()==0){
   Files.write(ROOT.resolve("before-times.csv"),times);times.clear();
   if(Boolean.getBoolean("renaissance.qa.video.strong")){
    System.setProperty("renaissance.light.qa.disable","false");phase=4;reloaded=true;
   }else{var repo=mc.getResourcePackRepository();repo.reload();List<String> ids=new ArrayList<>(repo.getSelectedIds());ids.add("file/vanilla-block-light");repo.setSelected(ids);phase=4;
   mc.reloadResourcePacks().thenRunAsync(()->{try{RuntimeQa.invoke(lighting,"clear");reloaded=true;}catch(Exception e){RuntimeQa.failure(e);}},mc);}
  }
  if(phase==4&&reloaded&&++ticks>70)begin(5);
  if(phase==6&&pending.get()==0){
   Files.write(ROOT.resolve("after-times.csv"),times);phase=7;RuntimeQa.state=40;
   System.out.println("[Video QA] COMPLETE before+after exposure=.75 lamps=true camera="+mc.player.position());
  }
 }
 static void begin(int nextPhase)throws Exception{
  phase=nextPhase;frame=0;ticks=0;start=System.nanoTime();next=start;last=start;
  Files.createDirectories(ROOT.resolve(phase==2?"before":"after"));
 }
 public static void frame(RenderFrameEvent.Post e){
  if(phase!=2&&phase!=5)return;
  long now=System.nanoTime();if(now<next)return;next=now+50_000_000L;
  var mc=Minecraft.getInstance();
  try{
   RuntimeQa.check(mc.player.position().distanceTo(new net.minecraft.world.phys.Vec3(LightingQa.originX+4.5,LightingQa.originY+1,LightingQa.originZ+3.5))<.2,"video camera fixed");
   var image=Screenshot.takeScreenshot(mc.getMainRenderTarget());
   if(frame==0)System.out.println("[Video QA] phase="+phase+" framebuffer="+image.getWidth()+"x"+image.getHeight());
   Path path=ROOT.resolve(phase==2?"before":"after").resolve(String.format("%05d.png",frame));
   var lightPixels=(com.mojang.blaze3d.platform.NativeImage)RuntimeQa.get(mc.gameRenderer.lightTexture(),"lightPixels");
   times.add(frame+","+(now-start)+","+mc.player.getX()+","+mc.player.getY()+","+mc.player.getZ()+","+mc.player.getYRot()+","+Integer.toUnsignedString(lightPixels.getPixelRGBA(6,0))+","+Integer.toUnsignedString(lightPixels.getPixelRGBA(10,0))+","+Integer.toUnsignedString(lightPixels.getPixelRGBA(14,0)));
   pending.incrementAndGet();writer.submit(()->{try{image.writeToFile(path);}catch(Exception ex){RuntimeQa.failure(ex);}finally{image.close();pending.decrementAndGet();}});
   frame++;if(now-start>=8_000_000_000L){phase=phase==2?3:6;ticks=0;}
  }catch(Exception ex){RuntimeQa.failure(ex);phase=9;}
 }
}
