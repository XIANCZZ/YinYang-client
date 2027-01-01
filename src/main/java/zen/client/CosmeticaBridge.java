package zen.client;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;

import java.lang.reflect.Method;

/**
 * Works alongside the Cosmetica mod, when the player has added it. Zen does not include it, so it
 * is reached by name and everything here does nothing without it.
 */
final class CosmeticaBridge {
	private CosmeticaBridge() {
	}

	static boolean installed() {
		return FabricLoader.getInstance().isModLoaded("cosmetica");
	}

	/** Opens Cosmetica's own menu, returning to the current screen afterwards. */
	static void open() {
		MinecraftClient client = MinecraftClient.getInstance();
		try {
			Object id = Class.forName("cc.cosmetica.cosmetica.gui.HomeScreen").getField("ID").get(null);
			for (Method method : Class.forName("cc.cosmetica.kupe.api.Screens").getMethods()) {
				if (method.getName().equals("getMinecraftScreen") && method.getParameterCount() == 2) {
					client.setScreen((Screen) method.invoke(null, id, client.currentScreen));
					return;
				}
			}
		} catch (ReflectiveOperationException | RuntimeException e) {
			System.out.println("[Zen] Could not open Cosmetica: " + e);
		}
		ZenHud.notice("Could not open Cosmetica");
	}

	/**
	 * Cosmetica also uses Right Shift. Once only, its menu key is cleared so the two do not open
	 * together. Setting it again in Controls is respected.
	 */
	static void freeMenuKey(MinecraftClient client, KeyBinding menuKey) {
		if (ZenConfig.cosmeticaKeyFreed() || !installed()) return;
		for (KeyBinding binding : client.options.allKeys) {
			if (!binding.getId().equals("key.cosmetica.customise")) continue;
			if (binding.getBoundKeyTranslationKey().equals(menuKey.getBoundKeyTranslationKey())) {
				binding.setBoundKey(InputUtil.UNKNOWN_KEY);
				KeyBinding.updateKeysByCode();
				client.options.write();
				ZenHud.notice("Cosmetica is now in YinYang's Wear tab");
			}
			ZenConfig.setCosmeticaKeyFreed();
			return;
		}
	}
}
