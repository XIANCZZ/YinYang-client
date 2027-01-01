package zen.client.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import zen.client.Feature;
import zen.client.ZenConfig;

/** Shows your own name over your head when the camera is outside you. */
@Mixin(LivingEntityRenderer.class)
public abstract class NameTagMixin {
	@Inject(method = "hasLabel(Lnet/minecraft/entity/LivingEntity;D)Z", at = @At("HEAD"), cancellable = true)
	private void zen$ownName(LivingEntity entity, double distance, CallbackInfoReturnable<Boolean> cir) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (entity == client.player && ZenConfig.isOn(Feature.NAME_TAG) && !client.options.hudHidden
				&& !client.options.getPerspective().isFirstPerson() && !entity.isInvisible() && client.currentScreen == null) {
			cir.setReturnValue(true);
		}
	}
}
