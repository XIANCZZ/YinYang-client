package zen.client.mixin;

import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zen.client.Emotes;

/** On the shared biped model so that armour moves with the body. */
@Mixin(BipedEntityModel.class)
public class PlayerPoseMixin {
	@Inject(method = "setAngles(Lnet/minecraft/client/render/entity/state/BipedEntityRenderState;)V", at = @At("TAIL"))
	private void zen$emote(BipedEntityRenderState state, CallbackInfo ci) {
		if (state instanceof PlayerEntityRenderState player) Emotes.pose((BipedEntityModel<?>) (Object) this, player);
	}
}
