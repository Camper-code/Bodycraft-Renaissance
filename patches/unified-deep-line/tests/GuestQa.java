package net.campstudio.renaissance.qa;
import net.campstudio.renaissance.QolMod;
import com.artem.dryline.client.QolClient;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.network.PacketDistributor;
import java.nio.file.*;
public final class GuestQa {
    static int ticks,phase;
    public static void client(Minecraft mc)throws Exception{
        if(mc.player==null)return;
        if(phase==0&&QolClient.flags==31){
            RuntimeQa.check(!QolClient.host(),"LAN guest has no host authority");
            PacketDistributor.sendToServer(new QolMod.Change(0));phase=1;ticks=0;
        }
        if(phase==1&&++ticks>40){
            RuntimeQa.check(QolClient.flags==31,"guest change rejected and server flags retained");
            Files.writeString(Path.of("/tmp/bodycraft-map/guest-denied.txt"),"31 retained");phase=2;
        }
        if(phase==2&&QolClient.flags==5){
            System.out.println("[Guest QA] PASS host change received live:5");
            Files.writeString(Path.of("/tmp/bodycraft-map/guest-success.txt"),"guest rejection + live host propagation passed");phase=3;
        }
    }
}
