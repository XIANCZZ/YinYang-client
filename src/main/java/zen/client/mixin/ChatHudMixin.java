package zen.client.mixin;

import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.client.gui.hud.ChatHudLine;
import net.minecraft.client.gui.hud.MessageIndicator;
import net.minecraft.network.message.MessageSignatureData;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zen.client.Combat;
import zen.client.Feature;
import zen.client.ZenConfig;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Time stamps, and folding a repeated message into the line above it. */
@Mixin(ChatHud.class)
public abstract class ChatHudMixin {
	@Unique
	private static final DateTimeFormatter ZEN_TIME = DateTimeFormatter.ofPattern("HH:mm");

	@Shadow
	@Final
	private List<ChatHudLine> messages;

	@Shadow
	private void refresh() {
		throw new AssertionError();
	}

	@Unique
	private String zen$lastText;
	@Unique
	private ChatHudLine zen$lastLine;
	@Unique
	private int zen$repeats = 1;

	@Unique
	private static final String ZEN_ADD =
			"addMessage(Lnet/minecraft/text/Text;Lnet/minecraft/network/message/MessageSignatureData;Lnet/minecraft/client/gui/hud/MessageIndicator;)V";

	@ModifyVariable(method = ZEN_ADD, at = @At("HEAD"), argsOnly = true)
	private Text zen$decorate(Text message) {
		String text = message.getString();
		boolean repeat = ZenConfig.isOn(Feature.CHAT_STACK) && !messages.isEmpty()
				&& messages.get(0) == zen$lastLine && text.equals(zen$lastText);
		if (repeat) {
			zen$repeats++;
			messages.remove(0);
			refresh();
		} else {
			zen$repeats = 1;
		}
		zen$lastText = text;

		Text shown = message;
		if (Combat.mentions(text)) {
			Combat.alert();
			shown = Text.empty().append(Text.literal("\u2605 ").styled(style -> style.withColor(0xFFC857))).append(shown);
		}
		if (ZenConfig.isOn(Feature.CHAT_TIME)) {
			shown = Text.empty()
					.append(Text.literal("[" + LocalTime.now().format(ZEN_TIME) + "] ").styled(style -> style.withColor(0x8A93A8)))
					.append(shown);
		}
		if (zen$repeats > 1) {
			shown = Text.empty().append(shown).append(Text.literal(" (x" + zen$repeats + ")").styled(style -> style.withColor(0x8A93A8)));
		}
		return shown;
	}

	@Inject(method = ZEN_ADD, at = @At("TAIL"))
	private void zen$remember(Text message, MessageSignatureData signature, MessageIndicator indicator, CallbackInfo ci) {
		zen$lastLine = messages.isEmpty() ? null : messages.get(0);
	}
}
