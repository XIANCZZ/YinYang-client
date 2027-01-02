package zen.client.mixin;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import zen.client.WeaponAids;

/** Acts only after the game has sent your own click to the server. */
@Mixin(ClientPlayerInteractionManager.class)
public class InteractionMixin {
	@Unique
	private boolean zen$exploding;

	@Inject(method = "attackEntity", at = @At("TAIL"))
	private void zen$attacked(PlayerEntity player, Entity target, CallbackInfo ci) {
		WeaponAids.attacked(target);
	}

	@Inject(method = "interactBlock", at = @At("HEAD"))
	private void zen$beforeUse(ClientPlayerEntity player, Hand hand, BlockHitResult hit,
							   CallbackInfoReturnable<ActionResult> cir) {
		zen$exploding = WeaponAids.willExplode(player, hand, hit.getBlockPos());
	}

	@Inject(method = "interactBlock", at = @At("RETURN"))
	private void zen$afterUse(ClientPlayerEntity player, Hand hand, BlockHitResult hit,
							  CallbackInfoReturnable<ActionResult> cir) {
		if (zen$exploding && cir.getReturnValue().isAccepted()) WeaponAids.exploded(hit.getBlockPos());
		zen$exploding = false;
	}
}
