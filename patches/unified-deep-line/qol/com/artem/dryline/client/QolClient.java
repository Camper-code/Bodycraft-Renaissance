package com.artem.dryline.client;

import net.campstudio.renaissance.QolMod;
import com.artem.dryline.LineNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import com.mojang.math.Axis;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.network.PacketDistributor;
import java.lang.reflect.*;
import java.util.*;

public final class QolClient {
    public static volatile int flags=QolMod.DEFAULT;
    private static boolean synced;
    private static long hitUntil;
    private static Object lastSector;
    private static net.minecraft.client.renderer.texture.DynamicTexture miniTexture;
    private static int miniVersion=-1,miniLevel=-1;
    private static boolean miniDrawing;
    private static final ResourceLocation MINI_TEXTURE=ResourceLocation.fromNamespaceAndPath("renaissance_qol","minimap");
    private static final Set<Integer> visited=new HashSet<>();
    public static void init(){
        NeoForge.EVENT_BUS.addListener(QolClient::tick);
        NeoForge.EVENT_BUS.addListener(QolClient::hud);
        NeoForge.EVENT_BUS.addListener(QolClient::logout);
    }
    public static void receive(int f){flags=f&31;synced=true;}
    public static boolean enabled(int bit){return synced&&(flags&bit)!=0;}
    public static boolean enemyFramesActive(){return enabled(QolMod.ENEMIES)&&LineClient.teamFramesActive();}
    public static void hit(){if(enabled(QolMod.HIT))hitUntil=System.nanoTime()+180_000_000L;}
    static void logout(ClientPlayerNetworkEvent.LoggingOut e){flags=QolMod.DEFAULT;synced=false;hitUntil=0;lastSector=null;visited.clear();if(miniTexture!=null){miniTexture.close();miniTexture=null;}miniVersion=-1;}
    static Object field(Object o,String n){
        try{Field f=(o instanceof Class<?> c?c:o.getClass()).getDeclaredField(n);f.setAccessible(true);return f.get(o instanceof Class<?>?null:o);}
        catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}
    }
    static Object call(Object o,String n,Object... args){
        for(Method m:(o instanceof Class<?> c?c:o.getClass()).getDeclaredMethods()) {
            if(!m.getName().equals(n)||m.getParameterCount()!=args.length)continue;
            try{m.setAccessible(true);return m.invoke(o instanceof Class<?>?null:o,args);}catch(IllegalArgumentException ex){continue;}catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}
        }
        throw new IllegalStateException("Missing map adapter "+n);
    }
    private static Object sector(){return field(DeepLineMap.class,"sector");}
    static void tick(ClientTickEvent.Post e){
        var mc=Minecraft.getInstance();
        if(mc.player==null||mc.level==null)return;
        Object s=sector();if(s!=lastSector){visited.clear();lastSector=s;miniVersion=-1;if(miniTexture!=null){miniTexture.close();miniTexture=null;}}
        if(s==null)return;
        LineNetwork.SectorMap info=(LineNetwork.SectorMap)field(s,"info");
        int level=((Number)call(s,"levelAt",mc.player.getY())).intValue();
        for(int i=0;i<info.rooms().size();i++) {
            if(info.storeys()&&i!=level)continue;
            var room=info.rooms().get(i);double x=mc.player.getX(),z=mc.player.getZ();
            if(x>=Math.min(room.from().getX(),room.to().getX())&&x<Math.max(room.from().getX(),room.to().getX())+1&&z>=Math.min(room.from().getZ(),room.to().getZ())&&z<Math.max(room.from().getZ(),room.to().getZ())+1)visited.add(i);
        }
    }
    // Match the flashlight's FieldLighting.REACH (19 blocks), independent of its toggle.
    public static double indicatorReach(){return 19.0;}
    public static void settings(Object screen){
        TabletScreen s=(TabletScreen)screen;
        s.control(66,238,422,20,Component.literal("Quality of Life"),false,b->Minecraft.getInstance().setScreen(new QolScreen((Screen)s)));
    }
    public static boolean host(){LineNetwork.Status status=LineClient.currentStatus();return synced&&status!=null&&status.host();}
    public static final class QolScreen extends Screen {
        final Screen parent;int last=-1;boolean lastHost;
        QolScreen(Screen parent){super(Component.literal("Quality of Life"));this.parent=parent;}
        @Override protected void init(){
            last=flags;lastHost=host();
            String[] names={"Hitmarker","Enemy outlines (red)","Heading-up minimap","Show unvisited rooms","Exit direction arrow"};
            for(int i=0;i<5;i++){
                int bit=1<<i;
                var button=Button.builder(Component.literal(((flags&bit)!=0?"[x] ":"[ ] ")+names[i]),b->{if(host())PacketDistributor.sendToServer(new QolMod.Change(flags^bit));})
                    .bounds(width/2-150,height/2-74+i*27,300,23).build();
                button.active=host();addRenderableWidget(button);
            }
            addRenderableWidget(Button.builder(Component.literal("Back"),b->onClose()).bounds(width/2-80,height/2+78,160,23).build());
        }
        @Override public void tick(){if(last!=flags||lastHost!=host())rebuildWidgets();}
        @Override public void onClose(){minecraft.setScreen(parent);}
        @Override public boolean isPauseScreen(){return false;}
        @Override public void render(GuiGraphics g,int x,int y,float delta){
            MenuTheme.surface(g,0,0,width,height);
            g.drawCenteredString(font,title,width/2,height/2-116,0xff91ecaa);
            g.drawCenteredString(font,host()?"Host settings — apply to everyone":"Controlled by the host",width/2,height/2-96,0xffa2b8aa);
            super.render(g,x,y,delta);
        }
    }
    public static void rooms(GuiGraphics g,Object s,Object frame,int level){
        LineNetwork.SectorMap info=(LineNetwork.SectorMap)field(s,"info");
        for(int i=0;i<info.rooms().size();i++){
            if(info.storeys()&&i!=level)continue;
            if(!enabled(QolMod.ROOMS)&&!visited.contains(i))continue;
            var room=info.rooms().get(i);
            int x0=Math.round(((Number)call(frame,"x",(double)Math.min(room.from().getX(),room.to().getX()))).floatValue());
            int y0=Math.round(((Number)call(frame,"y",(double)Math.min(room.from().getZ(),room.to().getZ()))).floatValue());
            int x1=Math.round(((Number)call(frame,"x",(double)Math.max(room.from().getX(),room.to().getX())+1)).floatValue());
            int y1=Math.round(((Number)call(frame,"y",(double)Math.max(room.from().getZ(),room.to().getZ())+1)).floatValue());
            boolean clear=info.cleared().contains(i);int color=clear?0xd06be995:0xc874ef9d;
            if(!clear&&!miniDrawing)g.fill(x0,y0,x1,y1,0x1c74ef9d);
            edges(g,x0,y0,x1,y1,color);
        }
    }
    public static void needle(Object g,float x,float y,Object exit,double fromX,double fromZ,float pulse){
        if(enabled(QolMod.EXIT))call(DeepLineMap.class,"needleOriginal",g,x,y,exit,fromX,fromZ,pulse);
    }
    static void edges(GuiGraphics g,int l,int t,int r,int b,int c){g.fill(l,t,r,t+1,c);g.fill(l,b-1,r,b,c);g.fill(l,t+1,l+1,b-1,c);g.fill(r-1,t+1,r,b-1,c);}
    static void hud(RenderGuiEvent.Post e){
        var mc=Minecraft.getInstance();if(mc.player==null||mc.screen!=null||mc.options.hideGui)return;
        GuiGraphics g=e.getGuiGraphics();
        if(enabled(QolMod.HIT)&&System.nanoTime()<hitUntil){
            int x=g.guiWidth()/2,y=g.guiHeight()/2;
            for(int n=3;n<7;n++){g.fill(x+n,y+n,x+n+1,y+n+1,-1);g.fill(x-n,y+n,x-n+1,y+n+1,-1);g.fill(x+n,y-n,x+n+1,y-n+1,-1);g.fill(x-n,y-n,x-n+1,y-n+1,-1);}
        }
        if(enabled(QolMod.MINI)&&DeepLineMap.available())minimap(g);
    }
    public static void minimap(GuiGraphics g){
        var mc=Minecraft.getInstance();Object s=sector();if(s==null||mc.player==null)return;
        int level=((Number)call(s,"levelAt",mc.player.getY())).intValue();call(s,"paint",level);
        int w=(int)field(s,"width"),d=(int)field(s,"depth"),minX=(int)field(s,"minX"),minZ=(int)field(s,"minZ");
        int size=Math.min(116,Math.min(g.guiWidth()/3,g.guiHeight()/3)),left=8;
        int top=g.guiHeight()-bottomReserve()-size,cx=left+size/2,cy=top+size/2;
        int version=(int)field(s,"version");
        if(miniTexture==null){miniTexture=new net.minecraft.client.renderer.texture.DynamicTexture(w,d,true);mc.getTextureManager().register(MINI_TEXTURE,miniTexture);miniVersion=-1;}
        if(miniVersion!=version||miniLevel!=level){
            byte[] cells=((byte[][])field(s,"terrain"))[level];
            var src=((net.minecraft.client.renderer.texture.DynamicTexture)field(s,"texture")).getPixels();var dst=miniTexture.getPixels();
            for(int z=0;z<d;z++)for(int x=0;x<w;x++){
                int kind=cells[x+z*w],ink=src.getPixelRGBA(x,z),rgba=0;
                if(kind==2)rgba=(ink&0x00ffffff)|0xd0000000;
                else if(kind==4||kind==5||ink==-1)rgba=ink;
                dst.setPixelRGBA(x,z,rgba);
            }
            miniTexture.upload();miniVersion=version;miniLevel=level;
        }
        g.enableScissor(left,top,left+size,top+size);
        var pose=g.pose();pose.pushPose();pose.translate(cx,cy,0);
        pose.mulPose(Axis.ZP.rotationDegrees(180-mc.player.getYRot()));
        float scale=2;pose.scale(scale,scale,1);
        pose.translate(-(mc.player.getX()-minX),-(mc.player.getZ()-minZ),0);
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        g.blit(MINI_TEXTURE,0,0,w,d,0,0,w,d,w,d);
        try{
            Class<?> f=Class.forName("com.artem.dryline.client.DeepLineMap$Frame");
            Constructor<?> ctor=f.getDeclaredConstructors()[0];ctor.setAccessible(true);
            Object frame=ctor.newInstance(0,0,w,d,1f,minX,minZ);miniDrawing=true;try{rooms(g,s,frame,level);}finally{miniDrawing=false;}
        }catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}
        LineNetwork.SectorMap info=(LineNetwork.SectorMap)field(s,"info");BlockPos exit=info.exit().orElse(null);
        if(exit!=null&&(!info.storeys()||level==((int[])field(s,"feet")).length-1)){
            boolean seen=(boolean)call(s,"seen",level,exit.getX()-minX,exit.getZ()-minZ);
            if(seen){int x=exit.getX()-minX,y=exit.getZ()-minZ;edges(g,x-2,y-2,x+3,y+3,0xff91ecaa);}
        }
        pose.popPose();
        // Arrow drawn separately in heading space so it remains within the viewport.
        if(exit!=null&&enabled(QolMod.EXIT)&&(!info.storeys()||level==((int[])field(s,"feet")).length-1)){
            double dx=exit.getX()+.5-mc.player.getX(),dz=exit.getZ()+.5-mc.player.getZ();
            float angle=(float)Math.toDegrees(Math.atan2(dx,-dz))+(180-mc.player.getYRot());
            double a=Math.toRadians(angle);float r=size*.36f;
            call(DeepLineMap.class,"arrow",g,cx+(float)Math.sin(a)*r,cy-(float)Math.cos(a)*r,angle,.65f);
        }
        call(DeepLineMap.class,"arrow",g,(float)cx,(float)cy,0f,.8f);
        g.disableScissor();
    }
    static int armorReserve(){
        var mc=Minecraft.getInstance();if(mc.player==null||mc.player.isSpectator()||LineClient.currentStatus()==null||LineClient.currentStatus().mode()!=LineNetwork.Mode.DEEP_LINE)return 0;
        int count=com.artem.dryline.ArmorPlates.count(mc.player);
        boolean breaking=java.util.Arrays.stream((long[])field(PlateHud.class,"broke")).anyMatch(t->t!=0&&(System.nanoTime()-t)<550_000_000L);
        if(PlateHud.armor()<=0&&((Number)field(PlateHud.class,"shown")).floatValue()<=0&&count==0&&!breaking&&!PlateClient.active())return 0;
        return (count>0&&PlateHud.armor()<29.99f&&!PlateClient.active()?28:16)+10;
    }
    public static int droneBottom(int original){int armor=armorReserve();return armor==0?original:original-armor-6;}
    static int bottomReserve(){
        int armor=armorReserve();var mc=Minecraft.getInstance();
        Object selected=field(LineClient.class,"selectedDrone");long until=(long)field(LineClient.class,"revealDroneUntil");
        boolean drone=mc.player!=null&&selected!=null&&selected==mc.player.getMainHandItem().getItem()&&System.nanoTime()<until;
        return Math.max(12,armor)+(drone?46:0)+(armor>0||drone?6:0);
    }
    // Font-independent 5x7 ink: available during the very first loading frame.
    public static void subtitle(GuiGraphics g,float x,float y,float width,float alpha){
        String text="RENAISSANCE";

        // Explicit glyphs avoid dependence on Minecraft's asynchronous font reload.
        Map<Character,String[]> glyph=Map.of(
          'R',new String[]{"11110","10001","10001","11110","10100","10010","10001"},
          'E',new String[]{"11111","10000","10000","11110","10000","10000","11111"},
          'N',new String[]{"10001","11001","11001","10101","10011","10011","10001"},
          'A',new String[]{"01110","10001","10001","11111","10001","10001","10001"},
          'I',new String[]{"11111","00100","00100","00100","00100","00100","11111"},
          'S',new String[]{"01111","10000","10000","01110","00001","00001","11110"},
          'C',new String[]{"01111","10000","10000","10000","10000","10000","01111"});
        float pixel=width*.42f/59f;
        var p=g.pose();p.pushPose();p.translate(x+width*.29f,y+width/6.9659863f+width*.018f,0);p.scale(pixel,pixel,1);
        int color=(Math.round(alpha*255)<<24)|0x72d993;
        for(int i=0;i<text.length();i++)for(int yy=0;yy<7;yy++)for(int xx=0;xx<5;xx++)if(glyph.get(text.charAt(i))[yy].charAt(xx)=='1')g.fill(i*6+xx,yy,i*6+xx+1,yy+1,color);
        p.popPose();
    }
}
