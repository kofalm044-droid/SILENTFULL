package com.example;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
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
import java.util.HashMap;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.nio.file.Files;
import java.nio.file.Path;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

public class ExampleMod implements ClientModInitializer {
	public enum ThemeMode {
		CYAN("Ледяное стекло", 0xE6050B16, 0xCC09182E, 0xFF1456D8, 0xFF4CC9FF, 0.50F, 0.66F),
		VIOLET("Фиолетовый неон", 0xE60D0A1A, 0xCC1B1533, 0xFF6D28D9, 0xFFC084FC, 0.72F, 0.86F),
		AURORA("Полярное сияние", 0xE6041016, 0xCC08222C, 0xFF0EA5E9, 0xFF2DD4BF, 0.42F, 0.78F),
		SUNSET("Закатный неон", 0xE6120714, 0xCC240D22, 0xFFDB2777, 0xFFF59E0B, 0.92F, 0.12F),
		CYBER_ICE("Кибер-лёд", 0xE6040D18, 0xCC081D30, 0xFF0284C7, 0xFF67E8F9, 0.53F, 0.58F),
		PLASMA("Плазма", 0xE60B0618, 0xCC190D2E, 0xFF4F46E5, 0xFFEC4899, 0.67F, 0.91F),
		TOXIC_MINT("Мятный импульс", 0xE605120E, 0xCC0A241B, 0xFF059669, 0xFFA3E635, 0.40F, 0.23F),
		CRIMSON("Багровый импульс", 0xE6140608, 0xCC260B10, 0xFF991B1B, 0xFFF97316, 0.98F, 0.06F),
		COBALT("Королевский синий", 0xE6050B1C, 0xCC0B1836, 0xFF1E3A8A, 0xFF93C5FD, 0.58F, 0.63F),
		SYNTHWAVE("Синтвейв", 0xE611061A, 0xCC210C30, 0xFFC026D3, 0xFF38BDF8, 0.81F, 0.55F),
		GOLD_NOIR("Золотая ночь", 0xE6120D05, 0xCC24190A, 0xFF92400E, 0xFFFBBF24, 0.08F, 0.14F),
		JADE("Нефритовая бездна", 0xE6041112, 0xCC082124, 0xFF0F766E, 0xFF22D3EE, 0.46F, 0.54F),
		BERRY("Ягодный неон", 0xE6140612, 0xCC260C22, 0xFF9D174D, 0xFFC084FC, 0.91F, 0.76F),
		SOLAR("Солнечная вспышка", 0xE6140A04, 0xCC261408, 0xFFEA580C, 0xFFFACC15, 0.06F, 0.15F),
		GHOST_MONO("Монохром", 0xE60B0D10, 0xCC171A1E, 0xFF6B727B, 0xFFE7E9EC, 0.58F, 0.55F);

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
		TALISMAN_TO_SPHERE("Талисман / Сфера"),
		TALISMAN_TO_TALISMAN("Талисман / Талисман"),
		SPHERE_TO_SPHERE("Сфера / Сфера");

		final String label;
		SwapMode(String label) { this.label = label; }
	}

	public enum BindSlot {
		MENU("ClickGUI", "Открыть меню клиента", GLFW.GLFW_KEY_RIGHT_SHIFT),
		HUD_TOGGLE("HUD Toggle", "Скрыть или показать интерфейс", GLFW.GLFW_KEY_G),
		SOUND("Toggle Sound", "Включить или выключить звуковые сигналы", GLFW.GLFW_KEY_V),
		SWAP("Item Swap", "Переключить режим автозамены предметов", GLFW.GLFW_KEY_R),
		PEARL("Pearl Throw", "Использовать жемчуг из инвентаря", GLFW.GLFW_KEY_GRAVE_ACCENT),
		TRAP("Trap Bind", "Использовать назначенный предмет", GLFW.GLFW_KEY_Z),
		DESOR("Disorient Bind", "Использовать назначенный предмет", GLFW.GLFW_KEY_X),
		PLAST("Plast Bind", "Использовать назначенный предмет", GLFW.GLFW_KEY_C),
		EXTRA("Extra FT Item", "Использовать дополнительный предмет", GLFW.GLFW_KEY_B),
		AIR_HELPER("Air Indicator", "Показывать состояние игрока в воздухе", GLFW.GLFW_KEY_H),
		HUD_EDITOR("HUD Editor", "Открыть редактор положения и размера HUD", GLFW.GLFW_KEY_J),
		KEYBINDS("Keybinds", "Показать или скрыть карточки активных функций", GLFW.GLFW_KEY_K);

		final String title;
		final String description;
		int keyCode;
		BindSlot(String title, String description, int keyCode) {
			this.title = title;
			this.description = description;
			this.keyCode = keyCode;
		}
	}

	private static final int TEXT_PRIMARY = 0xFFF7FAFF;
	private static final int TEXT_MUTED = 0xFFA6ADB5;
	private static final int BAR_TRACK = 0xFF24282D;
	private static final int ABS_BAR = 0xFFBFC5CC;
		private static final Identifier UI_WINDOW = Identifier.fromNamespaceAndPath("silent", "textures/gui/window.png");
	private static final Identifier UI_BACKDROP = Identifier.fromNamespaceAndPath("silent", "textures/gui/backdrop.png");
	private static final Identifier UI_LOGO_TILE = Identifier.fromNamespaceAndPath("silent", "textures/gui/logo_tile.png");
	private static final Identifier UI_SIDEBAR = Identifier.fromNamespaceAndPath("silent", "textures/gui/sidebar.png");
	private static final Identifier UI_MODULE = Identifier.fromNamespaceAndPath("silent", "textures/gui/module.png");
	private static final Identifier UI_MODULE_HOVER = Identifier.fromNamespaceAndPath("silent", "textures/gui/module_hover.png");
	private static final Identifier UI_MODULE_ACTIVE = Identifier.fromNamespaceAndPath("silent", "textures/gui/module_active.png");
	private static final Identifier UI_TAB_ACTIVE = Identifier.fromNamespaceAndPath("silent", "textures/gui/tab_active.png");
	private static final Identifier UI_FOOTER = Identifier.fromNamespaceAndPath("silent", "textures/gui/footer.png");
	private static final Identifier UI_BADGE = Identifier.fromNamespaceAndPath("silent", "textures/gui/badge.png");
	private static final Identifier UI_BADGE_ON = Identifier.fromNamespaceAndPath("silent", "textures/gui/badge_on.png");
	private static final Identifier UI_HUD_PANEL = Identifier.fromNamespaceAndPath("silent", "textures/gui/hud_panel.png");
	private static final Identifier UI_SEARCH = Identifier.fromNamespaceAndPath("silent", "textures/gui/search.png");
	private static final Identifier UI_ICON_BRAND = Identifier.fromNamespaceAndPath("silent", "textures/gui/icon_brand.png");
	private static final Identifier UI_ICON_HUD = Identifier.fromNamespaceAndPath("silent", "textures/gui/icon_hud.png");
	private static final Identifier UI_ICON_FUNTIME = Identifier.fromNamespaceAndPath("silent", "textures/gui/icon_funtime.png");
	private static final Identifier UI_ICON_BINDS = Identifier.fromNamespaceAndPath("silent", "textures/gui/icon_binds.png");
	private static final Identifier UI_ICON_THEMES = Identifier.fromNamespaceAndPath("silent", "textures/gui/icon_themes.png");
	private static final Identifier UI_ICON_EFFECT = Identifier.fromNamespaceAndPath("silent", "textures/gui/icon_effect.png");
	private static final Identifier UI_HEALTH_TRACK = Identifier.fromNamespaceAndPath("silent", "textures/gui/health_track.png");

	public static ThemeMode activeTheme = ThemeMode.GHOST_MONO;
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
	public static boolean showKeybinds = false;
	public static boolean soundOnToggle = true;

	// Visual-only airborne status indicator. It never attacks or changes combat input.
	public static boolean airHelperEnabled = false;
	private static boolean airStatusActive = false;

	public static boolean bindTrapEnabled = true;
	public static boolean bindDesorEnabled = true;
	public static boolean bindPlastEnabled = true;
	public static boolean bindExtraFtEnabled = true;
	public static boolean pearlReturnSlot = true;

	private static final class HudPart {
		int x, y; float scale = 1.0F;
		HudPart(int x, int y) { this.x = x; this.y = y; }
	}
	private static final Map<String, HudPart> HUD_PARTS = new LinkedHashMap<>();
	static {
		HUD_PARTS.put("Watermark", new HudPart(10, 10));
		HUD_PARTS.put("Swap", new HudPart(10, 35));
		HUD_PARTS.put("Combo", new HudPart(10, 60));
		HUD_PARTS.put("Effects", new HudPart(10, 86));
		HUD_PARTS.put("Target", new HudPart(-1, -1));
		HUD_PARTS.put("Keybinds", new HudPart(-1, 10));
	}
	private static HudPart hudPart(String id) { return HUD_PARTS.get(id); }
	private static void beginHudScale(GuiGraphics g, HudPart p) { g.pose().pushMatrix(); g.pose().translate(p.x, p.y); g.pose().scale(p.scale, p.scale); g.pose().translate(-p.x, -p.y); }
	private static void endHudScale(GuiGraphics g) { g.pose().popMatrix(); }

	private static final Map<BindSlot, KeyMapping> keyMappings = new HashMap<>();
	private static final Map<BindSlot, Boolean> prevPressed = new HashMap<>();

	private static LivingEntity lastTarget;
	private static long lastTargetTimeMs = 0L;
	private static float targetAlpha = 0.0F;
	private static float displayedHpRatio = 1.0F;
	private static float damageFlash = 0.0F;
	private static float playerHoverAlpha = 0.0F;

	private static int comboCount = 0;
	private static long lastComboHitMs = 0L;
	private static int lastKnownHurtTime = 0;
	private static float comboAlpha = 0.0F;

	private static String lastSwapNote = "ОЖИДАНИЕ";
	private static final Map<String, Float> effectAppearProgress = new HashMap<>();
	private static final Map<String, Float> keybindAppearProgress = new LinkedHashMap<>();
	private static double smoothFlowClock = 0.0;
	private static long lastFrameNs = System.nanoTime();
	private static String lastSavedConfig = "";
	private static int configCheckTicks = 0;
	private static final Path CONFIG_FILE = FabricLoader.getInstance().getConfigDir().resolve("silent-client.properties");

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

		loadConfig();
		lastSavedConfig = ""; // force creation of the config file on first launch
		saveConfigIfChanged();
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (++configCheckTicks >= 10) { configCheckTicks = 0; saveConfigIfChanged(); }
			if (isTriggered(client, BindSlot.MENU) && client.screen == null) {
				client.setScreen(new SilentMenuScreen(null));
			}
			if (isTriggered(client, BindSlot.HUD_EDITOR) && (client.screen == null || client.screen instanceof ChatScreen)) {
				client.setScreen(new HudEditorScreen(client.screen));
			}
			if (isTriggered(client, BindSlot.HUD_TOGGLE)) {
				hudVisible = !hudVisible;
				notifyActionBar(client, "SILENT • Интерфейс: " + (hudVisible ? "ВКЛ" : "ВЫКЛ"));
			}
			if (isTriggered(client, BindSlot.SOUND)) {
				soundOnToggle = !soundOnToggle;
				if (soundOnToggle) playToggleSound(client, true);
				notifyActionBar(client, "Toggle Sound: " + (soundOnToggle ? "ВКЛ" : "ВЫКЛ"));
			}
			if (isTriggered(client, BindSlot.SWAP)) {
				performAutoSwap(client);
			}
			if (isTriggered(client, BindSlot.AIR_HELPER)) {
				airHelperEnabled = !airHelperEnabled;
				resetAirHelperState();
				notifyActionBar(client, "Air Indicator: " + (airHelperEnabled ? "ВКЛ" : "ВЫКЛ"));
				if (soundOnToggle) playToggleSound(client, airHelperEnabled);
			}
			if (isTriggered(client, BindSlot.KEYBINDS)) {
				showKeybinds = !showKeybinds;
				notifyActionBar(client, "Keybinds: " + (showKeybinds ? "ВКЛ" : "ВЫКЛ"));
				if (soundOnToggle) playToggleSound(client, showKeybinds);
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

			airStatusActive = airHelperEnabled && (!client.player.onGround() || client.player.isFallFlying());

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

		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("silent", "client_hud"), this::renderHud);
	}

	private static void resetAirHelperState() {
		airStatusActive = false;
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
			lastSwapNote = "НЕТ ПРЕДМЕТА";
			notifyActionBar(client, "Автозамена: предмет не найден");
			return;
		}

		int containerId = client.player.inventoryMenu.containerId;
		int syncSlot = targetSlot < 9 ? targetSlot + 36 : targetSlot;
		client.gameMode.handleInventoryMouseClick(containerId, syncSlot, 40, ClickType.SWAP, client.player);

		ItemStack nowOff = client.player.getOffhandItem();
		lastSwapNote = nowOff.isEmpty() ? "ПУСТО" : trimToWidth(client.font, nowOff.getHoverName().getString(), 18);
		if (soundOnToggle) {
			playToggleSound(client, true);
		}
		notifyActionBar(client, "Автозамена: " + nowOff.getHoverName().getString());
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
			notifyActionBar(client, "Предмет ФТ не найден на панели быстрого доступа");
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
			case 0 -> "Медленно";
			case 2 -> "Быстро";
			default -> "Обычно";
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
			if (!colorFlowEnabled) return withAlpha(customColorA, alpha / 255.0F);
			float t = (float) (0.5 + 0.5 * Math.sin(smoothFlowClock * 1.25F + phase));
			return withAlpha(lerpColor(customColorA, customColorB, t), alpha / 255.0F);
		}
		if (!colorFlowEnabled) return withAlpha(activeTheme.baseBright, alpha / 255.0F);
		float t = (float) (0.5 + 0.5 * Math.sin(smoothFlowClock * 1.25F + phase));
		if (activeTheme == ThemeMode.GHOST_MONO) {
			return withAlpha(lerpColor(0xFF8B929B, 0xFFF7F8FA, t), alpha / 255.0F);
		}
		float hue = activeTheme.hueA + (activeTheme.hueB - activeTheme.hueA) * t;
		return hsvToArgb(hue, 0.72F, 1.0F, alpha);
	}

	private static int flowDark(float phase, float alpha01) {
		int alpha = Math.max(0, Math.min(255, Math.round(255 * alpha01)));
		if (customColorsEnabled) {
			if (!colorFlowEnabled) return withAlpha(customColorB, alpha / 255.0F);
			float t = (float) (0.5 + 0.5 * Math.sin(smoothFlowClock * 1.25F + phase + 1.1F));
			return withAlpha(lerpColor(customColorB, customColorA, t), alpha / 255.0F);
		}
		if (!colorFlowEnabled) return withAlpha(activeTheme.baseDark, alpha / 255.0F);
		float t = (float) (0.5 + 0.5 * Math.sin(smoothFlowClock * 1.25F + phase + 1.1F));
		if (activeTheme == ThemeMode.GHOST_MONO) {
			return withAlpha(lerpColor(0xFF343A42, 0xFFB9C0C9, t), alpha / 255.0F);
		}
		float hue = activeTheme.hueA + (activeTheme.hueB - activeTheme.hueA) * t;
		return hsvToArgb(hue, 0.85F, 0.62F, alpha);
	}

	private static int palettePanelFill(float alpha01) {
		int base;
		if (customColorsEnabled) {
			int tint = flowDark(0.22F, 1.0F);
			base = lerpColor(0xFF080A0D, tint, 0.20F);
		} else {
			base = activeTheme == ThemeMode.GHOST_MONO ? 0xFF090B0E : activeTheme.glassBg;
		}
		return withAlpha(base, alpha01);
	}

	private static int palettePanelInner(float alpha01) {
		int base;
		if (customColorsEnabled) {
			int tint = flowAccent(0.85F, 1.0F);
			base = lerpColor(0xFF11151A, tint, 0.12F);
		} else {
			base = activeTheme == ThemeMode.GHOST_MONO ? 0xFF15191F : activeTheme.glassInner;
		}
		return withAlpha(base, alpha01);
	}

	private static int uiTextureTint(float phase) {
		if (!customColorsEnabled && activeTheme == ThemeMode.GHOST_MONO) return 0xFFFFFFFF;
		return lerpColor(0xFFFFFFFF, flowAccent(phase, 1.0F), customColorsEnabled ? 0.52F : 0.16F);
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

	private static String configSnapshot() {
		StringBuilder b = new StringBuilder();
		b.append(activeTheme.name()).append('|').append(activeSwapMode.name()).append('|').append(colorFlowEnabled).append('|').append(flowSpeedLevel).append('|').append(customColorsEnabled).append('|').append(customColorA).append('|').append(customColorB);
		b.append('|').append(hudVisible).append('|').append(showWatermark).append('|').append(showPotions).append('|').append(showTargetHud).append('|').append(showCombo).append('|').append(showSwapStatus).append('|').append(showKeybinds).append('|').append(soundOnToggle).append('|').append(airHelperEnabled);
		b.append('|').append(bindTrapEnabled).append('|').append(bindDesorEnabled).append('|').append(bindPlastEnabled).append('|').append(bindExtraFtEnabled).append('|').append(pearlReturnSlot);
		for (BindSlot slot : BindSlot.values()) b.append('|').append(slot.name()).append('=').append(slot.keyCode);
		for (Map.Entry<String, HudPart> e : HUD_PARTS.entrySet()) { HudPart h = e.getValue(); b.append('|').append(e.getKey()).append('=').append(h.x).append(',').append(h.y).append(',').append(h.scale); }
		return b.toString();
	}
	private static void loadConfig() {
		if (!Files.exists(CONFIG_FILE)) { lastSavedConfig = configSnapshot(); return; }
		Properties p = new Properties();
		try (InputStream in = Files.newInputStream(CONFIG_FILE)) {
			p.load(in);
			activeTheme = ThemeMode.valueOf(p.getProperty("theme", activeTheme.name()));
			activeSwapMode = SwapMode.valueOf(p.getProperty("swapMode", activeSwapMode.name()));
			colorFlowEnabled = Boolean.parseBoolean(p.getProperty("colorFlow", "true"));
			flowSpeedLevel = Integer.parseInt(p.getProperty("flowSpeed", "1"));
			customColorsEnabled = Boolean.parseBoolean(p.getProperty("customColors", "false"));
			customColorA = Integer.parseInt(p.getProperty("colorA", Integer.toString(customColorA)));
			customColorB = Integer.parseInt(p.getProperty("colorB", Integer.toString(customColorB)));
			hudVisible = Boolean.parseBoolean(p.getProperty("hudVisible", "true"));
			showWatermark = Boolean.parseBoolean(p.getProperty("showWatermark", "true")); showPotions = Boolean.parseBoolean(p.getProperty("showPotions", "true")); showTargetHud = Boolean.parseBoolean(p.getProperty("showTargetHud", "true")); showCombo = Boolean.parseBoolean(p.getProperty("showCombo", "true")); showSwapStatus = Boolean.parseBoolean(p.getProperty("showSwapStatus", "true")); showKeybinds = Boolean.parseBoolean(p.getProperty("showKeybinds", "false")); soundOnToggle = Boolean.parseBoolean(p.getProperty("soundOnToggle", "true")); airHelperEnabled = Boolean.parseBoolean(p.getProperty("airHelperEnabled", "false"));
			bindTrapEnabled = Boolean.parseBoolean(p.getProperty("bindTrapEnabled", "true")); bindDesorEnabled = Boolean.parseBoolean(p.getProperty("bindDesorEnabled", "true")); bindPlastEnabled = Boolean.parseBoolean(p.getProperty("bindPlastEnabled", "true")); bindExtraFtEnabled = Boolean.parseBoolean(p.getProperty("bindExtraFtEnabled", "true")); pearlReturnSlot = Boolean.parseBoolean(p.getProperty("pearlReturnSlot", "true"));
			for (BindSlot slot : BindSlot.values()) { int key = Integer.parseInt(p.getProperty("bind." + slot.name(), Integer.toString(slot.keyCode))); slot.keyCode = key; KeyMapping km = keyMappings.get(slot); if (km != null) km.setKey(InputConstants.Type.KEYSYM.getOrCreate(key)); }
			for (Map.Entry<String, HudPart> e : HUD_PARTS.entrySet()) { HudPart h=e.getValue(); String[] v=p.getProperty("hud."+e.getKey(), h.x+","+h.y+","+h.scale).split(","); if(v.length==3){h.x=Integer.parseInt(v[0]);h.y=Integer.parseInt(v[1]);h.scale=Float.parseFloat(v[2]);} }
		} catch (Exception ex) { System.err.println("[SILENT] Config load failed: " + ex.getMessage()); }
		lastSavedConfig = configSnapshot();
	}
	private static void saveConfigIfChanged() {
		String snapshot = configSnapshot(); if (snapshot.equals(lastSavedConfig)) return;
		Properties p = new Properties();
		p.setProperty("theme", activeTheme.name()); p.setProperty("swapMode", activeSwapMode.name()); p.setProperty("colorFlow", Boolean.toString(colorFlowEnabled)); p.setProperty("flowSpeed", Integer.toString(flowSpeedLevel)); p.setProperty("customColors", Boolean.toString(customColorsEnabled)); p.setProperty("colorA", Integer.toString(customColorA)); p.setProperty("colorB", Integer.toString(customColorB));
		p.setProperty("hudVisible", Boolean.toString(hudVisible)); p.setProperty("showWatermark", Boolean.toString(showWatermark)); p.setProperty("showPotions", Boolean.toString(showPotions)); p.setProperty("showTargetHud", Boolean.toString(showTargetHud)); p.setProperty("showCombo", Boolean.toString(showCombo)); p.setProperty("showSwapStatus", Boolean.toString(showSwapStatus)); p.setProperty("showKeybinds", Boolean.toString(showKeybinds)); p.setProperty("soundOnToggle", Boolean.toString(soundOnToggle)); p.setProperty("airHelperEnabled", Boolean.toString(airHelperEnabled));
		p.setProperty("bindTrapEnabled", Boolean.toString(bindTrapEnabled)); p.setProperty("bindDesorEnabled", Boolean.toString(bindDesorEnabled)); p.setProperty("bindPlastEnabled", Boolean.toString(bindPlastEnabled)); p.setProperty("bindExtraFtEnabled", Boolean.toString(bindExtraFtEnabled)); p.setProperty("pearlReturnSlot", Boolean.toString(pearlReturnSlot));
		for (BindSlot slot : BindSlot.values()) p.setProperty("bind."+slot.name(), Integer.toString(slot.keyCode));
		for (Map.Entry<String,HudPart> e : HUD_PARTS.entrySet()) { HudPart h=e.getValue(); p.setProperty("hud."+e.getKey(), h.x+","+h.y+","+h.scale); }
		try { Files.createDirectories(CONFIG_FILE.getParent()); try(OutputStream out=Files.newOutputStream(CONFIG_FILE)){p.store(out,"SILENT client settings");} lastSavedConfig=snapshot; } catch(IOException ex) { System.err.println("[SILENT] Config save failed: "+ex.getMessage()); }
	}

	private void renderHud(GuiGraphics graphics, DeltaTracker deltaTracker) {
		float dt = frameDeltaSec();
		tickFlowClock(dt);
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || client.options.hideGui) return;

		// The HUD toggle hides ordinary widgets, but Keybinds remains visible so it can show
		// the current hidden/shown state and fade out smoothly when disabled.
		if (hudVisible) {
			if (showWatermark) { HudPart p = hudPart("Watermark"); beginHudScale(graphics, p); renderWatermark(client, graphics); endHudScale(graphics); }
			if (showSwapStatus) { HudPart p = hudPart("Swap"); beginHudScale(graphics, p); renderSwapPill(client, graphics); endHudScale(graphics); }
			if (showCombo) { HudPart p = hudPart("Combo"); beginHudScale(graphics, p); renderComboPill(client, graphics, dt); endHudScale(graphics); }
			if (showPotions) { HudPart p = hudPart("Effects"); beginHudScale(graphics, p); renderPotionCards(client, graphics, dt); endHudScale(graphics); }
			if (showTargetHud) { HudPart p = hudPart("Target"); if (p.x < 0) p.x = (client.getWindow().getGuiScaledWidth() - 286) / 2; if (p.y < 0) p.y = client.getWindow().getGuiScaledHeight() - 126; beginHudScale(graphics, p); renderTargetHud(client, graphics, dt); endHudScale(graphics); }
			renderPlayerHoverIndicator(client, graphics, dt);
		}
		if (showKeybinds || !keybindAppearProgress.isEmpty()) {
			HudPart p = hudPart("Keybinds");
			if (p.x < 0) p.x = Math.max(8, client.getWindow().getGuiScaledWidth() - 192);
			beginHudScale(graphics, p);
			renderKeybindCards(client, graphics, dt);
			endHudScale(graphics);
		}
	}

	private void renderPlayerHoverIndicator(Minecraft client, GuiGraphics graphics, float dt) {
		boolean hoveringPlayer = client.hitResult instanceof EntityHitResult hit
				&& hit.getEntity() instanceof Player target
				&& target != client.player && target.isAlive();
		playerHoverAlpha = damp(playerHoverAlpha, hoveringPlayer ? 1.0F : 0.0F, 15.0F, dt);
		if (playerHoverAlpha < 0.025F) return;

		float alpha = easeOutCubic(playerHoverAlpha);
		float pulse = 0.5F + 0.5F * (float) Math.sin(smoothFlowClock * 4.2F);
		int cx = client.getWindow().getGuiScaledWidth() / 2;
		int cy = client.getWindow().getGuiScaledHeight() / 2;
		int size = 19 + Math.round(pulse * 3.0F);
		int outer = flowDark(0.4F, 0.18F * alpha);
		int edge = flowAccent(0.8F + pulse * 0.45F, 0.92F * alpha);
		int thin = flowAccent(1.35F, 0.55F * alpha);
		drawRectBorder(graphics, cx - size - 3, cy - size - 3, (size + 3) * 2, (size + 3) * 2, outer);
		int corner = 7;
		int left = cx - size, right = cx + size, top = cy - size, bottom = cy + size;
		// Four corner brackets form a clean 2D target ghost without a world-render hook.
		graphics.fill(left, top, left + corner, top + 2, edge);
		graphics.fill(left, top, left + 2, top + corner, edge);
		graphics.fill(right - corner, top, right, top + 2, edge);
		graphics.fill(right - 2, top, right, top + corner, edge);
		graphics.fill(left, bottom - 2, left + corner, bottom, edge);
		graphics.fill(left, bottom - corner, left + 2, bottom, edge);
		graphics.fill(right - corner, bottom - 2, right, bottom, edge);
		graphics.fill(right - 2, bottom - corner, right, bottom, edge);
		graphics.fill(cx - 1, cy - 1, cx + 2, cy + 2, thin);
		String label = "PLAYER";
		int labelWidth = client.font.width(label) + 10;
		int labelX = cx - labelWidth / 2;
		int labelY = bottom + 7;
		drawRoundPanel(graphics, labelX, labelY, labelWidth, 14, 5, palettePanelFill(0.84F * alpha), flowAccent(0.7F, 0.55F * alpha));
		graphics.drawCenteredString(client.font, label, cx, labelY + 3, withAlpha(TEXT_PRIMARY, alpha));
	}

	private record ActiveFunction(String id, String title, String description, BindSlot bind) {}

	private void renderKeybindCards(Minecraft client, GuiGraphics graphics, float dt) {
		List<ActiveFunction> active = new ArrayList<>();
		if (showKeybinds) {
			active.add(new ActiveFunction("hud", "HUD Toggle", hudVisible ? "Интерфейс клиента отображается" : "Интерфейс клиента скрыт", BindSlot.HUD_TOGGLE));
			if (showWatermark) active.add(new ActiveFunction("watermark", "Watermark", "Подпись клиента включена", null));
			if (showPotions) active.add(new ActiveFunction("potions", "Potions", "Карточки эффектов включены", null));
			if (showTargetHud) active.add(new ActiveFunction("target", "Target HUD", "Панель цели включена", null));
			if (showCombo) active.add(new ActiveFunction("combo", "Combo", "Счётчик серии включён", null));
			if (showSwapStatus) active.add(new ActiveFunction("swap", "Swap Status", "Статус замены включён", BindSlot.SWAP));
			if (soundOnToggle) active.add(new ActiveFunction("sound", "Toggle Sound", "Звуковые сигналы включены", BindSlot.SOUND));
			if (airHelperEnabled) active.add(new ActiveFunction("air", "Air Indicator", airStatusActive ? "Игрок находится в воздухе" : "Ожидание состояния в воздухе", BindSlot.AIR_HELPER));
			if (pearlReturnSlot) active.add(new ActiveFunction("pearl", "Pearl Return", "Возврат предыдущего слота включён", BindSlot.PEARL));
			if (bindTrapEnabled) active.add(new ActiveFunction("trap", "Trap Bind", "Быстрый предмет разрешён", BindSlot.TRAP));
			if (bindDesorEnabled) active.add(new ActiveFunction("desor", "Disorient Bind", "Быстрый предмет разрешён", BindSlot.DESOR));
			if (bindPlastEnabled) active.add(new ActiveFunction("plast", "Plast Bind", "Быстрый предмет разрешён", BindSlot.PLAST));
			if (bindExtraFtEnabled) active.add(new ActiveFunction("extra", "Extra FT Item", "Дополнительный предмет разрешён", BindSlot.EXTRA));
			active.add(new ActiveFunction("keybinds", "Keybinds", "Карточки активных функций включены", BindSlot.KEYBINDS));
		}

		List<String> activeIds = active.stream().map(ActiveFunction::id).toList();
		for (ActiveFunction function : active) {
			float current = keybindAppearProgress.getOrDefault(function.id(), 0.0F);
			keybindAppearProgress.put(function.id(), damp(current, 1.0F, 12.0F, dt));
		}
		for (String id : new ArrayList<>(keybindAppearProgress.keySet())) {
			if (!activeIds.contains(id)) {
				float next = damp(keybindAppearProgress.getOrDefault(id, 0.0F), 0.0F, 12.0F, dt);
				if (next < 0.025F) keybindAppearProgress.remove(id); else keybindAppearProgress.put(id, next);
			}
		}

		Map<String, ActiveFunction> byId = new HashMap<>();
		for (ActiveFunction function : active) byId.put(function.id(), function);
		HudPart part = hudPart("Keybinds");
		int visibleIndex = 0;
		for (Map.Entry<String, Float> entry : keybindAppearProgress.entrySet()) {
			float alpha = easeOutCubic(entry.getValue());
			if (alpha < 0.025F) continue;
			ActiveFunction function = byId.get(entry.getKey());
			String title = function == null ? keybindTitle(entry.getKey()) : function.title();
			String description = function == null ? "Функция выключена" : function.description();
			BindSlot bind = function == null ? null : function.bind();
			int y = Math.round(part.y + visibleIndex * 34.0F + (1.0F - alpha) * 7.0F);
			drawGlowPill(graphics, part.x, y, 184, 30, 7, visibleIndex * 0.32F, alpha);
			drawRoundFill(graphics, part.x + 7, y + 7, 16, 16, 5, palettePanelInner(alpha));
			graphics.fill(part.x + 12, y + 11, part.x + 18, y + 12, flowAccent(0.4F, alpha));
			graphics.fill(part.x + 12, y + 14, part.x + 18, y + 15, flowAccent(1.0F, alpha));
			int textWidth = bind == null ? 145 : 108;
			graphics.drawString(client.font, trimToWidth(client.font, title, textWidth), part.x + 29, y + 5, withAlpha(TEXT_PRIMARY, alpha), false);
			graphics.drawString(client.font, trimToWidth(client.font, description, bind == null ? 145 : 103), part.x + 29, y + 17, withAlpha(TEXT_MUTED, alpha), false);
			if (bind != null) {
				String key = localizedKeyName(bind.keyCode);
				int badgeW = Math.max(24, Math.min(39, client.font.width(key) + 10));
				int badgeX = part.x + 184 - badgeW - 6;
				drawRoundPanel(graphics, badgeX, y + 6, badgeW, 18, 5,
						palettePanelInner(0.96F * alpha), flowAccent(0.75F, 0.62F * alpha));
				graphics.drawCenteredString(client.font, trimToWidth(client.font, key, badgeW - 6), badgeX + badgeW / 2,
						y + 11, withAlpha(TEXT_PRIMARY, alpha));
			}
			visibleIndex++;
			if (visibleIndex >= 14) break;
		}
	}

	private static String keybindTitle(String id) {
		return switch (id) {
			case "hud" -> "HUD Toggle";
			case "watermark" -> "Watermark";
			case "potions" -> "Potions";
			case "target" -> "Target HUD";
			case "combo" -> "Combo";
			case "swap" -> "Swap Status";
			case "sound" -> "Toggle Sound";
			case "air" -> "Air Indicator";
			case "pearl" -> "Pearl Return";
			case "trap" -> "Trap Bind";
			case "desor" -> "Disorient Bind";
			case "plast" -> "Plast Bind";
			case "extra" -> "Extra FT Item";
			case "keybinds" -> "Keybinds";
			default -> id;
		};
	}

	private static void drawUiIcon(GuiGraphics graphics, Identifier texture, int x, int y, int size) {
		if (hasUiTexture(texture)) {
			graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0.0F, 0.0F,
					size, size, 128, 128, 128, 128, uiTextureTint(0.4F));
		}
	}

	private static boolean hasUiTexture(Identifier texture) {
		return Minecraft.getInstance().getResourceManager().getResource(texture).isPresent();
	}

	// Draws a resource-pack skin with stretched middle sections and fixed-size corners.
	// If the pack is disabled, the original code-drawn panel remains as a safe fallback.
	private static void drawUiPanel(GuiGraphics g, Identifier texture, int x, int y, int w, int h,
			int fallbackFill, int fallbackBorder) {
		if (w <= 0 || h <= 0) return;
		if (!hasUiTexture(texture)) {
			drawRoundPanel(g, x, y, w, h, 8, fallbackFill, fallbackBorder);
			return;
		}
		final int size = 256;
		final int sourceBorder = 38;
		int b = Math.min(11, Math.min(w, h) / 2);
		int[] dx = {x, x + b, x + w - b, x + w};
		int[] dy = {y, y + b, y + h - b, y + h};
		int[] uv = {0, sourceBorder, size - sourceBorder, size};
		int tint = uiTextureTint(0.6F);
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 3; col++) {
				int dw = dx[col + 1] - dx[col];
				int dh = dy[row + 1] - dy[row];
				if (dw <= 0 || dh <= 0) continue;
				g.blit(RenderPipelines.GUI_TEXTURED, texture, dx[col], dy[row],
						(float) uv[col] / size, (float) uv[row] / size,
						dw, dh, uv[col + 1] - uv[col], uv[row + 1] - uv[row], size, size, tint);
			}
		}
		// A live palette wash makes resource-pack panels follow custom colors too.
		if (customColorsEnabled) {
			g.fill(x + 2, y + 2, x + w - 2, y + h - 2, flowDark(0.55F, 0.14F));
		}
	}

	private static void drawUiStretch(GuiGraphics g, Identifier texture, int x, int y, int w, int h,
			int fallbackFill, int fallbackBorder, int radius) {
		if (w <= 0 || h <= 0) return;
		if (!hasUiTexture(texture)) {
			drawRoundPanel(g, x, y, w, h, radius, fallbackFill, fallbackBorder);
			return;
		}
		g.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0.0F, 0.0F,
				w, h, 256, 256, 256, 256, uiTextureTint(0.3F));
	}

	private void renderWatermark(Minecraft client, GuiGraphics graphics) {
		String timeStr = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT));
		String uuid = client.player.getUUID().toString().replace("-", "");
		String uid = uuid.substring(0, Math.min(6, uuid.length())).toUpperCase(Locale.ROOT);
		String playerName = trimToWidth(client.font, client.player.getName().getString(), 92);
		int width = 34 + client.font.width("SILENT") + client.font.width(playerName) + client.font.width(uid) + client.font.width(timeStr) + 66;
		int x = hudPart("Watermark").x;
		int y = hudPart("Watermark").y;
		drawGlowPill(graphics, x, y, width, 24, 8, 0.0F, 1.0F);
		drawRoundFill(graphics, x + 4, y + 4, 16, 16, 5, palettePanelInner(1.0F));
		drawUiIcon(graphics, UI_ICON_BRAND, x + 5, y + 5, 14);
		int tx = x + 25;
		graphics.drawString(client.font, "SILENT", tx, y + 8, TEXT_PRIMARY, false);
		tx += client.font.width("SILENT") + 9;
		graphics.fill(tx - 5, y + 6, tx - 4, y + 18, flowAccent(0.3F, 0.45F));
		graphics.drawString(client.font, playerName, tx, y + 8, TEXT_PRIMARY, false);
		tx += client.font.width(playerName) + 9;
		graphics.drawString(client.font, "UID " + uid, tx, y + 8, TEXT_MUTED, false);
		tx += client.font.width("UID " + uid) + 9;
		graphics.drawString(client.font, timeStr, tx, y + 8, TEXT_PRIMARY, false);
	}

	private void renderSwapPill(Minecraft client, GuiGraphics graphics) {
		String text = "ЗАМЕНА  /  " + activeSwapMode.label + "  |  " + displaySwapNote(lastSwapNote);
		int paddingX = 9;
		int w = client.font.width(text) + paddingX * 2;
		HudPart p = hudPart("Swap"); drawGlowPill(graphics, p.x, p.y, w, 22, 7, 0.45F, 1.0F);
		drawHudTextCenteredY(graphics, client.font, text, p.x + paddingX, p.y, 22, TEXT_PRIMARY);
	}

	private void renderComboPill(Minecraft client, GuiGraphics graphics, float dt) {
		comboAlpha = damp(comboAlpha, comboCount > 0 ? 1.0F : 0.0F, 12.0F, dt);
		if (comboAlpha < 0.02F) {
			return;
		}
		float eased = easeOutCubic(comboAlpha);
		String text = "СЕРИЯ  /  " + Math.max(1, comboCount) + "×";
		int paddingX = 9;
		int w = client.font.width(text) + paddingX * 2;
		HudPart p = hudPart("Combo"); int y = Math.round(p.y - (1.0F - eased) * 6.0F);
		drawGlowPill(graphics, p.x, y, w, 22, 7, 0.8F, eased);
		drawHudTextCenteredY(graphics, client.font, text, p.x + paddingX, y, 22, withAlpha(TEXT_PRIMARY, eased));
	}

	private void renderPotionCards(Minecraft client, GuiGraphics graphics, float dt) {
		List<MobEffectInstance> effects = new ArrayList<>(client.player.getActiveEffects());
		List<String> activeKeys = new ArrayList<>();
		HudPart part = hudPart("Effects");
		float baseY = part.y;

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
			drawGlowPill(graphics, part.x, y, 142, 36, 7, phase, eased);

			String title = formatEffectName(rawName, effect.getAmplifier());
			String duration = formatDuration(effect.getDuration());
			drawRoundFill(graphics, part.x + 7, y + 7, 22, 22, 7, palettePanelInner(eased));
			boolean iconDrawn = false;
			try {
				Identifier sprite = Gui.getMobEffectSprite(holder);
				Identifier spriteFile = Identifier.fromNamespaceAndPath(sprite.getNamespace(), "textures/" + sprite.getPath() + ".png");
				if (client.getResourceManager().getResource(spriteFile).isPresent()) {
					graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, part.x + 10, y + 10, 16, 16);
					iconDrawn = true;
				}
			} catch (RuntimeException ignored) {
				// A missing sprite falls back to a readable abbreviation below.
			}
			if (!iconDrawn) {
				String badge = getInitials(title);
				graphics.drawCenteredString(client.font, badge, part.x + 18, y + 15, withAlpha(TEXT_PRIMARY, eased));
			}
			graphics.drawString(client.font, trimToWidth(client.font, title, 96), part.x + 38, y + 7, withAlpha(TEXT_PRIMARY, eased), false);
			graphics.drawString(client.font, duration, part.x + 38, y + 20, withAlpha(TEXT_MUTED, eased), false);
		}
		effectAppearProgress.keySet().removeIf(k -> !activeKeys.contains(k));
	}

	private void renderTargetHud(Minecraft client, GuiGraphics graphics, float dt) {
		LivingEntity target = lastTarget;
		boolean hasTarget = target != null && target.isAlive() && !target.isRemoved();
		targetAlpha = damp(targetAlpha, hasTarget ? 1.0F : 0.0F, 11.0F, dt);
		damageFlash = damp(damageFlash, 0.0F, 9.5F, dt);

		if (targetAlpha < 0.02F || target == null) return;
		float eased = easeOutCubic(targetAlpha);
		int screenH = client.getWindow().getGuiScaledHeight();
		int w = 286;
		int h = 86;
		HudPart part = hudPart("Target");
		int x = part.x < 0 ? (client.getWindow().getGuiScaledWidth() - w) / 2 : part.x;
		int y = part.y < 0 ? Math.round(screenH - 126 + (1.0F - eased) * 10.0F) : Math.round(part.y + (1.0F - eased) * 10.0F);

		drawCleanHudPanel(graphics, x, y, w, h, 10, 1.4F, eased);
		graphics.fill(x + 12, y + 10, x + 15, y + h - 10, flowAccent(1.1F, eased));

		float hitMix = Math.max(damageFlash, target.hurtTime > 0 ? 0.75F : 0.0F);
		int orbColor = hitMix > 0.05F ? lerpColor(palettePanelInner(1.0F), flowAccent(2.1F, 1.0F), hitMix) : palettePanelInner(1.0F);
		drawCircle(graphics, x + 39, y + 40, 22, withAlpha(flowAccent(1.4F, 0.95F * eased), eased));
		drawCircle(graphics, x + 39, y + 40, 19, withAlpha(orbColor, eased));
		graphics.drawCenteredString(client.font, getInitials(target.getName().getString()), x + 39, y + 35,
				withAlpha(TEXT_PRIMARY, eased));

		int tx = x + 69;
		String targetName = trimToWidth(client.font, target.getName().getString(), w - 88);
		graphics.drawString(client.font, targetName, tx, y + 12, withAlpha(TEXT_PRIMARY, eased), false);

		float hp = Math.max(0.0F, target.getHealth());
		float maxHp = Math.max(1.0F, target.getMaxHealth());
		float absorption = Math.max(0.0F, target.getAbsorptionAmount());
		String hpText = String.format(Locale.ROOT, "%.1f / %.1f ОЗ", hp, maxHp);
		if (absorption > 0.05F) hpText += String.format(Locale.ROOT, "   +%.1f", absorption);
		graphics.drawString(client.font, hpText, tx, y + 29, withAlpha(TEXT_MUTED, eased), false);

		int barX = tx;
		int barY = y + 52;
		int barW = w - 88;
		int barH = 10;
		float hpRatio = Math.min(1.0F, hp / maxHp);
		displayedHpRatio = damp(displayedHpRatio, hpRatio, 10.0F, dt);
		drawUiPanel(graphics, UI_HEALTH_TRACK, barX, barY, barW, barH, withAlpha(palettePanelFill(1.0F), eased), 0x00000000);
		int fillW = Math.round((barW - 2) * displayedHpRatio);
		if (fillW > 0) {
			int leftColor = flowDark(1.0F, 1.0F);
			int rightColor = flowAccent(2.4F, 1.0F);
			drawGradientBar(graphics, barX + 1, barY + 1, fillW, barH - 2, withAlpha(leftColor, eased), withAlpha(rightColor, eased));
		}
		if (absorption > 0.05F) {
			graphics.drawString(client.font, "ПОГЛОЩЕНИЕ", barX, y + 69, withAlpha(flowAccent(2.7F, 1.0F), eased), false);
		}
	}

	/** Clean HUD surface: no resource-pack 9-slice, sprite seams or decorative overdraw. */
	private static void drawCleanHudPanel(GuiGraphics graphics, int x, int y, int w, int h,
			int radius, float phase, float alpha01) {
		if (w <= 0 || h <= 0 || alpha01 <= 0.005F) return;
		graphics.enableScissor(x, y, x + w, y + h);
		try {
			int border = flowAccent(phase, 0.48F * alpha01);
			drawRoundPanel(graphics, x, y, w, h, radius, palettePanelFill(alpha01), border);
		} finally {
			graphics.disableScissor();
		}
	}

	private static void drawGlowPill(GuiGraphics graphics, int x, int y, int w, int h, int radius, float phase, float alpha01) {
		drawCleanHudPanel(graphics, x, y, w, h, radius, phase, alpha01);
	}

	private static void drawHudTextCenteredY(GuiGraphics graphics, net.minecraft.client.gui.Font font,
			String text, int x, int y, int height, int color) {
		int textY = y + Math.max(0, (height - font.lineHeight) / 2);
		graphics.drawString(font, text, x, textY, color, false);
	}

	private static void drawGradientBorder(GuiGraphics graphics, int x, int y, int w, int h, float phase, float alpha01) {
		// Lightweight border: constant draw calls instead of dozens of tiny rectangles per HUD element.
		int top = flowAccent(phase + 0.35F, 0.92F * alpha01);
		int bottom = flowDark(phase + 1.15F, 0.82F * alpha01);
		int side = flowAccent(phase + 1.8F, 0.78F * alpha01);
		graphics.fill(x + 5, y, x + w - 5, y + 1, top);
		graphics.fill(x + 5, y + h - 1, x + w - 5, y + h, bottom);
		graphics.fill(x, y + 5, x + 1, y + h - 5, side);
		graphics.fill(x + w - 1, y + 5, x + w, y + h - 5, side);
	}

	private static void drawSoftPanel(GuiGraphics g, int x, int y, int w, int h, int radius, int fill, int border) {
		drawRoundPanel(g, x, y, w, h, radius, fill, border);
	}

	private static void drawRoundPanel(GuiGraphics g, int x, int y, int w, int h, int radius, int fill, int border) {
		drawRoundFill(g, x, y, w, h, radius, border);
		drawRoundFill(g, x + 1, y + 1, w - 2, h - 2, Math.max(2, radius - 1), fill);
	}

	private static void drawRoundFill(GuiGraphics g, int x, int y, int w, int h, int radius, int color) {
		if (w <= 0 || h <= 0) return;
		int r = Math.max(1, Math.min(radius, Math.min(w / 2, h / 2)));
		g.fill(x + r, y, x + w - r, y + h, color);
		g.fill(x, y + r, x + w, y + h - r, color);
		for (int row = 0; row < r; row++) {
			int dy = r - row;
			int inset = Math.max(0, (int) Math.ceil(r - Math.sqrt((double) r * r - (double) dy * dy)));
			g.fill(x + inset, y + row, x + w - inset, y + row + 1, color);
			g.fill(x + inset, y + h - 1 - row, x + w - inset, y + h - row, color);
		}
	}

	private static void drawCircle(GuiGraphics g, int centerX, int centerY, int radius, int color) {
		for (int dy = -radius; dy <= radius; dy++) {
			int half = (int) Math.floor(Math.sqrt((double) radius * radius - (double) dy * dy));
			g.fill(centerX - half, centerY + dy, centerX + half + 1, centerY + dy + 1, color);
		}
	}

	private static void drawRectBorder(GuiGraphics graphics, int x, int y, int w, int h, int color) {
		graphics.fill(x, y, x + w, y + 1, color);
		graphics.fill(x, y + h - 1, x + w, y + h, color);
		graphics.fill(x, y + 1, x + 1, y + h - 1, color);
		graphics.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
	}

	private static void drawRoundedBar(GuiGraphics graphics, int x, int y, int w, int h, int color) {
		drawRoundFill(graphics, x, y, w, h, Math.max(2, h / 2), color);
	}

	// A continuous gradient: every row is painted edge-to-edge, so the HP bar never looks segmented.
	private static void drawGradientBar(GuiGraphics graphics, int x, int y, int w, int h, int left, int right) {
		if (w <= 0 || h <= 0) return;
		int steps = Math.max(1, Math.min(16, w));
		for (int i = 0; i < steps; i++) {
			int x0 = x + (w * i) / steps;
			int x1 = x + (w * (i + 1)) / steps;
			if (x1 <= x0) continue;
			float t = (i + 0.5F) / steps;
			graphics.fill(x0, y, x1, y + h, lerpColor(left, right, t));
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

	private static String localizedKeyName(int keyCode) {
		String known = switch (keyCode) {
			case GLFW.GLFW_KEY_SPACE -> "ПРОБЕЛ";
			case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> "ENTER";
			case GLFW.GLFW_KEY_TAB -> "TAB";
			case GLFW.GLFW_KEY_ESCAPE -> "ESC";
			case GLFW.GLFW_KEY_BACKSPACE -> "BACKSPACE";
			case GLFW.GLFW_KEY_LEFT_SHIFT -> "ЛЕВЫЙ SHIFT";
			case GLFW.GLFW_KEY_RIGHT_SHIFT -> "ПРАВЫЙ SHIFT";
			case GLFW.GLFW_KEY_LEFT_CONTROL -> "ЛЕВЫЙ CTRL";
			case GLFW.GLFW_KEY_RIGHT_CONTROL -> "ПРАВЫЙ CTRL";
			case GLFW.GLFW_KEY_LEFT_ALT -> "ЛЕВЫЙ ALT";
			case GLFW.GLFW_KEY_RIGHT_ALT -> "ПРАВЫЙ ALT";
			case GLFW.GLFW_KEY_CAPS_LOCK -> "CAPS LOCK";
			case GLFW.GLFW_KEY_INSERT -> "INSERT";
			case GLFW.GLFW_KEY_DELETE -> "DELETE";
			case GLFW.GLFW_KEY_HOME -> "HOME";
			case GLFW.GLFW_KEY_END -> "END";
			case GLFW.GLFW_KEY_PAGE_UP -> "PAGE UP";
			case GLFW.GLFW_KEY_PAGE_DOWN -> "PAGE DOWN";
			case GLFW.GLFW_KEY_UP -> "СТРЕЛКА ВВЕРХ";
			case GLFW.GLFW_KEY_DOWN -> "СТРЕЛКА ВНИЗ";
			case GLFW.GLFW_KEY_LEFT -> "СТРЕЛКА ВЛЕВО";
			case GLFW.GLFW_KEY_RIGHT -> "СТРЕЛКА ВПРАВО";
			default -> null;
		};
		if (known != null) return known;
		String name = GLFW.glfwGetKeyName(keyCode, 0);
		return name == null ? "КЛАВИША " + keyCode : name.toUpperCase(Locale.ROOT);
	}

	private static String displaySwapNote(String value) {
		return switch (value) {
			case "IDLE", "ОЖИДАНИЕ" -> "ОЖИДАНИЕ";
			case "NO ITEM", "НЕТ ПРЕДМЕТА" -> "НЕТ ПРЕДМЕТА";
			case "EMPTY", "ПУСТО" -> "ПУСТО";
			default -> value;
		};
	}

	private static String hudDisplayName(String id) {
		return switch (id) {
			case "Watermark" -> "Watermark";
			case "Swap" -> "Swap Status";
			case "Combo" -> "Combo";
			case "Effects" -> "Potions";
			case "Target" -> "Target HUD";
			case "Keybinds" -> "Keybinds";
			default -> id;
		};
	}

	private static String formatEffectName(String path, int amp) {
		String base = switch (path) {
			case "speed" -> "Speed";
			case "slowness" -> "Slowness";
			case "haste" -> "Haste";
			case "mining_fatigue" -> "Mining Fatigue";
			case "strength" -> "Strength";
			case "instant_health" -> "Instant Health";
			case "instant_damage" -> "Instant Damage";
			case "jump_boost" -> "Jump Boost";
			case "nausea" -> "Nausea";
			case "regeneration" -> "Regeneration";
			case "resistance" -> "Resistance";
			case "fire_resistance" -> "Fire Resistance";
			case "water_breathing" -> "Water Breathing";
			case "invisibility" -> "Invisibility";
			case "blindness" -> "Blindness";
			case "night_vision" -> "Night Vision";
			case "hunger" -> "Hunger";
			case "weakness" -> "Weakness";
			case "poison" -> "Poison";
			case "wither" -> "Wither";
			case "health_boost" -> "Health Boost";
			case "absorption" -> "Absorption";
			case "saturation" -> "Saturation";
			case "glowing" -> "Glowing";
			case "levitation" -> "Levitation";
			case "luck" -> "Luck";
			case "unluck" -> "Bad Luck";
			case "slow_falling" -> "Slow Falling";
			case "conduit_power" -> "Conduit Power";
			case "dolphins_grace" -> "Dolphin's Grace";
			case "bad_omen" -> "Bad Omen";
			case "hero_of_the_village" -> "Hero of the Village";
			case "darkness" -> "Darkness";
			case "trial_omen" -> "Trial Omen";
			case "raid_omen" -> "Raid Omen";
			case "wind_charged" -> "Wind Charged";
			case "weaving" -> "Weaving";
			case "oozing" -> "Oozing";
			case "infested" -> "Infested";
			case "breath_of_the_nautilus" -> "Breath of the Nautilus";
			default -> "Effect";
		};
		if (amp <= 0) return base;
		String level = switch (amp + 1) {
			case 2 -> "II";
			case 3 -> "III";
			case 4 -> "IV";
			case 5 -> "V";
			case 6 -> "VI";
			default -> Integer.toString(amp + 1);
		};
		return base + " " + level;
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
		String ellipsis = "...";
		int allowed = Math.max(0, maxWidth - font.width(ellipsis));
		return font.substrByWidth(Component.literal(text), allowed).getString() + ellipsis;
	}

	public static class HudEditorScreen extends Screen {
		private String selected = null;
		private int dragX, dragY;
		private final Screen parent;
		private final String[] ids = {"Watermark", "Swap", "Combo", "Effects", "Target", "Keybinds"};

		protected HudEditorScreen(Screen parent) {
			super(Component.literal("SILENT • Редактор интерфейса"));
			this.parent = parent;
		}

		@Override
		protected void init() {
			HudPart target = hudPart("Target");
			if (target.x < 0) target.x = (width - 286) / 2;
			if (target.y < 0) target.y = height - 126;
			HudPart keybinds = hudPart("Keybinds");
			if (keybinds.x < 0) keybinds.x = Math.max(8, width - 192);
		}

		private int previewWidth(String id) {
			return switch (id) {
				case "Watermark" -> 236;
				case "Swap" -> 220;
				case "Combo" -> 132;
				case "Effects" -> 164;
				case "Keybinds" -> 184;
				default -> 286;
			};
		}

		private int previewHeight(String id) {
			if (id.equals("Effects")) {
				Minecraft client = Minecraft.getInstance();
				int count = client.player == null ? 1 : Math.max(1, Math.min(6, client.player.getActiveEffects().size()));
				return count * 40;
			}
			if (id.equals("Keybinds")) {
				int count = 1; // HUD Toggle state is always represented while Keybinds is enabled.
				if (showWatermark) count++;
				if (showPotions) count++;
				if (showTargetHud) count++;
				if (showCombo) count++;
				if (showSwapStatus) count++;
				if (soundOnToggle) count++;
				if (airHelperEnabled) count++;
				if (pearlReturnSlot) count++;
				if (bindTrapEnabled) count++;
				if (bindDesorEnabled) count++;
				if (bindPlastEnabled) count++;
				if (bindExtraFtEnabled) count++;
				if (showKeybinds) count++;
				return Math.max(34, Math.min(14, count) * 34);
			}
			return id.equals("Target") ? 86 : 24;
		}

		private void drawPreview(GuiGraphics g, String id, HudPart part) {
			int x = part.x;
			int y = part.y;
			int w = previewWidth(id);
			int h = previewHeight(id);
			boolean active = id.equals(selected);
			beginHudScale(g, part);
			if (!id.equals("Effects") && !id.equals("Keybinds")) {
				drawCleanHudPanel(g, x, y, w, h, 9, 0.6F, 0.96F);
			}
			switch (id) {
				case "Watermark" -> g.drawString(font, "SILENT   /   PLAYER   /   12:48", x + 10, y + 8, TEXT_PRIMARY, false);
				case "Swap" -> g.drawString(font, "SWAP STATUS   /   ITEM", x + 10, y + 8, TEXT_PRIMARY, false);
				case "Combo" -> g.drawString(font, "COMBO   5x", x + 10, y + 8, TEXT_PRIMARY, false);
				case "Effects" -> {
					Minecraft client = Minecraft.getInstance();
					List<MobEffectInstance> effects = client.player == null ? List.of() : new ArrayList<>(client.player.getActiveEffects());
					int count = Math.max(1, Math.min(6, effects.size()));
					for (int i = 0; i < count; i++) {
						int cy = y + i * 40;
						drawCleanHudPanel(g, x, cy, 142, 36, 7, i * 0.55F, 0.96F);
						drawCircle(g, x + 20, cy + 18, 12, palettePanelInner(0.95F));
						String title = i < effects.size() ? formatEffectName(effects.get(i).getEffect().unwrapKey().map(key -> key.identifier().getPath()).orElse("effect"), effects.get(i).getAmplifier()) : "Сила II";
						String duration = i < effects.size() ? formatDuration(effects.get(i).getDuration()) : "2:34";
						if (i < effects.size()) {
							try { g.blitSprite(RenderPipelines.GUI_TEXTURED, Gui.getMobEffectSprite(effects.get(i).getEffect()), x + 10, cy + 8, 20, 20); }
							catch (RuntimeException ignored) { g.drawCenteredString(font, "P", x + 20, cy + 14, TEXT_PRIMARY); }
						} else g.drawCenteredString(font, "P", x + 20, cy + 14, TEXT_PRIMARY);
						g.drawString(font, trimToWidth(font, title, 96), x + 39, cy + 7, TEXT_PRIMARY, false);
						g.drawString(font, duration, x + 39, cy + 20, TEXT_MUTED, false);
					}
				}
				case "Target" -> {
					drawCircle(g, x + 39, y + 40, 21, flowAccent(1.2F, 0.95F));
					drawCircle(g, x + 39, y + 40, 18, palettePanelInner(1.0F));
					g.drawCenteredString(font, "ЦЕЛЬ", x + 39, y + 35, TEXT_PRIMARY);
					g.drawString(font, "Player", x + 69, y + 12, TEXT_PRIMARY, false);
					g.drawString(font, "18,0 / 20,0 ОЗ", x + 69, y + 29, TEXT_MUTED, false);
					drawUiPanel(g, UI_HEALTH_TRACK, x + 69, y + 52, w - 88, 10, palettePanelFill(1.0F), 0x00000000);
					drawGradientBar(g, x + 70, y + 53, w - 91, 8, flowDark(1.0F, 1.0F), flowAccent(2.4F, 1.0F));
				}
				case "Keybinds" -> {
					String[] preview = {"Watermark", "Potions", "Target HUD", "Toggle Sound"};
					for (int i = 0; i < preview.length; i++) {
						int cy = y + i * 34;
						drawCleanHudPanel(g, x, cy, 184, 30, 7, i * 0.45F, 0.96F);
						g.drawString(font, preview[i], x + 10, cy + 5, TEXT_PRIMARY, false);
						g.drawString(font, "Активная функция", x + 10, cy + 17, TEXT_MUTED, false);
					}
				}
			}
			if (active) {
				drawRoundPanel(g, x - 3, y - 3, w + 6, h + 6, id.equals("Target") ? 12 : 8, 0x00000000, flowAccent(1.7F, 1.0F));
				drawCircle(g, x + w - 5, y + 5, 5, flowAccent(2.0F, 1.0F));
			}
			endHudScale(g);
		}

		@Override
		public void render(GuiGraphics g, int mx, int my, float pt) {
			// Keep the opened chat visible underneath the editor; J opens this editor from chat.
			if (parent != null) parent.render(g, mx, my, pt);
			g.fill(0, 0, width, height, withAlpha(0xFF050607, 0.48F));
			drawUiPanel(g, UI_WINDOW, 12, 12, 310, 50, palettePanelFill(0.94F), flowAccent(0.4F, 0.85F));
			g.drawString(font, "SILENT  /  РЕДАКТОР ИНТЕРФЕЙСА", 27, 22, TEXT_PRIMARY, false);
			g.drawString(font, "ЗАЖМИ ЛКМ И ПЕРЕТАСКИВАЙ   /   КОЛЕСО МЕНЯЕТ РАЗМЕР", 27, 38, TEXT_MUTED, false);

			for (String id : ids) drawPreview(g, id, hudPart(id));

			String selectedText = selected == null ? "Выбери элемент интерфейса" : hudDisplayName(selected) + "  •  " + Math.round(hudPart(selected).scale * 100.0F) + "%";
			drawUiPanel(g, UI_FOOTER, 12, height - 48, 310, 34, palettePanelFill(0.92F), flowAccent(1.1F, 0.65F));
			g.drawString(font, selectedText, 25, height - 36, TEXT_PRIMARY, false);
			g.drawCenteredString(font, "ЛКМ - ПЕРЕМЕЩЕНИЕ     |     КОЛЕСО - РАЗМЕР     |     R - СБРОС     |     ESC - ВЫХОД", width / 2, height - 18, 0xFFE8EAF4);
			super.render(g, mx, my, pt);
		}

		@Override
		public boolean mouseClicked(MouseButtonEvent e, boolean dbl) {
			if (e.button() != 0) return super.mouseClicked(e, dbl);
			for (int i = ids.length - 1; i >= 0; i--) {
				String id = ids[i];
				HudPart part = hudPart(id);
				int w = Math.round(previewWidth(id) * part.scale);
				int h = Math.round(previewHeight(id) * part.scale);
				if (e.x() >= part.x - 3 && e.x() <= part.x + w + 3 && e.y() >= part.y - 3 && e.y() <= part.y + h + 3) {
					selected = id;
					dragX = (int) e.x() - part.x;
					dragY = (int) e.y() - part.y;
					return true;
				}
			}
			selected = null;
			return true;
		}

		@Override
		public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
			if (selected != null) {
				HudPart part = hudPart(selected);
				int w = Math.round(previewWidth(selected) * part.scale);
				int h = Math.round(previewHeight(selected) * part.scale);
				part.x = Math.max(0, Math.min(width - w, (int) e.x() - dragX));
				part.y = Math.max(0, Math.min(height - h, (int) e.y() - dragY));
				return true;
			}
			return super.mouseDragged(e, dx, dy);
		}

		@Override
		public boolean mouseReleased(MouseButtonEvent e) {
			saveConfigIfChanged();
			return super.mouseReleased(e);
		}

		@Override
		public boolean mouseScrolled(double x, double y, double sx, double sy) {
			if (selected != null && sy != 0) {
				HudPart part = hudPart(selected);
				part.scale = Math.max(0.55F, Math.min(2.4F, part.scale + (sy > 0 ? 0.05F : -0.05F)));
				saveConfigIfChanged();
				return true;
			}
			return super.mouseScrolled(x, y, sx, sy);
		}

		@Override
		public boolean keyPressed(KeyEvent e) {
			if (e.key() == GLFW.GLFW_KEY_ESCAPE) { onClose(); return true; }
			if (e.key() == GLFW.GLFW_KEY_R && selected != null) {
				hudPart(selected).scale = 1.0F;
				saveConfigIfChanged();
				return true;
			}
			return super.keyPressed(e);
		}

		@Override
		public void onClose() {
			saveConfigIfChanged();
			if (minecraft != null) minecraft.setScreen(parent);
		}
	}

	public static class SilentMenuScreen extends Screen {
		private enum Tab {
			HUD("HUD"), FUNTIME("UTILITIES"), BINDS("KEYBINDS"), THEMES("THEMES");
			final String label;
			Tab(String label) { this.label = label; }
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

		private int panelWidth() { return Math.max(1, Math.min(540, width - 32)); }
		private int panelHeight() { return Math.max(1, Math.min(360, height - 32)); }
		private int panelLeft() { return (width - panelWidth()) / 2; }
		private int panelTop() { return (height - panelHeight()) / 2; }
		private int sidebarWidth() { return Math.min(162, Math.max(108, Math.round(panelWidth() * 0.29F))); }
		private int contentX() { return panelLeft() + sidebarWidth() + 22; }

		@Override
		protected void init() {
			clearWidgets();
			int left = panelLeft();
			int top = panelTop();
			int sx = contentX();
			searchBox = new EditBox(font, sx, top + 17, Math.max(130, panelWidth() - sidebarWidth() - 190), 23, Component.literal("Поиск по функциям"));
			searchBox.setHint(Component.literal("Найти настройку..."));
			searchBox.setBordered(false);
			addRenderableWidget(searchBox);
			customColorABox = new EditBox(font, sx, top + 103, 76, 21, Component.literal("Цвет 1"));
			customColorABox.setMaxLength(7);
			customColorABox.setBordered(false);
			customColorABox.setValue(String.format("#%06X", customColorA & 0xFFFFFF));
			customColorABox.setVisible(false);
			addRenderableWidget(customColorABox);
			customColorBBox = new EditBox(font, sx + 82, top + 103, 76, 21, Component.literal("Цвет 2"));
			customColorBBox.setMaxLength(7);
			customColorBBox.setBordered(false);
			customColorBBox.setValue(String.format("#%06X", customColorB & 0xFFFFFF));
			customColorBBox.setVisible(false);
			addRenderableWidget(customColorBBox);
		}

		@Override
		public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
			if (super.mouseClicked(event, doubleClick)) return true;
			if (event.button() != 0) return false;
			double mx = event.x();
			double my = event.y();
			int left = panelLeft();
			int top = panelTop();
			int panelH = panelHeight();
			int exitY = top + panelH - 31;
			if (mx >= left + 17 && mx <= left + sidebarWidth() - 17 && my >= exitY && my <= exitY + 26) {
				onClose();
				return true;
			}
			if (activeTab == Tab.THEMES) {
				int ax = contentX() + 164;
				int ay = top + 103;
				if (mx >= ax && mx <= ax + 70 && my >= ay && my <= ay + 22) {
					try {
						customColorA = 0xFF000000 | Integer.parseInt(customColorABox.getValue().replace("#", ""), 16);
						customColorB = 0xFF000000 | Integer.parseInt(customColorBBox.getValue().replace("#", ""), 16);
						customColorsEnabled = true;
						saveConfigIfChanged();
					} catch (NumberFormatException ignored) { }
					return true;
				}
			}
			for (CardRect tab : tabRects) {
				if (mx >= tab.x && mx <= tab.x + tab.w && my >= tab.y && my <= tab.y + tab.h) {
					tab.action.run();
					saveConfigIfChanged();
					return true;
				}
			}
			for (CardRect card : cards) {
				if (mx >= card.x && mx <= card.x + card.w && my >= card.y && my <= card.y + card.h) {
					card.action.run();
					saveConfigIfChanged();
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
					if (km != null) km.setKey(InputConstants.Type.KEYSYM.getOrCreate(event.key()));
					saveConfigIfChanged();
				}
				listeningBind = null;
				return true;
			}
			return super.keyPressed(event);
		}

		@Override
		public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
			if (scrollY != 0) {
				targetScroll = Math.max(0.0F, targetScroll - (float) scrollY * 60.0F);
				return true;
			}
			return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
		}

		@Override
		public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
			float dt = frameDeltaSec();
			tickFlowClock(dt);
			openProgress = damp(openProgress, 1.0F, 13.0F, dt);
			smoothScroll = damp(smoothScroll, targetScroll, 15.0F, dt);
			float a = easeOutCubic(openProgress);
			g.fill(0, 0, width, height, withAlpha(0xFF050607, 0.94F * a));
			if (hasUiTexture(UI_BACKDROP)) g.blit(UI_BACKDROP, 0, 0, width, height, 0.0F, 1.0F, 0.0F, 1.0F);

			int panelW = panelWidth();
			int panelH = panelHeight();
			int left = panelLeft();
			int top = Math.round(panelTop() + (1.0F - a) * 13.0F);
			int sideW = sidebarWidth();
			int cx = left + sideW + 22;

			// Monochrome skin: graphite surfaces, silver edges and a recessed navigation rail.
			drawUiPanel(g, UI_WINDOW, left, top, panelW, panelH, palettePanelFill(0.98F * a), flowAccent(0.35F, 0.72F * a));
			drawUiPanel(g, UI_SIDEBAR, left + 8, top + 8, sideW + 5, panelH - 16, palettePanelInner(0.98F * a), flowAccent(0.35F, 0.45F * a));
			g.fill(left + sideW + 13, top + 22, left + sideW + 14, top + panelH - 22, flowDark(0.85F, 0.32F * a));
			drawUiStretch(g, UI_LOGO_TILE, left + 20, top + 20, 43, 43, flowDark(0.2F, a), flowAccent(0.4F, a), 9);
			drawUiIcon(g, UI_ICON_BRAND, left + 29, top + 29, 26);
			g.drawString(font, "SILENT", left + 73, top + 24, TEXT_PRIMARY, false);
			g.drawString(font, "CLIENT INTERFACE", left + 73, top + 42, withAlpha(TEXT_MUTED, a), false);

			// Sidebar categories.
			tabRects.clear();
			int navY = top + 88;
			g.drawString(font, "SECTIONS", left + 22, navY - 17, withAlpha(TEXT_MUTED, 0.82F * a), false);
			for (Tab tab : Tab.values()) {
				boolean active = tab == activeTab;
				int ty = navY;
				if (active) tabIndicatorY = tabIndicatorY == 0.0F ? ty : damp(tabIndicatorY, ty, 17.0F, dt);
				tabRects.add(new CardRect(left + 17, ty, sideW - 34, 34, () -> {
					activeTab = tab;
					targetScroll = 0.0F;
					smoothScroll = 0.0F;
					listeningBind = null;
				}, tab.label, "", "", active));
				navY += 36;
			}
			drawUiPanel(g, UI_TAB_ACTIVE, left + 17, Math.round(tabIndicatorY), sideW - 34, 34, flowDark(0.45F, 0.78F * a), flowAccent(0.7F, 0.65F * a));
			for (CardRect tab : tabRects) {
				boolean hover = mouseX >= tab.x && mouseX <= tab.x + tab.w && mouseY >= tab.y && mouseY <= tab.y + tab.h;
				int color = tab.active ? TEXT_PRIMARY : (hover ? flowAccent(0.2F, a) : TEXT_MUTED);
				Identifier navIcon = switch (tab.title) {
					case "HUD" -> UI_ICON_HUD;
					case "UTILITIES" -> UI_ICON_FUNTIME;
					case "KEYBINDS" -> UI_ICON_BINDS;
					case "THEMES" -> UI_ICON_THEMES;
					default -> UI_ICON_HUD;
				};
				drawUiIcon(g, navIcon, tab.x + 11, tab.y + 8, 18);
				g.drawString(font, tab.title, tab.x + 39, tab.y + 12, color, false);
			}

			// Sidebar footer.
			int footerY = top + panelH - 78;
			drawUiPanel(g, UI_FOOTER, left + 17, footerY, sideW - 34, 45, palettePanelInner(0.88F * a), flowAccent(1.1F, 0.45F * a));
			g.drawString(font, "SHIFT", left + 29, footerY + 8, flowAccent(0.4F, a), false);
			g.drawString(font, "ОТКРЫТЬ МЕНЮ", left + 83, footerY + 9, TEXT_MUTED, false);
			g.drawString(font, "J", left + 29, footerY + 24, flowAccent(1.2F, a), false);
			g.drawString(font, "РЕДАКТОР ИНТЕРФЕЙСА", left + 83, footerY + 25, TEXT_MUTED, false);
			int exitY = top + panelH - 31;
			drawUiPanel(g, UI_MODULE, left + 17, exitY, sideW - 34, 26, palettePanelFill(0.96F * a), flowAccent(0.8F, 0.28F * a));
			g.drawString(font, "ЗАКРЫТЬ МЕНЮ", left + 29, exitY + 8, withAlpha(TEXT_MUTED, a), false);

			// Header, current section and search.
			String header = switch (activeTab) {
				case HUD -> "HUD WIDGETS";
				case FUNTIME -> "FUNTIME TOOLS";
				case BINDS -> "KEYBINDS";
				case THEMES -> "APPEARANCE";
			};
			g.drawString(font, header, cx, top + 55, TEXT_PRIMARY, false);
			g.drawString(font, "Настраивай функции и внешний вид клиента", cx, top + 69, TEXT_MUTED, false);
			if (searchBox != null) {
				searchBox.setX(cx + panelW - sideW - 210);
				searchBox.setY(top + 23);
				searchBox.setWidth(Math.max(90, Math.min(180, panelW - sideW - 72)));
				drawUiPanel(g, UI_SEARCH, searchBox.getX(), searchBox.getY(), searchBox.getWidth(), searchBox.getHeight(), palettePanelFill(0.96F * a), flowAccent(0.7F, 0.75F * a));
			}

			boolean themes = activeTab == Tab.THEMES;
			if (customColorABox != null) customColorABox.setVisible(themes);
			if (customColorBBox != null) customColorBBox.setVisible(themes);
			if (themes) {
				g.drawString(font, "CUSTOM PALETTE", cx, top + 87, withAlpha(TEXT_MUTED, a), false);
				customColorABox.setX(cx);
				customColorABox.setY(top + 103);
				customColorBBox.setX(cx + 82);
				customColorBBox.setY(top + 103);
				drawUiPanel(g, UI_SEARCH, cx, top + 103, 76, 21, palettePanelFill(0.96F * a), flowAccent(0.7F, 0.75F * a));
				drawUiPanel(g, UI_SEARCH, cx + 82, top + 103, 76, 21, palettePanelFill(0.96F * a), flowAccent(0.7F, 0.75F * a));
				drawUiPanel(g, UI_BADGE_ON, cx + 164, top + 103, 58, 22, flowDark(0.4F, 0.9F * a), flowAccent(0.5F, 0.8F * a));
				g.drawCenteredString(font, "APPLY", cx + 193, top + 110, TEXT_PRIMARY);
				drawRoundPanel(g, cx + 230, top + 103, 20, 22, 6, customColorA, flowAccent(0.3F, a));
				drawRoundPanel(g, cx + 256, top + 103, 20, 22, 6, customColorB, flowAccent(1.1F, a));
			}

			cards.clear();
			String query = searchBox == null ? "" : searchBox.getValue().trim().toLowerCase(Locale.ROOT);
			int contentY = top + (themes ? 142 : 91);
			int gap = 11;
			int contentW = Math.max(110, panelW - sideW - 42);
			int columns = contentW >= 300 ? 2 : 1;
			int cardW = columns == 2 ? (contentW - gap) / 2 : contentW;
			int cardH = 58;
			List<CardRect> definitions = buildDefinitions(cx, contentY, cardW, cardH, gap, query, columns);
			int rows = (definitions.size() + columns - 1) / columns;
			int visibleH = top + panelH - 22 - contentY;
			int maxScroll = Math.max(0, rows * (cardH + gap) - visibleH);
			targetScroll = Math.min(targetScroll, maxScroll);

			g.enableScissor(cx - 2, contentY - 2, left + panelW - 15, top + panelH - 14);
			for (CardRect def : definitions) {
				int y = def.y - Math.round(smoothScroll);
				boolean hover = mouseX >= def.x && mouseX <= def.x + def.w && mouseY >= y && mouseY <= y + def.h
						&& mouseY >= contentY && mouseY <= top + panelH - 14;
				int bg = def.active ? palettePanelInner(0.94F * a) : palettePanelFill(0.94F * a);
				int border = def.active ? flowAccent(0.8F, 0.86F * a) : withAlpha(hover ? flowAccent(0.25F, 0.38F) : 0x667A818A, a);
				Identifier cardTexture = def.active ? UI_MODULE_ACTIVE : (hover ? UI_MODULE_HOVER : UI_MODULE);
				drawUiPanel(g, cardTexture, def.x, y, def.w, def.h, bg, border);
				if (def.active) drawRoundFill(g, def.x + 7, y + 10, 2, def.h - 20, 1, flowAccent(0.45F, 0.92F * a));
				g.drawString(font, trimToWidth(font, def.title, def.w - 100), def.x + 18, y + 11, TEXT_PRIMARY, false);
				g.drawString(font, trimToWidth(font, def.sub, def.w - 32), def.x + 18, y + 34, TEXT_MUTED, false);
				if (!def.badge.isEmpty()) {
					int badgeW = Math.max(46, font.width(def.badge) + 20);
					Identifier badgeTexture = def.active ? UI_BADGE_ON : UI_BADGE;
					drawUiPanel(g, badgeTexture, def.x + def.w - badgeW - 12, y + 10, badgeW, 22,
							def.active ? flowDark(0.65F, 0.88F * a) : palettePanelFill(0.92F * a),
							def.active ? flowAccent(0.7F, 0.7F * a) : flowAccent(0.85F, 0.24F * a));
					g.drawCenteredString(font, def.badge, def.x + def.w - badgeW / 2 - 12, y + 17,
							def.active ? TEXT_PRIMARY : TEXT_MUTED);
				}
				cards.add(new CardRect(def.x, y, def.w, def.h, def.action, def.title, def.sub, def.badge, def.active));
			}
			g.disableScissor();
			super.render(g, mouseX, mouseY, partialTick);
		}

		private List<CardRect> buildDefinitions(int x, int y, int w, int h, int gap, String q, int columns) {
			List<Object[]> entries = new ArrayList<>();
			if (activeTab == Tab.HUD || !q.isEmpty()) {
				entries.add(new Object[]{"HUD Editor", "Перемещай и меняй размер каждого элемента", "ОТКРЫТЬ", false, (Runnable) () -> this.minecraft.setScreen(new HudEditorScreen(this))});
				entries.add(new Object[]{"Watermark", "Показывает название клиента, ник, UID и время", showWatermark ? "ВКЛ" : "ВЫКЛ", showWatermark, (Runnable) () -> showWatermark = !showWatermark});
				entries.add(new Object[]{"Swap Status", "Показывает выбранный режим замены предметов", showSwapStatus ? "ВКЛ" : "ВЫКЛ", showSwapStatus, (Runnable) () -> showSwapStatus = !showSwapStatus});
				entries.add(new Object[]{"Potions", "Отображает активные эффекты и время действия", showPotions ? "ВКЛ" : "ВЫКЛ", showPotions, (Runnable) () -> showPotions = !showPotions});
				entries.add(new Object[]{"Target HUD", "Показывает имя цели и плавную шкалу здоровья", showTargetHud ? "ВКЛ" : "ВЫКЛ", showTargetHud, (Runnable) () -> showTargetHud = !showTargetHud});
				entries.add(new Object[]{"Combo", "Показывает счётчик последовательных попаданий", showCombo ? "ВКЛ" : "ВЫКЛ", showCombo, (Runnable) () -> showCombo = !showCombo});
				entries.add(new Object[]{"Color Flow", "Плавно меняет акцентные цвета интерфейса", colorFlowEnabled ? "ВКЛ" : "ВЫКЛ", colorFlowEnabled, (Runnable) () -> colorFlowEnabled = !colorFlowEnabled});
				entries.add(new Object[]{"Animation Speed", "Настраивает скорость смены оттенков", flowSpeedLabel(), colorFlowEnabled, (Runnable) ExampleMod::cycleFlowSpeed});
				entries.add(new Object[]{"Toggle Sound", "Включает звуковой сигнал при переключении", soundOnToggle ? "ВКЛ" : "ВЫКЛ", soundOnToggle, (Runnable) () -> soundOnToggle = !soundOnToggle});
				entries.add(new Object[]{"Keybinds", "Показывает карточки включённых функций и настроек", showKeybinds ? "ВКЛ" : "ВЫКЛ", showKeybinds, (Runnable) () -> showKeybinds = !showKeybinds});
			}
			if (activeTab == Tab.FUNTIME || !q.isEmpty()) {
				entries.add(new Object[]{"Air Indicator", "Показывает состояние игрока в воздухе без автоударов", airHelperEnabled ? "ВКЛ" : "ВЫКЛ", airHelperEnabled, (Runnable) () -> { airHelperEnabled = !airHelperEnabled; resetAirHelperState(); }});
				entries.add(new Object[]{"Item Swap Mode", "Выбери режим замены предметов", activeSwapMode.label, true, (Runnable) ExampleMod::cycleSwapMode});
				entries.add(new Object[]{"Pearl Slot Return", "Возвращает предыдущий слот после броска жемчуга", pearlReturnSlot ? "ВКЛ" : "ВЫКЛ", pearlReturnSlot, (Runnable) () -> pearlReturnSlot = !pearlReturnSlot});
				entries.add(new Object[]{"Trap Bind", "Разрешает использование предмета по назначенной клавише", bindTrapEnabled ? "ВКЛ" : "ВЫКЛ", bindTrapEnabled, (Runnable) () -> bindTrapEnabled = !bindTrapEnabled});
				entries.add(new Object[]{"Disorient Bind", "Разрешает использование предмета по назначенной клавише", bindDesorEnabled ? "ВКЛ" : "ВЫКЛ", bindDesorEnabled, (Runnable) () -> bindDesorEnabled = !bindDesorEnabled});
				entries.add(new Object[]{"Plast Bind", "Разрешает использование предмета по назначенной клавише", bindPlastEnabled ? "ВКЛ" : "ВЫКЛ", bindPlastEnabled, (Runnable) () -> bindPlastEnabled = !bindPlastEnabled});
				entries.add(new Object[]{"Extra FT Item", "Разрешает дополнительный предмет по назначенной клавише", bindExtraFtEnabled ? "ВКЛ" : "ВЫКЛ", bindExtraFtEnabled, (Runnable) () -> bindExtraFtEnabled = !bindExtraFtEnabled});
			}
			if (activeTab == Tab.BINDS || !q.isEmpty()) {
				for (BindSlot slot : BindSlot.values()) {
					boolean waiting = listeningBind == slot;
					String keyName = waiting ? "НАЖМИ КЛАВИШУ" : localizedKeyName(slot.keyCode);
					entries.add(new Object[]{slot.title, slot.description, keyName.toUpperCase(Locale.ROOT), waiting, (Runnable) () -> listeningBind = slot});
				}
			}
			if (activeTab == Tab.THEMES || !q.isEmpty()) {
				entries.add(new Object[]{"Custom Colors", "Использовать два собственных оттенка во всём интерфейсе", customColorsEnabled ? "ВКЛ" : "ВЫКЛ", customColorsEnabled, (Runnable) () -> customColorsEnabled = !customColorsEnabled});
				for (ThemeMode theme : ThemeMode.values()) {
					entries.add(new Object[]{theme.name().replace('_', ' '), theme.label, activeTheme == theme ? "ВЫБРАНО" : "ВЫБРАТЬ", activeTheme == theme, (Runnable) () -> activeTheme = theme});
				}
			}
			List<CardRect> out = new ArrayList<>();
			int index = 0;
			for (Object[] entry : entries) {
				String title = (String) entry[0];
				String sub = (String) entry[1];
				if (!q.isEmpty() && !title.toLowerCase(Locale.ROOT).contains(q) && !sub.toLowerCase(Locale.ROOT).contains(q)) continue;
				int col = index % columns;
				int row = index / columns;
				int cx = x + col * (w + gap);
				int cy = y + row * (h + gap);
				out.add(new CardRect(cx, cy, w, h, (Runnable) entry[4], title, sub, (String) entry[2], (Boolean) entry[3]));
				index++;
			}
			return out;
		}

		@Override
		public void onClose() {
			saveConfigIfChanged();
			if (minecraft != null) minecraft.setScreen(parent);
		}
	}

}package com.example;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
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
import java.util.HashMap;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.nio.file.Files;
import java.nio.file.Path;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

public class ExampleMod implements ClientModInitializer {
	public enum ThemeMode {
		CYAN("Ледяное стекло", 0xE6050B16, 0xCC09182E, 0xFF1456D8, 0xFF4CC9FF, 0.50F, 0.66F),
		VIOLET("Фиолетовый неон", 0xE60D0A1A, 0xCC1B1533, 0xFF6D28D9, 0xFFC084FC, 0.72F, 0.86F),
		AURORA("Полярное сияние", 0xE6041016, 0xCC08222C, 0xFF0EA5E9, 0xFF2DD4BF, 0.42F, 0.78F),
		SUNSET("Закатный неон", 0xE6120714, 0xCC240D22, 0xFFDB2777, 0xFFF59E0B, 0.92F, 0.12F),
		CYBER_ICE("Кибер-лёд", 0xE6040D18, 0xCC081D30, 0xFF0284C7, 0xFF67E8F9, 0.53F, 0.58F),
		PLASMA("Плазма", 0xE60B0618, 0xCC190D2E, 0xFF4F46E5, 0xFFEC4899, 0.67F, 0.91F),
		TOXIC_MINT("Мятный импульс", 0xE605120E, 0xCC0A241B, 0xFF059669, 0xFFA3E635, 0.40F, 0.23F),
		CRIMSON("Багровый импульс", 0xE6140608, 0xCC260B10, 0xFF991B1B, 0xFFF97316, 0.98F, 0.06F),
		COBALT("Королевский синий", 0xE6050B1C, 0xCC0B1836, 0xFF1E3A8A, 0xFF93C5FD, 0.58F, 0.63F),
		SYNTHWAVE("Синтвейв", 0xE611061A, 0xCC210C30, 0xFFC026D3, 0xFF38BDF8, 0.81F, 0.55F),
		GOLD_NOIR("Золотая ночь", 0xE6120D05, 0xCC24190A, 0xFF92400E, 0xFFFBBF24, 0.08F, 0.14F),
		JADE("Нефритовая бездна", 0xE6041112, 0xCC082124, 0xFF0F766E, 0xFF22D3EE, 0.46F, 0.54F),
		BERRY("Ягодный неон", 0xE6140612, 0xCC260C22, 0xFF9D174D, 0xFFC084FC, 0.91F, 0.76F),
		SOLAR("Солнечная вспышка", 0xE6140A04, 0xCC261408, 0xFFEA580C, 0xFFFACC15, 0.06F, 0.15F),
		GHOST_MONO("Монохром", 0xE60B0D10, 0xCC171A1E, 0xFF6B727B, 0xFFE7E9EC, 0.58F, 0.55F);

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
		TALISMAN_TO_SPHERE("Талисман / Сфера"),
		TALISMAN_TO_TALISMAN("Талисман / Талисман"),
		SPHERE_TO_SPHERE("Сфера / Сфера");

		final String label;
		SwapMode(String label) { this.label = label; }
	}

	public enum BindSlot {
		MENU("ClickGUI", "Открыть меню клиента", GLFW.GLFW_KEY_RIGHT_SHIFT),
		HUD_TOGGLE("HUD Toggle", "Скрыть или показать интерфейс", GLFW.GLFW_KEY_G),
		SOUND("Toggle Sound", "Включить или выключить звуковые сигналы", GLFW.GLFW_KEY_V),
		SWAP("Item Swap", "Переключить режим автозамены предметов", GLFW.GLFW_KEY_R),
		PEARL("Pearl Throw", "Использовать жемчуг из инвентаря", GLFW.GLFW_KEY_GRAVE_ACCENT),
		TRAP("Trap Bind", "Использовать назначенный предмет", GLFW.GLFW_KEY_Z),
		DESOR("Disorient Bind", "Использовать назначенный предмет", GLFW.GLFW_KEY_X),
		PLAST("Plast Bind", "Использовать назначенный предмет", GLFW.GLFW_KEY_C),
		EXTRA("Extra FT Item", "Использовать дополнительный предмет", GLFW.GLFW_KEY_B),
		AIR_HELPER("Air Indicator", "Показывать состояние игрока в воздухе", GLFW.GLFW_KEY_H),
		HUD_EDITOR("HUD Editor", "Открыть редактор положения и размера HUD", GLFW.GLFW_KEY_J),
		KEYBINDS("Keybinds", "Показать или скрыть карточки активных функций", GLFW.GLFW_KEY_K);

		final String title;
		final String description;
		int keyCode;
		BindSlot(String title, String description, int keyCode) {
			this.title = title;
			this.description = description;
			this.keyCode = keyCode;
		}
	}

	private static final int TEXT_PRIMARY = 0xFFF7FAFF;
	private static final int TEXT_MUTED = 0xFFA6ADB5;
	private static final int BAR_TRACK = 0xFF24282D;
	private static final int ABS_BAR = 0xFFBFC5CC;
		private static final Identifier UI_WINDOW = Identifier.fromNamespaceAndPath("silent", "textures/gui/window.png");
	private static final Identifier UI_BACKDROP = Identifier.fromNamespaceAndPath("silent", "textures/gui/backdrop.png");
	private static final Identifier UI_LOGO_TILE = Identifier.fromNamespaceAndPath("silent", "textures/gui/logo_tile.png");
	private static final Identifier UI_SIDEBAR = Identifier.fromNamespaceAndPath("silent", "textures/gui/sidebar.png");
	private static final Identifier UI_MODULE = Identifier.fromNamespaceAndPath("silent", "textures/gui/module.png");
	private static final Identifier UI_MODULE_HOVER = Identifier.fromNamespaceAndPath("silent", "textures/gui/module_hover.png");
	private static final Identifier UI_MODULE_ACTIVE = Identifier.fromNamespaceAndPath("silent", "textures/gui/module_active.png");
	private static final Identifier UI_TAB_ACTIVE = Identifier.fromNamespaceAndPath("silent", "textures/gui/tab_active.png");
	private static final Identifier UI_FOOTER = Identifier.fromNamespaceAndPath("silent", "textures/gui/footer.png");
	private static final Identifier UI_BADGE = Identifier.fromNamespaceAndPath("silent", "textures/gui/badge.png");
	private static final Identifier UI_BADGE_ON = Identifier.fromNamespaceAndPath("silent", "textures/gui/badge_on.png");
	private static final Identifier UI_HUD_PANEL = Identifier.fromNamespaceAndPath("silent", "textures/gui/hud_panel.png");
	private static final Identifier UI_SEARCH = Identifier.fromNamespaceAndPath("silent", "textures/gui/search.png");
	private static final Identifier UI_ICON_BRAND = Identifier.fromNamespaceAndPath("silent", "textures/gui/icon_brand.png");
	private static final Identifier UI_ICON_HUD = Identifier.fromNamespaceAndPath("silent", "textures/gui/icon_hud.png");
	private static final Identifier UI_ICON_FUNTIME = Identifier.fromNamespaceAndPath("silent", "textures/gui/icon_funtime.png");
	private static final Identifier UI_ICON_BINDS = Identifier.fromNamespaceAndPath("silent", "textures/gui/icon_binds.png");
	private static final Identifier UI_ICON_THEMES = Identifier.fromNamespaceAndPath("silent", "textures/gui/icon_themes.png");
	private static final Identifier UI_ICON_EFFECT = Identifier.fromNamespaceAndPath("silent", "textures/gui/icon_effect.png");
	private static final Identifier UI_HEALTH_TRACK = Identifier.fromNamespaceAndPath("silent", "textures/gui/health_track.png");

	public static ThemeMode activeTheme = ThemeMode.GHOST_MONO;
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
	public static boolean showKeybinds = false;
	public static boolean soundOnToggle = true;

	// Visual-only airborne status indicator. It never attacks or changes combat input.
	public static boolean airHelperEnabled = false;
	private static boolean airStatusActive = false;

	public static boolean bindTrapEnabled = true;
	public static boolean bindDesorEnabled = true;
	public static boolean bindPlastEnabled = true;
	public static boolean bindExtraFtEnabled = true;
	public static boolean pearlReturnSlot = true;

	private static final class HudPart {
		int x, y; float scale = 1.0F;
		HudPart(int x, int y) { this.x = x; this.y = y; }
	}
	private static final Map<String, HudPart> HUD_PARTS = new LinkedHashMap<>();
	static {
		HUD_PARTS.put("Watermark", new HudPart(10, 10));
		HUD_PARTS.put("Swap", new HudPart(10, 35));
		HUD_PARTS.put("Combo", new HudPart(10, 60));
		HUD_PARTS.put("Effects", new HudPart(10, 86));
		HUD_PARTS.put("Target", new HudPart(-1, -1));
		HUD_PARTS.put("Keybinds", new HudPart(-1, 10));
	}
	private static HudPart hudPart(String id) { return HUD_PARTS.get(id); }
	private static void beginHudScale(GuiGraphics g, HudPart p) { g.pose().pushMatrix(); g.pose().translate(p.x, p.y); g.pose().scale(p.scale, p.scale); g.pose().translate(-p.x, -p.y); }
	private static void endHudScale(GuiGraphics g) { g.pose().popMatrix(); }

	private static final Map<BindSlot, KeyMapping> keyMappings = new HashMap<>();
	private static final Map<BindSlot, Boolean> prevPressed = new HashMap<>();

	private static LivingEntity lastTarget;
	private static long lastTargetTimeMs = 0L;
	private static float targetAlpha = 0.0F;
	private static float displayedHpRatio = 1.0F;
	private static float damageFlash = 0.0F;
	private static float playerHoverAlpha = 0.0F;

	private static int comboCount = 0;
	private static long lastComboHitMs = 0L;
	private static int lastKnownHurtTime = 0;
	private static float comboAlpha = 0.0F;

	private static String lastSwapNote = "ОЖИДАНИЕ";
	private static final Map<String, Float> effectAppearProgress = new HashMap<>();
	private static final Map<String, Float> keybindAppearProgress = new LinkedHashMap<>();
	private static double smoothFlowClock = 0.0;
	private static long lastFrameNs = System.nanoTime();
	private static String lastSavedConfig = "";
	private static int configCheckTicks = 0;
	private static final Path CONFIG_FILE = FabricLoader.getInstance().getConfigDir().resolve("silent-client.properties");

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

		loadConfig();
		lastSavedConfig = ""; // force creation of the config file on first launch
		saveConfigIfChanged();
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (++configCheckTicks >= 10) { configCheckTicks = 0; saveConfigIfChanged(); }
			if (isTriggered(client, BindSlot.MENU) && client.screen == null) {
				client.setScreen(new SilentMenuScreen(null));
			}
			if (isTriggered(client, BindSlot.HUD_EDITOR) && (client.screen == null || client.screen instanceof ChatScreen)) {
				client.setScreen(new HudEditorScreen(client.screen));
			}
			if (isTriggered(client, BindSlot.HUD_TOGGLE)) {
				hudVisible = !hudVisible;
				notifyActionBar(client, "SILENT • Интерфейс: " + (hudVisible ? "ВКЛ" : "ВЫКЛ"));
			}
			if (isTriggered(client, BindSlot.SOUND)) {
				soundOnToggle = !soundOnToggle;
				if (soundOnToggle) playToggleSound(client, true);
				notifyActionBar(client, "Toggle Sound: " + (soundOnToggle ? "ВКЛ" : "ВЫКЛ"));
			}
			if (isTriggered(client, BindSlot.SWAP)) {
				performAutoSwap(client);
			}
			if (isTriggered(client, BindSlot.AIR_HELPER)) {
				airHelperEnabled = !airHelperEnabled;
				resetAirHelperState();
				notifyActionBar(client, "Air Indicator: " + (airHelperEnabled ? "ВКЛ" : "ВЫКЛ"));
				if (soundOnToggle) playToggleSound(client, airHelperEnabled);
			}
			if (isTriggered(client, BindSlot.KEYBINDS)) {
				showKeybinds = !showKeybinds;
				notifyActionBar(client, "Keybinds: " + (showKeybinds ? "ВКЛ" : "ВЫКЛ"));
				if (soundOnToggle) playToggleSound(client, showKeybinds);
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

			airStatusActive = airHelperEnabled && (!client.player.onGround() || client.player.isFallFlying());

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

		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("silent", "client_hud"), this::renderHud);
	}

	private static void resetAirHelperState() {
		airStatusActive = false;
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
			lastSwapNote = "НЕТ ПРЕДМЕТА";
			notifyActionBar(client, "Автозамена: предмет не найден");
			return;
		}

		int containerId = client.player.inventoryMenu.containerId;
		int syncSlot = targetSlot < 9 ? targetSlot + 36 : targetSlot;
		client.gameMode.handleInventoryMouseClick(containerId, syncSlot, 40, ClickType.SWAP, client.player);

		ItemStack nowOff = client.player.getOffhandItem();
		lastSwapNote = nowOff.isEmpty() ? "ПУСТО" : trimToWidth(client.font, nowOff.getHoverName().getString(), 18);
		if (soundOnToggle) {
			playToggleSound(client, true);
		}
		notifyActionBar(client, "Автозамена: " + nowOff.getHoverName().getString());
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
			notifyActionBar(client, "Предмет ФТ не найден на панели быстрого доступа");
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
			case 0 -> "Медленно";
			case 2 -> "Быстро";
			default -> "Обычно";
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
			if (!colorFlowEnabled) return withAlpha(customColorA, alpha / 255.0F);
			float t = (float) (0.5 + 0.5 * Math.sin(smoothFlowClock * 1.25F + phase));
			return withAlpha(lerpColor(customColorA, customColorB, t), alpha / 255.0F);
		}
		if (!colorFlowEnabled) return withAlpha(activeTheme.baseBright, alpha / 255.0F);
		float t = (float) (0.5 + 0.5 * Math.sin(smoothFlowClock * 1.25F + phase));
		if (activeTheme == ThemeMode.GHOST_MONO) {
			return withAlpha(lerpColor(0xFF8B929B, 0xFFF7F8FA, t), alpha / 255.0F);
		}
		float hue = activeTheme.hueA + (activeTheme.hueB - activeTheme.hueA) * t;
		return hsvToArgb(hue, 0.72F, 1.0F, alpha);
	}

	private static int flowDark(float phase, float alpha01) {
		int alpha = Math.max(0, Math.min(255, Math.round(255 * alpha01)));
		if (customColorsEnabled) {
			if (!colorFlowEnabled) return withAlpha(customColorB, alpha / 255.0F);
			float t = (float) (0.5 + 0.5 * Math.sin(smoothFlowClock * 1.25F + phase + 1.1F));
			return withAlpha(lerpColor(customColorB, customColorA, t), alpha / 255.0F);
		}
		if (!colorFlowEnabled) return withAlpha(activeTheme.baseDark, alpha / 255.0F);
		float t = (float) (0.5 + 0.5 * Math.sin(smoothFlowClock * 1.25F + phase + 1.1F));
		if (activeTheme == ThemeMode.GHOST_MONO) {
			return withAlpha(lerpColor(0xFF343A42, 0xFFB9C0C9, t), alpha / 255.0F);
		}
		float hue = activeTheme.hueA + (activeTheme.hueB - activeTheme.hueA) * t;
		return hsvToArgb(hue, 0.85F, 0.62F, alpha);
	}

	private static int palettePanelFill(float alpha01) {
		int base;
		if (customColorsEnabled) {
			int tint = flowDark(0.22F, 1.0F);
			base = lerpColor(0xFF080A0D, tint, 0.20F);
		} else {
			base = activeTheme == ThemeMode.GHOST_MONO ? 0xFF090B0E : activeTheme.glassBg;
		}
		return withAlpha(base, alpha01);
	}

	private static int palettePanelInner(float alpha01) {
		int base;
		if (customColorsEnabled) {
			int tint = flowAccent(0.85F, 1.0F);
			base = lerpColor(0xFF11151A, tint, 0.12F);
		} else {
			base = activeTheme == ThemeMode.GHOST_MONO ? 0xFF15191F : activeTheme.glassInner;
		}
		return withAlpha(base, alpha01);
	}

	private static int uiTextureTint(float phase) {
		if (!customColorsEnabled && activeTheme == ThemeMode.GHOST_MONO) return 0xFFFFFFFF;
		return lerpColor(0xFFFFFFFF, flowAccent(phase, 1.0F), customColorsEnabled ? 0.52F : 0.16F);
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

	private static String configSnapshot() {
		StringBuilder b = new StringBuilder();
		b.append(activeTheme.name()).append('|').append(activeSwapMode.name()).append('|').append(colorFlowEnabled).append('|').append(flowSpeedLevel).append('|').append(customColorsEnabled).append('|').append(customColorA).append('|').append(customColorB);
		b.append('|').append(hudVisible).append('|').append(showWatermark).append('|').append(showPotions).append('|').append(showTargetHud).append('|').append(showCombo).append('|').append(showSwapStatus).append('|').append(showKeybinds).append('|').append(soundOnToggle).append('|').append(airHelperEnabled);
		b.append('|').append(bindTrapEnabled).append('|').append(bindDesorEnabled).append('|').append(bindPlastEnabled).append('|').append(bindExtraFtEnabled).append('|').append(pearlReturnSlot);
		for (BindSlot slot : BindSlot.values()) b.append('|').append(slot.name()).append('=').append(slot.keyCode);
		for (Map.Entry<String, HudPart> e : HUD_PARTS.entrySet()) { HudPart h = e.getValue(); b.append('|').append(e.getKey()).append('=').append(h.x).append(',').append(h.y).append(',').append(h.scale); }
		return b.toString();
	}
	private static void loadConfig() {
		if (!Files.exists(CONFIG_FILE)) { lastSavedConfig = configSnapshot(); return; }
		Properties p = new Properties();
		try (InputStream in = Files.newInputStream(CONFIG_FILE)) {
			p.load(in);
			activeTheme = ThemeMode.valueOf(p.getProperty("theme", activeTheme.name()));
			activeSwapMode = SwapMode.valueOf(p.getProperty("swapMode", activeSwapMode.name()));
			colorFlowEnabled = Boolean.parseBoolean(p.getProperty("colorFlow", "true"));
			flowSpeedLevel = Integer.parseInt(p.getProperty("flowSpeed", "1"));
			customColorsEnabled = Boolean.parseBoolean(p.getProperty("customColors", "false"));
			customColorA = Integer.parseInt(p.getProperty("colorA", Integer.toString(customColorA)));
			customColorB = Integer.parseInt(p.getProperty("colorB", Integer.toString(customColorB)));
			hudVisible = Boolean.parseBoolean(p.getProperty("hudVisible", "true"));
			showWatermark = Boolean.parseBoolean(p.getProperty("showWatermark", "true")); showPotions = Boolean.parseBoolean(p.getProperty("showPotions", "true")); showTargetHud = Boolean.parseBoolean(p.getProperty("showTargetHud", "true")); showCombo = Boolean.parseBoolean(p.getProperty("showCombo", "true")); showSwapStatus = Boolean.parseBoolean(p.getProperty("showSwapStatus", "true")); showKeybinds = Boolean.parseBoolean(p.getProperty("showKeybinds", "false")); soundOnToggle = Boolean.parseBoolean(p.getProperty("soundOnToggle", "true")); airHelperEnabled = Boolean.parseBoolean(p.getProperty("airHelperEnabled", "false"));
			bindTrapEnabled = Boolean.parseBoolean(p.getProperty("bindTrapEnabled", "true")); bindDesorEnabled = Boolean.parseBoolean(p.getProperty("bindDesorEnabled", "true")); bindPlastEnabled = Boolean.parseBoolean(p.getProperty("bindPlastEnabled", "true")); bindExtraFtEnabled = Boolean.parseBoolean(p.getProperty("bindExtraFtEnabled", "true")); pearlReturnSlot = Boolean.parseBoolean(p.getProperty("pearlReturnSlot", "true"));
			for (BindSlot slot : BindSlot.values()) { int key = Integer.parseInt(p.getProperty("bind." + slot.name(), Integer.toString(slot.keyCode))); slot.keyCode = key; KeyMapping km = keyMappings.get(slot); if (km != null) km.setKey(InputConstants.Type.KEYSYM.getOrCreate(key)); }
			for (Map.Entry<String, HudPart> e : HUD_PARTS.entrySet()) { HudPart h=e.getValue(); String[] v=p.getProperty("hud."+e.getKey(), h.x+","+h.y+","+h.scale).split(","); if(v.length==3){h.x=Integer.parseInt(v[0]);h.y=Integer.parseInt(v[1]);h.scale=Float.parseFloat(v[2]);} }
		} catch (Exception ex) { System.err.println("[SILENT] Config load failed: " + ex.getMessage()); }
		lastSavedConfig = configSnapshot();
	}
	private static void saveConfigIfChanged() {
		String snapshot = configSnapshot(); if (snapshot.equals(lastSavedConfig)) return;
		Properties p = new Properties();
		p.setProperty("theme", activeTheme.name()); p.setProperty("swapMode", activeSwapMode.name()); p.setProperty("colorFlow", Boolean.toString(colorFlowEnabled)); p.setProperty("flowSpeed", Integer.toString(flowSpeedLevel)); p.setProperty("customColors", Boolean.toString(customColorsEnabled)); p.setProperty("colorA", Integer.toString(customColorA)); p.setProperty("colorB", Integer.toString(customColorB));
		p.setProperty("hudVisible", Boolean.toString(hudVisible)); p.setProperty("showWatermark", Boolean.toString(showWatermark)); p.setProperty("showPotions", Boolean.toString(showPotions)); p.setProperty("showTargetHud", Boolean.toString(showTargetHud)); p.setProperty("showCombo", Boolean.toString(showCombo)); p.setProperty("showSwapStatus", Boolean.toString(showSwapStatus)); p.setProperty("showKeybinds", Boolean.toString(showKeybinds)); p.setProperty("soundOnToggle", Boolean.toString(soundOnToggle)); p.setProperty("airHelperEnabled", Boolean.toString(airHelperEnabled));
		p.setProperty("bindTrapEnabled", Boolean.toString(bindTrapEnabled)); p.setProperty("bindDesorEnabled", Boolean.toString(bindDesorEnabled)); p.setProperty("bindPlastEnabled", Boolean.toString(bindPlastEnabled)); p.setProperty("bindExtraFtEnabled", Boolean.toString(bindExtraFtEnabled)); p.setProperty("pearlReturnSlot", Boolean.toString(pearlReturnSlot));
		for (BindSlot slot : BindSlot.values()) p.setProperty("bind."+slot.name(), Integer.toString(slot.keyCode));
		for (Map.Entry<String,HudPart> e : HUD_PARTS.entrySet()) { HudPart h=e.getValue(); p.setProperty("hud."+e.getKey(), h.x+","+h.y+","+h.scale); }
		try { Files.createDirectories(CONFIG_FILE.getParent()); try(OutputStream out=Files.newOutputStream(CONFIG_FILE)){p.store(out,"SILENT client settings");} lastSavedConfig=snapshot; } catch(IOException ex) { System.err.println("[SILENT] Config save failed: "+ex.getMessage()); }
	}

	private void renderHud(GuiGraphics graphics, DeltaTracker deltaTracker) {
		float dt = frameDeltaSec();
		tickFlowClock(dt);
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || client.options.hideGui) return;

		// The HUD toggle hides ordinary widgets, but Keybinds remains visible so it can show
		// the current hidden/shown state and fade out smoothly when disabled.
		if (hudVisible) {
			if (showWatermark) { HudPart p = hudPart("Watermark"); beginHudScale(graphics, p); renderWatermark(client, graphics); endHudScale(graphics); }
			if (showSwapStatus) { HudPart p = hudPart("Swap"); beginHudScale(graphics, p); renderSwapPill(client, graphics); endHudScale(graphics); }
			if (showCombo) { HudPart p = hudPart("Combo"); beginHudScale(graphics, p); renderComboPill(client, graphics, dt); endHudScale(graphics); }
			if (showPotions) { HudPart p = hudPart("Effects"); beginHudScale(graphics, p); renderPotionCards(client, graphics, dt); endHudScale(graphics); }
			if (showTargetHud) { HudPart p = hudPart("Target"); if (p.x < 0) p.x = (client.getWindow().getGuiScaledWidth() - 286) / 2; if (p.y < 0) p.y = client.getWindow().getGuiScaledHeight() - 126; beginHudScale(graphics, p); renderTargetHud(client, graphics, dt); endHudScale(graphics); }
			renderPlayerHoverIndicator(client, graphics, dt);
		}
		if (showKeybinds || !keybindAppearProgress.isEmpty()) {
			HudPart p = hudPart("Keybinds");
			if (p.x < 0) p.x = Math.max(8, client.getWindow().getGuiScaledWidth() - 192);
			beginHudScale(graphics, p);
			renderKeybindCards(client, graphics, dt);
			endHudScale(graphics);
		}
	}

	private void renderPlayerHoverIndicator(Minecraft client, GuiGraphics graphics, float dt) {
		boolean hoveringPlayer = client.hitResult instanceof EntityHitResult hit
				&& hit.getEntity() instanceof Player target
				&& target != client.player && target.isAlive();
		playerHoverAlpha = damp(playerHoverAlpha, hoveringPlayer ? 1.0F : 0.0F, 15.0F, dt);
		if (playerHoverAlpha < 0.025F) return;

		float alpha = easeOutCubic(playerHoverAlpha);
		float pulse = 0.5F + 0.5F * (float) Math.sin(smoothFlowClock * 4.2F);
		int cx = client.getWindow().getGuiScaledWidth() / 2;
		int cy = client.getWindow().getGuiScaledHeight() / 2;
		int size = 19 + Math.round(pulse * 3.0F);
		int outer = flowDark(0.4F, 0.18F * alpha);
		int edge = flowAccent(0.8F + pulse * 0.45F, 0.92F * alpha);
		int thin = flowAccent(1.35F, 0.55F * alpha);
		drawRectBorder(graphics, cx - size - 3, cy - size - 3, (size + 3) * 2, (size + 3) * 2, outer);
		int corner = 7;
		int left = cx - size, right = cx + size, top = cy - size, bottom = cy + size;
		// Four corner brackets form a clean 2D target ghost without a world-render hook.
		graphics.fill(left, top, left + corner, top + 2, edge);
		graphics.fill(left, top, left + 2, top + corner, edge);
		graphics.fill(right - corner, top, right, top + 2, edge);
		graphics.fill(right - 2, top, right, top + corner, edge);
		graphics.fill(left, bottom - 2, left + corner, bottom, edge);
		graphics.fill(left, bottom - corner, left + 2, bottom, edge);
		graphics.fill(right - corner, bottom - 2, right, bottom, edge);
		graphics.fill(right - 2, bottom - corner, right, bottom, edge);
		graphics.fill(cx - 1, cy - 1, cx + 2, cy + 2, thin);
		String label = "PLAYER";
		int labelWidth = client.font.width(label) + 10;
		int labelX = cx - labelWidth / 2;
		int labelY = bottom + 7;
		drawRoundPanel(graphics, labelX, labelY, labelWidth, 14, 5, palettePanelFill(0.84F * alpha), flowAccent(0.7F, 0.55F * alpha));
		graphics.drawCenteredString(client.font, label, cx, labelY + 3, withAlpha(TEXT_PRIMARY, alpha));
	}

	private record ActiveFunction(String id, String title, String description, BindSlot bind) {}

	private void renderKeybindCards(Minecraft client, GuiGraphics graphics, float dt) {
		List<ActiveFunction> active = new ArrayList<>();
		if (showKeybinds) {
			active.add(new ActiveFunction("hud", "HUD Toggle", hudVisible ? "Интерфейс клиента отображается" : "Интерфейс клиента скрыт", BindSlot.HUD_TOGGLE));
			if (showWatermark) active.add(new ActiveFunction("watermark", "Watermark", "Подпись клиента включена", null));
			if (showPotions) active.add(new ActiveFunction("potions", "Potions", "Карточки эффектов включены", null));
			if (showTargetHud) active.add(new ActiveFunction("target", "Target HUD", "Панель цели включена", null));
			if (showCombo) active.add(new ActiveFunction("combo", "Combo", "Счётчик серии включён", null));
			if (showSwapStatus) active.add(new ActiveFunction("swap", "Swap Status", "Статус замены включён", BindSlot.SWAP));
			if (soundOnToggle) active.add(new ActiveFunction("sound", "Toggle Sound", "Звуковые сигналы включены", BindSlot.SOUND));
			if (airHelperEnabled) active.add(new ActiveFunction("air", "Air Indicator", airStatusActive ? "Игрок находится в воздухе" : "Ожидание состояния в воздухе", BindSlot.AIR_HELPER));
			if (pearlReturnSlot) active.add(new ActiveFunction("pearl", "Pearl Return", "Возврат предыдущего слота включён", BindSlot.PEARL));
			if (bindTrapEnabled) active.add(new ActiveFunction("trap", "Trap Bind", "Быстрый предмет разрешён", BindSlot.TRAP));
			if (bindDesorEnabled) active.add(new ActiveFunction("desor", "Disorient Bind", "Быстрый предмет разрешён", BindSlot.DESOR));
			if (bindPlastEnabled) active.add(new ActiveFunction("plast", "Plast Bind", "Быстрый предмет разрешён", BindSlot.PLAST));
			if (bindExtraFtEnabled) active.add(new ActiveFunction("extra", "Extra FT Item", "Дополнительный предмет разрешён", BindSlot.EXTRA));
			active.add(new ActiveFunction("keybinds", "Keybinds", "Карточки активных функций включены", BindSlot.KEYBINDS));
		}

		List<String> activeIds = active.stream().map(ActiveFunction::id).toList();
		for (ActiveFunction function : active) {
			float current = keybindAppearProgress.getOrDefault(function.id(), 0.0F);
			keybindAppearProgress.put(function.id(), damp(current, 1.0F, 12.0F, dt));
		}
		for (String id : new ArrayList<>(keybindAppearProgress.keySet())) {
			if (!activeIds.contains(id)) {
				float next = damp(keybindAppearProgress.getOrDefault(id, 0.0F), 0.0F, 12.0F, dt);
				if (next < 0.025F) keybindAppearProgress.remove(id); else keybindAppearProgress.put(id, next);
			}
		}

		Map<String, ActiveFunction> byId = new HashMap<>();
		for (ActiveFunction function : active) byId.put(function.id(), function);
		HudPart part = hudPart("Keybinds");
		int visibleIndex = 0;
		for (Map.Entry<String, Float> entry : keybindAppearProgress.entrySet()) {
			float alpha = easeOutCubic(entry.getValue());
			if (alpha < 0.025F) continue;
			ActiveFunction function = byId.get(entry.getKey());
			String title = function == null ? keybindTitle(entry.getKey()) : function.title();
			String description = function == null ? "Функция выключена" : function.description();
			BindSlot bind = function == null ? null : function.bind();
			int y = Math.round(part.y + visibleIndex * 34.0F + (1.0F - alpha) * 7.0F);
			drawGlowPill(graphics, part.x, y, 184, 30, 7, visibleIndex * 0.32F, alpha);
			drawRoundFill(graphics, part.x + 7, y + 7, 16, 16, 5, palettePanelInner(alpha));
			graphics.fill(part.x + 12, y + 11, part.x + 18, y + 12, flowAccent(0.4F, alpha));
			graphics.fill(part.x + 12, y + 14, part.x + 18, y + 15, flowAccent(1.0F, alpha));
			int textWidth = bind == null ? 145 : 108;
			graphics.drawString(client.font, trimToWidth(client.font, title, textWidth), part.x + 29, y + 5, withAlpha(TEXT_PRIMARY, alpha), false);
			graphics.drawString(client.font, trimToWidth(client.font, description, bind == null ? 145 : 103), part.x + 29, y + 17, withAlpha(TEXT_MUTED, alpha), false);
			if (bind != null) {
				String key = localizedKeyName(bind.keyCode);
				int badgeW = Math.max(24, Math.min(39, client.font.width(key) + 10));
				int badgeX = part.x + 184 - badgeW - 6;
				drawRoundPanel(graphics, badgeX, y + 6, badgeW, 18, 5,
						palettePanelInner(0.96F * alpha), flowAccent(0.75F, 0.62F * alpha));
				graphics.drawCenteredString(client.font, trimToWidth(client.font, key, badgeW - 6), badgeX + badgeW / 2,
						y + 11, withAlpha(TEXT_PRIMARY, alpha));
			}
			visibleIndex++;
			if (visibleIndex >= 14) break;
		}
	}

	private static String keybindTitle(String id) {
		return switch (id) {
			case "hud" -> "HUD Toggle";
			case "watermark" -> "Watermark";
			case "potions" -> "Potions";
			case "target" -> "Target HUD";
			case "combo" -> "Combo";
			case "swap" -> "Swap Status";
			case "sound" -> "Toggle Sound";
			case "air" -> "Air Indicator";
			case "pearl" -> "Pearl Return";
			case "trap" -> "Trap Bind";
			case "desor" -> "Disorient Bind";
			case "plast" -> "Plast Bind";
			case "extra" -> "Extra FT Item";
			case "keybinds" -> "Keybinds";
			default -> id;
		};
	}

	private static void drawUiIcon(GuiGraphics graphics, Identifier texture, int x, int y, int size) {
		if (hasUiTexture(texture)) {
			graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0.0F, 0.0F,
					size, size, 128, 128, 128, 128, uiTextureTint(0.4F));
		}
	}

	private static boolean hasUiTexture(Identifier texture) {
		return Minecraft.getInstance().getResourceManager().getResource(texture).isPresent();
	}

	// Draws a resource-pack skin with stretched middle sections and fixed-size corners.
	// If the pack is disabled, the original code-drawn panel remains as a safe fallback.
	private static void drawUiPanel(GuiGraphics g, Identifier texture, int x, int y, int w, int h,
			int fallbackFill, int fallbackBorder) {
		if (w <= 0 || h <= 0) return;
		if (!hasUiTexture(texture)) {
			drawRoundPanel(g, x, y, w, h, 8, fallbackFill, fallbackBorder);
			return;
		}
		final int size = 256;
		final int sourceBorder = 38;
		int b = Math.min(11, Math.min(w, h) / 2);
		int[] dx = {x, x + b, x + w - b, x + w};
		int[] dy = {y, y + b, y + h - b, y + h};
		int[] uv = {0, sourceBorder, size - sourceBorder, size};
		int tint = uiTextureTint(0.6F);
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 3; col++) {
				int dw = dx[col + 1] - dx[col];
				int dh = dy[row + 1] - dy[row];
				if (dw <= 0 || dh <= 0) continue;
				g.blit(RenderPipelines.GUI_TEXTURED, texture, dx[col], dy[row],
						(float) uv[col] / size, (float) uv[row] / size,
						dw, dh, uv[col + 1] - uv[col], uv[row + 1] - uv[row], size, size, tint);
			}
		}
		// A live palette wash makes resource-pack panels follow custom colors too.
		if (customColorsEnabled) {
			g.fill(x + 2, y + 2, x + w - 2, y + h - 2, flowDark(0.55F, 0.14F));
		}
	}

	private static void drawUiStretch(GuiGraphics g, Identifier texture, int x, int y, int w, int h,
			int fallbackFill, int fallbackBorder, int radius) {
		if (w <= 0 || h <= 0) return;
		if (!hasUiTexture(texture)) {
			drawRoundPanel(g, x, y, w, h, radius, fallbackFill, fallbackBorder);
			return;
		}
		g.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0.0F, 0.0F,
				w, h, 256, 256, 256, 256, uiTextureTint(0.3F));
	}

	private void renderWatermark(Minecraft client, GuiGraphics graphics) {
		String timeStr = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT));
		String uuid = client.player.getUUID().toString().replace("-", "");
		String uid = uuid.substring(0, Math.min(6, uuid.length())).toUpperCase(Locale.ROOT);
		String playerName = trimToWidth(client.font, client.player.getName().getString(), 92);
		int width = 34 + client.font.width("SILENT") + client.font.width(playerName) + client.font.width(uid) + client.font.width(timeStr) + 66;
		int x = hudPart("Watermark").x;
		int y = hudPart("Watermark").y;
		drawGlowPill(graphics, x, y, width, 24, 8, 0.0F, 1.0F);
		drawRoundFill(graphics, x + 4, y + 4, 16, 16, 5, palettePanelInner(1.0F));
		drawUiIcon(graphics, UI_ICON_BRAND, x + 5, y + 5, 14);
		int tx = x + 25;
		graphics.drawString(client.font, "SILENT", tx, y + 8, TEXT_PRIMARY, false);
		tx += client.font.width("SILENT") + 9;
		graphics.fill(tx - 5, y + 6, tx - 4, y + 18, flowAccent(0.3F, 0.45F));
		graphics.drawString(client.font, playerName, tx, y + 8, TEXT_PRIMARY, false);
		tx += client.font.width(playerName) + 9;
		graphics.drawString(client.font, "UID " + uid, tx, y + 8, TEXT_MUTED, false);
		tx += client.font.width("UID " + uid) + 9;
		graphics.drawString(client.font, timeStr, tx, y + 8, TEXT_PRIMARY, false);
	}

	private void renderSwapPill(Minecraft client, GuiGraphics graphics) {
		String text = "ЗАМЕНА  /  " + activeSwapMode.label + "  |  " + displaySwapNote(lastSwapNote);
		int w = client.font.width(text) + 22;
		HudPart p = hudPart("Swap"); drawGlowPill(graphics, p.x, p.y, w, 20, 6, 0.45F, 1.0F);
		graphics.drawString(client.font, text, p.x + 10, p.y + 6, TEXT_PRIMARY, false);
	}

	private void renderComboPill(Minecraft client, GuiGraphics graphics, float dt) {
		comboAlpha = damp(comboAlpha, comboCount > 0 ? 1.0F : 0.0F, 12.0F, dt);
		if (comboAlpha < 0.02F) {
			return;
		}
		float eased = easeOutCubic(comboAlpha);
		String text = "СЕРИЯ  /  " + Math.max(1, comboCount) + "×";
		int w = client.font.width(text) + 22;
		HudPart p = hudPart("Combo"); int y = Math.round(p.y - (1.0F - eased) * 6.0F);
		drawGlowPill(graphics, p.x, y, w, 20, 6, 0.8F, eased);
		graphics.drawString(client.font, text, p.x + 10, y + 6, withAlpha(TEXT_PRIMARY, eased), false);
	}

	private void renderPotionCards(Minecraft client, GuiGraphics graphics, float dt) {
		List<MobEffectInstance> effects = new ArrayList<>(client.player.getActiveEffects());
		List<String> activeKeys = new ArrayList<>();
		HudPart part = hudPart("Effects");
		float baseY = part.y;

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
			drawGlowPill(graphics, part.x, y, 142, 36, 7, phase, eased);

			String title = formatEffectName(rawName, effect.getAmplifier());
			String duration = formatDuration(effect.getDuration());
			drawRoundFill(graphics, part.x + 7, y + 7, 22, 22, 7, palettePanelInner(eased));
			boolean iconDrawn = false;
			try {
				Identifier sprite = Gui.getMobEffectSprite(holder);
				Identifier spriteFile = Identifier.fromNamespaceAndPath(sprite.getNamespace(), "textures/" + sprite.getPath() + ".png");
				if (client.getResourceManager().getResource(spriteFile).isPresent()) {
					graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, part.x + 10, y + 10, 16, 16);
					iconDrawn = true;
				}
			} catch (RuntimeException ignored) {
				// A missing sprite falls back to a readable abbreviation below.
			}
			if (!iconDrawn) {
				String badge = getInitials(title);
				graphics.drawCenteredString(client.font, badge, part.x + 18, y + 15, withAlpha(TEXT_PRIMARY, eased));
			}
			graphics.drawString(client.font, trimToWidth(client.font, title, 96), part.x + 38, y + 7, withAlpha(TEXT_PRIMARY, eased), false);
			graphics.drawString(client.font, duration, part.x + 38, y + 20, withAlpha(TEXT_MUTED, eased), false);
		}
		effectAppearProgress.keySet().removeIf(k -> !activeKeys.contains(k));
	}

	private void renderTargetHud(Minecraft client, GuiGraphics graphics, float dt) {
		LivingEntity target = lastTarget;
		boolean hasTarget = target != null && target.isAlive() && !target.isRemoved();
		targetAlpha = damp(targetAlpha, hasTarget ? 1.0F : 0.0F, 11.0F, dt);
		damageFlash = damp(damageFlash, 0.0F, 9.5F, dt);

		if (targetAlpha < 0.02F || target == null) return;
		float eased = easeOutCubic(targetAlpha);
		int screenH = client.getWindow().getGuiScaledHeight();
		int w = 286;
		int h = 86;
		HudPart part = hudPart("Target");
		int x = part.x < 0 ? (client.getWindow().getGuiScaledWidth() - w) / 2 : part.x;
		int y = part.y < 0 ? Math.round(screenH - 126 + (1.0F - eased) * 10.0F) : Math.round(part.y + (1.0F - eased) * 10.0F);

		drawUiPanel(graphics, UI_HUD_PANEL, x, y, w, h,
				palettePanelFill(eased), flowAccent(1.4F, 0.78F * eased));
		graphics.fill(x + 12, y + 10, x + 15, y + h - 10, flowAccent(1.1F, eased));

		float hitMix = Math.max(damageFlash, target.hurtTime > 0 ? 0.75F : 0.0F);
		int orbColor = hitMix > 0.05F ? lerpColor(palettePanelInner(1.0F), flowAccent(2.1F, 1.0F), hitMix) : palettePanelInner(1.0F);
		drawCircle(graphics, x + 39, y + 40, 22, withAlpha(flowAccent(1.4F, 0.95F * eased), eased));
		drawCircle(graphics, x + 39, y + 40, 19, withAlpha(orbColor, eased));
		graphics.drawCenteredString(client.font, getInitials(target.getName().getString()), x + 39, y + 35,
				withAlpha(TEXT_PRIMARY, eased));

		int tx = x + 69;
		String targetName = trimToWidth(client.font, target.getName().getString(), w - 88);
		graphics.drawString(client.font, targetName, tx, y + 12, withAlpha(TEXT_PRIMARY, eased), false);

		float hp = Math.max(0.0F, target.getHealth());
		float maxHp = Math.max(1.0F, target.getMaxHealth());
		float absorption = Math.max(0.0F, target.getAbsorptionAmount());
		String hpText = String.format(Locale.ROOT, "%.1f / %.1f ОЗ", hp, maxHp);
		if (absorption > 0.05F) hpText += String.format(Locale.ROOT, "   +%.1f", absorption);
		graphics.drawString(client.font, hpText, tx, y + 29, withAlpha(TEXT_MUTED, eased), false);

		int barX = tx;
		int barY = y + 52;
		int barW = w - 88;
		int barH = 10;
		float hpRatio = Math.min(1.0F, hp / maxHp);
		displayedHpRatio = damp(displayedHpRatio, hpRatio, 10.0F, dt);
		drawUiPanel(graphics, UI_HEALTH_TRACK, barX, barY, barW, barH, withAlpha(palettePanelFill(1.0F), eased), 0x00000000);
		int fillW = Math.round((barW - 2) * displayedHpRatio);
		if (fillW > 0) {
			int leftColor = flowDark(1.0F, 1.0F);
			int rightColor = flowAccent(2.4F, 1.0F);
			drawGradientBar(graphics, barX + 1, barY + 1, fillW, barH - 2, withAlpha(leftColor, eased), withAlpha(rightColor, eased));
		}
		if (absorption > 0.05F) {
			graphics.drawString(client.font, "ПОГЛОЩЕНИЕ", barX, y + 69, withAlpha(flowAccent(2.7F, 1.0F), eased), false);
		}
	}

	private static void drawGlowPill(GuiGraphics graphics, int x, int y, int w, int h, int radius, float phase, float alpha01) {
		if (hasUiTexture(UI_HUD_PANEL)) {
			drawUiPanel(graphics, UI_HUD_PANEL, x, y, w, h, palettePanelFill(alpha01), flowAccent(phase, 0.8F * alpha01));
		} else {
			drawRoundFill(graphics, x - 1, y - 1, w + 2, h + 2, radius + 1, flowAccent(phase + 0.4F, 0.16F * alpha01));
			drawRoundPanel(graphics, x, y, w, h, radius, palettePanelFill(alpha01), flowAccent(phase + 0.35F, 0.78F * alpha01));
			drawRoundFill(graphics, x + radius, y, w - radius * 2, 1, 1, flowAccent(phase + 0.8F, 0.72F * alpha01));
		}
	}

	private static void drawGradientBorder(GuiGraphics graphics, int x, int y, int w, int h, float phase, float alpha01) {
		// Lightweight border: constant draw calls instead of dozens of tiny rectangles per HUD element.
		int top = flowAccent(phase + 0.35F, 0.92F * alpha01);
		int bottom = flowDark(phase + 1.15F, 0.82F * alpha01);
		int side = flowAccent(phase + 1.8F, 0.78F * alpha01);
		graphics.fill(x + 5, y, x + w - 5, y + 1, top);
		graphics.fill(x + 5, y + h - 1, x + w - 5, y + h, bottom);
		graphics.fill(x, y + 5, x + 1, y + h - 5, side);
		graphics.fill(x + w - 1, y + 5, x + w, y + h - 5, side);
	}

	private static void drawSoftPanel(GuiGraphics g, int x, int y, int w, int h, int radius, int fill, int border) {
		drawRoundPanel(g, x, y, w, h, radius, fill, border);
	}

	private static void drawRoundPanel(GuiGraphics g, int x, int y, int w, int h, int radius, int fill, int border) {
		drawRoundFill(g, x, y, w, h, radius, border);
		drawRoundFill(g, x + 1, y + 1, w - 2, h - 2, Math.max(2, radius - 1), fill);
	}

	private static void drawRoundFill(GuiGraphics g, int x, int y, int w, int h, int radius, int color) {
		if (w <= 0 || h <= 0) return;
		int r = Math.max(1, Math.min(radius, Math.min(w / 2, h / 2)));
		g.fill(x + r, y, x + w - r, y + h, color);
		g.fill(x, y + r, x + w, y + h - r, color);
		for (int row = 0; row < r; row++) {
			int dy = r - row;
			int inset = Math.max(0, (int) Math.ceil(r - Math.sqrt((double) r * r - (double) dy * dy)));
			g.fill(x + inset, y + row, x + w - inset, y + row + 1, color);
			g.fill(x + inset, y + h - 1 - row, x + w - inset, y + h - row, color);
		}
	}

	private static void drawCircle(GuiGraphics g, int centerX, int centerY, int radius, int color) {
		for (int dy = -radius; dy <= radius; dy++) {
			int half = (int) Math.floor(Math.sqrt((double) radius * radius - (double) dy * dy));
			g.fill(centerX - half, centerY + dy, centerX + half + 1, centerY + dy + 1, color);
		}
	}

	private static void drawRectBorder(GuiGraphics graphics, int x, int y, int w, int h, int color) {
		graphics.fill(x, y, x + w, y + 1, color);
		graphics.fill(x, y + h - 1, x + w, y + h, color);
		graphics.fill(x, y + 1, x + 1, y + h - 1, color);
		graphics.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
	}

	private static void drawRoundedBar(GuiGraphics graphics, int x, int y, int w, int h, int color) {
		drawRoundFill(graphics, x, y, w, h, Math.max(2, h / 2), color);
	}

	// A continuous gradient: every row is painted edge-to-edge, so the HP bar never looks segmented.
	private static void drawGradientBar(GuiGraphics graphics, int x, int y, int w, int h, int left, int right) {
		if (w <= 0 || h <= 0) return;
		int steps = Math.max(1, Math.min(16, w));
		for (int i = 0; i < steps; i++) {
			int x0 = x + (w * i) / steps;
			int x1 = x + (w * (i + 1)) / steps;
			if (x1 <= x0) continue;
			float t = (i + 0.5F) / steps;
			graphics.fill(x0, y, x1, y + h, lerpColor(left, right, t));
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

	private static String localizedKeyName(int keyCode) {
		String known = switch (keyCode) {
			case GLFW.GLFW_KEY_SPACE -> "ПРОБЕЛ";
			case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> "ENTER";
			case GLFW.GLFW_KEY_TAB -> "TAB";
			case GLFW.GLFW_KEY_ESCAPE -> "ESC";
			case GLFW.GLFW_KEY_BACKSPACE -> "BACKSPACE";
			case GLFW.GLFW_KEY_LEFT_SHIFT -> "ЛЕВЫЙ SHIFT";
			case GLFW.GLFW_KEY_RIGHT_SHIFT -> "ПРАВЫЙ SHIFT";
			case GLFW.GLFW_KEY_LEFT_CONTROL -> "ЛЕВЫЙ CTRL";
			case GLFW.GLFW_KEY_RIGHT_CONTROL -> "ПРАВЫЙ CTRL";
			case GLFW.GLFW_KEY_LEFT_ALT -> "ЛЕВЫЙ ALT";
			case GLFW.GLFW_KEY_RIGHT_ALT -> "ПРАВЫЙ ALT";
			case GLFW.GLFW_KEY_CAPS_LOCK -> "CAPS LOCK";
			case GLFW.GLFW_KEY_INSERT -> "INSERT";
			case GLFW.GLFW_KEY_DELETE -> "DELETE";
			case GLFW.GLFW_KEY_HOME -> "HOME";
			case GLFW.GLFW_KEY_END -> "END";
			case GLFW.GLFW_KEY_PAGE_UP -> "PAGE UP";
			case GLFW.GLFW_KEY_PAGE_DOWN -> "PAGE DOWN";
			case GLFW.GLFW_KEY_UP -> "СТРЕЛКА ВВЕРХ";
			case GLFW.GLFW_KEY_DOWN -> "СТРЕЛКА ВНИЗ";
			case GLFW.GLFW_KEY_LEFT -> "СТРЕЛКА ВЛЕВО";
			case GLFW.GLFW_KEY_RIGHT -> "СТРЕЛКА ВПРАВО";
			default -> null;
		};
		if (known != null) return known;
		String name = GLFW.glfwGetKeyName(keyCode, 0);
		return name == null ? "КЛАВИША " + keyCode : name.toUpperCase(Locale.ROOT);
	}

	private static String displaySwapNote(String value) {
		return switch (value) {
			case "IDLE", "ОЖИДАНИЕ" -> "ОЖИДАНИЕ";
			case "NO ITEM", "НЕТ ПРЕДМЕТА" -> "НЕТ ПРЕДМЕТА";
			case "EMPTY", "ПУСТО" -> "ПУСТО";
			default -> value;
		};
	}

	private static String hudDisplayName(String id) {
		return switch (id) {
			case "Watermark" -> "Watermark";
			case "Swap" -> "Swap Status";
			case "Combo" -> "Combo";
			case "Effects" -> "Potions";
			case "Target" -> "Target HUD";
			case "Keybinds" -> "Keybinds";
			default -> id;
		};
	}

	private static String formatEffectName(String path, int amp) {
		String base = switch (path) {
			case "speed" -> "Speed";
			case "slowness" -> "Slowness";
			case "haste" -> "Haste";
			case "mining_fatigue" -> "Mining Fatigue";
			case "strength" -> "Strength";
			case "instant_health" -> "Instant Health";
			case "instant_damage" -> "Instant Damage";
			case "jump_boost" -> "Jump Boost";
			case "nausea" -> "Nausea";
			case "regeneration" -> "Regeneration";
			case "resistance" -> "Resistance";
			case "fire_resistance" -> "Fire Resistance";
			case "water_breathing" -> "Water Breathing";
			case "invisibility" -> "Invisibility";
			case "blindness" -> "Blindness";
			case "night_vision" -> "Night Vision";
			case "hunger" -> "Hunger";
			case "weakness" -> "Weakness";
			case "poison" -> "Poison";
			case "wither" -> "Wither";
			case "health_boost" -> "Health Boost";
			case "absorption" -> "Absorption";
			case "saturation" -> "Saturation";
			case "glowing" -> "Glowing";
			case "levitation" -> "Levitation";
			case "luck" -> "Luck";
			case "unluck" -> "Bad Luck";
			case "slow_falling" -> "Slow Falling";
			case "conduit_power" -> "Conduit Power";
			case "dolphins_grace" -> "Dolphin's Grace";
			case "bad_omen" -> "Bad Omen";
			case "hero_of_the_village" -> "Hero of the Village";
			case "darkness" -> "Darkness";
			case "trial_omen" -> "Trial Omen";
			case "raid_omen" -> "Raid Omen";
			case "wind_charged" -> "Wind Charged";
			case "weaving" -> "Weaving";
			case "oozing" -> "Oozing";
			case "infested" -> "Infested";
			case "breath_of_the_nautilus" -> "Breath of the Nautilus";
			default -> "Effect";
		};
		if (amp <= 0) return base;
		String level = switch (amp + 1) {
			case 2 -> "II";
			case 3 -> "III";
			case 4 -> "IV";
			case 5 -> "V";
			case 6 -> "VI";
			default -> Integer.toString(amp + 1);
		};
		return base + " " + level;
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
		String ellipsis = "...";
		int allowed = Math.max(0, maxWidth - font.width(ellipsis));
		return font.substrByWidth(Component.literal(text), allowed).getString() + ellipsis;
	}

	public static class HudEditorScreen extends Screen {
		private String selected = null;
		private int dragX, dragY;
		private final Screen parent;
		private final String[] ids = {"Watermark", "Swap", "Combo", "Effects", "Target", "Keybinds"};

		protected HudEditorScreen(Screen parent) {
			super(Component.literal("SILENT • Редактор интерфейса"));
			this.parent = parent;
		}

		@Override
		protected void init() {
			HudPart target = hudPart("Target");
			if (target.x < 0) target.x = (width - 286) / 2;
			if (target.y < 0) target.y = height - 126;
			HudPart keybinds = hudPart("Keybinds");
			if (keybinds.x < 0) keybinds.x = Math.max(8, width - 192);
		}

		private int previewWidth(String id) {
			return switch (id) {
				case "Watermark" -> 236;
				case "Swap" -> 220;
				case "Combo" -> 132;
				case "Effects" -> 164;
				case "Keybinds" -> 184;
				default -> 286;
			};
		}

		private int previewHeight(String id) {
			if (id.equals("Effects")) {
				Minecraft client = Minecraft.getInstance();
				int count = client.player == null ? 1 : Math.max(1, Math.min(6, client.player.getActiveEffects().size()));
				return count * 40;
			}
			if (id.equals("Keybinds")) {
				int count = 1; // HUD Toggle state is always represented while Keybinds is enabled.
				if (showWatermark) count++;
				if (showPotions) count++;
				if (showTargetHud) count++;
				if (showCombo) count++;
				if (showSwapStatus) count++;
				if (soundOnToggle) count++;
				if (airHelperEnabled) count++;
				if (pearlReturnSlot) count++;
				if (bindTrapEnabled) count++;
				if (bindDesorEnabled) count++;
				if (bindPlastEnabled) count++;
				if (bindExtraFtEnabled) count++;
				if (showKeybinds) count++;
				return Math.max(34, Math.min(14, count) * 34);
			}
			return id.equals("Target") ? 86 : 24;
		}

		private void drawPreview(GuiGraphics g, String id, HudPart part) {
			int x = part.x;
			int y = part.y;
			int w = previewWidth(id);
			int h = previewHeight(id);
			boolean active = id.equals(selected);
			beginHudScale(g, part);
			if (!id.equals("Effects") && !id.equals("Keybinds")) {
				drawUiPanel(g, UI_HUD_PANEL, x, y, w, h, palettePanelFill(0.96F),
						active ? flowAccent(1.0F, 1.0F) : flowAccent(0.6F, 0.75F));
			}
			switch (id) {
				case "Watermark" -> g.drawString(font, "SILENT   /   PLAYER   /   12:48", x + 10, y + 8, TEXT_PRIMARY, false);
				case "Swap" -> g.drawString(font, "SWAP STATUS   /   ITEM", x + 10, y + 8, TEXT_PRIMARY, false);
				case "Combo" -> g.drawString(font, "COMBO   5x", x + 10, y + 8, TEXT_PRIMARY, false);
				case "Effects" -> {
					Minecraft client = Minecraft.getInstance();
					List<MobEffectInstance> effects = client.player == null ? List.of() : new ArrayList<>(client.player.getActiveEffects());
					int count = Math.max(1, Math.min(6, effects.size()));
					for (int i = 0; i < count; i++) {
						int cy = y + i * 40;
						drawUiPanel(g, UI_HUD_PANEL, x, cy, 142, 36, palettePanelFill(0.96F), flowAccent(i * 0.55F, active ? 1.0F : 0.75F));
						drawCircle(g, x + 20, cy + 18, 12, palettePanelInner(0.95F));
						String title = i < effects.size() ? formatEffectName(effects.get(i).getEffect().unwrapKey().map(key -> key.identifier().getPath()).orElse("effect"), effects.get(i).getAmplifier()) : "Сила II";
						String duration = i < effects.size() ? formatDuration(effects.get(i).getDuration()) : "2:34";
						if (i < effects.size()) {
							try { g.blitSprite(RenderPipelines.GUI_TEXTURED, Gui.getMobEffectSprite(effects.get(i).getEffect()), x + 10, cy + 8, 20, 20); }
							catch (RuntimeException ignored) { g.drawCenteredString(font, "P", x + 20, cy + 14, TEXT_PRIMARY); }
						} else g.drawCenteredString(font, "P", x + 20, cy + 14, TEXT_PRIMARY);
						g.drawString(font, trimToWidth(font, title, 96), x + 39, cy + 7, TEXT_PRIMARY, false);
						g.drawString(font, duration, x + 39, cy + 20, TEXT_MUTED, false);
					}
				}
				case "Target" -> {
					drawCircle(g, x + 39, y + 40, 21, flowAccent(1.2F, 0.95F));
					drawCircle(g, x + 39, y + 40, 18, palettePanelInner(1.0F));
					g.drawCenteredString(font, "ЦЕЛЬ", x + 39, y + 35, TEXT_PRIMARY);
					g.drawString(font, "Player", x + 69, y + 12, TEXT_PRIMARY, false);
					g.drawString(font, "18,0 / 20,0 ОЗ", x + 69, y + 29, TEXT_MUTED, false);
					drawUiPanel(g, UI_HEALTH_TRACK, x + 69, y + 52, w - 88, 10, palettePanelFill(1.0F), 0x00000000);
					drawGradientBar(g, x + 70, y + 53, w - 91, 8, flowDark(1.0F, 1.0F), flowAccent(2.4F, 1.0F));
				}
				case "Keybinds" -> {
					String[] preview = {"Watermark", "Potions", "Target HUD", "Toggle Sound"};
					for (int i = 0; i < preview.length; i++) {
						int cy = y + i * 34;
						drawUiPanel(g, UI_HUD_PANEL, x, cy, 184, 30, palettePanelFill(0.96F), flowAccent(i * 0.45F, active ? 1.0F : 0.72F));
						g.drawString(font, preview[i], x + 10, cy + 5, TEXT_PRIMARY, false);
						g.drawString(font, "Активная функция", x + 10, cy + 17, TEXT_MUTED, false);
					}
				}
			}
			if (active) {
				drawRoundPanel(g, x - 3, y - 3, w + 6, h + 6, id.equals("Target") ? 12 : 8, 0x00000000, flowAccent(1.7F, 1.0F));
				drawCircle(g, x + w - 5, y + 5, 5, flowAccent(2.0F, 1.0F));
			}
			endHudScale(g);
		}

		@Override
		public void render(GuiGraphics g, int mx, int my, float pt) {
			// Keep the opened chat visible underneath the editor; J opens this editor from chat.
			if (parent != null) parent.render(g, mx, my, pt);
			g.fill(0, 0, width, height, withAlpha(0xFF050607, 0.48F));
			drawUiPanel(g, UI_WINDOW, 12, 12, 310, 50, palettePanelFill(0.94F), flowAccent(0.4F, 0.85F));
			g.drawString(font, "SILENT  /  РЕДАКТОР ИНТЕРФЕЙСА", 27, 22, TEXT_PRIMARY, false);
			g.drawString(font, "ЗАЖМИ ЛКМ И ПЕРЕТАСКИВАЙ   /   КОЛЕСО МЕНЯЕТ РАЗМЕР", 27, 38, TEXT_MUTED, false);

			for (String id : ids) drawPreview(g, id, hudPart(id));

			String selectedText = selected == null ? "Выбери элемент интерфейса" : hudDisplayName(selected) + "  •  " + Math.round(hudPart(selected).scale * 100.0F) + "%";
			drawUiPanel(g, UI_FOOTER, 12, height - 48, 310, 34, palettePanelFill(0.92F), flowAccent(1.1F, 0.65F));
			g.drawString(font, selectedText, 25, height - 36, TEXT_PRIMARY, false);
			g.drawCenteredString(font, "ЛКМ - ПЕРЕМЕЩЕНИЕ     |     КОЛЕСО - РАЗМЕР     |     R - СБРОС     |     ESC - ВЫХОД", width / 2, height - 18, 0xFFE8EAF4);
			super.render(g, mx, my, pt);
		}

		@Override
		public boolean mouseClicked(MouseButtonEvent e, boolean dbl) {
			if (e.button() != 0) return super.mouseClicked(e, dbl);
			for (int i = ids.length - 1; i >= 0; i--) {
				String id = ids[i];
				HudPart part = hudPart(id);
				int w = Math.round(previewWidth(id) * part.scale);
				int h = Math.round(previewHeight(id) * part.scale);
				if (e.x() >= part.x - 3 && e.x() <= part.x + w + 3 && e.y() >= part.y - 3 && e.y() <= part.y + h + 3) {
					selected = id;
					dragX = (int) e.x() - part.x;
					dragY = (int) e.y() - part.y;
					return true;
				}
			}
			selected = null;
			return true;
		}

		@Override
		public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
			if (selected != null) {
				HudPart part = hudPart(selected);
				int w = Math.round(previewWidth(selected) * part.scale);
				int h = Math.round(previewHeight(selected) * part.scale);
				part.x = Math.max(0, Math.min(width - w, (int) e.x() - dragX));
				part.y = Math.max(0, Math.min(height - h, (int) e.y() - dragY));
				return true;
			}
			return super.mouseDragged(e, dx, dy);
		}

		@Override
		public boolean mouseReleased(MouseButtonEvent e) {
			saveConfigIfChanged();
			return super.mouseReleased(e);
		}

		@Override
		public boolean mouseScrolled(double x, double y, double sx, double sy) {
			if (selected != null && sy != 0) {
				HudPart part = hudPart(selected);
				part.scale = Math.max(0.55F, Math.min(2.4F, part.scale + (sy > 0 ? 0.05F : -0.05F)));
				saveConfigIfChanged();
				return true;
			}
			return super.mouseScrolled(x, y, sx, sy);
		}

		@Override
		public boolean keyPressed(KeyEvent e) {
			if (e.key() == GLFW.GLFW_KEY_ESCAPE) { onClose(); return true; }
			if (e.key() == GLFW.GLFW_KEY_R && selected != null) {
				hudPart(selected).scale = 1.0F;
				saveConfigIfChanged();
				return true;
			}
			return super.keyPressed(e);
		}

		@Override
		public void onClose() {
			saveConfigIfChanged();
			if (minecraft != null) minecraft.setScreen(parent);
		}
	}

	public static class SilentMenuScreen extends Screen {
		private enum Tab {
			HUD("HUD"), FUNTIME("UTILITIES"), BINDS("KEYBINDS"), THEMES("THEMES");
			final String label;
			Tab(String label) { this.label = label; }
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

		private int panelWidth() { return Math.max(1, Math.min(540, width - 32)); }
		private int panelHeight() { return Math.max(1, Math.min(360, height - 32)); }
		private int panelLeft() { return (width - panelWidth()) / 2; }
		private int panelTop() { return (height - panelHeight()) / 2; }
		private int sidebarWidth() { return Math.min(162, Math.max(108, Math.round(panelWidth() * 0.29F))); }
		private int contentX() { return panelLeft() + sidebarWidth() + 22; }

		@Override
		protected void init() {
			clearWidgets();
			int left = panelLeft();
			int top = panelTop();
			int sx = contentX();
			searchBox = new EditBox(font, sx, top + 17, Math.max(130, panelWidth() - sidebarWidth() - 190), 23, Component.literal("Поиск по функциям"));
			searchBox.setHint(Component.literal("Найти настройку..."));
			searchBox.setBordered(false);
			addRenderableWidget(searchBox);
			customColorABox = new EditBox(font, sx, top + 103, 76, 21, Component.literal("Цвет 1"));
			customColorABox.setMaxLength(7);
			customColorABox.setBordered(false);
			customColorABox.setValue(String.format("#%06X", customColorA & 0xFFFFFF));
			customColorABox.setVisible(false);
			addRenderableWidget(customColorABox);
			customColorBBox = new EditBox(font, sx + 82, top + 103, 76, 21, Component.literal("Цвет 2"));
			customColorBBox.setMaxLength(7);
			customColorBBox.setBordered(false);
			customColorBBox.setValue(String.format("#%06X", customColorB & 0xFFFFFF));
			customColorBBox.setVisible(false);
			addRenderableWidget(customColorBBox);
		}

		@Override
		public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
			if (super.mouseClicked(event, doubleClick)) return true;
			if (event.button() != 0) return false;
			double mx = event.x();
			double my = event.y();
			int left = panelLeft();
			int top = panelTop();
			int panelH = panelHeight();
			int exitY = top + panelH - 31;
			if (mx >= left + 17 && mx <= left + sidebarWidth() - 17 && my >= exitY && my <= exitY + 26) {
				onClose();
				return true;
			}
			if (activeTab == Tab.THEMES) {
				int ax = contentX() + 164;
				int ay = top + 103;
				if (mx >= ax && mx <= ax + 70 && my >= ay && my <= ay + 22) {
					try {
						customColorA = 0xFF000000 | Integer.parseInt(customColorABox.getValue().replace("#", ""), 16);
						customColorB = 0xFF000000 | Integer.parseInt(customColorBBox.getValue().replace("#", ""), 16);
						customColorsEnabled = true;
						saveConfigIfChanged();
					} catch (NumberFormatException ignored) { }
					return true;
				}
			}
			for (CardRect tab : tabRects) {
				if (mx >= tab.x && mx <= tab.x + tab.w && my >= tab.y && my <= tab.y + tab.h) {
					tab.action.run();
					saveConfigIfChanged();
					return true;
				}
			}
			for (CardRect card : cards) {
				if (mx >= card.x && mx <= card.x + card.w && my >= card.y && my <= card.y + card.h) {
					card.action.run();
					saveConfigIfChanged();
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
					if (km != null) km.setKey(InputConstants.Type.KEYSYM.getOrCreate(event.key()));
					saveConfigIfChanged();
				}
				listeningBind = null;
				return true;
			}
			return super.keyPressed(event);
		}

		@Override
		public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
			if (scrollY != 0) {
				targetScroll = Math.max(0.0F, targetScroll - (float) scrollY * 60.0F);
				return true;
			}
			return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
		}

		@Override
		public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
			float dt = frameDeltaSec();
			tickFlowClock(dt);
			openProgress = damp(openProgress, 1.0F, 13.0F, dt);
			smoothScroll = damp(smoothScroll, targetScroll, 15.0F, dt);
			float a = easeOutCubic(openProgress);
			g.fill(0, 0, width, height, withAlpha(0xFF050607, 0.94F * a));
			if (hasUiTexture(UI_BACKDROP)) g.blit(UI_BACKDROP, 0, 0, width, height, 0.0F, 1.0F, 0.0F, 1.0F);

			int panelW = panelWidth();
			int panelH = panelHeight();
			int left = panelLeft();
			int top = Math.round(panelTop() + (1.0F - a) * 13.0F);
			int sideW = sidebarWidth();
			int cx = left + sideW + 22;

			// Monochrome skin: graphite surfaces, silver edges and a recessed navigation rail.
			drawRoundPanel(g, left, top, panelW, panelH, 12, palettePanelFill(0.98F * a), flowAccent(0.35F, 0.72F * a));
			drawRoundPanel(g, left + 8, top + 8, sideW + 5, panelH - 16, 9, palettePanelInner(0.98F * a), flowAccent(0.35F, 0.45F * a));
			g.fill(left + sideW + 13, top + 22, left + sideW + 14, top + panelH - 22, flowDark(0.85F, 0.32F * a));
			drawUiStretch(g, UI_LOGO_TILE, left + 20, top + 20, 43, 43, flowDark(0.2F, a), flowAccent(0.4F, a), 9);
			drawUiIcon(g, UI_ICON_BRAND, left + 29, top + 29, 26);
			g.drawString(font, "SILENT", left + 73, top + 24, TEXT_PRIMARY, false);
			g.drawString(font, "CLIENT INTERFACE", left + 73, top + 42, withAlpha(TEXT_MUTED, a), false);

			// Sidebar categories.
			tabRects.clear();
			int navY = top + 88;
			g.drawString(font, "SECTIONS", left + 22, navY - 17, withAlpha(TEXT_MUTED, 0.82F * a), false);
			for (Tab tab : Tab.values()) {
				boolean active = tab == activeTab;
				int ty = navY;
				if (active) tabIndicatorY = tabIndicatorY == 0.0F ? ty : damp(tabIndicatorY, ty, 17.0F, dt);
				tabRects.add(new CardRect(left + 17, ty, sideW - 34, 34, () -> {
					activeTab = tab;
					targetScroll = 0.0F;
					smoothScroll = 0.0F;
					listeningBind = null;
				}, tab.label, "", "", active));
				navY += 36;
			}
			drawRoundPanel(g, left + 17, Math.round(tabIndicatorY), sideW - 34, 34, 7, flowDark(0.45F, 0.78F * a), flowAccent(0.7F, 0.65F * a));
			for (CardRect tab : tabRects) {
				boolean hover = mouseX >= tab.x && mouseX <= tab.x + tab.w && mouseY >= tab.y && mouseY <= tab.y + tab.h;
				int color = tab.active ? TEXT_PRIMARY : (hover ? flowAccent(0.2F, a) : TEXT_MUTED);
				Identifier navIcon = switch (tab.title) {
					case "HUD" -> UI_ICON_HUD;
					case "UTILITIES" -> UI_ICON_FUNTIME;
					case "KEYBINDS" -> UI_ICON_BINDS;
					case "THEMES" -> UI_ICON_THEMES;
					default -> UI_ICON_HUD;
				};
				drawUiIcon(g, navIcon, tab.x + 11, tab.y + 8, 18);
				g.drawString(font, tab.title, tab.x + 39, tab.y + 12, color, false);
			}

			// Sidebar footer.
			int footerY = top + panelH - 78;
			drawRoundPanel(g, left + 17, footerY, sideW - 34, 45, 7, palettePanelInner(0.88F * a), flowAccent(1.1F, 0.45F * a));
			g.drawString(font, "SHIFT", left + 29, footerY + 8, flowAccent(0.4F, a), false);
			g.drawString(font, "ОТКРЫТЬ МЕНЮ", left + 83, footerY + 9, TEXT_MUTED, false);
			g.drawString(font, "J", left + 29, footerY + 24, flowAccent(1.2F, a), false);
			g.drawString(font, "РЕДАКТОР ИНТЕРФЕЙСА", left + 83, footerY + 25, TEXT_MUTED, false);
			int exitY = top + panelH - 31;
			drawRoundPanel(g, left + 17, exitY, sideW - 34, 26, 6, palettePanelFill(0.96F * a), flowAccent(0.8F, 0.28F * a));
			g.drawString(font, "ЗАКРЫТЬ МЕНЮ", left + 29, exitY + 8, withAlpha(TEXT_MUTED, a), false);

			// Header, current section and search.
			String header = switch (activeTab) {
				case HUD -> "HUD WIDGETS";
				case FUNTIME -> "FUNTIME TOOLS";
				case BINDS -> "KEYBINDS";
				case THEMES -> "APPEARANCE";
			};
			g.drawString(font, header, cx, top + 55, TEXT_PRIMARY, false);
			g.drawString(font, "Настраивай функции и внешний вид клиента", cx, top + 69, TEXT_MUTED, false);
			if (searchBox != null) {
				searchBox.setX(cx + panelW - sideW - 210);
				searchBox.setY(top + 23);
				searchBox.setWidth(Math.max(90, Math.min(180, panelW - sideW - 72)));
				drawRoundPanel(g, searchBox.getX(), searchBox.getY(), searchBox.getWidth(), searchBox.getHeight(), 6, palettePanelFill(0.96F * a), flowAccent(0.7F, 0.75F * a));
			}

			boolean themes = activeTab == Tab.THEMES;
			if (customColorABox != null) customColorABox.setVisible(themes);
			if (customColorBBox != null) customColorBBox.setVisible(themes);
			if (themes) {
				g.drawString(font, "CUSTOM PALETTE", cx, top + 87, withAlpha(TEXT_MUTED, a), false);
				customColorABox.setX(cx);
				customColorABox.setY(top + 103);
				customColorBBox.setX(cx + 82);
				customColorBBox.setY(top + 103);
				drawRoundPanel(g, cx, top + 103, 76, 21, 5, palettePanelFill(0.96F * a), flowAccent(0.7F, 0.75F * a));
				drawRoundPanel(g, cx + 82, top + 103, 76, 21, 5, palettePanelFill(0.96F * a), flowAccent(0.7F, 0.75F * a));
				drawRoundPanel(g, cx + 164, top + 103, 58, 22, 5, flowDark(0.4F, 0.9F * a), flowAccent(0.5F, 0.8F * a));
				g.drawCenteredString(font, "APPLY", cx + 193, top + 110, TEXT_PRIMARY);
				drawRoundPanel(g, cx + 230, top + 103, 20, 22, 6, customColorA, flowAccent(0.3F, a));
				drawRoundPanel(g, cx + 256, top + 103, 20, 22, 6, customColorB, flowAccent(1.1F, a));
			}

			cards.clear();
			String query = searchBox == null ? "" : searchBox.getValue().trim().toLowerCase(Locale.ROOT);
			int contentY = top + (themes ? 142 : 91);
			int gap = 11;
			int contentW = Math.max(110, panelW - sideW - 42);
			int columns = contentW >= 440 ? 2 : 1; // keep readable full-width cards on compact 540px menus
			int cardW = columns == 2 ? (contentW - gap) / 2 : contentW;
			int cardH = 58;
			List<CardRect> definitions = buildDefinitions(cx, contentY, cardW, cardH, gap, query, columns);
			int rows = (definitions.size() + columns - 1) / columns;
			int clipTop = contentY;
			int clipBottom = top + panelH - 24; // keep a clean bottom inset above the window edge
			int visibleH = Math.max(1, clipBottom - clipTop);
			int maxScroll = Math.max(0, rows * (cardH + gap) - visibleH);
			targetScroll = Math.min(targetScroll, maxScroll);

			g.enableScissor(cx, clipTop, left + panelW - 14, clipBottom);
			for (CardRect def : definitions) {
				int y = def.y - Math.round(smoothScroll);
				boolean hover = mouseX >= def.x && mouseX <= def.x + def.w && mouseY >= y && mouseY <= y + def.h
						&& mouseY >= clipTop && mouseY <= clipBottom;
				int bg = def.active ? palettePanelInner(0.94F * a) : palettePanelFill(0.94F * a);
				int border = def.active ? flowAccent(0.8F, 0.86F * a) : withAlpha(hover ? flowAccent(0.25F, 0.38F) : 0x667A818A, a);
				Identifier cardTexture = def.active ? UI_MODULE_ACTIVE : (hover ? UI_MODULE_HOVER : UI_MODULE);
				drawRoundPanel(g, def.x, y, def.w, def.h, 7, bg, border);
				if (def.active) drawRoundFill(g, def.x + 7, y + 10, 2, def.h - 20, 1, flowAccent(0.45F, 0.92F * a));
				int badgeW = def.badge.isEmpty() ? 0 : Math.max(46, font.width(def.badge) + 20);
				int textW = Math.max(24, def.w - badgeW - (badgeW == 0 ? 28 : 48));
				g.drawString(font, trimToWidth(font, def.title, textW), def.x + 18, y + 11, TEXT_PRIMARY, false);
				g.drawString(font, trimToWidth(font, def.sub, textW), def.x + 18, y + 34, TEXT_MUTED, false);
				if (!def.badge.isEmpty()) {
					Identifier badgeTexture = def.active ? UI_BADGE_ON : UI_BADGE;
					drawRoundPanel(g, def.x + def.w - badgeW - 12, y + 10, badgeW, 22, 5,
							def.active ? flowDark(0.65F, 0.88F * a) : palettePanelFill(0.92F * a),
							def.active ? flowAccent(0.7F, 0.7F * a) : flowAccent(0.85F, 0.24F * a));
					g.drawCenteredString(font, def.badge, def.x + def.w - badgeW / 2 - 12, y + 17,
							def.active ? TEXT_PRIMARY : TEXT_MUTED);
				}
				if (y + def.h > clipTop && y < clipBottom) {
					cards.add(new CardRect(def.x, Math.max(y, clipTop), def.w, Math.min(y + def.h, clipBottom) - Math.max(y, clipTop), def.action, def.title, def.sub, def.badge, def.active));
				}
			}
			g.disableScissor();
			super.render(g, mouseX, mouseY, partialTick);
		}

		private List<CardRect> buildDefinitions(int x, int y, int w, int h, int gap, String q, int columns) {
			List<Object[]> entries = new ArrayList<>();
			if (activeTab == Tab.HUD || !q.isEmpty()) {
				entries.add(new Object[]{"HUD Editor", "Перемещай и меняй размер каждого элемента", "ОТКРЫТЬ", false, (Runnable) () -> this.minecraft.setScreen(new HudEditorScreen(this))});
				entries.add(new Object[]{"Watermark", "Показывает название клиента, ник, UID и время", showWatermark ? "ВКЛ" : "ВЫКЛ", showWatermark, (Runnable) () -> showWatermark = !showWatermark});
				entries.add(new Object[]{"Swap Status", "Показывает выбранный режим замены предметов", showSwapStatus ? "ВКЛ" : "ВЫКЛ", showSwapStatus, (Runnable) () -> showSwapStatus = !showSwapStatus});
				entries.add(new Object[]{"Potions", "Отображает активные эффекты и время действия", showPotions ? "ВКЛ" : "ВЫКЛ", showPotions, (Runnable) () -> showPotions = !showPotions});
				entries.add(new Object[]{"Target HUD", "Показывает имя цели и плавную шкалу здоровья", showTargetHud ? "ВКЛ" : "ВЫКЛ", showTargetHud, (Runnable) () -> showTargetHud = !showTargetHud});
				entries.add(new Object[]{"Combo", "Показывает счётчик последовательных попаданий", showCombo ? "ВКЛ" : "ВЫКЛ", showCombo, (Runnable) () -> showCombo = !showCombo});
				entries.add(new Object[]{"Color Flow", "Плавно меняет акцентные цвета интерфейса", colorFlowEnabled ? "ВКЛ" : "ВЫКЛ", colorFlowEnabled, (Runnable) () -> colorFlowEnabled = !colorFlowEnabled});
				entries.add(new Object[]{"Animation Speed", "Настраивает скорость смены оттенков", flowSpeedLabel(), colorFlowEnabled, (Runnable) ExampleMod::cycleFlowSpeed});
				entries.add(new Object[]{"Toggle Sound", "Включает звуковой сигнал при переключении", soundOnToggle ? "ВКЛ" : "ВЫКЛ", soundOnToggle, (Runnable) () -> soundOnToggle = !soundOnToggle});
				entries.add(new Object[]{"Keybinds", "Показывает карточки включённых функций и настроек", showKeybinds ? "ВКЛ" : "ВЫКЛ", showKeybinds, (Runnable) () -> showKeybinds = !showKeybinds});
			}
			if (activeTab == Tab.FUNTIME || !q.isEmpty()) {
				entries.add(new Object[]{"Air Indicator", "Показывает состояние игрока в воздухе без автоударов", airHelperEnabled ? "ВКЛ" : "ВЫКЛ", airHelperEnabled, (Runnable) () -> { airHelperEnabled = !airHelperEnabled; resetAirHelperState(); }});
				entries.add(new Object[]{"Item Swap Mode", "Выбери режим замены предметов", activeSwapMode.label, true, (Runnable) ExampleMod::cycleSwapMode});
				entries.add(new Object[]{"Pearl Slot Return", "Возвращает предыдущий слот после броска жемчуга", pearlReturnSlot ? "ВКЛ" : "ВЫКЛ", pearlReturnSlot, (Runnable) () -> pearlReturnSlot = !pearlReturnSlot});
				entries.add(new Object[]{"Trap Bind", "Разрешает использование предмета по назначенной клавише", bindTrapEnabled ? "ВКЛ" : "ВЫКЛ", bindTrapEnabled, (Runnable) () -> bindTrapEnabled = !bindTrapEnabled});
				entries.add(new Object[]{"Disorient Bind", "Разрешает использование предмета по назначенной клавише", bindDesorEnabled ? "ВКЛ" : "ВЫКЛ", bindDesorEnabled, (Runnable) () -> bindDesorEnabled = !bindDesorEnabled});
				entries.add(new Object[]{"Plast Bind", "Разрешает использование предмета по назначенной клавише", bindPlastEnabled ? "ВКЛ" : "ВЫКЛ", bindPlastEnabled, (Runnable) () -> bindPlastEnabled = !bindPlastEnabled});
				entries.add(new Object[]{"Extra FT Item", "Разрешает дополнительный предмет по назначенной клавише", bindExtraFtEnabled ? "ВКЛ" : "ВЫКЛ", bindExtraFtEnabled, (Runnable) () -> bindExtraFtEnabled = !bindExtraFtEnabled});
			}
			if (activeTab == Tab.BINDS || !q.isEmpty()) {
				for (BindSlot slot : BindSlot.values()) {
					boolean waiting = listeningBind == slot;
					String keyName = waiting ? "НАЖМИ КЛАВИШУ" : localizedKeyName(slot.keyCode);
					entries.add(new Object[]{slot.title, slot.description, keyName.toUpperCase(Locale.ROOT), waiting, (Runnable) () -> listeningBind = slot});
				}
			}
			if (activeTab == Tab.THEMES || !q.isEmpty()) {
				entries.add(new Object[]{"Custom Colors", "Использовать два собственных оттенка во всём интерфейсе", customColorsEnabled ? "ВКЛ" : "ВЫКЛ", customColorsEnabled, (Runnable) () -> customColorsEnabled = !customColorsEnabled});
				for (ThemeMode theme : ThemeMode.values()) {
					entries.add(new Object[]{theme.name().replace('_', ' '), theme.label, activeTheme == theme ? "ВЫБРАНО" : "ВЫБРАТЬ", activeTheme == theme, (Runnable) () -> activeTheme = theme});
				}
			}
			List<CardRect> out = new ArrayList<>();
			int index = 0;
			for (Object[] entry : entries) {
				String title = (String) entry[0];
				String sub = (String) entry[1];
				if (!q.isEmpty() && !title.toLowerCase(Locale.ROOT).contains(q) && !sub.toLowerCase(Locale.ROOT).contains(q)) continue;
				int col = index % columns;
				int row = index / columns;
				int cx = x + col * (w + gap);
				int cy = y + row * (h + gap);
				out.add(new CardRect(cx, cy, w, h, (Runnable) entry[4], title, sub, (String) entry[2], (Boolean) entry[3]));
				index++;
			}
			return out;
		}

		@Override
		public void onClose() {
			saveConfigIfChanged();
			if (minecraft != null) minecraft.setScreen(parent);
		}
	}

}
