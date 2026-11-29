package net.campstudio.renaissance;

import java.nio.file.*;
import java.util.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@Mod("renaissance_qol")
public final class QolMod {
    public static final int HIT=1, ENEMIES=2, MINI=4, ROOMS=8, EXIT=16, DEFAULT=ROOMS|EXIT;
    private static final Map<MinecraftServer,Integer> settings=Collections.synchronizedMap(new WeakHashMap<>());
    public QolMod(IEventBus bus) {
        bus.addListener(this::register);
        NeoForge.EVENT_BUS.addListener(this::login);
        NeoForge.EVENT_BUS.addListener(this::damage);
        if(FMLEnvironment.dist.isClient()) com.artem.dryline.client.QolClient.init();
    }
    public record State(int flags) implements CustomPacketPayload {
        public static final Type<State> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("renaissance_qol","state"));
        public static final StreamCodec<RegistryFriendlyByteBuf,State> CODEC=StreamCodec.composite(ByteBufCodecs.VAR_INT,State::flags,State::new);
        public Type<State> type(){return TYPE;}
    }
    public record Change(int flags) implements CustomPacketPayload {
        public static final Type<Change> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("renaissance_qol","change"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Change> CODEC=StreamCodec.composite(ByteBufCodecs.VAR_INT,Change::flags,Change::new);
        public Type<Change> type(){return TYPE;}
    }
    public record Hit(int target) implements CustomPacketPayload {
        public static final Type<Hit> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("renaissance_qol","hit"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Hit> CODEC=StreamCodec.composite(ByteBufCodecs.VAR_INT,Hit::target,Hit::new);
        public Type<Hit> type(){return TYPE;}
    }
    void register(RegisterPayloadHandlersEvent e) {
        var r=e.registrar("1");
        r.playToClient(State.TYPE,State.CODEC,(p,c)->c.enqueueWork(()->com.artem.dryline.client.QolClient.receive(p.flags())));
        r.playToClient(Hit.TYPE,Hit.CODEC,(p,c)->c.enqueueWork(()->com.artem.dryline.client.QolClient.hit()));
        r.playToServer(Change.TYPE,Change.CODEC,(p,c)->c.enqueueWork(()->{
            if(c.player() instanceof ServerPlayer player) change(player,p.flags());
        }));
    }
    public static boolean host(ServerPlayer p) {
        return p.server.isDedicatedServer()?p.hasPermissions(2):p.server.isSingleplayerOwner(p.getGameProfile());
    }
    private static Path file(MinecraftServer s){return s.getWorldPath(LevelResource.ROOT).resolve("serverconfig/renaissance-qol.properties");}
    public static int flags(MinecraftServer s) {
        return settings.computeIfAbsent(s,k->{
            Properties p=new Properties();Path f=file(k);
            if(Files.exists(f))try(var in=Files.newInputStream(f)){p.load(in);}catch(Exception ex){throw new IllegalStateException("Cannot read QoL host settings",ex);}
            try{return Integer.parseInt(p.getProperty("flags",Integer.toString(DEFAULT)))&31;}catch(NumberFormatException ex){return DEFAULT;}
        });
    }
    public static void change(ServerPlayer p,int flags) {
        if(!host(p)){sync(p);return;}
        flags&=31;
        Properties props=new Properties();props.setProperty("flags",Integer.toString(flags));
        Path target=file(p.server),temp=target.resolveSibling("renaissance-qol.properties.tmp");
        try {Files.createDirectories(target.getParent());try(var out=Files.newOutputStream(temp)){props.store(out,"Renaissance QoL — authoritative host settings");}
            Files.move(temp,target,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);
        }catch(Exception ex){throw new IllegalStateException("Cannot persist QoL host settings",ex);}
        settings.put(p.server,flags);
        for(ServerPlayer guest:p.server.getPlayerList().getPlayers())sync(guest);
    }
    public static void sync(ServerPlayer p){PacketDistributor.sendToPlayer(p,new State(flags(p.server)));}
    void login(PlayerEvent.PlayerLoggedInEvent e){if(e.getEntity() instanceof ServerPlayer p)sync(p);}
    void damage(LivingDamageEvent.Post e) {
        if(e.getNewDamage()<=0 || !(e.getSource().getEntity() instanceof ServerPlayer p) || e.getEntity()==p || p.isAlliedTo(e.getEntity()))return;
        if((flags(p.server)&HIT)!=0)PacketDistributor.sendToPlayer(p,new Hit(e.getEntity().getId()));
    }
}
