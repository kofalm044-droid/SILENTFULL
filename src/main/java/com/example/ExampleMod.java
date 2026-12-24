package com.example;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.EntityHitResult;
import org.lwjgl.glfw.GLFW;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ExampleMod implements ClientModInitializer {
	public enum ThemeMode {
		CYAN("Cyan Glass", 0xE6050B16, 0xCC09182E, 0xFF1456D8, 0xFF4CC9FF, 0.50F, 0.66F),
		VIOLET("Violet Recode", 0xE60D0A1A, 0xCC1B1533, 0xFF6D28D9, 0xFFC084FC, 0.72F, 0.86F),
		AURORA("Aurora Flow", 0xE6041016, 0xCC08222C, 0xFF0EA5E9, 0xFF2DD4BF, 0.42F, 0.78F),
		SUNSET("Sunset Neon", 0xE6120714, 0xCC240D22, 0xFFDB2777, 0xFFF59E0B, 0.92F, 0.12F),
		CYBER_ICE("Cyber Ice", 0xE6040D18, 0xCC081D30, 0xFF0284C7, 0xFF67E8F9, 0.53F, 0.58F),
		PLASMA("Plasma Wave", 0xE60B0618, 0xCC190D2E, 0xFF4F46E5, 0xFFEC4899, 0.67F, 0.91F),
		TOXIC_MINT("Toxic Mint", 0xE605120E, 0xCC0A241B, 0xFF059669, 0xFFA3E635, 0.40F, 0.23F),
		CRIMSON("Crimson Pulse", 0xE6140608, 0xCC260B10, 0xFF991B1B, 0xFFF97316, 0.98F, 0.06F),
		COBALT("Royal Cobalt", 0xE6050B1C, 0xCC0B1836, 0xFF1E3A8A, 0xFF93C5FD, 0.58F, 0.63F),
		SYNTHWAVE("Synthwave", 0xE611061A, 0xCC210C30, 0xFFC026D3, 0xFF38BDF8, 0.81F, 0.55F),
		GOLD_NOIR("Gold Noir", 0xE6120D05, 0xCC24190A, 0xFF92400E, 0xFFFBBF24, 0.08F, 0.14F),
		JADE("Abyssal Jade", 0xE6041112, 0xCC082124, 0xFF0F766E, 0xFF22D3EE, 0.46F, 0.54F),
		BERRY("Hyper Berry", 0xE6140612, 0xCC260C22, 0xFF9D174D, 0xFFC084FC, 0.91F, 0.76F),
		SOLAR("Solar Flare", 0xE6140A04, 0xCC261408, 0xFFEA580C, 0xFFFACC15, 0.06F, 0.15F),
		GHOST_MONO("Ghost Mono", 0xE6080B12, 0xCC111722, 0xFF475569, 0xFFCBD5E1, 0.58F, 0.55F);

		final String label;
		final int glassBg;
		final int glassInner;
		final int baseDark;
		final int baseBright;
		final float hueA;
		final float hueB;

		ThemeMode(String label, int glassBg, int glassInner, int baseDark, int baseBright, float hueA, float hueB) {
			this.label = label;
			this.glassBg = glassBg;
			this.glassInner = glassInner;
			this.baseDark = baseDark;
			this.baseBright = baseBright;
			this.hueA = hueA;
			this.hueB = hueB;
		}
	}

	public enum SwapMode {
		TALISMAN_TO_SPHERE("Талик <-> Сфера"),
		TALISMAN_TO_TALISMAN("Талик <-> Талик"),
		SPHERE_TO_SPHERE("Сфера <-> Сфера");

		final String label;
		SwapMode(String label) { this.label = label; }
	}

	public enum BindSlot {
		MENU("Меню SILENT", GLFW.GLFW_KEY_RIGHT_SHIFT),
		HUD_TOGGLE("Скрыть HUD", GLFW.GLFW_KEY_G),
		SOUND("Звук тогла", GLFW.GLFW_KEY_V),
		SWAP("AutoSwap", GLFW.GLFW_KEY_R),
		PEARL("Перл (Ё)", GLFW.GLFW_KEY_GRAVE_ACCENT),
		TRAP("Трапка", GLFW.GLFW_KEY_Z),
		DESOR("Дезориент", GLFW.GLFW_KEY_X),
		PLAST("Пласт", GLFW.GLFW_KEY_C),
		EXTRA("FT доп.", GLFW.GLFW_KEY_B),
		AIR_HELPER("Air Helper", GLFW.GLFW_KEY_H),
		HUD_EDITOR("HUD Editor", GLFW.GLFW_KEY_J);

		final String title;
		int keyCode;
		BindSlot(String title, int keyCode) {
			this.title = title;
			this.keyCode = keyCode;
		}
	}

	private static final int TEXT_PRIMARY = 0xFFF7FAFF;
	private static final int TEXT_MUTED = 0xFFA4A1B8;
	private static final int BAR_TRACK = 0xFF1A222E;
	private static final int ABS_BAR = 0xFF7CE8FF;

	public static ThemeMode activeTheme = ThemeMode.VIOLET;
	public static SwapMode activeSwapMode = SwapMode.TALISMAN_TO_SPHERE;
	public static boolean colorFlowEnabled = true;
	public static int flowSpeedLevel = 1;
	public static boolean customColorsEnabled = false;
	public static int customColorA = 0xFF38BDF8;
	public static int customColorB = 0xFF8B5CF6;

	public static boolean hudVisible = true;
	public static boolean showWatermark = true;
	public static boolean showPotions = true;
	public static boolean showTargetHud = true;
	public static boolean showCombo = true;
	public static boolean showSwapStatus = true;
	public static boolean soundOnToggle = true;
	public static boolean auraToggleState = false;

	// Air Helper
	public static boolean airHelperEnabled = false;
	private static final double AIR_HELPER_RANGE = 3.6;
	private static int airHelperCooldown = 0;
	private static boolean airHelperHitDoneThisFall = false;
	private static int airHelperHits = 0;

	public static boolean bindTrapEnabled = true;
	public static boolean bindDesorEnabled = true;
	public static boolean bindPlastEnabled = true;
	public static boolean bindExtraFtEnabled = true;
	public static boolean pearlReturnSlot = true;

	private static final class HudPart {
		int x, y; float scale = 1.0F;
		HudPart(int x, int y) { this.x = x; this.y = y; }
	}
	private static final Map<String, HudPart> HUD_PARTS = new HashMap<>();
	static {
		HUD_PARTS.put("Watermark", new HudPart(10, 10));
		HUD_PARTS.put("Swap", new HudPart(10, 35));
		HUD_PARTS.put("Combo", new HudPart(10, 60));
		HUD_PARTS.put("Effects", new HudPart(10, 86));
		HUD_PARTS.put("Target", new HudPart(-1, -1));
	}
	private static HudPart hudPart(String id) { return HUD_PARTS.get(id); }
	private static void beginHudScale(GuiGraphics g, HudPart p) { g.pose().pushPose(); g.pose().translate(p.x, p.y, 0); g.pose().scale(p.scale, p.scale, 1); g.pose().translate(-p.x, -p.y, 0); }
	private static void endHudScale(GuiGraphics g) { g.pose().popPose(); }

	private static final Map<BindSlot, KeyMapping> keyMappings = new HashMap<>();
	private static final Map<BindSlot, Boolean> prevPressed = new HashMap<>();

	private static LivingEntity lastTarget;
	private static long lastTargetTimeMs = 0L;
	private static float targetAlpha = 0.0F;
	private static float displayedHpRatio = 1.0F;
	private static float damageFlash = 0.0F;

	private static int comboCount = 0;
	private static long lastComboHitMs = 0L;
	private static int lastKnownHurtTime = 0;
	private static float comboAlpha = 0.0F;

	private static String lastSwapNote = "IDLE";
	private static final Map<String, Float> effectAppearProgress = new HashMap<>();
	private static double smoothFlowClock = 0.0;
	private static long lastFrameNs = System.nanoTime();

	@Override
	public void onInitializeClient() {
		for (BindSlot slot : BindSlot.values()) {
			KeyMapping km = KeyBindingHelper.registerKeyBinding(new KeyMapping(
					"key.silenthud." + slot.name().toLowerCase(Locale.ROOT),
					InputConstants.Type.KEYSYM,
					slot.keyCode,
					KeyMapping.Category.MISC
			));
			keyMappings.put(slot, km);
			prevPressed.put(slot, false);
		}

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (isTriggered(client, BindSlot.MENU) && client.screen == null) {
				client.setScreen(new SilentMenuScreen(null));
			}
			if (isTriggered(client, BindSlot.HUD_EDITOR) && (client.screen == null || client.screen instanceof ChatScreen)) {
				client.setScreen(new HudEditorScreen(client.screen));
			}
			if (isTriggered(client, BindSlot.HUD_TOGGLE)) {
				hudVisible = !hudVisible;
				notifyActionBar(client, "SILENT HUD: " + (hudVisible ? "ON" : "OFF"));
			}
			if (isTriggered(client, BindSlot.SOUND)) {
				auraToggleState = !auraToggleState;
				if (soundOnToggle) {
					playToggleSound(client, auraToggleState);
				}
				notifyActionBar(client, "SILENT Sound: " + (auraToggleState ? "ON" : "OFF"));
			}
			if (isTriggered(client, BindSlot.SWAP)) {
				performAutoSwap(client);
			}
			if (isTriggered(client, BindSlot.AIR_HELPER)) {
				airHelperEnabled = !airHelperEnabled;
				resetAirHelperState();
				notifyActionBar(client, "Air Helper: " + (airHelperEnabled ? "ON" : "OFF"));
				if (soundOnToggle) playToggleSound(client, airHelperEnabled);
			}
			if (isTriggered(client, BindSlot.PEARL)) {
				throwPearlFromAnywhere(client);
			}
			if (isTriggered(client, BindSlot.TRAP) && bindTrapEnabled) {
				useFtItem(client, "трап", "trap", "огнебор");
			}
			if (isTriggered(client, BindSlot.DESOR) && bindDesorEnabled) {
				useFtItem(client, "дез", "дезориент", "disorient");
			}
			if (isTriggered(client, BindSlot.PLAST) && bindPlastEnabled) {
				useFtItem(client, "пласт", "plast", "блок");
			}
			if (isTriggered(client, BindSlot.EXTRA) && bindExtraFtEnabled) {
				useFtItem(client, "аура", "пыль", "стан", "взрыв");
			}

			if (client.player == null || client.level == null) {
				resetAirHelperState();
				lastTarget = null;
				comboCount = 0;
				lastKnownHurtTime = 0;
				return;
			}

			if (airHelperEnabled) {
				tickAirHelper(client, client.player);
			}

			long now = System.currentTimeMillis();
			if (client.player.hurtTime > 0 && lastKnownHurtTime == 0) {
				comboCount = 0;
			}
			lastKnownHurtTime = client.player.hurtTime;

			if (comboCount > 0 && now - lastComboHitMs > 3500L) {
				comboCount = 0;
			}

			if (client.hitResult instanceof EntityHitResult ehr && ehr.getEntity() instanceof LivingEntity living) {
				boolean isNewHit = living != lastTarget && living.hurtTime > 0;
				if (living == lastTarget && living.hurtTime == 9) {
					comboCount++;
					lastComboHitMs = now;
					damageFlash = 1.0F;
				} else if (isNewHit) {
					comboCount = Math.max(1, comboCount + 1);
					lastComboHitMs = now;
					damageFlash = 1.0F;
				}
				lastTarget = living;
				lastTargetTimeMs = now;
			} else if (now - lastTargetTimeMs > 4000L) {
				lastTarget = null;
			}
		});

		HudRenderCallback.EVENT.register(this::renderHud);
	}

	private static void resetAirHelperState() {
		airHelperCooldown = 0;
		airHelperHitDoneThisFall = false;
	}

	private static void tickAirHelper(Minecraft client, Player player) {
		if (airHelperCooldown > 0) airHelperCooldown--;
		if (player.onGround()) airHelperHitDoneThisFall = false;
		if (client.level == null || client.gameMode == null || client.screen != null) return;

		double rangeSq = AIR_HELPER_RANGE * AIR_HELPER_RANGE;
		LivingEntity target = client.level.getEntitiesOfClass(
				LivingEntity.class,
				player.getBoundingBox().inflate(AIR_HELPER_RANGE),
				entity -> entity.isAlive()
						&& entity != player
						&& entity.distanceToSqr(player) <= rangeSq
						&& player.hasLineOfSight(entity)
		).stream().min(Comparator.comparingDouble(entity -> entity.distanceToSqr(player))).orElse(null);

		if (target == null) return;
		if (!player.onGround()
				&& !airHelperHitDoneThisFall
				&& airHelperCooldown <= 0
				&& player.getAttackStrengthScale(0.5F) >= 0.88F
				&& canAirStrike(player)) {
			if (player.isSprinting()) player.setSprinting(false);
			client.gameMode.attack(player, target);
			player.swing(InteractionHand.MAIN_HAND);
			airHelperHitDoneThisFall = true;
			airHelperHits++;
			airHelperCooldown = getAirHelperWeaponCooldown(player.getMainHandItem());
			notifyActionBar(client, "Air Helper: ON | hits: " + airHelperHits);
		}
	}

	private static boolean canAirStrike(Player player) {
		return !player.isInWater()
				&& !player.isInLava()
				&& !player.onClimbable()
				&& !player.isPassenger()
				&& !player.isFallFlying()
				&& !player.hasEffect(MobEffects.BLINDNESS)
				&& player.getDeltaMovement().y < -0.02
				&& player.fallDistance > 0.0F;
	}

	private static int getAirHelperWeaponCooldown(ItemStack stack) {
		if (stack == null || stack.isEmpty()) return 4;
		String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().toLowerCase(Locale.ROOT);
		if (path.contains("netherite_axe") || path.contains("diamond_axe")) return 12;
		if (path.endsWith("_axe")) return 14;
		if (path.endsWith("_sword")) return 7;
		if (path.contains("trident") || path.contains("spear")) return 10;
		if (path.endsWith("_pickaxe") || path.endsWith("_shovel")) return 11;
		return 6;
	}

	private static boolean isTriggered(Minecraft client, BindSlot slot) {
		KeyMapping km = keyMappings.get(slot);
		boolean mappedDown = km != null && km.isDown();
		long window = client.getWindow().handle();
		boolean rawDown = slot.keyCode > 0 && GLFW.glfwGetKey(window, slot.keyCode) == GLFW.GLFW_PRESS;
		boolean down = mappedDown || rawDown;
		boolean was = prevPressed.getOrDefault(slot, false);
		prevPressed.put(slot, down);
		while (km != null && km.consumeClick()) {
			// drain queue
		}
		return down && !was;
	}

	private static void performAutoSwap(Minecraft client) {
		if (client.player == null || client.gameMode == null) {
			return;
		}
		ItemStack offhand = client.player.getOffhandItem();
		boolean offHasTalisman = isTalisman(offhand);
		boolean offHasSphere = isSphere(offhand);

		int targetSlot = switch (activeSwapMode) {
			case TALISMAN_TO_SPHERE -> offHasTalisman
					? findInventorySlot(client, true, false, offhand)
					: findInventorySlot(client, false, true, offhand);
			case TALISMAN_TO_TALISMAN -> findInventorySlot(client, false, true, offhand);
			case SPHERE_TO_SPHERE -> findInventorySlot(client, true, false, offhand);
		};

		if (targetSlot == -1) {
			targetSlot = findInventorySlot(client, !offHasSphere, offHasTalisman, offhand);
		}
		if (targetSlot == -1) {
			lastSwapNote = "NO ITEM";
			notifyActionBar(client, "AutoSwap: предмет не найден");
			return;
		}

		int containerId = client.player.inventoryMenu.containerId;
		int syncSlot = targetSlot < 9 ? targetSlot + 36 : targetSlot;
		client.gameMode.handleInventoryMouseClick(containerId, syncSlot, 40, ClickType.SWAP, client.player);

		ItemStack nowOff = client.player.getOffhandItem();
		lastSwapNote = nowOff.isEmpty() ? "EMPTY" : trimToWidth(client.font, nowOff.getHoverName().getString(), 18);
		if (soundOnToggle) {
			playToggleSound(client, true);
		}
		notifyActionBar(client, "AutoSwap -> " + nowOff.getHoverName().getString());
	}

	private static int findInventorySlot(Minecraft client, boolean preferSphere, boolean preferTalisman, ItemStack exclude) {
		int fallback = -1;
		for (int i = 0; i < 36; i++) {
			ItemStack stack = client.player.getInventory().getItem(i);
			if (stack.isEmpty() || ItemStack.isSameItemSameComponents(stack, exclude)) {
				continue;
			}
			if (preferSphere && isSphere(stack)) {
				return i;
			}
			if (preferTalisman && isTalisman(stack)) {
				return i;
			}
			if (fallback == -1 && (isSphere(stack) || isTalisman(stack))) {
				fallback = i;
			}
		}
		return fallback;
	}

	private static boolean isTalisman(ItemStack stack) {
		if (stack.isEmpty()) {
			return false;
		}
		String n = stack.getHoverName().getString().toLowerCase(Locale.ROOT);
		return n.contains("талисман") || n.contains("talisman") || n.contains("талик");
	}

	private static boolean isSphere(ItemStack stack) {
		if (stack.isEmpty()) {
			return false;
		}
		String n = stack.getHoverName().getString().toLowerCase(Locale.ROOT);
		return n.contains("сфер") || n.contains("sphere") || n.contains("орб");
	}

	private static void throwPearlFromAnywhere(Minecraft client) {
		if (client.player == null || client.gameMode == null) {
			return;
		}
		int previousSelected = client.player.getInventory().getSelectedSlot();

		for (int slot = 0; slot < 9; slot++) {
			if (client.player.getInventory().getItem(slot).is(Items.ENDER_PEARL)) {
				client.player.getInventory().setSelectedSlot(slot);
				client.gameMode.useItem(client.player, InteractionHand.MAIN_HAND);
				if (pearlReturnSlot) {
					client.player.getInventory().setSelectedSlot(previousSelected);
				}
				return;
			}
		}

		int invSlot = -1;
		for (int slot = 9; slot < 36; slot++) {
			if (client.player.getInventory().getItem(slot).is(Items.ENDER_PEARL)) {
				invSlot = slot;
				break;
			}
		}
		if (invSlot == -1) {
			notifyActionBar(client, "Перл не найден в инвентаре");
			return;
		}

		int containerId = client.player.inventoryMenu.containerId;
		client.gameMode.handleInventoryMouseClick(containerId, invSlot, previousSelected, ClickType.SWAP, client.player);
		client.player.getInventory().setSelectedSlot(previousSelected);
		client.gameMode.useItem(client.player, InteractionHand.MAIN_HAND);
		if (pearlReturnSlot) {
			client.gameMode.handleInventoryMouseClick(containerId, invSlot, previousSelected, ClickType.SWAP, client.player);
			client.player.getInventory().setSelectedSlot(previousSelected);
		}
	}

	private static void useFtItem(Minecraft client, String... keywords) {
		if (client.player == null || client.gameMode == null) {
			return;
		}
		int foundSlot = -1;
		for (int slot = 0; slot < 9; slot++) {
			ItemStack stack = client.player.getInventory().getItem(slot);
			if (stack.isEmpty()) {
				continue;
			}
			String name = stack.getHoverName().getString().toLowerCase(Locale.ROOT);
			for (String kw : keywords) {
				if (name.contains(kw.toLowerCase(Locale.ROOT))) {
					foundSlot = slot;
					break;
				}
			}
			if (foundSlot != -1) {
				break;
			}
		}

		if (foundSlot == -1) {
			notifyActionBar(client, "Предмет FT не найден в хотбаре");
			return;
		}

		client.player.getInventory().setSelectedSlot(foundSlot);
		client.gameMode.useItem(client.player, InteractionHand.MAIN_HAND);
	}

	private static float frameDeltaSec() {
		long now = System.nanoTime();
		float dt = (now - lastFrameNs) / 1_000_000_000.0F;
		lastFrameNs = now;
		return Math.max(0.001F, Math.min(0.05F, dt));
	}

	private static float damp(float current, float target, float speed, float dt) {
		float factor = 1.0F - (float) Math.exp(-speed * dt);
		return current + (target - current) * factor;
	}

	private static float easeOutCubic(float t) {
		t = Math.max(0.0F, Math.min(1.0F, t));
		float inv = 1.0F - t;
		return 1.0F - inv * inv * inv;
	}

	private static void tickFlowClock(float dt) {
		float mult = switch (flowSpeedLevel) {
			case 0 -> 0.40F;
			case 2 -> 1.95F;
			default -> 1.05F;
		};
		smoothFlowClock += dt * mult;
		if (smoothFlowClock > 10_000.0) {
			smoothFlowClock %= 628.31853;
		}
	}

	private static String flowSpeedLabel() {
		return switch (flowSpeedLevel) {
			case 0 -> "Slow";
			case 2 -> "Fast";
			default -> "Normal";
		};
	}

	private static void cycleFlowSpeed() {
		flowSpeedLevel = (flowSpeedLevel + 1) % 3;
	}

	private static void cycleSwapMode() {
		SwapMode[] values = SwapMode.values();
		activeSwapMode = values[(activeSwapMode.ordinal() + 1) % values.length];
	}

	private static int withAlpha(int argb, float alpha01) {
		int a = Math.max(0, Math.min(255, Math.round(((argb >>> 24) & 0xFF) * alpha01)));
		return (a << 24) | (argb & 0x00FFFFFF);
	}

	private static int flowAccent(float phase, float alpha01) {
		int alpha = Math.max(0, Math.min(255, Math.round(255 * alpha01)));
		if (customColorsEnabled) {
			if (!colorFlowEnabled) return (alpha << 24) | (customColorA & 0x00FFFFFF);
			float t = (float) (0.5 + 0.5 * Math.sin(smoothFlowClock * 1.25F + phase));
			return withAlpha(lerpColor(customColorA, customColorB, t), alpha / 255.0F);
		}
		if (!colorFlowEnabled) {
			return (alpha << 24) | (activeTheme.baseBright & 0x00FFFFFF);
		}
		float t = (float) (0.5 + 0.5 * Math.sin(smoothFlowClock * 1.25F + phase));
		float hue = activeTheme.hueA + (activeTheme.hueB - activeTheme.hueA) * t;
		return hsvToArgb(hue, 0.72F, 1.0F, alpha);
	}

	private static int flowDark(float phase, float alpha01) {
		int alpha = Math.max(0, Math.min(255, Math.round(255 * alpha01)));
		if (customColorsEnabled) {
			if (!colorFlowEnabled) return (alpha << 24) | (customColorB & 0x00FFFFFF);
			float t = (float) (0.5 + 0.5 * Math.sin(smoothFlowClock * 1.25F + phase + 1.1F));
			return withAlpha(lerpColor(customColorB, customColorA, t), alpha / 255.0F);
		}
		if (!colorFlowEnabled) {
			return (alpha << 24) | (activeTheme.baseDark & 0x00FFFFFF);
		}
		float t = (float) (0.5 + 0.5 * Math.sin(smoothFlowClock * 1.25F + phase + 1.1F));
		float hue = activeTheme.hueA + (activeTheme.hueB - activeTheme.hueA) * t;
		return hsvToArgb(hue, 0.85F, 0.62F, alpha);
	}

	private static int hsvToArgb(float h, float s, float v, int alpha) {
		h = h - (float) Math.floor(h);
		float r = 0, g = 0, b = 0;
		int i = (int) (h * 6.0F);
		float f = h * 6.0F - i;
		float p = v * (1.0F - s);
		float q = v * (1.0F - f * s);
		float t = v * (1.0F - (1.0F - f) * s);
		switch (i % 6) {
			case 0 -> { r = v; g = t; b = p; }
			case 1 -> { r = q; g = v; b = p; }
			case 2 -> { r = p; g = v; b = t; }
			case 3 -> { r = p; g = q; b = v; }
			case 4 -> { r = t; g = p; b = v; }
			case 5 -> { r = v; g = p; b = q; }
		}
		return ((alpha & 0xFF) << 24) | (Math.round(r * 255) << 16) | (Math.round(g * 255) << 8) | Math.round(b * 255);
	}

	private static void playToggleSound(Minecraft client, boolean enabled) {
		if (client.player == null) {
			return;
		}
		float pitch = enabled ? 1.35F : 0.85F;
		client.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_CHIME.value(), pitch, 0.7F));
		client.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, pitch * 1.1F, 0.35F));
	}

	private static void notifyActionBar(Minecraft client, String text) {
		if (client.player != null) {
			client.player.displayClientMessage(Component.literal(text), true);
		}
	}

	private void renderHud(GuiGraphics graphics, DeltaTracker deltaTracker) {
		float dt = frameDeltaSec();
		tickFlowClock(dt);

		if (!hudVisible) {
			return;
		}
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || client.options.hideGui) {
			return;
		}

		if (showWatermark) { HudPart p = hudPart("Watermark"); beginHudScale(graphics, p); renderWatermark(client, graphics); endHudScale(graphics); }
		if (showSwapStatus) { HudPart p = hudPart("Swap"); beginHudScale(graphics, p); renderSwapPill(client, graphics); endHudScale(graphics); }
		if (showCombo) { HudPart p = hudPart("Combo"); beginHudScale(graphics, p); renderComboPill(client, graphics, dt); endHudScale(graphics); }
		if (showPotions) { HudPart p = hudPart("Effects"); beginHudScale(graphics, p); renderPotionCards(client, graphics, dt); endHudScale(graphics); }
		if (showTargetHud) { HudPart p = hudPart("Target"); if (p.x < 0) p.x = (client.getWindow().getGuiScaledWidth() - 250) / 2; if (p.y < 0) p.y = client.getWindow().getGuiScaledHeight() - 112; beginHudScale(graphics, p); renderTargetHud(client, graphics, dt); endHudScale(graphics); }
	}

	private void renderWatermark(Minecraft client, GuiGraphics graphics) {
		String timeStr = LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH));
		String uuid = client.player.getUUID().toString().replace("-", "");
		String uid = uuid.substring(0, Math.min(6, uuid.length())).toUpperCase(Locale.ROOT);
		String text = "CELESTIAL » " + client.player.getName().getString() + " » UID: " + uid + " » " + timeStr;
		int h = 20;
		int w = Math.max(190, client.font.width(text) + 24);
		HudPart p = hudPart("Watermark"); drawGlowPill(graphics, p.x, p.y, w, h, 10, 0.0F, 1.0F);
		graphics.drawString(client.font, text, hudPart("Watermark").x + 8, hudPart("Watermark").y + 6, TEXT_PRIMARY, true);
	}

	private void renderSwapPill(Minecraft client, GuiGraphics graphics) {
		String text = "SWAP » " + activeSwapMode.label + " [" + lastSwapNote + "]";
		int w = client.font.width(text) + 22;
		HudPart p = hudPart("Swap"); drawGlowPill(graphics, p.x, p.y, w, 20, 10, 0.45F, 1.0F);
		graphics.drawString(client.font, text, p.x + 10, p.y + 6, TEXT_PRIMARY, true);
	}

	private void renderComboPill(Minecraft client, GuiGraphics graphics, float dt) {
		comboAlpha = damp(comboAlpha, comboCount > 0 ? 1.0F : 0.0F, 12.0F, dt);
		if (comboAlpha < 0.02F) {
			return;
		}
		float eased = easeOutCubic(comboAlpha);
		String text = "COMBO » " + Math.max(1, comboCount) + "x";
		int w = client.font.width(text) + 22;
		HudPart p = hudPart("Combo"); int y = Math.round(p.y - (1.0F - eased) * 6.0F);
		drawGlowPill(graphics, p.x, y, w, 20, 10, 0.8F, eased);
		graphics.drawString(client.font, text, p.x + 10, y + 6, withAlpha(TEXT_PRIMARY, eased), true);
	}

	private void renderPotionCards(Minecraft client, GuiGraphics graphics, float dt) {
		List<MobEffectInstance> effects = new ArrayList<>(client.player.getActiveEffects());
		List<String> activeKeys = new ArrayList<>();
		HudPart part = hudPart("Effects"); float baseY = part.y;

		for (int i = 0; i < Math.min(effects.size(), 6); i++) {
			MobEffectInstance effect = effects.get(i);
			Holder<MobEffect> holder = effect.getEffect();
			String rawName = holder.unwrapKey().map(k -> k.identifier().getPath()).orElse("effect");
			String key = rawName + "#" + effect.getAmplifier();
			activeKeys.add(key);

			float eased = easeOutCubic(damp(effectAppearProgress.getOrDefault(key, 0.0F), 1.0F, 11.0F, dt));
			effectAppearProgress.put(key, eased);

			float phase = i * 0.65F;
			int y = Math.round(baseY + i * 40.0F - (1.0F - eased) * 8.0F);
			drawGlowPill(graphics, part.x, y, 142, 36, 11, phase, eased);

			String title = formatEffectName(rawName, effect.getAmplifier());
			String duration = formatDuration(effect.getDuration());

			graphics.fill(part.x + 7, y + 7, part.x + 31, y + 31, withAlpha(activeTheme.glassInner, eased));
			ResourceLocation iconTexture = ResourceLocation.fromNamespaceAndPath("minecraft", "textures/mob_effect/" + rawName + ".png");
			graphics.blit(iconTexture, part.x + 10, y + 10, 0, 0, 18, 18, 18, 18);
			graphics.drawString(client.font, trimToWidth(client.font, title, 96), part.x + 38, y + 7, withAlpha(TEXT_PRIMARY, eased), true);
			graphics.drawString(client.font, duration, part.x + 38, y + 20, withAlpha(TEXT_MUTED, eased), false);
		}
		effectAppearProgress.keySet().removeIf(k -> !activeKeys.contains(k));
	}

	private void renderTargetHud(Minecraft client, GuiGraphics graphics, float dt) {
		LivingEntity target = lastTarget;
		boolean hasTarget = target != null && target.isAlive() && !target.isRemoved();
		targetAlpha = damp(targetAlpha, hasTarget ? 1.0F : 0.0F, 11.0F, dt);
		damageFlash = damp(damageFlash, 0.0F, 9.5F, dt);

		if (targetAlpha < 0.02F || target == null) {
			return;
		}
		float eased = easeOutCubic(targetAlpha);
		int screenW = client.getWindow().getGuiScaledWidth();
		int screenH = client.getWindow().getGuiScaledHeight();
		int w = 250;
		int h = 72;
		HudPart targetPart = hudPart("Target");
		int x = targetPart.x < 0 ? (screenW - w) / 2 : targetPart.x;
		int y = targetPart.y < 0 ? Math.round(screenH - 112 + (1.0F - eased) * 10.0F) : Math.round(targetPart.y + (1.0F - eased) * 10.0F);

		drawGlowPill(graphics, x, y, w, h, 9, 1.4F, eased);

		float hitMix = Math.max(damageFlash, target.hurtTime > 0 ? 0.75F : 0.0F);
		int avatarBg = hitMix > 0.05F ? lerpColor(activeTheme.glassInner, 0xE6B91C1C, hitMix) : activeTheme.glassInner;
		graphics.fill(x + 8, y + 8, x + 54, y + 54, withAlpha(avatarBg, eased));
		drawRectBorder(graphics, x + 8, y + 8, 46, 46, flowAccent(1.4F, eased));
		graphics.drawCenteredString(client.font, getInitials(target.getName().getString()), x + 31, y + 27, withAlpha(TEXT_PRIMARY, eased));

		int tx = x + 66;
		graphics.drawString(client.font, trimToWidth(client.font, target.getName().getString(), w - 74), tx, y + 10, withAlpha(TEXT_PRIMARY, eased), true);

		float hp = Math.max(0.0F, target.getHealth());
		float maxHp = Math.max(1.0F, target.getMaxHealth());
		float abs = Math.max(0.0F, target.getAbsorptionAmount());
		String hpText = abs > 0.05F
				? String.format(Locale.ROOT, "HP: %.1f (+%.1f)", hp, abs)
				: String.format(Locale.ROOT, "HP: %.1f", hp);
		graphics.drawString(client.font, hpText, tx, y + 25, withAlpha(TEXT_MUTED, eased), true);

		int barW = w - 82;
		displayedHpRatio = damp(displayedHpRatio, Math.min(1.0F, hp / maxHp), 10.0F, dt);
		drawRoundedBar(graphics, tx, y + 43, barW, 11, withAlpha(BAR_TRACK, eased));
		int fillW = Math.round(barW * displayedHpRatio);
		if (fillW > 0) {
			drawGradientBar(graphics, tx, y + 43, fillW, 11, flowDark(1.2F, eased), flowAccent(2.4F, eased));
		}
		if (abs > 0.05F) {
			int absW = Math.min(barW, Math.max(2, Math.round(barW * (abs / maxHp))));
			graphics.fill(tx, y + 41, tx + absW, y + 43, withAlpha(ABS_BAR, eased));
		}
	}

	private static void drawGlowPill(GuiGraphics graphics, int x, int y, int w, int h, int radius, float phase, float alpha01) {
		graphics.fill(x - 3, y - 2, x + w + 3, y + h + 2, flowAccent(phase, 0.14F * alpha01));
		graphics.fill(x - 1, y - 1, x + w + 1, y + h + 1, flowAccent(phase + 0.4F, 0.30F * alpha01));
		graphics.fill(x, y, x + w, y + h, withAlpha(activeTheme.glassBg, alpha01));
		graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, withAlpha(activeTheme.glassInner, alpha01));
		drawGradientBorder(graphics, x, y, w, h, phase, alpha01);
		graphics.fill(x + radius, y, x + w - radius, y + 1, flowAccent(phase + 0.8F, alpha01));
	}

	private static void drawGradientBorder(GuiGraphics graphics, int x, int y, int w, int h, float phase, float alpha01) {
		int segs = 18;
		for (int i = 0; i < segs; i++) {
			float t0 = (float) i / segs;
			float t1 = (float) (i + 1) / segs;
			int x0 = x + Math.round(w * t0);
			int x1 = x + Math.round(w * t1);
			graphics.fill(x0, y, Math.max(x0 + 1, x1), y + 1, flowAccent(phase + t0 * 2.2F, 0.90F * alpha01));
			graphics.fill(x0, y + h - 1, Math.max(x0 + 1, x1), y + h, flowDark(phase + t0 * 2.2F + 1.1F, 0.90F * alpha01));
		}
		for (int i = 0; i < 6; i++) {
			float t0 = (float) i / 6;
			float t1 = (float) (i + 1) / 6;
			int y0 = y + Math.round(h * t0);
			int y1 = y + Math.round(h * t1);
			int col = flowAccent(phase + t0 * 1.4F, 0.82F * alpha01);
			graphics.fill(x, y0, x + 1, Math.max(y0 + 1, y1), col);
			graphics.fill(x + w - 1, y0, x + w, Math.max(y0 + 1, y1), col);
		}
	}

	private static void drawSoftPanel(GuiGraphics g, int x, int y, int w, int h, int radius, int fill, int border) {
		for (int row = 0; row < h; row++) {
			int inset = row < radius ? radius - row : row >= h - radius ? row - (h - radius) + 1 : 0;
			int left = x + Math.max(0, inset); int right = x + w - Math.max(0, inset);
			if (right > left) g.fill(left, y + row, right, y + row + 1, fill);
		}
		for (int i = 0; i < w; i++) {
			int inset = i < radius ? radius - i : i >= w - radius ? i - (w - radius) + 1 : 0;
			int top = y + Math.max(0, inset), bottom = y + h - Math.max(0, inset);
			if (bottom > top) { g.fill(x + i, top, x + i + 1, top + 1, border); g.fill(x + i, bottom - 1, x + i + 1, bottom, border); }
		}
		for (int j = radius; j < h - radius; j++) { g.fill(x, y + j, x + 1, y + j + 1, border); g.fill(x + w - 1, y + j, x + w, y + j + 1, border); }
	}

	private static void drawRectBorder(GuiGraphics graphics, int x, int y, int w, int h, int color) {
		graphics.fill(x, y, x + w, y + 1, color);
		graphics.fill(x, y + h - 1, x + w, y + h, color);
		graphics.fill(x, y + 1, x + 1, y + h - 1, color);
		graphics.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
	}

	private static void drawRoundedBar(GuiGraphics graphics, int x, int y, int w, int h, int color) {
		graphics.fill(x + 2, y, x + w - 2, y + h, color);
		graphics.fill(x, y + 2, x + w, y + h - 2, color);
		graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, color);
	}

	private static void drawGradientBar(GuiGraphics graphics, int x, int y, int w, int h, int left, int right) {
		int steps = Math.max(1, Math.min(28, w));
		for (int i = 0; i < steps; i++) {
			float t0 = (float) i / steps;
			float t1 = (float) (i + 1) / steps;
			int sx0 = x + Math.round(w * t0);
			int sx1 = x + Math.round(w * t1);
			drawRoundedBar(graphics, sx0, y, Math.max(1, sx1 - sx0), h, lerpColor(left, right, (t0 + t1) * 0.5F));
		}
	}

	private static int lerpColor(int c1, int c2, float t) {
		t = Math.max(0.0F, Math.min(1.0F, t));
		int a = Math.round(((c1 >>> 24) & 0xFF) + (((c2 >>> 24) & 0xFF) - ((c1 >>> 24) & 0xFF)) * t);
		int r = Math.round(((c1 >>> 16) & 0xFF) + (((c2 >>> 16) & 0xFF) - ((c1 >>> 16) & 0xFF)) * t);
		int g = Math.round(((c1 >>> 8) & 0xFF) + (((c2 >>> 8) & 0xFF) - ((c1 >>> 8) & 0xFF)) * t);
		int b = Math.round((c1 & 0xFF) + ((c2 & 0xFF) - (c1 & 0xFF)) * t);
		return (a << 24) | (r << 16) | (g << 8) | b;
	}

	private static String formatEffectName(String path, int amp) {
		String base = switch (path) {
			case "strength" -> "Сила";
			case "speed" -> "Скорость";
			case "absorption" -> "Поглощение";
			case "resistance" -> "Сопротивление";
			case "fire_resistance" -> "Огнестойкость";
			case "regeneration" -> "Регенерация";
			default -> path.replace('_', ' ');
		};
		return amp <= 0 ? base : base + " " + (amp + 1);
	}

	private static String formatDuration(int ticks) {
		if (ticks < 0) {
			return "∞";
		}
		int totalSec = ticks / 20;
		return String.format(Locale.ROOT, "%d:%02d", totalSec / 60, totalSec % 60);
	}

	private static String getInitials(String name) {
		return (name == null || name.isBlank()) ? "?" : name.substring(0, Math.min(2, name.length())).toUpperCase(Locale.ROOT);
	}

	private static String trimToWidth(net.minecraft.client.gui.Font font, String text, int maxWidth) {
		if (font.width(text) <= maxWidth) {
			return text;
		}
		String ellipsis = "…";
		int allowed = Math.max(0, maxWidth - font.width(ellipsis));
		return font.substrByWidth(Component.literal(text), allowed).getString() + ellipsis;
	}

	public static class HudEditorScreen extends Screen {
		private String selected = null; private int dragX, dragY; private final Screen parent;
		private final String[] ids = {"Watermark", "Swap", "Combo", "Effects", "Target"};
		protected HudEditorScreen(Screen parent) { super(Component.literal("HUD Editor")); this.parent = parent; }
		@Override public void render(GuiGraphics g, int mx, int my, float pt) {
			g.fill(0, 0, width, height, 0x99000000);
			g.drawCenteredString(font, "HUD EDITOR  •  Перетаскивай элементы мышью", width / 2, 14, 0xFFFFFFFF);
			for (String id : ids) { HudPart p = hudPart(id); int x = p.x < 0 ? (width - 250) / 2 : p.x; int y = p.y < 0 ? height - 112 : p.y; int w = id.equals("Target") ? 250 : id.equals("Effects") ? 142 : 130; int h = id.equals("Target") ? 72 : id.equals("Effects") ? 36 : 20;
				int c = id.equals(selected) ? 0xCC9B6BFF : 0xAA252039; g.fill(x, y, x + w, y + h, c); drawRectBorder(g, x, y, w, h, 0xFFB78CFF); g.drawString(font, id + "  " + Math.round(p.scale * 100) + "%", x + 7, y + 6, 0xFFFFFFFF, true); }
			g.drawCenteredString(font, "Кликни элемент, колесо: размер • ESC: закрыть", width / 2, height - 22, 0xFFE4D7FF); super.render(g, mx, my, pt);
		}
		@Override public boolean mouseClicked(MouseButtonEvent e, boolean dbl) { if (e.button() != 0) return super.mouseClicked(e, dbl); for (int i = ids.length - 1; i >= 0; i--) { String id = ids[i]; HudPart p = hudPart(id); int x = p.x < 0 ? (width - 250) / 2 : p.x; int y = p.y < 0 ? height - 112 : p.y; int w = id.equals("Target") ? 250 : id.equals("Effects") ? 142 : 150; int h = id.equals("Target") ? 72 : 40; if (e.x() >= x && e.x() <= x + w && e.y() >= y && e.y() <= y + h) { selected = id; dragX = (int)e.x() - x; dragY = (int)e.y() - y; return true; } } return true; }
		@Override public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) { if (selected != null) { HudPart p = hudPart(selected); p.x = (int)e.x() - dragX; p.y = (int)e.y() - dragY; return true; } return super.mouseDragged(e, dx, dy); }
		@Override public boolean mouseReleased(MouseButtonEvent e) { return super.mouseReleased(e); }
		@Override public boolean mouseScrolled(double x, double y, double sx, double sy) { if (selected != null) { HudPart p = hudPart(selected); p.scale = Math.max(0.65F, Math.min(1.8F, p.scale + (sy > 0 ? 0.05F : -0.05F))); return true; } return super.mouseScrolled(x, y, sx, sy); }
		@Override public boolean keyPressed(KeyEvent e) { if (e.key() == GLFW.GLFW_KEY_ESCAPE) { onClose(); return true; } return super.keyPressed(e); }
		@Override public void onClose() { if (minecraft != null) minecraft.setScreen(parent); }
	}

	public static class SilentMenuScreen extends Screen {
		private enum Tab {
			HUD("HUD", true),
			FUNTIME("FunTime", true),
			BINDS("Binds", true),
			THEMES("Themes", false);

			final String label;
			final boolean mainGroup;
			Tab(String label, boolean mainGroup) {
				this.label = label;
				this.mainGroup = mainGroup;
			}
		}

		private record CardRect(int x, int y, int w, int h, Runnable action, String title, String sub, String badge, boolean active) {}

		private final Screen parent;
		private Tab activeTab = Tab.HUD;
		private EditBox searchBox;
		private EditBox customColorABox;
		private EditBox customColorBBox;
		private BindSlot listeningBind = null;

		private float openProgress = 0.0F;
		private float tabIndicatorY = 0.0F;
		private float targetScroll = 0.0F;
		private float smoothScroll = 0.0F;
		private final List<CardRect> cards = new ArrayList<>();
		private final List<CardRect> tabRects = new ArrayList<>();

		protected SilentMenuScreen(Screen parent) {
			super(Component.literal("SILENT"));
			this.parent = parent;
		}

		@Override
		protected void init() {
			clearWidgets();
			int panelW = Math.min(620, this.width - 24);
			int panelH = Math.min(340, this.height - 24);
			int left = (this.width - panelW) / 2;
			int top = (this.height - panelH) / 2;
			int sideW = 148;

			searchBox = new EditBox(this.font, left + sideW + 14, top + 12, panelW - sideW - 68, 22, Component.literal("Поиск"));
			searchBox.setHint(Component.literal("Поиск"));
			addRenderableWidget(searchBox);
			customColorABox = new EditBox(this.font, left + sideW + 18, top + 66, 86, 20, Component.literal("Цвет 1"));
			customColorABox.setMaxLength(7);
			customColorABox.setValue(String.format("#%06X", customColorA & 0xFFFFFF));
			customColorABox.setVisible(false);
			addRenderableWidget(customColorABox);
			customColorBBox = new EditBox(this.font, left + sideW + 116, top + 66, 86, 20, Component.literal("Цвет 2"));
			customColorBBox.setMaxLength(7);
			customColorBBox.setValue(String.format("#%06X", customColorB & 0xFFFFFF));
			customColorBBox.setVisible(false);
			addRenderableWidget(customColorBBox);
		}

		@Override
		public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
			if (super.mouseClicked(event, doubleClick)) {
				return true;
			}
			if (event.button() != 0) {
				return false;
			}
			double mx = event.x();
			double my = event.y();

			int panelW = Math.min(620, this.width - 24);
			int panelH = Math.min(340, this.height - 24);
			int left = (this.width - panelW) / 2;
			int top = (this.height - panelH) / 2;
			int exitY = top + panelH - 30;
			if (mx >= left + 10 && mx <= left + 138 && my >= exitY && my <= exitY + 22) {
				onClose();
				return true;
			}

			if (activeTab == Tab.THEMES) {
				int panelW2 = Math.min(620, this.width - 24);
				int left2 = (this.width - panelW2) / 2;
				int top2 = (this.height - Math.min(340, this.height - 24)) / 2;
				int bx = left2 + 148 + 14 + 214;
				int by = top2 + 66;
				if (mx >= bx && mx <= bx + 70 && my >= by && my <= by + 20) {
					try {
						customColorA = 0xFF000000 | Integer.parseInt(customColorABox.getValue().replace("#", ""), 16);
						customColorB = 0xFF000000 | Integer.parseInt(customColorBBox.getValue().replace("#", ""), 16);
						customColorsEnabled = true;
					} catch (NumberFormatException ignored) { }
					return true;
				}
			}
			for (CardRect tab : tabRects) {
				if (mx >= tab.x && mx <= tab.x + tab.w && my >= tab.y && my <= tab.y + tab.h) {
					tab.action.run();
					return true;
				}
			}
			for (CardRect card : cards) {
				if (mx >= card.x && mx <= card.x + card.w && my >= card.y && my <= card.y + card.h) {
					card.action.run();
					return true;
				}
			}
			return false;
		}

		@Override
		public boolean keyPressed(KeyEvent event) {
			if (listeningBind != null) {
				if (event.key() != GLFW.GLFW_KEY_ESCAPE) {
					listeningBind.keyCode = event.key();
					KeyMapping km = keyMappings.get(listeningBind);
					if (km != null) {
						km.setKey(InputConstants.Type.KEYSYM.getOrCreate(event.key()));
					}
				}
				listeningBind = null;
				return true;
			}
			return super.keyPressed(event);
		}

		@Override
		public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
			if (scrollY != 0) {
				targetScroll = Math.max(0.0F, targetScroll - (float) scrollY * 52.0F);
				return true;
			}
			return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
		}

		@Override
		public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
			float dt = frameDeltaSec();
			tickFlowClock(dt);
			openProgress = damp(openProgress, 1.0F, 14.0F, dt);
			smoothScroll = damp(smoothScroll, targetScroll, 16.0F, dt);

			float eased = easeOutCubic(openProgress);
			graphics.fill(0, 0, this.width, this.height, withAlpha(0xB805040C, eased));

			int panelW = Math.min(620, this.width - 24);
			int panelH = Math.min(340, this.height - 24);
			int left = (this.width - panelW) / 2;
			int top = Math.round((this.height - panelH) / 2.0F + (1.0F - eased) * 10.0F);
			int sideW = 148;

			// Внешний закрывающий квадрат слева сверху (как на референсе)
			graphics.fill(left - 34, top, left - 8, top + 26, withAlpha(0xE6141222, eased));
			drawRectBorder(graphics, left - 34, top, 26, 26, withAlpha(0x664A426E, eased));
			graphics.drawCenteredString(this.font, "×", left - 21, top + 9, TEXT_PRIMARY);

			// Основная панель в стиле Celka / Celestial
			drawSoftPanel(graphics, left, top, panelW, panelH, 12, withAlpha(0xF212101E, eased), flowAccent(0.35F, 0.55F * eased));

			// Левый сайдбар
			graphics.fill(left, top, left + sideW, top + panelH, withAlpha(0xF80D0B16, eased));
			graphics.fill(left + sideW, top, left + sideW + 1, top + panelH, withAlpha(0x553B3458, eased));

			// Логотип и бренд SILENT
			graphics.fill(left + 12, top + 12, left + 38, top + 38, flowDark(0.2F, 0.55F * eased));
			drawRectBorder(graphics, left + 12, top + 12, 26, 26, flowAccent(0.1F, 0.85F * eased));
			graphics.drawCenteredString(this.font, "S", left + 25, top + 21, TEXT_PRIMARY);
			graphics.drawString(this.font, "CelkaRecode", left + 45, top + 16, TEXT_PRIMARY, true);
			graphics.drawString(this.font, "R-Shift", left + 45, top + 28, flowAccent(0.0F, eased), false);

			// Правые кнопки панели (пресет / поток)
			int toolsX = left + panelW - 56;
			graphics.fill(toolsX, top + 12, toolsX + 22, top + 34, withAlpha(0xE61C182E, eased));
			drawRectBorder(graphics, toolsX, top + 12, 22, 22, withAlpha(0x554B4370, eased));
			graphics.drawCenteredString(this.font, "◈", toolsX + 11, top + 19, flowAccent(0.4F, eased));

			graphics.fill(toolsX + 26, top + 12, toolsX + 48, top + 34, withAlpha(0xE61C182E, eased));
			drawRectBorder(graphics, toolsX + 26, top + 12, 22, 22, withAlpha(0x554B4370, eased));
			graphics.drawCenteredString(this.font, "⚙", toolsX + 37, top + 19, TEXT_MUTED);

			// Группы вкладок (Основные / Другие)
			tabRects.clear();
			int yCursor = top + 54;
			graphics.drawString(this.font, "Основные", left + 14, yCursor, withAlpha(0xFF6F6B85, eased), false);
			yCursor += 15;

			for (Tab tab : Tab.values()) {
				if (tab == Tab.THEMES) {
					yCursor += 10;
					graphics.drawString(this.font, "Другие", left + 14, yCursor, withAlpha(0xFF6F6B85, eased), false);
					yCursor += 15;
				}
				boolean selected = tab == activeTab;
				if (selected) {
					tabIndicatorY = tabIndicatorY == 0.0F ? yCursor : damp(tabIndicatorY, yCursor, 18.0F, dt);
				}
				int ty = yCursor;
				tabRects.add(new CardRect(left + 10, ty, sideW - 20, 26, () -> {
					activeTab = tab;
					targetScroll = 0.0F;
					listeningBind = null;
				}, tab.label, "", "", selected));
				yCursor += 31;
			}

			// Фиолетово-сиреневая капсула активной вкладки
			int indY = Math.round(tabIndicatorY);
			graphics.fill(left + 10, indY, left + sideW - 10, indY + 26, flowDark(0.3F, 0.72F * eased));
			drawRectBorder(graphics, left + 10, indY, sideW - 20, 26, flowAccent(0.6F, 0.85F * eased));

			for (CardRect tab : tabRects) {
				boolean hov = mouseX >= tab.x && mouseX <= tab.x + tab.w && mouseY >= tab.y && mouseY <= tab.y + tab.h;
				int col = tab.active ? TEXT_PRIMARY : (hov ? flowAccent(0.4F, eased) : TEXT_MUTED);
				graphics.drawString(this.font, "› " + tab.title, tab.x + 10, tab.y + 9, col, tab.active);
			}

			// Кнопка Выйти внизу сайдбара
			int exitY = top + panelH - 30;
			graphics.fill(left + 10, exitY, left + sideW - 10, exitY + 22, withAlpha(0xCC191529, eased));
			drawRectBorder(graphics, left + 10, exitY, sideW - 20, 22, withAlpha(0x443B3458, eased));
			graphics.drawString(this.font, "⏻ Выйти", left + 18, exitY + 7, TEXT_MUTED, false);

			// Поля пользовательских HEX-цветов во вкладке Themes
			int contentX = left + sideW + 14;
			boolean showColorFields = activeTab == Tab.THEMES;
			if (customColorABox != null) customColorABox.setVisible(showColorFields);
			if (customColorBBox != null) customColorBBox.setVisible(showColorFields);
			if (showColorFields) {
				graphics.drawString(this.font, "CUSTOM COLORS  |  HEX", contentX, top + 52, TEXT_MUTED, false);
				graphics.fill(contentX + 214, top + 66, contentX + 284, top + 86, flowDark(0.4F, 0.8F));
				drawRectBorder(graphics, contentX + 214, top + 66, 70, 20, flowAccent(0.4F, 0.9F));
				graphics.drawCenteredString(this.font, "APPLY", contentX + 249, top + 72, TEXT_PRIMARY);
				graphics.fill(contentX + 302, top + 66, contentX + 326, top + 86, customColorA);
				graphics.fill(contentX + 330, top + 66, contentX + 354, top + 86, customColorB);
			}

			// Сетка карточек модулей (2 колонки, как в Celestial)
			cards.clear();
			String q = searchBox == null ? "" : searchBox.getValue().trim().toLowerCase(Locale.ROOT);
			int contentY = top + (showColorFields ? 94 : 46);
			int colGap = 12;
			int cardW = (panelW - sideW - 28 - colGap) / 2;
			int cardH = 54;
			int rowGap = 10;

			List<CardRect> defs = buildDefinitions(contentX, contentY, cardW, cardH, rowGap, q);
			int totalRows = (defs.size() + 1) / 2;
			int maxScroll = Math.max(0, totalRows * (cardH + rowGap) - (panelH - 58));
			targetScroll = Math.min(targetScroll, maxScroll);

			graphics.enableScissor(contentX - 2, contentY - 2, left + panelW - 10, top + panelH - 10);
			for (CardRect def : defs) {
				int y = def.y - Math.round(smoothScroll);
				boolean hov = mouseX >= def.x && mouseX <= def.x + def.w && mouseY >= y && mouseY <= y + def.h
						&& mouseY >= contentY && mouseY <= top + panelH - 10;

				int bg = def.active ? flowDark(0.55F, 0.78F * eased) : withAlpha(0xE6181526, eased);
				int border = def.active ? flowAccent(0.85F, 0.95F * eased) : (hov ? flowAccent(0.45F, 0.7F * eased) : withAlpha(0x5536314D, eased));
				drawSoftPanel(graphics, def.x, y, def.w, def.h, 9, bg, border);

				// Верхняя строка карточки: иконка + название + шестерёнка
				graphics.drawString(this.font, "◎ " + def.title, def.x + 10, y + 9, TEXT_PRIMARY, true);
				if (!def.badge.isEmpty()) {
					String tag = def.badge + " ⚙";
					int tw = this.font.width(tag);
					graphics.drawString(this.font, tag, def.x + def.w - tw - 10, y + 9, def.active ? TEXT_PRIMARY : TEXT_MUTED, false);
				}

				// Описание в 2 строки
				graphics.drawString(this.font, trimToWidth(this.font, def.sub, def.w - 20), def.x + 10, y + 25, TEXT_MUTED, false);

				cards.add(new CardRect(def.x, y, def.w, def.h, def.action, def.title, def.sub, def.badge, def.active));
			}
			graphics.disableScissor();

			super.render(graphics, mouseX, mouseY, partialTick);
		}

		private List<CardRect> buildDefinitions(int x, int y, int w, int h, int gap, String q) {
			List<Object[]> entries = new ArrayList<>();
			if (activeTab == Tab.HUD || !q.isEmpty()) {
				entries.add(new Object[]{"HUD Editor", "Перетаскивай каждый элемент и меняй размер", "OPEN", false, (Runnable) () -> this.minecraft.setScreen(new HudEditorScreen(this))});
				entries.add(new Object[]{"Watermark", "Капсула SILENT с ником и временем", showWatermark ? "ON" : "OFF", showWatermark, (Runnable) () -> showWatermark = !showWatermark});
				entries.add(new Object[]{"Swap Badge", "Статус AutoSwap в HUD", showSwapStatus ? "ON" : "OFF", showSwapStatus, (Runnable) () -> showSwapStatus = !showSwapStatus});
				entries.add(new Object[]{"Potions HUD", "Карточки эффектов и таймеров", showPotions ? "ON" : "OFF", showPotions, (Runnable) () -> showPotions = !showPotions});
				entries.add(new Object[]{"Target HUD", "Карточка цели и градиент HP", showTargetHud ? "ON" : "OFF", showTargetHud, (Runnable) () -> showTargetHud = !showTargetHud});
				entries.add(new Object[]{"Combo Badge", "Счётчик серий попаданий", showCombo ? "ON" : "OFF", showCombo, (Runnable) () -> showCombo = !showCombo});
				entries.add(new Object[]{"Color Flow", "Переливание рамок и свечения", colorFlowEnabled ? "ON" : "OFF", colorFlowEnabled, (Runnable) () -> colorFlowEnabled = !colorFlowEnabled});
				entries.add(new Object[]{"Flow Speed", "Скорость волны цветов", flowSpeedLabel(), colorFlowEnabled, (Runnable) ExampleMod::cycleFlowSpeed});
				entries.add(new Object[]{"Toggle Sound", "Звук при переключении", soundOnToggle ? "ON" : "OFF", soundOnToggle, (Runnable) () -> soundOnToggle = !soundOnToggle});
			}
			if (activeTab == Tab.FUNTIME || !q.isEmpty()) {
				entries.add(new Object[]{"Air Helper", "Автоудар в воздухе (переключение в Binds)", airHelperEnabled ? "ON" : "OFF", airHelperEnabled, (Runnable) () -> { airHelperEnabled = !airHelperEnabled; resetAirHelperState(); }});
				entries.add(new Object[]{"AutoSwap Mode", "Переключение слотов (бинд в Binds)", activeSwapMode.label, true, (Runnable) ExampleMod::cycleSwapMode});
				entries.add(new Object[]{"Pearl Return", "Возврат слота после Ё", pearlReturnSlot ? "ON" : "OFF", pearlReturnSlot, (Runnable) () -> pearlReturnSlot = !pearlReturnSlot});
				entries.add(new Object[]{"Bind Trap", "Трапка из хотбара (Z)", bindTrapEnabled ? "ON" : "OFF", bindTrapEnabled, (Runnable) () -> bindTrapEnabled = !bindTrapEnabled});
				entries.add(new Object[]{"Bind Desor", "Дезориент из хотбара (X)", bindDesorEnabled ? "ON" : "OFF", bindDesorEnabled, (Runnable) () -> bindDesorEnabled = !bindDesorEnabled});
				entries.add(new Object[]{"Bind Plast", "Пласт из хотбара (C)", bindPlastEnabled ? "ON" : "OFF", bindPlastEnabled, (Runnable) () -> bindPlastEnabled = !bindPlastEnabled});
				entries.add(new Object[]{"Bind FT Extra", "Аура / пыль / стан (B)", bindExtraFtEnabled ? "ON" : "OFF", bindExtraFtEnabled, (Runnable) () -> bindExtraFtEnabled = !bindExtraFtEnabled});
			}
			if (activeTab == Tab.BINDS || !q.isEmpty()) {
				for (BindSlot slot : BindSlot.values()) {
					boolean waiting = listeningBind == slot;
					String keyName = waiting ? "PRESS" : GLFW.glfwGetKeyName(slot.keyCode, 0);
					if (keyName == null) {
						keyName = slot == BindSlot.MENU ? "R-SHIFT" : "KEY_" + slot.keyCode;
					}
					entries.add(new Object[]{slot.title, "Кликни и нажми клавишу", keyName.toUpperCase(Locale.ROOT), waiting, (Runnable) () -> listeningBind = slot});
				}
			}
			if (activeTab == Tab.THEMES || !q.isEmpty()) {
				entries.add(new Object[]{"Custom Colors", "Использовать два своих HEX-цвета", customColorsEnabled ? "ON" : "OFF", customColorsEnabled, (Runnable) () -> customColorsEnabled = !customColorsEnabled});
				for (ThemeMode t : ThemeMode.values()) {
					entries.add(new Object[]{t.label, "Палитра переливания SILENT", activeTheme == t ? "ACTIVE" : "OFF", activeTheme == t, (Runnable) () -> activeTheme = t});
				}
			}

			List<CardRect> out = new ArrayList<>();
			int idx = 0;
			for (Object[] e : entries) {
				String title = (String) e[0];
				String sub = (String) e[1];
				if (!q.isEmpty() && !title.toLowerCase(Locale.ROOT).contains(q) && !sub.toLowerCase(Locale.ROOT).contains(q)) {
					continue;
				}
				int col = idx % 2;
				int row = idx / 2;
				int cx = x + col * (w + gap);
				int cy = y + row * (h + gap);
				out.add(new CardRect(cx, cy, w, h, (Runnable) e[4], title, sub, (String) e[2], (Boolean) e[3]));
				idx++;
			}
			return out;
		}

		@Override
		public void onClose() {
			if (this.minecraft != null) {
				this.minecraft.setScreen(this.parent);
			}
		}
	}
}package com.example;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.EntityHitResult;
import org.lwjgl.glfw.GLFW;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ExampleMod implements ClientModInitializer {
	public enum ThemeMode {
		CYAN("Cyan Glass", 0xE6050B16, 0xCC09182E, 0xFF1456D8, 0xFF4CC9FF, 0.50F, 0.66F),
		VIOLET("Violet Recode", 0xE60D0A1A, 0xCC1B1533, 0xFF6D28D9, 0xFFC084FC, 0.72F, 0.86F),
		AURORA("Aurora Flow", 0xE6041016, 0xCC08222C, 0xFF0EA5E9, 0xFF2DD4BF, 0.42F, 0.78F),
		SUNSET("Sunset Neon", 0xE6120714, 0xCC240D22, 0xFFDB2777, 0xFFF59E0B, 0.92F, 0.12F),
		CYBER_ICE("Cyber Ice", 0xE6040D18, 0xCC081D30, 0xFF0284C7, 0xFF67E8F9, 0.53F, 0.58F),
		PLASMA("Plasma Wave", 0xE60B0618, 0xCC190D2E, 0xFF4F46E5, 0xFFEC4899, 0.67F, 0.91F),
		TOXIC_MINT("Toxic Mint", 0xE605120E, 0xCC0A241B, 0xFF059669, 0xFFA3E635, 0.40F, 0.23F),
		CRIMSON("Crimson Pulse", 0xE6140608, 0xCC260B10, 0xFF991B1B, 0xFFF97316, 0.98F, 0.06F),
		COBALT("Royal Cobalt", 0xE6050B1C, 0xCC0B1836, 0xFF1E3A8A, 0xFF93C5FD, 0.58F, 0.63F),
		SYNTHWAVE("Synthwave", 0xE611061A, 0xCC210C30, 0xFFC026D3, 0xFF38BDF8, 0.81F, 0.55F),
		GOLD_NOIR("Gold Noir", 0xE6120D05, 0xCC24190A, 0xFF92400E, 0xFFFBBF24, 0.08F, 0.14F),
		JADE("Abyssal Jade", 0xE6041112, 0xCC082124, 0xFF0F766E, 0xFF22D3EE, 0.46F, 0.54F),
		BERRY("Hyper Berry", 0xE6140612, 0xCC260C22, 0xFF9D174D, 0xFFC084FC, 0.91F, 0.76F),
		SOLAR("Solar Flare", 0xE6140A04, 0xCC261408, 0xFFEA580C, 0xFFFACC15, 0.06F, 0.15F),
		GHOST_MONO("Ghost Mono", 0xE6080B12, 0xCC111722, 0xFF475569, 0xFFCBD5E1, 0.58F, 0.55F);

		final String label;
		final int glassBg;
		final int glassInner;
		final int baseDark;
		final int baseBright;
		final float hueA;
		final float hueB;

		ThemeMode(String label, int glassBg, int glassInner, int baseDark, int baseBright, float hueA, float hueB) {
			this.label = label;
			this.glassBg = glassBg;
			this.glassInner = glassInner;
			this.baseDark = baseDark;
			this.baseBright = baseBright;
			this.hueA = hueA;
			this.hueB = hueB;
		}
	}

	public enum SwapMode {
		TALISMAN_TO_SPHERE("Талик <-> Сфера"),
		TALISMAN_TO_TALISMAN("Талик <-> Талик"),
		SPHERE_TO_SPHERE("Сфера <-> Сфера");

		final String label;
		SwapMode(String label) { this.label = label; }
	}

	public enum BindSlot {
		MENU("Меню SILENT", GLFW.GLFW_KEY_RIGHT_SHIFT),
		HUD_TOGGLE("Скрыть HUD", GLFW.GLFW_KEY_G),
		SOUND("Звук тогла", GLFW.GLFW_KEY_V),
		SWAP("AutoSwap", GLFW.GLFW_KEY_R),
		PEARL("Перл (Ё)", GLFW.GLFW_KEY_GRAVE_ACCENT),
		TRAP("Трапка", GLFW.GLFW_KEY_Z),
		DESOR("Дезориент", GLFW.GLFW_KEY_X),
		PLAST("Пласт", GLFW.GLFW_KEY_C),
		EXTRA("FT доп.", GLFW.GLFW_KEY_B),
		AIR_HELPER("Air Helper", GLFW.GLFW_KEY_H);

		final String title;
		int keyCode;
		BindSlot(String title, int keyCode) {
			this.title = title;
			this.keyCode = keyCode;
		}
	}

	private static final int TEXT_PRIMARY = 0xFFF7FAFF;
	private static final int TEXT_MUTED = 0xFFA4A1B8;
	private static final int BAR_TRACK = 0xFF1A222E;
	private static final int ABS_BAR = 0xFF7CE8FF;

	public static ThemeMode activeTheme = ThemeMode.VIOLET;
	public static SwapMode activeSwapMode = SwapMode.TALISMAN_TO_SPHERE;
	public static boolean colorFlowEnabled = true;
	public static int flowSpeedLevel = 1;
	public static boolean customColorsEnabled = false;
	public static int customColorA = 0xFF38BDF8;
	public static int customColorB = 0xFF8B5CF6;

	public static boolean hudVisible = true;
	public static boolean showWatermark = true;
	public static boolean showPotions = true;
	public static boolean showTargetHud = true;
	public static boolean showCombo = true;
	public static boolean showSwapStatus = true;
	public static boolean soundOnToggle = true;
	public static boolean auraToggleState = false;

	// Air Helper
	public static boolean airHelperEnabled = false;
	private static final double AIR_HELPER_RANGE = 3.6;
	private static int airHelperCooldown = 0;
	private static boolean airHelperHitDoneThisFall = false;
	private static int airHelperHits = 0;

	public static boolean bindTrapEnabled = true;
	public static boolean bindDesorEnabled = true;
	public static boolean bindPlastEnabled = true;
	public static boolean bindExtraFtEnabled = true;
	public static boolean pearlReturnSlot = true;

	private static final Map<BindSlot, KeyMapping> keyMappings = new HashMap<>();
	private static final Map<BindSlot, Boolean> prevPressed = new HashMap<>();

	private static LivingEntity lastTarget;
	private static long lastTargetTimeMs = 0L;
	private static float targetAlpha = 0.0F;
	private static float displayedHpRatio = 1.0F;
	private static float damageFlash = 0.0F;

	private static int comboCount = 0;
	private static long lastComboHitMs = 0L;
	private static int lastKnownHurtTime = 0;
	private static float comboAlpha = 0.0F;

	private static String lastSwapNote = "IDLE";
	private static final Map<String, Float> effectAppearProgress = new HashMap<>();
	private static double smoothFlowClock = 0.0;
	private static long lastFrameNs = System.nanoTime();

	@Override
	public void onInitializeClient() {
		for (BindSlot slot : BindSlot.values()) {
			KeyMapping km = KeyBindingHelper.registerKeyBinding(new KeyMapping(
					"key.silenthud." + slot.name().toLowerCase(Locale.ROOT),
					InputConstants.Type.KEYSYM,
					slot.keyCode,
					KeyMapping.Category.MISC
			));
			keyMappings.put(slot, km);
			prevPressed.put(slot, false);
		}

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (isTriggered(client, BindSlot.MENU) && client.screen == null) {
				client.setScreen(new SilentMenuScreen(null));
			}
			if (isTriggered(client, BindSlot.HUD_TOGGLE)) {
				hudVisible = !hudVisible;
				notifyActionBar(client, "SILENT HUD: " + (hudVisible ? "ON" : "OFF"));
			}
			if (isTriggered(client, BindSlot.SOUND)) {
				auraToggleState = !auraToggleState;
				if (soundOnToggle) {
					playToggleSound(client, auraToggleState);
				}
				notifyActionBar(client, "SILENT Sound: " + (auraToggleState ? "ON" : "OFF"));
			}
			if (isTriggered(client, BindSlot.SWAP)) {
				performAutoSwap(client);
			}
			if (isTriggered(client, BindSlot.AIR_HELPER)) {
				airHelperEnabled = !airHelperEnabled;
				resetAirHelperState();
				notifyActionBar(client, "Air Helper: " + (airHelperEnabled ? "ON" : "OFF"));
				if (soundOnToggle) playToggleSound(client, airHelperEnabled);
			}
			if (isTriggered(client, BindSlot.PEARL)) {
				throwPearlFromAnywhere(client);
			}
			if (isTriggered(client, BindSlot.TRAP) && bindTrapEnabled) {
				useFtItem(client, "трап", "trap", "огнебор");
			}
			if (isTriggered(client, BindSlot.DESOR) && bindDesorEnabled) {
				useFtItem(client, "дез", "дезориент", "disorient");
			}
			if (isTriggered(client, BindSlot.PLAST) && bindPlastEnabled) {
				useFtItem(client, "пласт", "plast", "блок");
			}
			if (isTriggered(client, BindSlot.EXTRA) && bindExtraFtEnabled) {
				useFtItem(client, "аура", "пыль", "стан", "взрыв");
			}

			if (client.player == null || client.level == null) {
				resetAirHelperState();
				lastTarget = null;
				comboCount = 0;
				lastKnownHurtTime = 0;
				return;
			}

			if (airHelperEnabled) {
				tickAirHelper(client, client.player);
			}

			long now = System.currentTimeMillis();
			if (client.player.hurtTime > 0 && lastKnownHurtTime == 0) {
				comboCount = 0;
			}
			lastKnownHurtTime = client.player.hurtTime;

			if (comboCount > 0 && now - lastComboHitMs > 3500L) {
				comboCount = 0;
			}

			if (client.hitResult instanceof EntityHitResult ehr && ehr.getEntity() instanceof LivingEntity living) {
				boolean isNewHit = living != lastTarget && living.hurtTime > 0;
				if (living == lastTarget && living.hurtTime == 9) {
					comboCount++;
					lastComboHitMs = now;
					damageFlash = 1.0F;
				} else if (isNewHit) {
					comboCount = Math.max(1, comboCount + 1);
					lastComboHitMs = now;
					damageFlash = 1.0F;
				}
				lastTarget = living;
				lastTargetTimeMs = now;
			} else if (now - lastTargetTimeMs > 4000L) {
				lastTarget = null;
			}
		});

		HudRenderCallback.EVENT.register(this::renderHud);
	}

	private static void resetAirHelperState() {
		airHelperCooldown = 0;
		airHelperHitDoneThisFall = false;
	}

	private static void tickAirHelper(Minecraft client, Player player) {
		if (airHelperCooldown > 0) airHelperCooldown--;
		if (player.onGround()) airHelperHitDoneThisFall = false;
		if (client.level == null || client.gameMode == null || client.screen != null) return;

		double rangeSq = AIR_HELPER_RANGE * AIR_HELPER_RANGE;
		LivingEntity target = client.level.getEntitiesOfClass(
				LivingEntity.class,
				player.getBoundingBox().inflate(AIR_HELPER_RANGE),
				entity -> entity.isAlive()
						&& entity != player
						&& entity.distanceToSqr(player) <= rangeSq
						&& player.hasLineOfSight(entity)
		).stream().min(Comparator.comparingDouble(entity -> entity.distanceToSqr(player))).orElse(null);

		if (target == null) return;
		if (!player.onGround()
				&& !airHelperHitDoneThisFall
				&& airHelperCooldown <= 0
				&& player.getAttackStrengthScale(0.5F) >= 0.88F
				&& canAirStrike(player)) {
			if (player.isSprinting()) player.setSprinting(false);
			client.gameMode.attack(player, target);
			player.swing(InteractionHand.MAIN_HAND);
			airHelperHitDoneThisFall = true;
			airHelperHits++;
			airHelperCooldown = getAirHelperWeaponCooldown(player.getMainHandItem());
			notifyActionBar(client, "Air Helper: ON | hits: " + airHelperHits);
		}
	}

	private static boolean canAirStrike(Player player) {
		return !player.isInWater()
				&& !player.isInLava()
				&& !player.onClimbable()
				&& !player.isPassenger()
				&& !player.isFallFlying()
				&& !player.hasEffect(MobEffects.BLINDNESS)
				&& player.getDeltaMovement().y < -0.02
				&& player.fallDistance > 0.0F;
	}

	private static int getAirHelperWeaponCooldown(ItemStack stack) {
		if (stack == null || stack.isEmpty()) return 4;
		String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().toLowerCase(Locale.ROOT);
		if (path.contains("netherite_axe") || path.contains("diamond_axe")) return 12;
		if (path.endsWith("_axe")) return 14;
		if (path.endsWith("_sword")) return 7;
		if (path.contains("trident") || path.contains("spear")) return 10;
		if (path.endsWith("_pickaxe") || path.endsWith("_shovel")) return 11;
		return 6;
	}

	private static boolean isTriggered(Minecraft client, BindSlot slot) {
		KeyMapping km = keyMappings.get(slot);
		boolean mappedDown = km != null && km.isDown();
		long window = client.getWindow().handle();
		boolean rawDown = slot.keyCode > 0 && GLFW.glfwGetKey(window, slot.keyCode) == GLFW.GLFW_PRESS;
		boolean down = mappedDown || rawDown;
		boolean was = prevPressed.getOrDefault(slot, false);
		prevPressed.put(slot, down);
		while (km != null && km.consumeClick()) {
			// drain queue
		}
		return down && !was;
	}

	private static void performAutoSwap(Minecraft client) {
		if (client.player == null || client.gameMode == null) {
			return;
		}
		ItemStack offhand = client.player.getOffhandItem();
		boolean offHasTalisman = isTalisman(offhand);
		boolean offHasSphere = isSphere(offhand);

		int targetSlot = switch (activeSwapMode) {
			case TALISMAN_TO_SPHERE -> offHasTalisman
					? findInventorySlot(client, true, false, offhand)
					: findInventorySlot(client, false, true, offhand);
			case TALISMAN_TO_TALISMAN -> findInventorySlot(client, false, true, offhand);
			case SPHERE_TO_SPHERE -> findInventorySlot(client, true, false, offhand);
		};

		if (targetSlot == -1) {
			targetSlot = findInventorySlot(client, !offHasSphere, offHasTalisman, offhand);
		}
		if (targetSlot == -1) {
			lastSwapNote = "NO ITEM";
			notifyActionBar(client, "AutoSwap: предмет не найден");
			return;
		}

		int containerId = client.player.inventoryMenu.containerId;
		int syncSlot = targetSlot < 9 ? targetSlot + 36 : targetSlot;
		client.gameMode.handleInventoryMouseClick(containerId, syncSlot, 40, ClickType.SWAP, client.player);

		ItemStack nowOff = client.player.getOffhandItem();
		lastSwapNote = nowOff.isEmpty() ? "EMPTY" : trimToWidth(client.font, nowOff.getHoverName().getString(), 18);
		if (soundOnToggle) {
			playToggleSound(client, true);
		}
		notifyActionBar(client, "AutoSwap -> " + nowOff.getHoverName().getString());
	}

	private static int findInventorySlot(Minecraft client, boolean preferSphere, boolean preferTalisman, ItemStack exclude) {
		int fallback = -1;
		for (int i = 0; i < 36; i++) {
			ItemStack stack = client.player.getInventory().getItem(i);
			if (stack.isEmpty() || ItemStack.isSameItemSameComponents(stack, exclude)) {
				continue;
			}
			if (preferSphere && isSphere(stack)) {
				return i;
			}
			if (preferTalisman && isTalisman(stack)) {
				return i;
			}
			if (fallback == -1 && (isSphere(stack) || isTalisman(stack))) {
				fallback = i;
			}
		}
		return fallback;
	}

	private static boolean isTalisman(ItemStack stack) {
		if (stack.isEmpty()) {
			return false;
		}
		String n = stack.getHoverName().getString().toLowerCase(Locale.ROOT);
		return n.contains("талисман") || n.contains("talisman") || n.contains("талик");
	}

	private static boolean isSphere(ItemStack stack) {
		if (stack.isEmpty()) {
			return false;
		}
		String n = stack.getHoverName().getString().toLowerCase(Locale.ROOT);
		return n.contains("сфер") || n.contains("sphere") || n.contains("орб");
	}

	private static void throwPearlFromAnywhere(Minecraft client) {
		if (client.player == null || client.gameMode == null) {
			return;
		}
		int previousSelected = client.player.getInventory().getSelectedSlot();

		for (int slot = 0; slot < 9; slot++) {
			if (client.player.getInventory().getItem(slot).is(Items.ENDER_PEARL)) {
				client.player.getInventory().setSelectedSlot(slot);
				client.gameMode.useItem(client.player, InteractionHand.MAIN_HAND);
				if (pearlReturnSlot) {
					client.player.getInventory().setSelectedSlot(previousSelected);
				}
				return;
			}
		}

		int invSlot = -1;
		for (int slot = 9; slot < 36; slot++) {
			if (client.player.getInventory().getItem(slot).is(Items.ENDER_PEARL)) {
				invSlot = slot;
				break;
			}
		}
		if (invSlot == -1) {
			notifyActionBar(client, "Перл не найден в инвентаре");
			return;
		}

		int containerId = client.player.inventoryMenu.containerId;
		client.gameMode.handleInventoryMouseClick(containerId, invSlot, previousSelected, ClickType.SWAP, client.player);
		client.player.getInventory().setSelectedSlot(previousSelected);
		client.gameMode.useItem(client.player, InteractionHand.MAIN_HAND);
		if (pearlReturnSlot) {
			client.gameMode.handleInventoryMouseClick(containerId, invSlot, previousSelected, ClickType.SWAP, client.player);
			client.player.getInventory().setSelectedSlot(previousSelected);
		}
	}

	private static void useFtItem(Minecraft client, String... keywords) {
		if (client.player == null || client.gameMode == null) {
			return;
		}
		int foundSlot = -1;
		for (int slot = 0; slot < 9; slot++) {
			ItemStack stack = client.player.getInventory().getItem(slot);
			if (stack.isEmpty()) {
				continue;
			}
			String name = stack.getHoverName().getString().toLowerCase(Locale.ROOT);
			for (String kw : keywords) {
				if (name.contains(kw.toLowerCase(Locale.ROOT))) {
					foundSlot = slot;
					break;
				}
			}
			if (foundSlot != -1) {
				break;
			}
		}

		if (foundSlot == -1) {
			notifyActionBar(client, "Предмет FT не найден в хотбаре");
			return;
		}

		client.player.getInventory().setSelectedSlot(foundSlot);
		client.gameMode.useItem(client.player, InteractionHand.MAIN_HAND);
	}

	private static float frameDeltaSec() {
		long now = System.nanoTime();
		float dt = (now - lastFrameNs) / 1_000_000_000.0F;
		lastFrameNs = now;
		return Math.max(0.001F, Math.min(0.05F, dt));
	}

	private static float damp(float current, float target, float speed, float dt) {
		float factor = 1.0F - (float) Math.exp(-speed * dt);
		return current + (target - current) * factor;
	}

	private static float easeOutCubic(float t) {
		t = Math.max(0.0F, Math.min(1.0F, t));
		float inv = 1.0F - t;
		return 1.0F - inv * inv * inv;
	}

	private static void tickFlowClock(float dt) {
		float mult = switch (flowSpeedLevel) {
			case 0 -> 0.40F;
			case 2 -> 1.95F;
			default -> 1.05F;
		};
		smoothFlowClock += dt * mult;
		if (smoothFlowClock > 10_000.0) {
			smoothFlowClock %= 628.31853;
		}
	}

	private static String flowSpeedLabel() {
		return switch (flowSpeedLevel) {
			case 0 -> "Slow";
			case 2 -> "Fast";
			default -> "Normal";
		};
	}

	private static void cycleFlowSpeed() {
		flowSpeedLevel = (flowSpeedLevel + 1) % 3;
	}

	private static void cycleSwapMode() {
		SwapMode[] values = SwapMode.values();
		activeSwapMode = values[(activeSwapMode.ordinal() + 1) % values.length];
	}

	private static int withAlpha(int argb, float alpha01) {
		int a = Math.max(0, Math.min(255, Math.round(((argb >>> 24) & 0xFF) * alpha01)));
		return (a << 24) | (argb & 0x00FFFFFF);
	}

	private static int flowAccent(float phase, float alpha01) {
		int alpha = Math.max(0, Math.min(255, Math.round(255 * alpha01)));
		if (customColorsEnabled) {
			if (!colorFlowEnabled) return (alpha << 24) | (customColorA & 0x00FFFFFF);
			float t = (float) (0.5 + 0.5 * Math.sin(smoothFlowClock * 1.25F + phase));
			return withAlpha(lerpColor(customColorA, customColorB, t), alpha / 255.0F);
		}
		if (!colorFlowEnabled) {
			return (alpha << 24) | (activeTheme.baseBright & 0x00FFFFFF);
		}
		float t = (float) (0.5 + 0.5 * Math.sin(smoothFlowClock * 1.25F + phase));
		float hue = activeTheme.hueA + (activeTheme.hueB - activeTheme.hueA) * t;
		return hsvToArgb(hue, 0.72F, 1.0F, alpha);
	}

	private static int flowDark(float phase, float alpha01) {
		int alpha = Math.max(0, Math.min(255, Math.round(255 * alpha01)));
		if (customColorsEnabled) {
			if (!colorFlowEnabled) return (alpha << 24) | (customColorB & 0x00FFFFFF);
			float t = (float) (0.5 + 0.5 * Math.sin(smoothFlowClock * 1.25F + phase + 1.1F));
			return withAlpha(lerpColor(customColorB, customColorA, t), alpha / 255.0F);
		}
		if (!colorFlowEnabled) {
			return (alpha << 24) | (activeTheme.baseDark & 0x00FFFFFF);
		}
		float t = (float) (0.5 + 0.5 * Math.sin(smoothFlowClock * 1.25F + phase + 1.1F));
		float hue = activeTheme.hueA + (activeTheme.hueB - activeTheme.hueA) * t;
		return hsvToArgb(hue, 0.85F, 0.62F, alpha);
	}

	private static int hsvToArgb(float h, float s, float v, int alpha) {
		h = h - (float) Math.floor(h);
		float r = 0, g = 0, b = 0;
		int i = (int) (h * 6.0F);
		float f = h * 6.0F - i;
		float p = v * (1.0F - s);
		float q = v * (1.0F - f * s);
		float t = v * (1.0F - (1.0F - f) * s);
		switch (i % 6) {
			case 0 -> { r = v; g = t; b = p; }
			case 1 -> { r = q; g = v; b = p; }
			case 2 -> { r = p; g = v; b = t; }
			case 3 -> { r = p; g = q; b = v; }
			case 4 -> { r = t; g = p; b = v; }
			case 5 -> { r = v; g = p; b = q; }
		}
		return ((alpha & 0xFF) << 24) | (Math.round(r * 255) << 16) | (Math.round(g * 255) << 8) | Math.round(b * 255);
	}

	private static void playToggleSound(Minecraft client, boolean enabled) {
		if (client.player == null) {
			return;
		}
		float pitch = enabled ? 1.35F : 0.85F;
		client.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_CHIME.value(), pitch, 0.7F));
		client.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, pitch * 1.1F, 0.35F));
	}

	private static void notifyActionBar(Minecraft client, String text) {
		if (client.player != null) {
			client.player.displayClientMessage(Component.literal(text), true);
		}
	}

	private void renderHud(GuiGraphics graphics, DeltaTracker deltaTracker) {
		float dt = frameDeltaSec();
		tickFlowClock(dt);

		if (!hudVisible) {
			return;
		}
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || client.options.hideGui) {
			return;
		}

		if (showWatermark) {
			renderWatermark(client, graphics);
		}
		if (showSwapStatus) {
			renderSwapPill(client, graphics);
		}
		if (showCombo) {
			renderComboPill(client, graphics, dt);
		}
		if (showPotions) {
			renderPotionCards(client, graphics, dt);
		}
		if (showTargetHud) {
			renderTargetHud(client, graphics, dt);
		}
	}

	private void renderWatermark(Minecraft client, GuiGraphics graphics) {
		String timeStr = LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH));
		String uuid = client.player.getUUID().toString().replace("-", "");
		String uid = uuid.substring(0, Math.min(6, uuid.length())).toUpperCase(Locale.ROOT);
		String text = "CELESTIAL » " + client.player.getName().getString() + " » UID: " + uid + " » " + timeStr;
		int h = 20;
		int w = Math.max(190, client.font.width(text) + 24);
		drawGlowPill(graphics, 10, 10, w, h, 9, 0.0F, 1.0F);
		graphics.drawString(client.font, text, 18, 16, TEXT_PRIMARY, true);
	}

	private void renderSwapPill(Minecraft client, GuiGraphics graphics) {
		String text = "SWAP » " + activeSwapMode.label + " [" + lastSwapNote + "]";
		int w = client.font.width(text) + 22;
		drawGlowPill(graphics, 10, 35, w, 19, 8, 0.45F, 1.0F);
		graphics.drawString(client.font, text, 21, 41, TEXT_PRIMARY, true);
	}

	private void renderComboPill(Minecraft client, GuiGraphics graphics, float dt) {
		comboAlpha = damp(comboAlpha, comboCount > 0 ? 1.0F : 0.0F, 12.0F, dt);
		if (comboAlpha < 0.02F) {
			return;
		}
		float eased = easeOutCubic(comboAlpha);
		String text = "COMBO » " + Math.max(1, comboCount) + "x";
		int w = client.font.width(text) + 22;
		int y = Math.round(60 - (1.0F - eased) * 6.0F);
		drawGlowPill(graphics, 10, y, w, 19, 8, 0.8F, eased);
		graphics.drawString(client.font, text, 21, y + 6, withAlpha(TEXT_PRIMARY, eased), true);
	}

	private void renderPotionCards(Minecraft client, GuiGraphics graphics, float dt) {
		List<MobEffectInstance> effects = new ArrayList<>(client.player.getActiveEffects());
		List<String> activeKeys = new ArrayList<>();
		float baseY = comboAlpha > 0.15F ? 86.0F : 60.0F;

		for (int i = 0; i < Math.min(effects.size(), 6); i++) {
			MobEffectInstance effect = effects.get(i);
			Holder<MobEffect> holder = effect.getEffect();
			String rawName = holder.unwrapKey().map(k -> k.identifier().getPath()).orElse("effect");
			String key = rawName + "#" + effect.getAmplifier();
			activeKeys.add(key);

			float eased = easeOutCubic(damp(effectAppearProgress.getOrDefault(key, 0.0F), 1.0F, 11.0F, dt));
			effectAppearProgress.put(key, eased);

			float phase = i * 0.65F;
			int y = Math.round(baseY + i * 40.0F - (1.0F - eased) * 8.0F);
			drawGlowPill(graphics, 10, y, 132, 34, 8, phase, eased);

			String title = formatEffectName(rawName, effect.getAmplifier());
			String duration = formatDuration(effect.getDuration());

			graphics.fill(16, y + 5, 40, y + 29, withAlpha(activeTheme.glassInner, eased));
			drawRectBorder(graphics, 16, y + 5, 24, 24, flowAccent(phase, 0.8F * eased));
			graphics.drawCenteredString(client.font, title.substring(0, 1).toUpperCase(Locale.ROOT), 28, y + 13, flowAccent(phase, eased));
			graphics.drawString(client.font, trimToWidth(client.font, title, 88), 46, y + 6, withAlpha(TEXT_PRIMARY, eased), true);
			graphics.drawString(client.font, duration, 46, y + 18, withAlpha(TEXT_MUTED, eased), false);
		}
		effectAppearProgress.keySet().removeIf(k -> !activeKeys.contains(k));
	}

	private void renderTargetHud(Minecraft client, GuiGraphics graphics, float dt) {
		LivingEntity target = lastTarget;
		boolean hasTarget = target != null && target.isAlive() && !target.isRemoved();
		targetAlpha = damp(targetAlpha, hasTarget ? 1.0F : 0.0F, 11.0F, dt);
		damageFlash = damp(damageFlash, 0.0F, 9.5F, dt);

		if (targetAlpha < 0.02F || target == null) {
			return;
		}
		float eased = easeOutCubic(targetAlpha);
		int screenW = client.getWindow().getGuiScaledWidth();
		int screenH = client.getWindow().getGuiScaledHeight();
		int w = 250;
		int h = 72;
		int x = (screenW - w) / 2;
		int y = Math.round(screenH - 112 + (1.0F - eased) * 10.0F);

		drawGlowPill(graphics, x, y, w, h, 9, 1.4F, eased);

		float hitMix = Math.max(damageFlash, target.hurtTime > 0 ? 0.75F : 0.0F);
		int avatarBg = hitMix > 0.05F ? lerpColor(activeTheme.glassInner, 0xE6B91C1C, hitMix) : activeTheme.glassInner;
		graphics.fill(x + 8, y + 8, x + 54, y + 54, withAlpha(avatarBg, eased));
		drawRectBorder(graphics, x + 8, y + 8, 46, 46, flowAccent(1.4F, eased));
		graphics.drawCenteredString(client.font, getInitials(target.getName().getString()), x + 31, y + 27, withAlpha(TEXT_PRIMARY, eased));

		int tx = x + 66;
		graphics.drawString(client.font, trimToWidth(client.font, target.getName().getString(), w - 74), tx, y + 10, withAlpha(TEXT_PRIMARY, eased), true);

		float hp = Math.max(0.0F, target.getHealth());
		float maxHp = Math.max(1.0F, target.getMaxHealth());
		float abs = Math.max(0.0F, target.getAbsorptionAmount());
		String hpText = abs > 0.05F
				? String.format(Locale.ROOT, "HP: %.1f (+%.1f)", hp, abs)
				: String.format(Locale.ROOT, "HP: %.1f", hp);
		graphics.drawString(client.font, hpText, tx, y + 25, withAlpha(TEXT_MUTED, eased), true);

		int barW = w - 82;
		displayedHpRatio = damp(displayedHpRatio, Math.min(1.0F, hp / maxHp), 10.0F, dt);
		drawRoundedBar(graphics, tx, y + 43, barW, 11, withAlpha(BAR_TRACK, eased));
		int fillW = Math.round(barW * displayedHpRatio);
		if (fillW > 0) {
			drawGradientBar(graphics, tx, y + 43, fillW, 11, flowDark(1.2F, eased), flowAccent(2.4F, eased));
		}
		if (abs > 0.05F) {
			int absW = Math.min(barW, Math.max(2, Math.round(barW * (abs / maxHp))));
			graphics.fill(tx, y + 41, tx + absW, y + 43, withAlpha(ABS_BAR, eased));
		}
	}

	private static void drawGlowPill(GuiGraphics graphics, int x, int y, int w, int h, int radius, float phase, float alpha01) {
		graphics.fill(x - 3, y - 2, x + w + 3, y + h + 2, flowAccent(phase, 0.14F * alpha01));
		graphics.fill(x - 1, y - 1, x + w + 1, y + h + 1, flowAccent(phase + 0.4F, 0.30F * alpha01));
		graphics.fill(x, y, x + w, y + h, withAlpha(activeTheme.glassBg, alpha01));
		graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, withAlpha(activeTheme.glassInner, alpha01));
		drawGradientBorder(graphics, x, y, w, h, phase, alpha01);
		graphics.fill(x + radius, y, x + w - radius, y + 1, flowAccent(phase + 0.8F, alpha01));
	}

	private static void drawGradientBorder(GuiGraphics graphics, int x, int y, int w, int h, float phase, float alpha01) {
		int segs = 18;
		for (int i = 0; i < segs; i++) {
			float t0 = (float) i / segs;
			float t1 = (float) (i + 1) / segs;
			int x0 = x + Math.round(w * t0);
			int x1 = x + Math.round(w * t1);
			graphics.fill(x0, y, Math.max(x0 + 1, x1), y + 1, flowAccent(phase + t0 * 2.2F, 0.90F * alpha01));
			graphics.fill(x0, y + h - 1, Math.max(x0 + 1, x1), y + h, flowDark(phase + t0 * 2.2F + 1.1F, 0.90F * alpha01));
		}
		for (int i = 0; i < 6; i++) {
			float t0 = (float) i / 6;
			float t1 = (float) (i + 1) / 6;
			int y0 = y + Math.round(h * t0);
			int y1 = y + Math.round(h * t1);
			int col = flowAccent(phase + t0 * 1.4F, 0.82F * alpha01);
			graphics.fill(x, y0, x + 1, Math.max(y0 + 1, y1), col);
			graphics.fill(x + w - 1, y0, x + w, Math.max(y0 + 1, y1), col);
		}
	}

	private static void drawRectBorder(GuiGraphics graphics, int x, int y, int w, int h, int color) {
		graphics.fill(x, y, x + w, y + 1, color);
		graphics.fill(x, y + h - 1, x + w, y + h, color);
		graphics.fill(x, y + 1, x + 1, y + h - 1, color);
		graphics.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
	}

	private static void drawRoundedBar(GuiGraphics graphics, int x, int y, int w, int h, int color) {
		graphics.fill(x + 2, y, x + w - 2, y + h, color);
		graphics.fill(x, y + 2, x + w, y + h - 2, color);
		graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, color);
	}

	private static void drawGradientBar(GuiGraphics graphics, int x, int y, int w, int h, int left, int right) {
		int steps = Math.max(1, Math.min(28, w));
		for (int i = 0; i < steps; i++) {
			float t0 = (float) i / steps;
			float t1 = (float) (i + 1) / steps;
			int sx0 = x + Math.round(w * t0);
			int sx1 = x + Math.round(w * t1);
			drawRoundedBar(graphics, sx0, y, Math.max(1, sx1 - sx0), h, lerpColor(left, right, (t0 + t1) * 0.5F));
		}
	}

	private static int lerpColor(int c1, int c2, float t) {
		t = Math.max(0.0F, Math.min(1.0F, t));
		int a = Math.round(((c1 >>> 24) & 0xFF) + (((c2 >>> 24) & 0xFF) - ((c1 >>> 24) & 0xFF)) * t);
		int r = Math.round(((c1 >>> 16) & 0xFF) + (((c2 >>> 16) & 0xFF) - ((c1 >>> 16) & 0xFF)) * t);
		int g = Math.round(((c1 >>> 8) & 0xFF) + (((c2 >>> 8) & 0xFF) - ((c1 >>> 8) & 0xFF)) * t);
		int b = Math.round((c1 & 0xFF) + ((c2 & 0xFF) - (c1 & 0xFF)) * t);
		return (a << 24) | (r << 16) | (g << 8) | b;
	}

	private static String formatEffectName(String path, int amp) {
		String base = switch (path) {
			case "strength" -> "Сила";
			case "speed" -> "Скорость";
			case "absorption" -> "Поглощение";
			case "resistance" -> "Сопротивление";
			case "fire_resistance" -> "Огнестойкость";
			case "regeneration" -> "Регенерация";
			default -> path.replace('_', ' ');
		};
		return amp <= 0 ? base : base + " " + (amp + 1);
	}

	private static String formatDuration(int ticks) {
		if (ticks < 0) {
			return "∞";
		}
		int totalSec = ticks / 20;
		return String.format(Locale.ROOT, "%d:%02d", totalSec / 60, totalSec % 60);
	}

	private static String getInitials(String name) {
		return (name == null || name.isBlank()) ? "?" : name.substring(0, Math.min(2, name.length())).toUpperCase(Locale.ROOT);
	}

	private static String trimToWidth(net.minecraft.client.gui.Font font, String text, int maxWidth) {
		if (font.width(text) <= maxWidth) {
			return text;
		}
		String ellipsis = "…";
		int allowed = Math.max(0, maxWidth - font.width(ellipsis));
		return font.substrByWidth(Component.literal(text), allowed).getString() + ellipsis;
	}

	public static class SilentMenuScreen extends Screen {
		private enum Tab {
			HUD("HUD", true),
			FUNTIME("FunTime", true),
			BINDS("Binds", true),
			THEMES("Themes", false);

			final String label;
			final boolean mainGroup;
			Tab(String label, boolean mainGroup) {
				this.label = label;
				this.mainGroup = mainGroup;
			}
		}

		private record CardRect(int x, int y, int w, int h, Runnable action, String title, String sub, String badge, boolean active) {}

		private final Screen parent;
		private Tab activeTab = Tab.HUD;
		private EditBox searchBox;
		private EditBox customColorABox;
		private EditBox customColorBBox;
		private BindSlot listeningBind = null;

		private float openProgress = 0.0F;
		private float tabIndicatorY = 0.0F;
		private float targetScroll = 0.0F;
		private float smoothScroll = 0.0F;
		private final List<CardRect> cards = new ArrayList<>();
		private final List<CardRect> tabRects = new ArrayList<>();

		protected SilentMenuScreen(Screen parent) {
			super(Component.literal("SILENT"));
			this.parent = parent;
		}

		@Override
		protected void init() {
			clearWidgets();
			int panelW = Math.min(620, this.width - 24);
			int panelH = Math.min(340, this.height - 24);
			int left = (this.width - panelW) / 2;
			int top = (this.height - panelH) / 2;
			int sideW = 148;

			searchBox = new EditBox(this.font, left + sideW + 14, top + 12, panelW - sideW - 68, 22, Component.literal("Поиск"));
			searchBox.setHint(Component.literal("Поиск"));
			addRenderableWidget(searchBox);
			customColorABox = new EditBox(this.font, left + sideW + 18, top + 66, 86, 20, Component.literal("Цвет 1"));
			customColorABox.setMaxLength(7);
			customColorABox.setValue(String.format("#%06X", customColorA & 0xFFFFFF));
			customColorABox.setVisible(false);
			addRenderableWidget(customColorABox);
			customColorBBox = new EditBox(this.font, left + sideW + 116, top + 66, 86, 20, Component.literal("Цвет 2"));
			customColorBBox.setMaxLength(7);
			customColorBBox.setValue(String.format("#%06X", customColorB & 0xFFFFFF));
			customColorBBox.setVisible(false);
			addRenderableWidget(customColorBBox);
		}

		@Override
		public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
			if (super.mouseClicked(event, doubleClick)) {
				return true;
			}
			if (event.button() != 0) {
				return false;
			}
			double mx = event.x();
			double my = event.y();

			int panelW = Math.min(620, this.width - 24);
			int panelH = Math.min(340, this.height - 24);
			int left = (this.width - panelW) / 2;
			int top = (this.height - panelH) / 2;
			int exitY = top + panelH - 30;
			if (mx >= left + 10 && mx <= left + 138 && my >= exitY && my <= exitY + 22) {
				onClose();
				return true;
			}

			if (activeTab == Tab.THEMES) {
				int panelW2 = Math.min(620, this.width - 24);
				int left2 = (this.width - panelW2) / 2;
				int top2 = (this.height - Math.min(340, this.height - 24)) / 2;
				int bx = left2 + 148 + 14 + 214;
				int by = top2 + 66;
				if (mx >= bx && mx <= bx + 70 && my >= by && my <= by + 20) {
					try {
						customColorA = 0xFF000000 | Integer.parseInt(customColorABox.getValue().replace("#", ""), 16);
						customColorB = 0xFF000000 | Integer.parseInt(customColorBBox.getValue().replace("#", ""), 16);
						customColorsEnabled = true;
					} catch (NumberFormatException ignored) { }
					return true;
				}
			}
			for (CardRect tab : tabRects) {
				if (mx >= tab.x && mx <= tab.x + tab.w && my >= tab.y && my <= tab.y + tab.h) {
					tab.action.run();
					return true;
				}
			}
			for (CardRect card : cards) {
				if (mx >= card.x && mx <= card.x + card.w && my >= card.y && my <= card.y + card.h) {
					card.action.run();
					return true;
				}
			}
			return false;
		}

		@Override
		public boolean keyPressed(KeyEvent event) {
			if (listeningBind != null) {
				if (event.key() != GLFW.GLFW_KEY_ESCAPE) {
					listeningBind.keyCode = event.key();
					KeyMapping km = keyMappings.get(listeningBind);
					if (km != null) {
						km.setKey(InputConstants.Type.KEYSYM.getOrCreate(event.key()));
					}
				}
				listeningBind = null;
				return true;
			}
			return super.keyPressed(event);
		}

		@Override
		public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
			if (scrollY != 0) {
				targetScroll = Math.max(0.0F, targetScroll - (float) scrollY * 52.0F);
				return true;
			}
			return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
		}

		@Override
		public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
			float dt = frameDeltaSec();
			tickFlowClock(dt);
			openProgress = damp(openProgress, 1.0F, 14.0F, dt);
			smoothScroll = damp(smoothScroll, targetScroll, 16.0F, dt);

			float eased = easeOutCubic(openProgress);
			graphics.fill(0, 0, this.width, this.height, withAlpha(0xB805040C, eased));

			int panelW = Math.min(620, this.width - 24);
			int panelH = Math.min(340, this.height - 24);
			int left = (this.width - panelW) / 2;
			int top = Math.round((this.height - panelH) / 2.0F + (1.0F - eased) * 10.0F);
			int sideW = 148;

			// Внешний закрывающий квадрат слева сверху (как на референсе)
			graphics.fill(left - 34, top, left - 8, top + 26, withAlpha(0xE6141222, eased));
			drawRectBorder(graphics, left - 34, top, 26, 26, withAlpha(0x664A426E, eased));
			graphics.drawCenteredString(this.font, "×", left - 21, top + 9, TEXT_PRIMARY);

			// Основная панель в стиле Celka / Celestial
			graphics.fill(left, top, left + panelW, top + panelH, withAlpha(0xF212101E, eased));
			drawRectBorder(graphics, left, top, panelW, panelH, flowAccent(0.35F, 0.55F * eased));

			// Левый сайдбар
			graphics.fill(left, top, left + sideW, top + panelH, withAlpha(0xF80D0B16, eased));
			graphics.fill(left + sideW, top, left + sideW + 1, top + panelH, withAlpha(0x553B3458, eased));

			// Логотип и бренд SILENT
			graphics.fill(left + 12, top + 12, left + 38, top + 38, flowDark(0.2F, 0.55F * eased));
			drawRectBorder(graphics, left + 12, top + 12, 26, 26, flowAccent(0.1F, 0.85F * eased));
			graphics.drawCenteredString(this.font, "S", left + 25, top + 21, TEXT_PRIMARY);
			graphics.drawString(this.font, "SILENT", left + 45, top + 16, TEXT_PRIMARY, true);
			graphics.drawString(this.font, "R-Shift", left + 45, top + 28, flowAccent(0.0F, eased), false);

			// Правые кнопки панели (пресет / поток)
			int toolsX = left + panelW - 56;
			graphics.fill(toolsX, top + 12, toolsX + 22, top + 34, withAlpha(0xE61C182E, eased));
			drawRectBorder(graphics, toolsX, top + 12, 22, 22, withAlpha(0x554B4370, eased));
			graphics.drawCenteredString(this.font, "◈", toolsX + 11, top + 19, flowAccent(0.4F, eased));

			graphics.fill(toolsX + 26, top + 12, toolsX + 48, top + 34, withAlpha(0xE61C182E, eased));
			drawRectBorder(graphics, toolsX + 26, top + 12, 22, 22, withAlpha(0x554B4370, eased));
			graphics.drawCenteredString(this.font, "⚙", toolsX + 37, top + 19, TEXT_MUTED);

			// Группы вкладок (Основные / Другие)
			tabRects.clear();
			int yCursor = top + 54;
			graphics.drawString(this.font, "Основные", left + 14, yCursor, withAlpha(0xFF6F6B85, eased), false);
			yCursor += 15;

			for (Tab tab : Tab.values()) {
				if (tab == Tab.THEMES) {
					yCursor += 10;
					graphics.drawString(this.font, "Другие", left + 14, yCursor, withAlpha(0xFF6F6B85, eased), false);
					yCursor += 15;
				}
				boolean selected = tab == activeTab;
				if (selected) {
					tabIndicatorY = tabIndicatorY == 0.0F ? yCursor : damp(tabIndicatorY, yCursor, 18.0F, dt);
				}
				int ty = yCursor;
				tabRects.add(new CardRect(left + 10, ty, sideW - 20, 26, () -> {
					activeTab = tab;
					targetScroll = 0.0F;
					listeningBind = null;
				}, tab.label, "", "", selected));
				yCursor += 31;
			}

			// Фиолетово-сиреневая капсула активной вкладки
			int indY = Math.round(tabIndicatorY);
			graphics.fill(left + 10, indY, left + sideW - 10, indY + 26, flowDark(0.3F, 0.72F * eased));
			drawRectBorder(graphics, left + 10, indY, sideW - 20, 26, flowAccent(0.6F, 0.85F * eased));

			for (CardRect tab : tabRects) {
				boolean hov = mouseX >= tab.x && mouseX <= tab.x + tab.w && mouseY >= tab.y && mouseY <= tab.y + tab.h;
				int col = tab.active ? TEXT_PRIMARY : (hov ? flowAccent(0.4F, eased) : TEXT_MUTED);
				graphics.drawString(this.font, "› " + tab.title, tab.x + 10, tab.y + 9, col, tab.active);
			}

			// Кнопка Выйти внизу сайдбара
			int exitY = top + panelH - 30;
			graphics.fill(left + 10, exitY, left + sideW - 10, exitY + 22, withAlpha(0xCC191529, eased));
			drawRectBorder(graphics, left + 10, exitY, sideW - 20, 22, withAlpha(0x443B3458, eased));
			graphics.drawString(this.font, "⏻ Выйти", left + 18, exitY + 7, TEXT_MUTED, false);

			// Поля пользовательских HEX-цветов во вкладке Themes
			int contentX = left + sideW + 14;
			boolean showColorFields = activeTab == Tab.THEMES;
			if (customColorABox != null) customColorABox.setVisible(showColorFields);
			if (customColorBBox != null) customColorBBox.setVisible(showColorFields);
			if (showColorFields) {
				graphics.drawString(this.font, "CUSTOM COLORS  |  HEX", contentX, top + 52, TEXT_MUTED, false);
				graphics.fill(contentX + 214, top + 66, contentX + 284, top + 86, flowDark(0.4F, 0.8F));
				drawRectBorder(graphics, contentX + 214, top + 66, 70, 20, flowAccent(0.4F, 0.9F));
				graphics.drawCenteredString(this.font, "APPLY", contentX + 249, top + 72, TEXT_PRIMARY);
				graphics.fill(contentX + 302, top + 66, contentX + 326, top + 86, customColorA);
				graphics.fill(contentX + 330, top + 66, contentX + 354, top + 86, customColorB);
			}

			// Сетка карточек модулей (2 колонки, как в Celestial)
			cards.clear();
			String q = searchBox == null ? "" : searchBox.getValue().trim().toLowerCase(Locale.ROOT);
			int contentY = top + (showColorFields ? 94 : 46);
			int colGap = 12;
			int cardW = (panelW - sideW - 28 - colGap) / 2;
			int cardH = 54;
			int rowGap = 10;

			List<CardRect> defs = buildDefinitions(contentX, contentY, cardW, cardH, rowGap, q);
			int totalRows = (defs.size() + 1) / 2;
			int maxScroll = Math.max(0, totalRows * (cardH + rowGap) - (panelH - 58));
			targetScroll = Math.min(targetScroll, maxScroll);

			graphics.enableScissor(contentX - 2, contentY - 2, left + panelW - 10, top + panelH - 10);
			for (CardRect def : defs) {
				int y = def.y - Math.round(smoothScroll);
				boolean hov = mouseX >= def.x && mouseX <= def.x + def.w && mouseY >= y && mouseY <= y + def.h
						&& mouseY >= contentY && mouseY <= top + panelH - 10;

				int bg = def.active ? flowDark(0.55F, 0.78F * eased) : withAlpha(0xE6181526, eased);
				int border = def.active ? flowAccent(0.85F, 0.95F * eased) : (hov ? flowAccent(0.45F, 0.7F * eased) : withAlpha(0x5536314D, eased));
				graphics.fill(def.x, y, def.x + def.w, y + def.h, bg);
				drawRectBorder(graphics, def.x, y, def.w, def.h, border);

				// Верхняя строка карточки: иконка + название + шестерёнка
				graphics.drawString(this.font, "◎ " + def.title, def.x + 10, y + 9, TEXT_PRIMARY, true);
				if (!def.badge.isEmpty()) {
					String tag = def.badge + " ⚙";
					int tw = this.font.width(tag);
					graphics.drawString(this.font, tag, def.x + def.w - tw - 10, y + 9, def.active ? TEXT_PRIMARY : TEXT_MUTED, false);
				}

				// Описание в 2 строки
				graphics.drawString(this.font, trimToWidth(this.font, def.sub, def.w - 20), def.x + 10, y + 25, TEXT_MUTED, false);

				cards.add(new CardRect(def.x, y, def.w, def.h, def.action, def.title, def.sub, def.badge, def.active));
			}
			graphics.disableScissor();

			super.render(graphics, mouseX, mouseY, partialTick);
		}

		private List<CardRect> buildDefinitions(int x, int y, int w, int h, int gap, String q) {
			List<Object[]> entries = new ArrayList<>();
			if (activeTab == Tab.HUD || !q.isEmpty()) {
				entries.add(new Object[]{"Watermark", "Капсула SILENT с ником и временем", showWatermark ? "ON" : "OFF", showWatermark, (Runnable) () -> showWatermark = !showWatermark});
				entries.add(new Object[]{"Swap Badge", "Статус AutoSwap в HUD", showSwapStatus ? "ON" : "OFF", showSwapStatus, (Runnable) () -> showSwapStatus = !showSwapStatus});
				entries.add(new Object[]{"Potions HUD", "Карточки эффектов и таймеров", showPotions ? "ON" : "OFF", showPotions, (Runnable) () -> showPotions = !showPotions});
				entries.add(new Object[]{"Target HUD", "Карточка цели и градиент HP", showTargetHud ? "ON" : "OFF", showTargetHud, (Runnable) () -> showTargetHud = !showTargetHud});
				entries.add(new Object[]{"Combo Badge", "Счётчик серий попаданий", showCombo ? "ON" : "OFF", showCombo, (Runnable) () -> showCombo = !showCombo});
				entries.add(new Object[]{"Color Flow", "Переливание рамок и свечения", colorFlowEnabled ? "ON" : "OFF", colorFlowEnabled, (Runnable) () -> colorFlowEnabled = !colorFlowEnabled});
				entries.add(new Object[]{"Flow Speed", "Скорость волны цветов", flowSpeedLabel(), colorFlowEnabled, (Runnable) ExampleMod::cycleFlowSpeed});
				entries.add(new Object[]{"Toggle Sound", "Звук при переключении", soundOnToggle ? "ON" : "OFF", soundOnToggle, (Runnable) () -> soundOnToggle = !soundOnToggle});
			}
			if (activeTab == Tab.FUNTIME || !q.isEmpty()) {
				entries.add(new Object[]{"Air Helper", "Автоудар в воздухе (переключение в Binds)", airHelperEnabled ? "ON" : "OFF", airHelperEnabled, (Runnable) () -> { airHelperEnabled = !airHelperEnabled; resetAirHelperState(); }});
				entries.add(new Object[]{"AutoSwap Mode", "Переключение слотов (бинд в Binds)", activeSwapMode.label, true, (Runnable) ExampleMod::cycleSwapMode});
				entries.add(new Object[]{"Pearl Return", "Возврат слота после Ё", pearlReturnSlot ? "ON" : "OFF", pearlReturnSlot, (Runnable) () -> pearlReturnSlot = !pearlReturnSlot});
				entries.add(new Object[]{"Bind Trap", "Трапка из хотбара (Z)", bindTrapEnabled ? "ON" : "OFF", bindTrapEnabled, (Runnable) () -> bindTrapEnabled = !bindTrapEnabled});
				entries.add(new Object[]{"Bind Desor", "Дезориент из хотбара (X)", bindDesorEnabled ? "ON" : "OFF", bindDesorEnabled, (Runnable) () -> bindDesorEnabled = !bindDesorEnabled});
				entries.add(new Object[]{"Bind Plast", "Пласт из хотбара (C)", bindPlastEnabled ? "ON" : "OFF", bindPlastEnabled, (Runnable) () -> bindPlastEnabled = !bindPlastEnabled});
				entries.add(new Object[]{"Bind FT Extra", "Аура / пыль / стан (B)", bindExtraFtEnabled ? "ON" : "OFF", bindExtraFtEnabled, (Runnable) () -> bindExtraFtEnabled = !bindExtraFtEnabled});
			}
			if (activeTab == Tab.BINDS || !q.isEmpty()) {
				for (BindSlot slot : BindSlot.values()) {
					boolean waiting = listeningBind == slot;
					String keyName = waiting ? "PRESS" : GLFW.glfwGetKeyName(slot.keyCode, 0);
					if (keyName == null) {
						keyName = slot == BindSlot.MENU ? "R-SHIFT" : "KEY_" + slot.keyCode;
					}
					entries.add(new Object[]{slot.title, "Кликни и нажми клавишу", keyName.toUpperCase(Locale.ROOT), waiting, (Runnable) () -> listeningBind = slot});
				}
			}
			if (activeTab == Tab.THEMES || !q.isEmpty()) {
				entries.add(new Object[]{"Custom Colors", "Использовать два своих HEX-цвета", customColorsEnabled ? "ON" : "OFF", customColorsEnabled, (Runnable) () -> customColorsEnabled = !customColorsEnabled});
				for (ThemeMode t : ThemeMode.values()) {
					entries.add(new Object[]{t.label, "Палитра переливания SILENT", activeTheme == t ? "ACTIVE" : "OFF", activeTheme == t, (Runnable) () -> activeTheme = t});
				}
			}

			List<CardRect> out = new ArrayList<>();
			int idx = 0;
			for (Object[] e : entries) {
				String title = (String) e[0];
				String sub = (String) e[1];
				if (!q.isEmpty() && !title.toLowerCase(Locale.ROOT).contains(q) && !sub.toLowerCase(Locale.ROOT).contains(q)) {
					continue;
				}
				int col = idx % 2;
				int row = idx / 2;
				int cx = x + col * (w + gap);
				int cy = y + row * (h + gap);
				out.add(new CardRect(cx, cy, w, h, (Runnable) e[4], title, sub, (String) e[2], (Boolean) e[3]));
				idx++;
			}
			return out;
		}

		@Override
		public void onClose() {
			if (this.minecraft != null) {
				this.minecraft.setScreen(this.parent);
			}
		}
	}
}
