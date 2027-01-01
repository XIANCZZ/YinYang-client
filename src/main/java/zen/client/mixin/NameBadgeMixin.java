package zen.client.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import zen.client.Feature;
import zen.client.ZenConfig;

/** Puts the Zen logo before your own name tag. Idea from the badges in Vynn and Velo Client. */
@Mixin(EntityRenderer.class)
public class NameBadgeMixin {
	@Inject(method = "getDisplayName", at = @At("RETURN"), cancellable = true)
	private void zen$badge(Entity entity, CallbackInfoReturnable<Text> cir) {
		if (entity != MinecraftClient.getInstance().player || !ZenConfig.isOn(Feature.NAME_BADGE)) return;
		Style logo = Style.EMPTY.withFont(new StyleSpriteSource.Font(Identifier.of("zen", "badge"))).withColor(0xFFFFFF);
		cir.setReturnValue(Text.empty()
				.append(Text.literal("\ue000").setStyle(logo))
				.append(" ")
				.append(cir.getReturnValue()));
	}
}
