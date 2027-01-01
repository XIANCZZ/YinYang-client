package zen.client.mixin;

import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.entity.EntityRenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ExperienceOrbEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.decoration.ItemFrameEntity;
import net.minecraft.entity.decoration.painting.PaintingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import zen.client.Feature;
import zen.client.ZenConfig;

/** Leaves small far away things undrawn. Players, mobs and armour stands are always drawn. */
@Mixin(EntityRenderManager.class)
public class EntityRenderManagerMixin {
	@Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
	private void zen$farClutter(Entity entity, Frustum frustum, double x, double y, double z,
								CallbackInfoReturnable<Boolean> cir) {
		if (!ZenConfig.isOn(Feature.FAR_CLUTTER)) return;
		boolean clutter = entity instanceof ItemEntity || entity instanceof ExperienceOrbEntity
				|| entity instanceof ItemFrameEntity || entity instanceof PaintingEntity;
		if (clutter && entity.squaredDistanceTo(x, y, z) > 40.0 * 40.0) cir.setReturnValue(false);
	}
}
