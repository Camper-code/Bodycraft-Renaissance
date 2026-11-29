package net.campstudio.renaissance;
import java.util.*;import net.minecraft.world.entity.*;import net.minecraft.server.level.ServerPlayer;import net.minecraft.world.phys.Vec3;import net.minecraft.network.*;import net.minecraft.network.codec.*;import net.minecraft.network.protocol.common.custom.CustomPacketPayload;import net.minecraft.resources.ResourceLocation;import net.neoforged.neoforge.network.*;import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;import com.tacz.guns.util.TacHitResult;import com.tacz.guns.entity.EntityKineticBullet;
/** Authoritative confirmed damage and the collision solver's actual impact, not target center. */
public final class WorldHits {
 private static final Map<TacHitResult,Float> before=Collections.synchronizedMap(new WeakHashMap<>());
 public record Hit(double x,double y,double z,boolean head,boolean kill) implements CustomPacketPayload {
  public static final Type<Hit> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("renaissance_qol","world_hit"));
  public static final StreamCodec<RegistryFriendlyByteBuf,Hit> CODEC=new StreamCodec<>(){
   public Hit decode(RegistryFriendlyByteBuf b){return new Hit(b.readDouble(),b.readDouble(),b.readDouble(),b.readBoolean(),b.readBoolean());}
   public void encode(RegistryFriendlyByteBuf b,Hit p){b.writeDouble(p.x);b.writeDouble(p.y);b.writeDouble(p.z);b.writeBoolean(p.head);b.writeBoolean(p.kill);}
  };public Type<Hit> type(){return TYPE;}
 }
 public static void register(RegisterPayloadHandlersEvent e){e.registrar("1").playToClient(Hit.TYPE,Hit.CODEC,(p,c)->c.enqueueWork(()->com.artem.dryline.client.WorldHitMarkers.receive(p)));}
 public static void begin(EntityKineticBullet bullet,TacHitResult hit){
  if(!bullet.level().isClientSide&&bullet.getOwner() instanceof ServerPlayer p&&com.artem.dryline.Match.isArena(p.level())&&hit.getEntity() instanceof LivingEntity v)before.put(hit,v.getHealth()+v.getAbsorptionAmount());
 }
 public static void end(EntityKineticBullet bullet,TacHitResult hit){
  Float health=before.remove(hit);if(health==null||!(bullet.getOwner() instanceof ServerPlayer p)||!(hit.getEntity() instanceof LivingEntity v)||v==p||p.isAlliedTo(v)||(QolMod.flags(p.server)&QolMod.HIT)==0)return;
  if(v.getHealth()+v.getAbsorptionAmount()>=health)return;
  Vec3 at=hit.getLocation();if(!Double.isFinite(at.x)||!Double.isFinite(at.y)||!Double.isFinite(at.z))return;
  PacketDistributor.sendToPlayer(p,new Hit(at.x,at.y,at.z,hit.isHeadshot(),v.isDeadOrDying()));
 }
}
