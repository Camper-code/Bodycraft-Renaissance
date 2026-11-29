package net.campstudio.renaissance.qa;

import com.artem.dryline.LineNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.lang.reflect.*;
import java.util.*;

/** Isolated test addon only. Never include in a release or owner's live instance. */
@Mod("renaissance_qa")
public final class RuntimeQa {
    static volatile int state;
    static int clientTicks, serverTicks;
    static boolean failed;
    static int enemyTicks;static volatile boolean damageRequested;static net.minecraft.world.entity.LivingEntity target;
    static Class<?> matchClass, lineClass;
    static Object match;
    public RuntimeQa() {
        NeoForge.EVENT_BUS.addListener(this::client);
        NeoForge.EVENT_BUS.addListener(this::server);
        if(Boolean.getBoolean("renaissance.qa.video"))NeoForge.EVENT_BUS.addListener(VideoQa::frame);
    }
    static Object get(Object o, String n) throws Exception {
        Field f = (o instanceof Class<?> c ? c : o.getClass()).getDeclaredField(n);
        f.setAccessible(true); return f.get(o instanceof Class<?> ? null : o);
    }
    static void set(Object o, String n, Object value) throws Exception {
        Field f = (o instanceof Class<?> c ? c : o.getClass()).getDeclaredField(n);
        f.setAccessible(true); f.set(o instanceof Class<?> ? null : o, value);
    }
    static Object invoke(Object o, String n, Object... args) throws Exception {
        for (Method m : (o instanceof Class<?> c ? c : o.getClass()).getDeclaredMethods()) {
            if (!m.getName().equals(n) || m.getParameterCount() != args.length) continue;
            m.setAccessible(true); return m.invoke(o instanceof Class<?> ? null : o, args);
        }
        throw new NoSuchMethodException(n);
    }
    static void check(boolean yes, String message) {
        if (!yes) throw new AssertionError(message);
        System.out.println("[Renaissance QA] PASS " + message);
    }
    static void failure(Throwable e) {
        failed = true; e.printStackTrace();
        System.err.println("[Renaissance QA] FAILED state=" + state);
    }
    void server(ServerTickEvent.Post event) {
        if(state==20&&Boolean.getBoolean("renaissance.qa.combat")){try{
            var server=event.getServer();var p=server.getPlayerList().getPlayers().getFirst();
            net.campstudio.renaissance.QolMod.change(p,31);
            target=com.artem.dryline.Match.testGuard(new Vec3(p.getX()-1.3,p.getY(),p.getZ()+7),180);
            ((net.minecraft.world.entity.Mob)target).setNoAi(true);target.setPos(p.getX()-1.3,p.getY(),p.getZ()+7);
            var ally=com.artem.dryline.Match.testGuard(new Vec3(p.getX()+1.8,p.getY(),p.getZ()+7),180);ally.setNoAi(true);ally.setPos(p.getX()+1.8,p.getY(),p.getZ()+7);
            if(p.getTeam()!=null)server.getScoreboard().addPlayerToTeam(ally.getScoreboardName(),(net.minecraft.world.scores.PlayerTeam)p.getTeam());

            p.getInventory().add(new net.minecraft.world.item.ItemStack(com.artem.dryline.ArmorPlates.ARMOR_PLATE.get(),3));
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.item.ItemStack(com.artem.pocketfpv.PocketFpv.OPEN_DRONE.get()));
            state=30;
        }catch(Exception ex){failure(ex);}}
        if(state==30&&damageRequested){
            var p=event.getServer().getPlayerList().getPlayers().getFirst();
            target.hurt(p.damageSources().playerAttack(p),1);damageRequested=false;
        }
        if(state==20){try{
            var server=event.getServer();var p=server.getPlayerList().getPlayers().getFirst();
            server.setUsesAuthentication(false);
            ((net.minecraft.client.server.IntegratedServer)server).publishServer(net.minecraft.world.level.GameType.ADVENTURE,false,25566);
            System.out.println("[Renaissance QA] LAN READY localhost:25566");state=21;
        }catch(Exception ex){failure(ex);}}
        if(state==21&&java.nio.file.Files.exists(java.nio.file.Path.of("/tmp/bodycraft-map/guest-denied.txt"))){
            net.campstudio.renaissance.QolMod.change(event.getServer().getPlayerList().getPlayers().getFirst(),5);state=22;
        }
        if(state>=12 && state<20&&!event.getServer().getPlayerList().getPlayers().isEmpty())try{LightingQa.server(event.getServer().getPlayerList().getPlayers().getFirst());}catch(Exception ex){failure(ex);}
        if (failed || state > 5 || event.getServer().getPlayerList().getPlayers().isEmpty()) return;
        try {
            if (matchClass == null) {
                matchClass = Class.forName("com.artem.dryline.Match");
                lineClass = Class.forName("com.artem.dryline.DeepLine");
            }
            match = get(matchClass, "active");
            if (match == null) return;
            if (state == 0 && ++serverTicks > 100) {
                set(match, "mode", LineNetwork.Mode.DEEP_LINE);
                invoke(match, "sendAll"); state = 1;
            }
            if (state == 3) {
                ServerPlayer player = event.getServer().getPlayerList().getPlayers().getFirst();
                net.campstudio.renaissance.QolMod.change(player,31);
                check(net.campstudio.renaissance.QolMod.flags(player.server)==31,"host flags persisted");
                int[] codes = {0,1,2,110,120,130};
                for (int type = 0; type < (Boolean.getBoolean("renaissance.qa.fast")?0:6); type++) {
                    System.setProperty("renaissance.qa.type", Integer.toString(type));
                    Object run = invoke(lineClass, "create", get(match,"arena"), List.of(player), get(match,"difficulty"), 0, 1);
                    check(run != null, "type " + type + " generated");
                    check(((Number)invoke(run,"sectorCode")).intValue() == codes[type], "type " + type + " unified HUD code");
                    check(get(run,"exit") != null && !((List<?>)get(run,"starts")).isEmpty(), "type " + type + " spawn and exit");
                    check(!((List<?>)get(run,"enemies")).isEmpty(), "type " + type + " enemy markers");
                    System.out.println("[Renaissance QA] type="+type+" rooms="+((List<?>)get(run,"rooms")).size()+" areas="+((List<?>)get(run,"areas")).size());
                }
                System.clearProperty("renaissance.qa.type");
                set(match,"sectorCount",5);
                invoke(match,"startRound");
                check(get(match,"deepLine") != null, "normal match start creates unified run");
                state=4; serverTicks=0;
            }
            if (state == 5 && ++serverTicks > 200) {
                Object run = get(match,"deepLine");
                ServerPlayer player = event.getServer().getPlayerList().getPlayers().getFirst();
                check(((Number)get(match,"phase")).intValue()==1, "actual live combat phase reached");
                check(((Set<?>)get(run,"party")).contains(player.getUUID()), "player belongs to run");
                // Verify the real extraction path increments the sector and builds its successor.
                net.minecraft.core.BlockPos exit=(net.minecraft.core.BlockPos)get(run,"exit");
                Vec3 pos=Vec3.atBottomCenterOf(exit);
                player.teleportTo(player.serverLevel(),pos.x,pos.y,pos.z,player.getYRot(),0);
                set(run,"extractionAt",0L);
                invoke(run,"tick");
                check(((Number)get(run,"sector")).intValue()==1, "extraction enters next independent sector");
                check(get(run,"exit")!=null, "next sector has exit");
                state=6;
            }
        } catch (Throwable e) { failure(e); }
    }
    void client(ClientTickEvent.Post event) {
        Minecraft mc=Minecraft.getInstance();
        if (failed || mc.player==null || mc.level==null) return;
        if(mc.player.getName().getString().equals("RenaissanceGuest")){try{GuestQa.client(mc);}catch(Exception ex){failure(ex);}return;}
        try {
            if(state>=12&&state<20){if(Boolean.getBoolean("renaissance.qa.video"))VideoQa.client(mc);else LightingQa.client(mc);return;}
            if(state==30&&++enemyTicks>30){
                Object subjects=get(Class.forName("com.artem.dryline.client.EnemyFrames"),"subjects");
                if(!((java.util.List<?>)subjects).isEmpty()&&!damageRequested){
                    check(true,"enemy frame captured with shared LOS/projection");damageRequested=true;
                }
                if(((Number)get(com.artem.dryline.client.QolClient.class,"hitUntil")).longValue()>System.nanoTime()){
                    check(true,"actual damage delivered hitmarker packet");
                    Screenshot.grab(mc.gameDirectory,"renaissance-combat-layout144.png",mc.getMainRenderTarget(),m->System.out.println("[Renaissance QA] screenshot "+m.getString()));
                    state=31;System.out.println("[Renaissance QA] COMBAT LAYOUT COMPLETE");
                }
                return;
            }
            if (state==1) {
                Class<?> client=Class.forName("com.artem.dryline.client.LineClient");
                Object status=invoke(client,"currentStatus");
                if(status==null || ((LineNetwork.Status)status).mode()!=LineNetwork.Mode.DEEP_LINE) return;
                Class<?> screen=Class.forName("com.artem.dryline.client.OperationsScreen");
                set(screen,"modeSettings",true);
                Constructor<?> ctor=screen.getDeclaredConstructors()[0];ctor.setAccessible(true);
                Object ui=ctor.newInstance(status); set(ui,"tab",0);
                mc.setScreen((Screen)ui); state=2;clientTicks=0;
            }
            if(state==2) for(var child:mc.screen.children()) if(child instanceof Button b && b.getMessage().getString().equals("Start match")) b.setFocused(true);
            if(state==2 && ++clientTicks>40) {
                List<String> buttons=mc.screen.children().stream().filter(x->x instanceof Button).map(x->((Button)x).getMessage().getString()).toList();
                System.out.println("[Renaissance QA] buttons="+buttons);
                check(buttons.stream().noneMatch(x->x.contains("Random operation")||x.contains("Random sectors")||x.equals("Deep Line")),"operation selector absent from UI");
                check(buttons.stream().anyMatch(x->x.toLowerCase(Locale.ROOT).contains("sectors")),"sector count control retained");
                Screenshot.grab(mc.gameDirectory,"renaissance-menu.png",mc.getMainRenderTarget(),m->System.out.println("[Renaissance QA] screenshot "+m.getString()));
                mc.setScreen(null); state=3;
            }
            if(state==4 && Boolean.getBoolean("renaissance.qa.map") && clientTicks==99) {
                Class<?> map=Class.forName("com.artem.dryline.client.DeepLineMap");
                Object sector=get(map,"sector"); check(sector!=null,"live map packet received");
                int width=(int)get(sector,"width"),depth=(int)get(sector,"depth");
                int level=((Number)invoke(sector,"levelAt",mc.player.getY())).intValue();
                byte[] cells=((byte[][])get(sector,"terrain"))[level];
                // Isolated colour fixture on real map texture; no owner world is used.
                int ox=width/2-7,oz=depth/2-4;
                for(int z=0;z<9;z++)for(int x=0;x<15;x++)cells[ox+x+(oz+z)*width]=1;
                cells[ox+3+(oz+4)*width]=7;cells[ox+7+(oz+4)*width]=4;
                cells[ox+9+(oz+4)*width]=5;cells[ox+12+(oz+4)*width]=6;
                set(sector,"paintedVersion",-1);invoke(sector,"paint",level);
                Object image=invoke(get(sector,"texture"),"getPixels");
                check(((Number)invoke(image,"getPixelRGBA",ox+3,oz+4)).intValue()==-1,"chest white texture pixel");
                check(((Number)invoke(image,"getPixelRGBA",ox+2,oz+3)).intValue()==-1,"chest 1px diagonal outline");
                check(((Number)invoke(image,"getPixelRGBA",ox+1,oz+4)).intValue()!=-1,"outline stops after 1px");
                check(((Number)invoke(image,"getPixelRGBA",ox+7,oz+4)).intValue()==0xffd0e040,"closed door turquoise ABGR");
                check(((Number)invoke(image,"getPixelRGBA",ox+9,oz+4)).intValue()==0xffd0e040,"open door turquoise ABGR");
                check(invoke(image,"getPixelRGBA",ox+12,oz+4).equals(invoke(image,"getPixelRGBA",ox+12,oz+3)),"height changes same ink as floor");
                image.getClass().getMethod("writeToFile",java.nio.file.Path.class).invoke(image,java.nio.file.Path.of("/tmp/bodycraft-map/map-texture.png"));
                Class<?> screen=Class.forName("com.artem.dryline.client.OperationsScreen");
                Constructor<?> ctor=screen.getDeclaredConstructors()[0];ctor.setAccessible(true);
                Object ui=ctor.newInstance(invoke(Class.forName("com.artem.dryline.client.LineClient"),"currentStatus"));
                set(ui,"tab",7);mc.setScreen((Screen)ui);state=8;clientTicks=0;
            }
            if(state==8 && ++clientTicks>40) {
                Screenshot.grab(mc.gameDirectory,"renaissance-map144.png",mc.getMainRenderTarget(),m->System.out.println("[Renaissance QA] screenshot "+m.getString()));
                check(com.artem.dryline.client.QolClient.flags==31,"host flags synchronized to client");
                Class<?> q=Class.forName("com.artem.dryline.client.QolClient$QolScreen");Constructor<?> ctor=q.getDeclaredConstructors()[0];ctor.setAccessible(true);
                mc.setScreen((Screen)ctor.newInstance(mc.screen));state=10;clientTicks=0;
            }
            if(state==10 && ++clientTicks>40){
                check(mc.screen.children().stream().filter(b->b instanceof Button).count()==6,"five QoL toggles plus Back");
                Screenshot.grab(mc.gameDirectory,"renaissance-qol144.png",mc.getMainRenderTarget(),m->System.out.println("[Renaissance QA] screenshot "+m.getString()));
                mc.setScreen(null);com.artem.dryline.client.QolClient.hit();state=11;clientTicks=0;
            }
            if(state==11 && ++clientTicks>2){
                Screenshot.grab(mc.gameDirectory,"renaissance-minimap144.png",mc.getMainRenderTarget(),m->System.out.println("[Renaissance QA] screenshot "+m.getString()));
                System.out.println("[Renaissance QA] MAP QOL COMPLETE");state=12;
            }
            if(state==4 && ++clientTicks>100) {
                Screenshot.grab(mc.gameDirectory,"renaissance-game.png",mc.getMainRenderTarget(),m->System.out.println("[Renaissance QA] screenshot "+m.getString()));
                state=5;
            }
            if(state==6 && ++clientTicks>180) {
                Screenshot.grab(mc.gameDirectory,"renaissance-transition.png",mc.getMainRenderTarget(),m->System.out.println("[Renaissance QA] screenshot "+m.getString()));
                System.out.println("[Renaissance QA] COMPLETE"); state=7;
            }
        } catch(Throwable e) {failure(e);}
    }
}
