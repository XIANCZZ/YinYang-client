package zen.client;

import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/** Pick an emote. */
public final class EmoteScreen extends Screen {
	public EmoteScreen() {
		super(Text.literal("Emotes"));
	}

	@Override
	protected void init() {
		Emotes.Emote[] emotes = Emotes.Emote.values();
		int rows = (emotes.length + 1) / 2;
		int top = height / 2 - rows * 12;
		for (int i = 0; i < emotes.length; i++) {
			Emotes.Emote emote = emotes[i];
			addDrawableChild(ButtonWidget.builder(Text.literal(emote.label), pressed -> {
				close();
				Emotes.start(emote);
			}).dimensions(width / 2 - 102 + i % 2 * 104, top + i / 2 * 24, 100, 20).build());
		}
	}

	@Override
	public boolean shouldPause() {
		return false;
	}
}
