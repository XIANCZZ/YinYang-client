package zen.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;
import zen.client.mixin.SimpleOptionAccessor;

public class ZenClient implements ClientModInitializer {
	private static final double FULLBRIGHT_GAMMA = 16.0;

	static KeyBinding menuKey;
	static KeyBinding sprintToggleKey;
	static KeyBinding sneakToggleKey;
	public static KeyBinding zoomKey;
	public static KeyBinding emoteKey;
	static KeyBinding freelookKey;
	static KeyBinding waypointKey;
	static KeyBinding hudKey;
	static KeyBinding copyKey;

	private static float smoothZoom = 1.0F;
	private static long lastZoomFrame;

	private boolean holdingSprint;
	private boolean holdingSneak;
	private boolean wasDead;

	/** Where the player last died: x, y, z. Null until it happens. */
	public static double[] deathPos;

	/** Deaths and blocks travelled since the game started. */
	public static int deaths;
	public static double travelled;

	/** Horizontal speed in blocks per second, updated every tick. */
	public static double speed;
	private double lastX;
	private double lastZ;

	/** The server's real time of day, kept while "Always day" overrides it. */
	public static long realTimeOfDay;

	/** Zoom strength, changed with the scroll wheel while zooming. */
	public static float zoomLevel = 4.0F;

	/** True while the view is meant to be zoomed, whether the key is held or toggled. */
	public static boolean zooming() {
		if (!ZenConfig.isOn(Feature.ZOOM)) return false;
		return ZenConfig.zoomToggle() ? zoomLatched : zoomKey.isPressed();
	}

	private static boolean zoomLatched;
	private Boolean cameraWasSmooth;

	/** The zoom factor on screen right now, without moving it on. */
	public static float currentZoom() {
		return smoothZoom;
	}

	// Steps per second for Instant, Fast, Smooth and Slow.
	private static final float[] ZOOM_SPEEDS = {1000.0F, 24.0F, 13.0F, 5.0F};

	/** Eases the zoom factor toward its target, at the same speed on any frame rate. */
	public static float smoothZoom() {
		long now = System.nanoTime();
		float step = Math.min(1.0F, (now - lastZoomFrame) / 1.0e9F * ZOOM_SPEEDS[ZenConfig.zoomSpeed()]);
		lastZoomFrame = now;
		float target = zooming() ? zoomLevel : 1.0F;
		smoothZoom += (target - smoothZoom) * step;
		return smoothZoom;
	}

	@Override
	public void onInitializeClient() {
		ZenConfig.load();

		KeyBinding.Category category = KeyBinding.Category.create(Identifier.of("zen", "main"));
		menuKey = register("key.zen.menu", GLFW.GLFW_KEY_RIGHT_SHIFT, category);
		zoomKey = register("key.zen.zoom", GLFW.GLFW_KEY_C, category);
		sprintToggleKey = register("key.zen.sprint", GLFW.GLFW_KEY_V, category);
		sneakToggleKey = register("key.zen.sneak", GLFW.GLFW_KEY_B, category);
		freelookKey = register("key.zen.freelook", GLFW.GLFW_KEY_LEFT_ALT, category);

		waypointKey = register("key.zen.waypoints", GLFW.GLFW_KEY_N, category);
		hudKey = register("key.zen.hud", GLFW.GLFW_KEY_H, category);
		copyKey = register("key.zen.copy", GLFW.GLFW_KEY_UNKNOWN, category);
		emoteKey = register("key.zen.emote", GLFW.GLFW_KEY_J, category);
		CoordsGuard.register();
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (renderer instanceof PlayerEntityRenderer<?> player) helper.register(new CosmeticsLayer(player));
		});
		Hooks.register();
		ShulkerPeek.register();
		AutoGg.register();

		HudElementRegistry.addLast(Identifier.of("zen", "hud"), (context, tickCounter) -> ZenHud.render(context));

		HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR,
				vanilla -> (context, tickCounter) -> {
					if (!ZenHud.renderCrosshair(context)) vanilla.render(context, tickCounter);
				});

		replaceHidden(VanillaHudElements.SCOREBOARD, Feature.HIDE_SCOREBOARD);
		replaceHidden(VanillaHudElements.BOSS_BAR, Feature.HIDE_BOSSBAR);
		// Zen lists your effects itself; the game's icons would sit under the keystrokes.
		HudElementRegistry.replaceElement(VanillaHudElements.STATUS_EFFECTS, vanilla -> (context, tickCounter) -> {
			if (ZenHud.hidden || !ZenConfig.isOn(Feature.POTIONS)) vanilla.render(context, tickCounter);
		});

		ClientTickEvents.START_CLIENT_TICK.register(this::tick);
		ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
			if (client.options.getGamma().getValue() > 1.0) {
				setGamma(client, ZenConfig.previousGamma());
				client.options.write();
			}
		});
	}

	private static void replaceHidden(Identifier element, Feature hideWhenOn) {
		HudElementRegistry.replaceElement(element, vanilla -> (context, tickCounter) -> {
			if (!ZenConfig.isOn(hideWhenOn)) vanilla.render(context, tickCounter);
		});
	}

	private static KeyBinding register(String name, int key, KeyBinding.Category category) {
		return KeyBindingHelper.registerKeyBinding(new KeyBinding(name, InputUtil.Type.KEYSYM, key, category));
	}

	/** OneConfig, which EvergreenHUD needs, opens with Right Shift. Once only, Zen moves to Right Ctrl. */
	private static void leaveRightShift(MinecraftClient client) {
		if (ZenConfig.evergreenKeyMoved() || client.player == null
				|| !net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("oneconfigv1")) return;
		InputUtil.Key shift = InputUtil.Type.KEYSYM.createFromCode(GLFW.GLFW_KEY_RIGHT_SHIFT);
		if (menuKey.getBoundKeyTranslationKey().equals(shift.getTranslationKey())) {
			menuKey.setBoundKey(InputUtil.Type.KEYSYM.createFromCode(GLFW.GLFW_KEY_RIGHT_CONTROL));
			KeyBinding.updateKeysByCode();
			client.options.write();
			ZenHud.notice("YinYang menu is now on Right Ctrl");
		}
		ZenConfig.setEvergreenKeyMoved();
	}

	private void tick(MinecraftClient client) {
		if (client.player != null) CosmeticaBridge.freeMenuKey(client, menuKey);
		leaveRightShift(client);
		while (menuKey.wasPressed()) client.setScreen(new ZenScreen());
		while (emoteKey.wasPressed()) {
			// The same key ends the one that is playing.
			if (Emotes.current() != null) Emotes.stop();
			else if (ZenConfig.isOn(Feature.EMOTES)) client.setScreen(new EmoteScreen());
		}
		Emotes.tick(client);
		while (waypointKey.wasPressed()) {
			if (ZenConfig.isOn(Feature.WAYPOINTS)) client.setScreen(new WaypointScreen());
		}
		while (copyKey.wasPressed()) {
			if (ZenConfig.isOn(Feature.COPY_COORDS) && client.player != null) {
				client.keyboard.setClipboard(String.format("%d %d %d",
						client.player.getBlockX(), client.player.getBlockY(), client.player.getBlockZ()));
				ZenHud.notice("Coords copied");
			}
		}
		while (hudKey.wasPressed()) {
			ZenHud.hidden = !ZenHud.hidden;
			ZenHud.notice(ZenHud.hidden ? "YinYang HUD hidden (H)" : "YinYang HUD shown");
		}
		while (sprintToggleKey.wasPressed()) toggleWithNotice(Feature.TOGGLE_SPRINT);

		while (sneakToggleKey.wasPressed()) toggleWithNotice(Feature.TOGGLE_SNEAK);
		Keys.tick(client);
		AutoGg.tick(client);
		while (zoomKey.wasPressed()) zoomLatched = ZenConfig.zoomToggle() && !zoomLatched;
		if (client.player == null) zoomLatched = false;
		if (!zooming()) zoomLevel = (float) ZenConfig.zoomStrength();
		updateCinematic(client);

		if (client.player != null) {
			boolean dead = client.player.isDead();
			if (dead && !wasDead) {
				deaths++;
				deathPos = new double[]{client.player.getX(), client.player.getY(), client.player.getZ()};
				Waypoints.markDeath(deathPos[0], deathPos[1], deathPos[2]);
			}
			wasDead = dead;
		}

		boolean freelookPressed = false;
		while (freelookKey.wasPressed()) freelookPressed = true;
		Freelook.tick(client, freelookKey.isPressed(), freelookPressed);
		Pickups.tick(client);
		Savers.tick();
		Combo.tick(client);
		Combat.tick(client);
		Effects.tick(client);
		updateSpeed(client);
		updateSneak(client);
		updateSprint(client);
		updateFullbright(client);
	}

	/** Gliding camera while zoomed, putting your own setting back afterwards. */
	private void updateCinematic(MinecraftClient client) {
		boolean wanted = ZenConfig.zoomCinematic() && zooming();
		if (wanted && cameraWasSmooth == null) {
			cameraWasSmooth = client.options.smoothCameraEnabled;
			client.options.smoothCameraEnabled = true;
		} else if (!wanted && cameraWasSmooth != null) {
			client.options.smoothCameraEnabled = cameraWasSmooth;
			cameraWasSmooth = null;
		}
	}

	private static void toggleWithNotice(Feature feature) {
		ZenConfig.toggle(feature);
		ZenHud.notice(feature.label + (ZenConfig.isOn(feature) ? " on" : " off"));
	}

	private void updateSpeed(MinecraftClient client) {
		if (client.player == null) {
			speed = 0;
			return;
		}
		double x = client.player.getX();
		double z = client.player.getZ();
		speed = Math.hypot(x - lastX, z - lastZ) * 20;
		if (speed > 200) speed = 0; // a teleport, not movement
		travelled += speed / 20;
		lastX = x;
		lastZ = z;
	}

	private void updateSneak(MinecraftClient client) {
		boolean wanted = ZenConfig.isOn(Feature.TOGGLE_SNEAK)
				&& !client.options.getSneakToggled().getValue()
				&& client.player != null
				&& client.currentScreen == null;

		if (wanted) {
			client.options.sneakKey.setPressed(true);
			holdingSneak = true;
		} else if (holdingSneak) {
			client.options.sneakKey.setPressed(false);
			holdingSneak = false;
		}
	}

	private void updateSprint(MinecraftClient client) {
		// If Minecraft's own "Sprint: Toggle" option is on, leave the key alone.
		boolean wanted = ZenConfig.isOn(Feature.TOGGLE_SPRINT)
				&& !client.options.getSprintToggled().getValue()
				&& client.player != null
				&& client.currentScreen == null;

		if (wanted) {
			client.options.sprintKey.setPressed(true);
			holdingSprint = true;
		} else if (holdingSprint) {
			client.options.sprintKey.setPressed(false);
			holdingSprint = false;
		}
	}

	private void updateFullbright(MinecraftClient client) {
		double gamma = client.options.getGamma().getValue();

		if (ZenConfig.isOn(Feature.FULLBRIGHT)) {
			if (gamma < FULLBRIGHT_GAMMA) {
				if (gamma <= 1.0) ZenConfig.setPreviousGamma(gamma);
				setGamma(client, FULLBRIGHT_GAMMA);
			}
		} else if (gamma > 1.0) {
			setGamma(client, ZenConfig.previousGamma());
		}
	}

	// The normal setter rejects values above 1.0, so write the field directly.
	private static void setGamma(MinecraftClient client, double value) {
		((SimpleOptionAccessor) (Object) client.options.getGamma()).zen$setValue(value);
	}
}
