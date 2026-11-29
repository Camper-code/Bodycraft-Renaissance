package com.artem.dryline.client;
import net.campstudio.renaissance.WorldHits;import net.minecraft.client.Minecraft;import net.minecraft.world.phys.Vec3;import java.util.*;import net.neoforged.neoforge.common.NeoForge;import net.neoforged.neoforge.client.event.*;
public final class WorldHitMarkers {
 private record Mark(Vec3 point,boolean head,boolean kill,long until){}
 private static final ArrayDeque<Mark> marks=new ArrayDeque<>();private static Object level;
 public static void init(){NeoForge.EVENT_BUS.addListener(WorldHitMarkers::hud);NeoForge.EVENT_BUS.addListener(WorldHitMarkers::logout);}
 public static void clear(){marks.clear();}
 static void logout(ClientPlayerNetworkEvent.LoggingOut e){clear();level=null;}
 public static void receive(WorldHits.Hit p){var mc=Minecraft.getInstance();if(level!=mc.level){clear();level=mc.level;}if(mc.player==null||!LineClient.hasArenaHud()||!QolClient.enabled(1))return;if(marks.size()==8)marks.removeFirst();marks.addLast(new Mark(new Vec3(p.x(),p.y(),p.z()),p.head(),p.kill(),System.nanoTime()+240_000_000L));}
 static void hud(RenderGuiEvent.Post e){var mc=Minecraft.getInstance();if(level!=mc.level||!QolClient.enabled(1)||!LineClient.hasArenaHud()){clear();level=mc.level;return;}long now=System.nanoTime();marks.removeIf(m->m.until<now);if(mc.screen!=null||mc.options.hideGui)return;var g=e.getGuiGraphics();for(var m:marks){Vec3 p=LaserDots.projectHit(m.point);if(p==null||Math.abs(p.x)>1||Math.abs(p.y)>1)continue;int x=(int)Math.round((p.x+1)*g.guiWidth()/2.),y=(int)Math.round((1-p.y)*g.guiHeight()/2.);int alpha=(int)Math.min(255,255.*(m.until-now)/100_000_000.);int color=(alpha<<24)|(m.head?0xff5555:m.kill?0xffd080:0xffffff);for(int n=3;n<7;n++){g.fill(x+n,y+n,x+n+1,y+n+1,color);g.fill(x-n,y+n,x-n+1,y+n+1,color);g.fill(x+n,y-n,x+n+1,y-n+1,color);g.fill(x-n,y-n,x-n+1,y-n+1,color);}}}
}
