package zen.client.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityStatuses;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.network.packet.s2c.play.WorldTimeUpdateS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zen.client.Combat;
import zen.client.ServerClock;

/** Hears about totems, deaths and the server's clock. The tail only runs on the game thread. */
@Mixin(ClientPlayNetworkHandler.class)
public class EntityStatusMixin {
	@Inject(method = "onEntityStatus", at = @At("TAIL"))
	private void zen$status(EntityStatusS2CPacket packet, CallbackInfo ci) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.world == null) return;
		Entity entity = packet.getEntity(client.world);
		if (entity == null) return;
		if (packet.getStatus() == EntityStatuses.USE_TOTEM_OF_UNDYING) Combat.popped(entity);
		else if (packet.getStatus() == EntityStatuses.PLAY_DEATH_SOUND_OR_ADD_PROJECTILE_HIT_PARTICLES) Combat.died(entity);
	}

	@Inject(method = "onWorldTimeUpdate", at = @At("TAIL"))
	private void zen$time(WorldTimeUpdateS2CPacket packet, CallbackInfo ci) {
		ServerClock.update(packet.time());
	}
}
