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
    static Class<?> matchClass, lineClass;
    static Object match;
    public RuntimeQa() {
        NeoForge.EVENT_BUS.addListener(this::client);
        NeoForge.EVENT_BUS.addListener(this::server);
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
                int[] codes = {0,1,2,110,120,130};
                for (int type = 0; type < 6; type++) {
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
        try {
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
