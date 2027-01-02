package zen.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.widget.ClickableWidget;
import zen.client.Feature;
import zen.client.HudBox;
import zen.client.HudEditorScreen;
import zen.client.ZenConfig;
import zen.client.ZenScreen;

/** Starts the real game with Zen, opens a world and takes screenshots of everything. */
public class ZenGameTest implements FabricClientGameTest {
	private static void set(Feature feature, boolean on) {
		if (ZenConfig.isOn(feature) != on) ZenConfig.toggle(feature);
	}

	/** The middle of one of the title screen's buttons, in window pixels. */
	private static int[] button(ClientGameTestContext context, String label) {
		return context.computeOnClient(client -> {
			double scale = client.getWindow().getScaleFactor();
			for (Object child : client.currentScreen.children()) {
				if (child instanceof ClickableWidget widget && widget.getMessage().getString().equals(label)) {
					return new int[]{(int) ((widget.getX() + widget.getWidth() / 2.0) * scale),
							(int) ((widget.getY() + widget.getHeight() / 2.0) * scale)};
				}
			}
			throw new AssertionError("no button called " + label);
		});
	}

	/** A place in the HUD editor, in window pixels. */
	private static int[] point(ClientGameTestContext context, java.util.function.Function<HudEditorScreen, double[]> where) {
		return context.computeOnClient(client -> {
			double scale = client.getWindow().getScaleFactor();
			double[] at = where.apply((HudEditorScreen) client.currentScreen);
			return new int[]{(int) (at[0] * scale), (int) (at[1] * scale)};
		});
	}

	private static void click(ClientGameTestContext context, int[] at, int button) {
		context.getInput().setCursorPos(at[0], at[1]);
		context.waitTicks(3);
		context.getInput().pressMouse(button);
		context.waitTicks(10);
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		// The build machine draws in software. Without this the loading screen is so slow that
		// the world never finishes loading in the test's lockstep.
		context.runOnClient(client -> {
			client.options.getMenuBackgroundBlurriness().setValue(0);
			client.options.getViewDistance().setValue(5);
			client.options.getMaxFps().setValue(260);
		});
		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			singleplayer.getClientWorld().waitForChunksRender();

			// Gear, items and an effect so the PvP part of the HUD has something to show.
			String[] setup = {
					"item replace entity @p armor.head with minecraft:netherite_helmet[minecraft:damage=120]",
					"item replace entity @p armor.chest with minecraft:diamond_chestplate[minecraft:damage=330]",
					"item replace entity @p armor.feet with minecraft:iron_boots[minecraft:damage=200]",
					"give @p minecraft:totem_of_undying 3",
					"give @p minecraft:golden_apple 5",
					"give @p minecraft:ender_pearl 12",
					"give @p minecraft:splash_potion[potion_contents={potion:'minecraft:strong_healing'}]",
					"give @p minecraft:splash_potion[potion_contents={potion:'minecraft:strong_healing'}]",
					"give @p minecraft:splash_potion[potion_contents={potion:'minecraft:strong_healing'}]",
					"give @p minecraft:potion[potion_contents={potion:'minecraft:strength'}]",
					"effect give @p minecraft:speed 120 1",
					"effect give @p minecraft:strength 25 0",
					"advancement revoke @a everything",
					"gamerule announceAdvancements false",
			};
			for (String command : setup) singleplayer.getServer().runCommand(command);
			context.waitTicks(80);
			context.takeScreenshot("1-hud-default");

			for (int font = 1; font < 10; font++) {
				int chosen = font;
				context.runOnClient(client -> ZenConfig.setFont(chosen));
				context.waitTicks(10);
				context.takeScreenshot("1b-hud-font-" + chosen);
			}
			context.runOnClient(client -> ZenConfig.setFont(0));

			// A fuller setup, as a player who turned more things on would have.
			set(Feature.NO_BREAK_PARTICLES, true);
			set(Feature.TPS, true);
			set(Feature.LOOKING_AT, true);
			set(Feature.ENTITIES, true);
			set(Feature.ITEM_POSITION, true);
			set(Feature.CLOCK, true);
			set(Feature.BIOME, true);
			set(Feature.SPEED, true);
			set(Feature.COMPASS, true);
			set(Feature.FPS_GRAPH, true);
			set(Feature.CROSSHAIR, true);
			set(Feature.SESSION, true);
			set(Feature.LIGHT, true);
			set(Feature.NETHER, true);
			set(Feature.ROTATION, true);
			singleplayer.getServer().runCommand("execute as @p at @p run summon minecraft:pig ~ ~ ~3 {NoAI:1b}");
			singleplayer.getServer().runCommand("execute as @p at @p run tp @s ~ ~ ~ 0 20");
			context.waitTicks(40);
			context.takeScreenshot("2-hud-full");

			// The 1.17 switches: flat items, a side shield, an aura and the speed savers.
			for (Feature added : new Feature[]{Feature.ITEM_PHYSICS, Feature.NO_VIEW_BOB, Feature.NO_PUMPKIN, Feature.SIDE_SHIELD,
					Feature.AURA, Feature.FAR_CLUTTER, Feature.PARTICLE_LIMIT}) set(added, true);
			singleplayer.getServer().runCommand("item replace entity @p weapon.offhand with minecraft:shield");
			singleplayer.getServer().runCommand("item replace entity @p armor.head with minecraft:carved_pumpkin");
			singleplayer.getServer().runCommand("execute as @p at @p run summon minecraft:item ~ ~ ~2 {Item:{id:\"minecraft:diamond_sword\"},PickupDelay:32767}");
			singleplayer.getServer().runCommand("execute as @p at @p run summon minecraft:item ~1 ~ ~2 {Item:{id:\"minecraft:oak_log\"},PickupDelay:32767}");
			singleplayer.getServer().runCommand("execute as @p at @p run tp @s ~ ~ ~ 0 40");
			context.waitTicks(30);
			context.takeScreenshot("2a-flat-items-side-shield");
			context.runOnClient(client -> client.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK));
			context.waitTicks(20);
			context.takeScreenshot("2b-aura");
			context.runOnClient(client -> client.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON));
			for (Feature added : new Feature[]{Feature.SIDE_SHIELD, Feature.AURA, Feature.FAR_CLUTTER}) set(added, false);
			singleplayer.getServer().runCommand("item replace entity @p armor.head with minecraft:netherite_helmet[minecraft:damage=120]");
			singleplayer.getServer().runCommand("kill @e[type=minecraft:item]");
			singleplayer.getServer().runCommand("execute as @p at @p run tp @s ~ ~ ~ 0 20");

			// Waypoints, the backpack, the pickup log and another crosshair.
			set(Feature.INVENTORY, true);
			ZenConfig.setCrosshairShape(1);
			context.runOnClient(client -> zen.client.Waypoints.add("Home"));
			singleplayer.getServer().runCommand("execute as @p at @p run tp @s ~ ~ ~-12 0 10");
			context.waitTicks(20);
			singleplayer.getServer().runCommand("give @p minecraft:oak_log 16");
			singleplayer.getServer().runCommand("give @p minecraft:diamond 3");
			context.waitTicks(10);
			context.takeScreenshot("2e-waypoint-inventory");
			context.setScreen(zen.client.WaypointScreen::new);
			context.waitTicks(20);
			context.takeScreenshot("2f-waypoint-screen");
			context.setScreen(() -> new net.minecraft.client.gui.screen.GameMenuScreen(true));
			context.waitTicks(20);
			context.takeScreenshot("2g-pause-menu");
			context.setScreen(() -> null);

			// The new switches that reach into the game: hitboxes, chat and the low health glow.
			set(Feature.HITBOXES, true);
			set(Feature.CHAT_TIME, true);
			ZenConfig.setCrosshairShape(0);
			singleplayer.getServer().runCommand("execute as @p at @p run summon minecraft:pig ~-1 ~ ~2 {NoAI:1b}");
			singleplayer.getServer().runCommand("execute as @p at @p run summon minecraft:cow ~3 ~ ~8 {NoAI:1b}");
			for (int i = 0; i < 3; i++) singleplayer.getServer().runCommand("tellraw @a \"Hello from the server\"");
			singleplayer.getServer().runCommand("damage @p 15");
			context.waitTicks(20);
			context.takeScreenshot("2h-hitbox-chat-glow");
			// Aim straight at the near pig: its box should turn red.
			singleplayer.getServer().runCommand("execute as @p at @p anchored eyes run tp @s ~ ~ ~ facing entity @e[type=minecraft:pig,limit=1,sort=nearest] eyes");
			context.waitTicks(20);
			context.takeScreenshot("2i-hitbox-aimed");
			set(Feature.CHUNK_BORDERS, true);
			context.waitTicks(5);
			context.takeScreenshot("2j-chunk-borders");
			set(Feature.CHUNK_BORDERS, false);
			// A larger drawn box, and health bars with a hurt pig among them.
			ZenConfig.setHitboxSize(1.3);
			singleplayer.getServer().runCommand("damage @e[type=minecraft:pig,limit=1,sort=nearest] 5");
			context.waitTicks(30);
			context.takeScreenshot("2k-hitbox-large-health");
			ZenConfig.setHitboxSize(1.0);
			ZenConfig.setHealthStyle(1);
			context.waitTicks(5);
			context.takeScreenshot("2l-health-hearts");
			ZenConfig.setHealthStyle(2);
			context.waitTicks(5);
			context.takeScreenshot("2l-health-numbers");
			ZenConfig.setHealthStyle(0);
			set(Feature.HITBOXES, false);

			// Zoom, then motion blur in the middle of a turn.
			context.getInput().holdKey(org.lwjgl.glfw.GLFW.GLFW_KEY_C);
			context.waitTicks(20);
			context.takeScreenshot("2m-zoom");
			context.getInput().releaseKey(org.lwjgl.glfw.GLFW.GLFW_KEY_C);
			ZenConfig.setBlurStrength(3);
			set(Feature.MOTION_BLUR, true);
			context.waitTicks(20);
			context.takeScreenshot("2n-blur-still");
			context.runOnClient(client -> client.player.changeLookDirection(250, 0));
			context.takeScreenshot("2o-blur-turning");
			if (!zen.client.CameraBlur.usable() || !zen.client.CameraBlur.drawn()) throw new AssertionError("camera blur did not draw");
			ZenConfig.setBlurStyle(1);
			context.waitTicks(5);
			context.takeScreenshot("2o-blur-trail");
			ZenConfig.setBlurStyle(0);
			set(Feature.MOTION_BLUR, false);

			// Freelook from the front.
			ZenConfig.setFreelookCamera(1);
			context.getInput().holdKey(org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_ALT);
			context.waitTicks(10);
			context.takeScreenshot("2p-freelook-front");
			context.getInput().releaseKey(org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_ALT);
			ZenConfig.setFreelookCamera(0);
			context.waitTicks(5);
			set(Feature.INVENTORY, false);
			singleplayer.getServer().runCommand("effect give @p minecraft:instant_health 1 5");
			context.waitTicks(10);

			// Health bars stay over the mob while the camera bobs from walking.
			singleplayer.getServer().runCommand("execute as @p at @p run tp @s ~ ~ ~ 0 15");
			singleplayer.getServer().runCommand("execute at @p run summon minecraft:pig ~1.5 ~ ~9 {NoAI:1b}");
			context.waitTicks(20);
			context.getInput().holdKey(org.lwjgl.glfw.GLFW.GLFW_KEY_W);
			context.waitTicks(12);
			context.takeScreenshot("9d-health-walking-a");
			context.waitTicks(3);
			context.takeScreenshot("9d-health-walking-b");
			context.getInput().releaseKey(org.lwjgl.glfw.GLFW.GLFW_KEY_W);
			context.waitTicks(10);

			// Loot beams over things on the ground.
			singleplayer.getServer().runCommand("execute as @p at @p run tp @s ~ ~ ~ 0 20");
			String[] loot = {"minecraft:totem_of_undying", "minecraft:ender_pearl", "minecraft:dirt"};
			for (int i = 0; i < loot.length; i++) {
				singleplayer.getServer().runCommand("execute at @p run summon minecraft:item ~" + (2 - i * 2)
						+ " ~ ~6 {Item:{id:\"" + loot[i] + "\",count:3},PickupDelay:32767,Tags:[\"loot\"]}");
			}
			context.waitTicks(30);
			context.takeScreenshot("9a-loot-beams");
			// Night, without and then with fullbright.
			singleplayer.getServer().runCommand("time set midnight");
			context.waitTicks(30);
			context.takeScreenshot("9b-night");
			set(Feature.FULLBRIGHT, true);
			context.waitTicks(20);
			context.takeScreenshot("9c-night-fullbright");
			set(Feature.FULLBRIGHT, false);
			singleplayer.getServer().runCommand("time set noon");
			singleplayer.getServer().runCommand("kill @e[tag=loot]");
			context.waitTicks(20);

			// Lit TNT shows how long it has left, and a match ending is answered with gg.
			singleplayer.getServer().runCommand("execute at @p run summon minecraft:tnt ~1.2 ~ ~4 {fuse:200,NoGravity:1b,Tags:[\"fuse\"]}");
			context.waitTicks(20);
			context.takeScreenshot("9e-tnt-timer");
			singleplayer.getServer().runCommand("kill @e[tag=fuse]");
			set(Feature.AUTO_GG, true);
			singleplayer.getServer().runCommand("tellraw @a \"Winner: Steve\"");
			context.waitTicks(50);
			context.takeScreenshot("9f-auto-gg");
			set(Feature.AUTO_GG, false);

			// Per box looks: other glass styles, sizes and backgrounds.
			ZenConfig.setBoxGlass(HudBox.CLOCK, 1);
			ZenConfig.setBoxColor(HudBox.FPS, 3);
			ZenConfig.setBoxTextColor(HudBox.PING, 2);
			ZenConfig.setBoxLabel(HudBox.CPS, false);
			ZenConfig.setArmorLayout(1);
			ZenConfig.setKeyMouse(false);
			ZenConfig.setBoxGlass(HudBox.POTIONS, 2);
			ZenConfig.setBoxScale(HudBox.POTIONS, 1.3);
			ZenConfig.setBoxScale(HudBox.FPS, 0.85);
			ZenConfig.setBoxOpacity(HudBox.FPS, 1.0);
			ZenConfig.setBoxRoundness(HudBox.KEYSTROKES, 2.0);
			ZenConfig.setBoxOpacity(HudBox.ARMOR, 0.3);
			context.waitTicks(10);
			context.takeScreenshot("2b-hud-styled");
			ZenConfig.resetPositions();
			ZenConfig.setArmorLayout(0);
			ZenConfig.setKeyMouse(true);
			for (HudBox box : HudBox.values()) ZenConfig.resetBox(box);

			// The flat fallback, for drivers that cannot run the glass shader.
			set(Feature.LIQUID_GLASS, false);
			context.waitTicks(10);
			context.takeScreenshot("2c-hud-flat");
			set(Feature.LIQUID_GLASS, true);

			// Freelook: hold the key and turn the view.
			context.getInput().holdKey(org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_ALT);
			context.waitTicks(5);
			context.runOnClient(client -> client.player.changeLookDirection(700, 0));
			context.waitTicks(10);
			context.takeScreenshot("2d-freelook");
			context.getInput().releaseKey(org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_ALT);
			context.waitTicks(5);

			// New looks, seen in the world: dragon wings with a new cape and hat.
			set(Feature.CAPE, true);
			set(Feature.WINGS, true);
			set(Feature.HAT, true);
			ZenConfig.setCapeStyle(12);
			ZenConfig.setWingStyle(8);
			ZenConfig.setHatStyle(16);
			context.runOnClient(client -> client.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK));
			context.waitTicks(30);
			context.takeScreenshot("7i-dragon-wings");
			set(Feature.WINGS, false);
			ZenConfig.setCapeStyle(14);
			context.waitTicks(20);
			context.takeScreenshot("7j-sharp-cape");
			ZenConfig.setCapeStyle(0);
			ZenConfig.setWingStyle(0);
			ZenConfig.setHatStyle(0);

			// Cosmetics from behind and in front, and the new combat aids.
			context.setScreen(() -> null);
			for (Feature feature : new Feature[]{Feature.CAPE, Feature.WINGS, Feature.HALO, Feature.HAT,
					Feature.TRAIL, Feature.TOTEM_WARNING, Feature.FACE, Feature.PET}) set(feature, true);
			singleplayer.getServer().runCommand("execute as @p at @p run tp @s ~ ~ ~ 0 10");
			context.runOnClient(client -> client.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK));
			context.waitTicks(20);
			context.takeScreenshot("7a-cosmetics-back");
			context.getInput().holdKey(org.lwjgl.glfw.GLFW.GLFW_KEY_W);
			context.getInput().holdKey(org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_CONTROL);
			context.waitTicks(25);
			context.takeScreenshot("7a-running-trail");
			// The cloth cape on its own, flying behind a run and hanging at a sneak.
			set(Feature.WINGS, false);
			context.waitTicks(20);
			context.takeScreenshot("7f-cape-running");
			context.getInput().releaseKey(org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_CONTROL);
			context.getInput().releaseKey(org.lwjgl.glfw.GLFW.GLFW_KEY_W);
			context.waitTicks(20);
			context.takeScreenshot("7g-cape-resting");
			context.getInput().holdKey(org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_SHIFT);
			context.waitTicks(20);
			context.takeScreenshot("7h-cape-sneaking");
			context.getInput().releaseKey(org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_SHIFT);
			set(Feature.WINGS, true);
			set(Feature.NAME_TAG, true);
			set(Feature.NAME_BADGE, true);
			context.waitTicks(20);
			ZenConfig.setHatStyle(1);
			ZenConfig.setCapeStyle(1);
			context.runOnClient(client -> client.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_FRONT));
			context.waitTicks(20);
			context.takeScreenshot("7b-cosmetics-front");
			set(Feature.WINGS, false);
			ZenConfig.setHatStyle(2);
			context.runOnClient(client -> client.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK));
			context.waitTicks(20);
			context.takeScreenshot("7c-cape-back");
			set(Feature.WINGS, true);
			ZenConfig.setWingStyle(4);
			ZenConfig.setCapeStyle(4);
			ZenConfig.setHatStyle(7);
			ZenConfig.setHaloStyle(3);
			context.waitTicks(20);
			context.takeScreenshot("7d-new-designs-back");
			ZenConfig.setFaceStyle(5);
			ZenConfig.setPetStyle(4);
			context.runOnClient(client -> client.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_FRONT));
			context.waitTicks(20);
			context.takeScreenshot("7e-face-pet-front");
			context.runOnClient(client -> client.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON));

			// Damage numbers, totem pops, the minimap, a name alert, a hit colour and small hands.
			set(Feature.MINIMAP, true);
			set(Feature.SMALL_HANDS, true);
			set(Feature.HIT_COLOR, true);
			set(Feature.HIT_SOUND, true);
			set(Feature.HIT_EFFECT, true);
			ZenConfig.setHitColor(1);
			singleplayer.getServer().runCommand("item replace entity @p weapon.mainhand with minecraft:diamond_sword");
			singleplayer.getServer().runCommand("item replace entity @p weapon.offhand with minecraft:shield");
			set(Feature.LOW_SHIELD, true);
			singleplayer.getServer().runCommand("execute as @p at @p run tp @s ~ ~ ~ 0 15");
			singleplayer.getServer().runCommand("execute as @p at @p run summon minecraft:pig ~ ~ ~2.2 {NoAI:1b,Tags:[\"zen\"]}");
			singleplayer.getServer().runCommand("tellraw @a \"<Alex> nice one Player0\"");
			context.waitTicks(30);
			singleplayer.getServer().runCommand("execute as @p at @p anchored eyes run tp @s ~ ~ ~ facing entity @e[tag=zen,limit=1] eyes");
			context.waitTicks(10);
			context.getInput().pressMouse(org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT);
			context.waitTicks(4);
			context.takeScreenshot("8a-hit-numbers-minimap");
			context.waitTicks(20);
			context.takeScreenshot("8b-hands-minimap");
			// The shulker peek, drawn over a chest screen's place.
			set(Feature.SMALL_HANDS, false);
			set(Feature.LOW_SHIELD, false);
			context.waitTicks(10);
			context.takeScreenshot("8c-hands-normal");
			singleplayer.getServer().runCommand("item replace entity @p inventory.0 with minecraft:shulker_box[container=[{slot:0,item:{id:\"minecraft:diamond\",count:12}},{slot:10,item:{id:\"minecraft:ender_pearl\",count:16}},{slot:26,item:{id:\"minecraft:totem_of_undying\",count:1}}]]");
			context.waitTicks(10);
			context.setScreen(() -> new net.minecraft.client.gui.screen.ingame.InventoryScreen(net.minecraft.client.MinecraftClient.getInstance().player));
			context.waitTicks(10);
			// The first backpack slot, in window pixels.
			int[] at = context.computeOnClient(client -> {
				double scale = client.getWindow().getScaleFactor();
				int left = (client.getWindow().getScaledWidth() - 176) / 2;
				int top = (client.getWindow().getScaledHeight() - 166) / 2;
				return new int[]{(int) ((left + 16) * scale), (int) ((top + 92) * scale)};
			});
			context.getInput().setCursorPos(at[0], at[1]);
			context.waitTicks(10);
			context.takeScreenshot("8d-shulker-peek");
			context.setScreen(() -> null);
			// Your own totem going off is counted like anyone's.
			singleplayer.getServer().runCommand("item replace entity @p weapon.offhand with minecraft:totem_of_undying");
			context.waitTicks(10);
			singleplayer.getServer().runCommand("damage @p 100");
			context.waitTicks(8);
			context.takeScreenshot("8e-totem-pop");
			context.waitTicks(40);
			// What is left of Zen's HUD when EvergreenHUD is installed.
			System.setProperty("zen.pretendEvergreen", "true");
			context.waitTicks(10);
			context.takeScreenshot("8f-with-evergreen-hud");
			ZenScreen.selectTab(0);
			context.setScreen(ZenScreen::new);
			context.waitTicks(20);
			context.takeScreenshot("8g-with-evergreen-menu");
			context.setScreen(() -> null);
			System.clearProperty("zen.pretendEvergreen");
			// The one tap performance settings must all be values the game accepts.
			context.runOnClient(client -> {
				for (int level = 2; level >= 0; level--) zen.client.Performance.apply(level);
			});
			context.waitTicks(20);
			// Saving a setup and loading it again brings the choice back.
			ZenConfig.setPetStyle(2);
			if (!ZenConfig.saveSetup(0)) throw new AssertionError("setup not saved");
			ZenConfig.setPetStyle(3);
			if (!ZenConfig.loadSetup(0) || ZenConfig.petStyle() != 2) throw new AssertionError("setup not loaded");
			context.runOnClient(client -> client.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON));

			// Each sky, looking up a little towards the south.
			singleplayer.getServer().runCommand("execute as @p at @p run tp @s ~ ~ ~ 0 -18");
			set(Feature.CUSTOM_SKY, true);
			for (int sky = 0; sky < 5; sky++) {
				ZenConfig.setSkyStyle(sky);
				context.waitTicks(15);
				context.takeScreenshot("6s-sky-" + sky);
			}
			if (!zen.client.CustomSky.drawn()) throw new AssertionError("the custom sky did not draw");
			set(Feature.CUSTOM_SKY, false);
			ZenConfig.setSkyStyle(0);

			// Each emote, part way through.
			singleplayer.getServer().runCommand("execute as @p at @p run tp @s ~ ~ ~ 0 0");
			// Nothing in the way of the camera: no mobs, HUD or cosmetics.
			singleplayer.getServer().runCommand("kill @e[type=!minecraft:player]");
			Feature[] worn = java.util.Arrays.stream(new Feature[]{Feature.CAPE, Feature.WINGS, Feature.HALO, Feature.HAT,
					Feature.TRAIL, Feature.FACE, Feature.PET, Feature.WAYPOINTS}).filter(ZenConfig::isOn).toArray(Feature[]::new);
			for (Feature feature : worn) set(feature, false);
			context.runOnClient(client -> client.options.hudHidden = true);
			context.waitTicks(40);
			for (zen.client.Emotes.Emote emote : zen.client.Emotes.Emote.values()) {
				context.runOnClient(client -> zen.client.Emotes.start(emote));
				context.waitTicks(14);
				context.takeScreenshot("6e-emote-" + emote.name().toLowerCase(java.util.Locale.ROOT));
				context.runOnClient(client -> zen.client.Emotes.stop());
				context.waitTicks(3);
			}
			context.runOnClient(client -> client.options.hudHidden = false);
			for (Feature feature : worn) set(feature, true);
			// The wheel: point at a slot, then click it.
			context.setScreen(zen.client.EmoteScreen::new);
			context.waitTicks(15);
			context.takeScreenshot("6e-wheel-open");
			int[] slot = context.computeOnClient(client -> {
				double[] middle = ((zen.client.EmoteScreen) client.currentScreen).slotCenter(3);
				double scale = client.getWindow().getScaleFactor();
				return new int[]{(int) (middle[0] * scale), (int) (middle[1] * scale)};
			});
			context.getInput().setCursorPos(slot[0], slot[1]);
			context.waitTicks(10);
			context.takeScreenshot("6e-wheel-pointing");
			click(context, slot, org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT);
			if (context.computeOnClient(client -> zen.client.Emotes.current()) != zen.client.Emotes.Emote.values()[3]) {
				throw new AssertionError("the wheel did not start the emote");
			}
			context.runOnClient(client -> zen.client.Emotes.stop());

			// A crystal vanishes as you hit it, before the server has answered.
			set(Feature.CRYSTAL_OPTIMIZER, true);
			set(Feature.SHIELD_STATUS, true);
			singleplayer.getServer().runCommand("effect clear @p");
			// The crystal and anchor really explode on the server, so the player must live through it.
			singleplayer.getServer().runCommand("effect give @p minecraft:resistance 60 4");
			singleplayer.getServer().runCommand("execute as @p at @p run tp @s ~ ~ ~ 0 0");
			singleplayer.getServer().runCommand("execute at @p run summon minecraft:end_crystal ~ ~ ~2.5 {Tags:[\"opt\"]}");
			context.waitTicks(20);
			boolean gone = context.computeOnClient(client -> {
				for (net.minecraft.entity.Entity entity : client.world.getEntities()) {
					if (entity instanceof net.minecraft.entity.decoration.EndCrystalEntity) {
						client.interactionManager.attackEntity(client.player, entity);
						return entity.isRemoved();
					}
				}
				throw new AssertionError("no crystal to hit");
			});
			if (!gone) throw new AssertionError("the crystal optimizer did nothing");
			context.waitTicks(20);
			set(Feature.CRYSTAL_OPTIMIZER, false);

			// An anchor set off outside the Nether is cleared at once.
			set(Feature.ANCHOR_OPTIMIZER, true);
			singleplayer.getServer().runCommand("item replace entity @p weapon.mainhand with minecraft:air");
			singleplayer.getServer().runCommand("item replace entity @p weapon.offhand with minecraft:shield");
			singleplayer.getServer().runCommand("execute at @p run setblock ~2 ~ ~ minecraft:respawn_anchor[charges=1]");
			context.waitTicks(20);
			context.takeScreenshot("9g-weapons-before");
			boolean cleared = context.computeOnClient(client -> {
				net.minecraft.util.math.BlockPos pos = client.player.getBlockPos().add(2, 0, 0);
				if (!client.world.getBlockState(pos).isOf(net.minecraft.block.Blocks.RESPAWN_ANCHOR)) {
					throw new AssertionError("no anchor to use");
				}
				client.interactionManager.interactBlock(client.player, net.minecraft.util.Hand.MAIN_HAND,
						new net.minecraft.util.hit.BlockHitResult(net.minecraft.util.math.Vec3d.ofCenter(pos),
								net.minecraft.util.math.Direction.UP, pos, false));
				return client.world.getBlockState(pos).isAir();
			});
			if (!cleared) throw new AssertionError("the anchor optimizer did nothing");
			context.waitTicks(20);
			context.takeScreenshot("9g-weapons-after");
			set(Feature.ANCHOR_OPTIMIZER, false);
			set(Feature.SHIELD_STATUS, false);

			for (int tab = 0; tab < ZenScreen.tabCount(); tab++) {
				ZenScreen.selectTab(tab);
				context.setScreen(ZenScreen::new);
				context.waitTicks(30);
				context.takeScreenshot("3-menu-" + tab);
			}

			// Further down the tabs that have settings.
			for (int tab = 0; tab < ZenScreen.tabCount(); tab++) {
				ZenScreen.selectTab(tab);
				ZenScreen.scrollNext(500);
				context.setScreen(ZenScreen::new);
				context.waitTicks(30);
				context.takeScreenshot("3b-menu-bottom-" + tab);
			}

			// Module pages, as a right click opens them.
			for (Feature feature : new Feature[]{Feature.HEALTH_BARS, Feature.FPS, Feature.ZOOM, Feature.HITBOXES,
					Feature.KEYSTROKES, Feature.LOOT_BEAMS}) {
				ZenScreen.openModule(feature);
				context.setScreen(ZenScreen::new);
				context.waitTicks(20);
				context.takeScreenshot("3c-page-" + feature.name().toLowerCase(java.util.Locale.ROOT));
			}

			// Real clicks on a card: left switches the module, right opens its page.
			ZenScreen.selectTab(0);
			context.setScreen(ZenScreen::new);
			context.waitTicks(20);
			int[] card = context.computeOnClient(client -> {
				double[] middle = ((ZenScreen) client.currentScreen).cardCenter(Feature.FPS);
				double scale = client.getWindow().getScaleFactor();
				return new int[]{(int) (middle[0] * scale), (int) (middle[1] * scale)};
			});
			boolean wasOn = ZenConfig.isOn(Feature.FPS);
			click(context, card, org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT);
			if (ZenConfig.isOn(Feature.FPS) == wasOn) throw new AssertionError("left click did not switch the module");
			click(context, card, org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT);
			click(context, card, org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_RIGHT);
			if (ZenScreen.page() != Feature.FPS) throw new AssertionError("right click did not open the settings");
			context.takeScreenshot("3d-right-clicked");
			context.setScreen(() -> null);

			// A key of your own switches a module while playing.
			ZenConfig.setBind(Feature.FULLBRIGHT, org.lwjgl.glfw.GLFW.GLFW_KEY_K);
			boolean bright = ZenConfig.isOn(Feature.FULLBRIGHT);
			context.getInput().holdKey(org.lwjgl.glfw.GLFW.GLFW_KEY_K);
			context.waitTicks(3);
			context.getInput().releaseKey(org.lwjgl.glfw.GLFW.GLFW_KEY_K);
			context.waitTicks(3);
			if (ZenConfig.isOn(Feature.FULLBRIGHT) == bright) throw new AssertionError("own key did nothing");
			ZenConfig.toggle(Feature.FULLBRIGHT);
			ZenConfig.setBind(Feature.FULLBRIGHT, -1);

			// A tinted panel in a chosen colour, and no panels at all.
			context.setScreen(() -> null);
			ZenConfig.setPanelColor(4);
			context.waitTicks(10);
			context.takeScreenshot("4c-hud-red-panels");
			set(Feature.HUD_BACKGROUND, false);
			context.waitTicks(10);
			context.takeScreenshot("4d-hud-no-panels");
			set(Feature.HUD_BACKGROUND, true);
			ZenConfig.setGlassStyle(0);

			context.setScreen(HudEditorScreen::new);
			context.waitTicks(15);
			context.takeScreenshot("4-hud-editor");
			context.setScreen(() -> {
				HudEditorScreen editor = new HudEditorScreen();
				editor.select(HudBox.FPS);
				return editor;
			});
			context.waitTicks(15);
			context.takeScreenshot("4b-hud-editor-box");
			context.setScreen(() -> {
				HudEditorScreen editor = new HudEditorScreen();
				editor.showList();
				return editor;
			});
			context.waitTicks(15);
			context.takeScreenshot("4b-hud-editor-list");

			// Real presses: the small button brings the panel out, a switch works and a row opens its options.
			context.setScreen(HudEditorScreen::new);
			context.waitTicks(10);
			click(context, point(context, editor -> editor.modulesButton()), org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT);
			if (!context.computeOnClient(client -> ((HudEditorScreen) client.currentScreen).panelOpen())) {
				throw new AssertionError("the button did not open the panel");
			}
			boolean sprint = ZenConfig.isOn(Feature.SPRINT_STATUS);
			click(context, point(context, editor -> editor.rowPoint(HudBox.SPRINT, true)), org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT);
			if (ZenConfig.isOn(Feature.SPRINT_STATUS) == sprint) throw new AssertionError("the switch did nothing");
			click(context, point(context, editor -> editor.rowPoint(HudBox.SPRINT, true)), org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT);
			click(context, point(context, editor -> editor.rowPoint(HudBox.SPRINT, false)), org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT);
			if (context.computeOnClient(client -> ((HudEditorScreen) client.currentScreen).shownBox()) != HudBox.SPRINT) {
				throw new AssertionError("a row did not open its options");
			}
			context.takeScreenshot("4b-hud-editor-picked-from-list");

			// Dragging a box moves it.
			context.setScreen(HudEditorScreen::new);
			context.waitTicks(10);
			int[] from = context.computeOnClient(client -> {
				double scale = client.getWindow().getScaleFactor();
				double[] line = HudBox.FPS.bounds(client.getWindow().getScaledWidth(), client.getWindow().getScaledHeight());
				return new int[]{(int) ((line[0] + line[2] / 2) * scale), (int) ((line[1] + line[3] / 2) * scale)};
			});
			context.getInput().setCursorPos(from[0], from[1]);
			context.waitTicks(3);
			context.getInput().holdMouse(org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT);
			context.waitTicks(3);
			context.getInput().setCursorPos(from[0] + 240, from[1] + 120);
			context.waitTicks(5);
			context.takeScreenshot("4b-hud-editor-dragging");
			context.getInput().releaseMouse(org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT);
			context.waitTicks(5);
			if (!ZenConfig.moved(HudBox.FPS)) throw new AssertionError("dragging did not move the box");
			ZenConfig.resetBox(HudBox.FPS);
			ZenConfig.resetPositions();
			// The new background styles.
			ZenConfig.setBoxGlass(HudBox.FPS, 4);
			ZenConfig.setBoxGlass(HudBox.PING, 5);
			ZenConfig.setBoxColor(HudBox.COORDS, 7);
			ZenConfig.setBoxGlass(HudBox.COORDS, 4);
			context.setScreen(() -> null);
			context.waitTicks(10);
			context.takeScreenshot("4e-hud-solid-outline");
			for (HudBox box : HudBox.values()) ZenConfig.resetBox(box);

			// A small, phone sized screen: the same GUI at a larger scale.
			context.runOnClient(client -> client.getWindow().setScaleFactor(3));
			for (int tab : new int[]{0, 2, 3, 5, 6, 7}) {
				ZenScreen.selectTab(tab);
				context.setScreen(ZenScreen::new);
				context.waitTicks(30);
				context.takeScreenshot("5-small-menu-" + tab);
			}
			context.setScreen(() -> null);
			context.waitTicks(10);
			context.takeScreenshot("6-small-hud");
			context.setScreen(HudEditorScreen::new);
			context.waitTicks(15);
			context.takeScreenshot("6b-small-editor");
			context.setScreen(() -> {
				HudEditorScreen editor = new HudEditorScreen();
				editor.select(HudBox.CLOCK);
				return editor;
			});
			context.waitTicks(15);
			context.takeScreenshot("6c-small-editor-box");
		}

		// Back at the title screen: the Zen main menu, at the normal GUI size again.
		context.runOnClient(client -> client.getWindow().setScaleFactor(2));
		context.setScreen(net.minecraft.client.gui.screen.TitleScreen::new);
		context.waitTicks(60);
		context.takeScreenshot("0-main-menu");
		context.setScreen(ZenScreen::new);
		context.waitTicks(20);
		context.takeScreenshot("0b-menu-from-title");

		// Each scenery picture behind the menu.
		for (int scene = 1; scene <= 4; scene++) {
			ZenConfig.setScene(scene);
			context.setScreen(net.minecraft.client.gui.screen.TitleScreen::new);
			context.waitTicks(30);
			context.takeScreenshot("0m-scene-" + scene);
		}
		ZenConfig.setScene(0);
		// Pointing at a tab lights it.
		ZenScreen.selectTab(1);
		context.setScreen(ZenScreen::new);
		context.waitTicks(20);
		double[] over = context.computeOnClient(client -> {
			double scale = client.getWindow().getScaleFactor();
			int w = Math.min(client.getWindow().getScaledWidth() - 12, 470);
			int h = Math.min(client.getWindow().getScaledHeight() - 12, 290);
			return new double[]{((client.getWindow().getScaledWidth() - w) / 2 + w / 2) * scale,
					((client.getWindow().getScaledHeight() - h) / 2 + 41) * scale};
		});
		context.getInput().setCursorPos(over[0], over[1]);
		context.waitTicks(10);
		context.takeScreenshot("0n-menu-tooltip");

		// Other backgrounds, the Minecraft logo and the phone sized layout.
		ZenConfig.setBackground(1);
		context.setScreen(net.minecraft.client.gui.screen.TitleScreen::new);
		context.waitTicks(30);
		context.takeScreenshot("0c-main-menu-sunset");
		ZenConfig.setBackgroundColor(4);
		ZenConfig.setMenuLogo(1);
		context.setScreen(net.minecraft.client.gui.screen.TitleScreen::new);
		context.waitTicks(30);
		context.takeScreenshot("0e-main-menu-colour-vanilla-logo");
		ZenConfig.setMenuLogo(0);
		ZenConfig.setBackground(4);
		context.setScreen(net.minecraft.client.gui.screen.TitleScreen::new);
		context.waitTicks(30);
		context.takeScreenshot("0f-main-menu-none");
		for (int style = 5; style <= 8; style++) {
			ZenConfig.setBackground(style);
			context.setScreen(net.minecraft.client.gui.screen.TitleScreen::new);
			context.waitTicks(30);
			context.takeScreenshot("0g-main-menu-" + style);
		}
		// The skin preview, from the front, the back and on a small screen.
		for (Feature feature : new Feature[]{Feature.CAPE, Feature.WINGS, Feature.HAT, Feature.HALO}) set(feature, true);
		ZenConfig.setHatStyle(0);
		ZenScreen.selectTab(ZenScreen.tabCount() - 3);
		double[] angles = {25, 150, 270};
		for (int i = 0; i < angles.length; i++) {
			zen.client.SkinPreview.hold(angles[i]);
			context.setScreen(ZenScreen::new);
			context.waitTicks(20);
			context.takeScreenshot("0i-preview-" + i);
		}
		context.runOnClient(client -> client.getWindow().setScaleFactor(3));
		zen.client.SkinPreview.hold(200);
		context.setScreen(ZenScreen::new);
		context.waitTicks(20);
		context.takeScreenshot("0j-preview-small");
		context.runOnClient(client -> client.getWindow().setScaleFactor(2));

		// Every kind of cosmetic in the picker, wearing some of the newer designs.
		ZenConfig.setCapeStyle(4);
		ZenConfig.setWingStyle(4);
		ZenConfig.setHatStyle(7);
		ZenConfig.setHaloStyle(3);
		zen.client.SkinPreview.hold(155);
		for (int kind = 0; kind < 9; kind++) {
			zen.client.FittingRoom.show(kind);
			context.setScreen(ZenScreen::new);
			context.waitTicks(20);
			context.takeScreenshot("0k-picker-" + kind);
		}
		ZenConfig.setWingStyle(8);
		ZenConfig.setCapeStyle(15);
		zen.client.FittingRoom.show(1);
		ZenScreen.scrollNext(1000);
		context.setScreen(ZenScreen::new);
		context.waitTicks(20);
		context.takeScreenshot("0k-picker-1-bottom");
		ZenScreen.scrollNext(1000);
		zen.client.FittingRoom.show(0);
		context.setScreen(ZenScreen::new);
		context.waitTicks(20);
		context.takeScreenshot("0k-picker-0-bottom");
		zen.client.FittingRoom.show(2);
		ZenScreen.scrollNext(1000);
		context.setScreen(ZenScreen::new);
		context.waitTicks(20);
		context.takeScreenshot("0k-picker-2-bottom");
		ZenConfig.setHatStyle(5);
		ZenConfig.setWingStyle(3);
		ZenConfig.setCapeStyle(7);
		zen.client.SkinPreview.hold(25);
		zen.client.FittingRoom.show(1);
		context.setScreen(ZenScreen::new);
		context.waitTicks(20);
		context.takeScreenshot("0l-picker-front");
		context.runOnClient(client -> client.getWindow().setScaleFactor(3));
		context.setScreen(ZenScreen::new);
		context.waitTicks(20);
		context.takeScreenshot("0l-picker-small");
		context.runOnClient(client -> client.getWindow().setScaleFactor(2));

		// The Style tab: fonts and backgrounds, then further down.
		ZenScreen.selectTab(ZenScreen.tabCount() - 2);
		context.setScreen(ZenScreen::new);
		context.waitTicks(20);
		context.takeScreenshot("0h-style-tab");
		ZenScreen.selectTab(ZenScreen.tabCount() - 2);
		ZenScreen.scrollNext(190);
		context.setScreen(ZenScreen::new);
		context.waitTicks(20);
		context.takeScreenshot("0h-style-tab-lower");
		ZenConfig.setBackground(0);
		context.runOnClient(client -> client.getWindow().setScaleFactor(3));
		context.setScreen(net.minecraft.client.gui.screen.TitleScreen::new);
		context.waitTicks(30);
		context.takeScreenshot("0d-main-menu-small");
		context.runOnClient(client -> client.getWindow().setScaleFactor(2));
		context.setScreen(net.minecraft.client.gui.screen.TitleScreen::new);
		context.waitTicks(30);

		// Press the real buttons.
		click(context, button(context, "Packs"), org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(10);
		context.waitForScreen(net.minecraft.client.gui.screen.pack.PackScreen.class);
		context.takeScreenshot("7a-resource-packs");
		context.setScreen(net.minecraft.client.gui.screen.TitleScreen::new);
		context.waitTicks(30);
		click(context, button(context, "Jump back in"), org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitFor(client -> client.world != null && client.player != null && client.currentScreen == null, 2400);
		context.waitTicks(20);
		context.takeScreenshot("7b-jumped-back-in");
		context.setScreen(() -> new net.minecraft.client.gui.screen.GameMenuScreen(true));
		context.clickScreenButton("menu.returnToMenu");
		context.waitForScreen(net.minecraft.client.gui.screen.TitleScreen.class);
		// Give the world's server time to finish saving and stop.
		context.waitFor(client -> !client.isIntegratedServerRunning() && client.getServer() == null, 2400);
		context.waitTicks(100);
		context.setScreen(net.minecraft.client.gui.screen.TitleScreen::new);
		context.waitTicks(10);
	}
}
