package net.campstudio.renaissance.qa;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.ModConfigSpec;

/** In-engine controlled lighting comparison; QA-only, never shipped. */
public final class LightingQa {
    static volatile int scene;
    static int ticks,shot;
    static volatile int originX,originY,originZ;
    static final String[] NAMES={"lamps-on","lamps-off","grade-on-interior","grade-off-interior","grade-on-window","grade-off-window"};
    static Class<?> lights,lamps;
    static void server(ServerPlayer p)throws Exception{
        if(scene==0)return;
        if(scene==1||scene==3){
            boolean window=scene==3;
            if(scene==1){originX=p.getBlockX()-4;originY=p.getBlockY()-1;originZ=p.getBlockZ()-3;}
            p.serverLevel().setDayTime(6000);p.serverLevel().setWeatherParameters(6000,0,false,false);
            for(int x=1000;x<=1009;x++)for(int z=1000;z<=1015;z++)for(int y=80;y<=86;y++){
                boolean shell=x==1000||x==1009||z==1000||z==1015||y==80||y==86;
                var state=shell?Blocks.STONE_BRICKS.defaultBlockState():Blocks.AIR.defaultBlockState();
                if(window&&z==1015&&y>=82&&y<=85&&x>=1002&&x<=1007)state=Blocks.AIR.defaultBlockState();
                p.serverLevel().setBlock(new BlockPos(originX+x-1000,originY+y-80,originZ+z-1000),state,3);
            }
            p.serverLevel().setBlock(new BlockPos(originX+2,originY+4,originZ+9),Blocks.LANTERN.defaultBlockState(),3);
            p.serverLevel().setBlock(new BlockPos(originX+7,originY+4,originZ+13),Blocks.LANTERN.defaultBlockState(),3);
            p.setGameMode(GameType.CREATIVE);p.setInvulnerable(true);scene++;
        }
        p.teleportTo(p.serverLevel(),originX+4.5,originY+1,originZ+3.5,0,0);
    }
    static void client(Minecraft mc)throws Exception{
        if(scene==0){scene=1;lights=Class.forName("com.artem.dryline.client.FieldLighting");lamps=Class.forName("com.artem.dryline.client.FieldLamps");ticks=0;shot=0;}
        if(scene==1||scene==3)return;
        mc.setScreen(null);mc.options.hideGui=true;
        mc.player.setYRot(0);mc.player.setXRot(0);
        ((java.util.Set<?>)RuntimeQa.get(lights,"ENABLED")).clear();
        ModConfigSpec.DoubleValue grade=(ModConfigSpec.DoubleValue)RuntimeQa.get(lights,"GRADE");
        grade.set(shot==3||shot==5?0.0:0.75);
        RuntimeQa.set(lamps,"enabled",shot==0);
        if(++ticks<70)return;
        RuntimeQa.check(mc.player.position().distanceTo(new net.minecraft.world.phys.Vec3(originX+4.5,originY+1,originZ+3.5))<.2,"comparison camera fixed");
        String name=NAMES[shot];
        System.out.println("[Lighting QA] "+name+" scene="+scene+" grade="+grade.get()+" lamps="+(shot==0)+" pos="+mc.player.position()+" yaw="+mc.player.getYRot());
        Screenshot.grab(mc.gameDirectory,"lighting-"+name+".png",mc.getMainRenderTarget(),m->System.out.println("[Lighting QA] screenshot "+m.getString()));
        ticks=0;shot++;
        if(shot==4)scene=3;
        if(shot==6){grade.set(.75);RuntimeQa.set(lamps,"enabled",true);mc.options.hideGui=false;RuntimeQa.state=20;System.out.println("[Lighting QA] COMPLETE 6/6");}
    }
}
