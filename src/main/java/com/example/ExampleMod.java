package com.example.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;

public class ExampleModClient implements ClientModInitializer {
    private enum Bind {
        MENU("Меню", GLFW.GLFW_KEY_RIGHT_SHIFT),
        AIR_HELPER("Air Helper", GLFW.GLFW_KEY_H),
        AUTO_SWAP("AutoSwap", GLFW.GLFW_KEY_R),
        PEARL("Перл", GLFW.GLFW_KEY_GRAVE_ACCENT),
        TRAP("Трапка", GLFW.GLFW_KEY_Z),
        DESOR("Дезориент", GLFW.GLFW_KEY_X),
        PLAST("Пласт", GLFW.GLFW_KEY_C),
        EXTRA("FT Extra", GLFW.GLFW_KEY_B);

        final String title;
        int key;
        Bind(String title, int key) { this.title = title; this.key = key; }
    }

    private enum SwapMode {
        TALISMAN_SPHERE("Талисман <-> Сфера"),
        TALISMAN_TALISMAN("Талисман <-> Талисман"),
        SPHERE_SPHERE("Сфера <-> Сфера");
        final String title;
        SwapMode(String title) { this.title = title; }
    }

    private static final Map<Bind, KeyMapping> KEY_MAPPINGS = new EnumMap<>(Bind.class);
    private static final Map<Bind, Boolean> WAS_DOWN = new EnumMap<>(Bind.class);
    private static final Path CONFIG = FabricLoader.getInstance().getConfigDir().resolve("silent-minimal.properties");

    private static SwapMode swapMode = SwapMode.TALISMAN_SPHERE;
    private static boolean airHelperEnabled;
    private static boolean pearlReturnSlot = true;
    private static boolean trapEnabled = true;
    private static boolean desorEnabled = true;
    private static boolean plastEnabled = true;
    private static boolean extraEnabled = true;
    private static int airCooldown;
    private static boolean airHitThisFall;
    private static Bind listening;

    @Override
    public void onInitializeClient() {
        for (Bind bind : Bind.values()) {
            KeyMapping mapping = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                    "key.silent." + bind.name().toLowerCase(Locale.ROOT),
                    InputConstants.Type.KEYSYM, bind.key, KeyMapping.Category.MISC));
            KEY_MAPPINGS.put(bind, mapping);
            WAS_DOWN.put(bind, false);
        }
        loadConfig();
        saveConfig();
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.screen != null) return;

            if (triggered(client, Bind.MENU) && client.screen == null) {
                client.setScreen(new BindMenuScreen());
            }
            if (triggered(client, Bind.AIR_HELPER)) {
                airHelperEnabled = !airHelperEnabled;
                resetAirHelper();
                message(client, "Air Helper: " + (airHelperEnabled ? "ON" : "OFF"));
                saveConfig();
            }
            if (triggered(client, Bind.AUTO_SWAP)) performAutoSwap(client);
            if (triggered(client, Bind.PEARL)) usePearl(client);
            if (triggered(client, Bind.TRAP) && trapEnabled) useFunTimeItem(client, "трап", "trap", "огнебор");
            if (triggered(client, Bind.DESOR) && desorEnabled) useFunTimeItem(client, "дез", "дезориент", "disorient");
            if (triggered(client, Bind.PLAST) && plastEnabled) useFunTimeItem(client, "пласт", "plast", "блок");
            if (triggered(client, Bind.EXTRA) && extraEnabled) useFunTimeItem(client, "аура", "пыль", "стан", "взрыв");

            if (client.player == null || client.level == null) {
                resetAirHelper();
                return;
            }
            if (airHelperEnabled) tickAirHelper(client, client.player);
        });
    }

    private static boolean triggered(Minecraft client, Bind bind) {
        long window = client.getWindow().handle();
        KeyMapping mapping = KEY_MAPPINGS.get(bind);
        boolean down = (mapping != null && mapping.isDown()) ||
                (bind.key > 0 && GLFW.glfwGetKey(window, bind.key) == GLFW.GLFW_PRESS);
        boolean was = WAS_DOWN.getOrDefault(bind, false);
        WAS_DOWN.put(bind, down);
        if (mapping != null) while (mapping.consumeClick()) { }
        return down && !was;
    }

    private static void resetAirHelper() {
        airCooldown = 0;
        airHitThisFall = false;
    }

    private static void tickAirHelper(Minecraft client, Player player) {
        if (airCooldown > 0) airCooldown--;
        if (player.onGround()) airHitThisFall = false;
        if (client.level == null || client.gameMode == null || client.screen != null) return;

        double range = 3.6;
        LivingEntity target = client.level.getEntitiesOfClass(
                LivingEntity.class,
                player.getBoundingBox().inflate(range),
                entity -> entity.isAlive() && entity != player &&
                        entity.distanceToSqr(player) <= range * range && player.hasLineOfSight(entity)
        ).stream().min(Comparator.comparingDouble(entity -> entity.distanceToSqr(player))).orElse(null);

        if (target == null || player.onGround() || airHitThisFall || airCooldown > 0 ||
                player.getAttackStrengthScale(0.5F) < 0.88F || !canAirStrike(player)) return;

        if (player.isSprinting()) player.setSprinting(false);
        client.gameMode.attack(player, target);
        player.swing(InteractionHand.MAIN_HAND);
        airHitThisFall = true;
        airCooldown = weaponCooldown(player.getMainHandItem());
    }

    private static boolean canAirStrike(Player player) {
        return !player.isInWater() && !player.isInLava() && !player.onClimbable() &&
                !player.isPassenger() && !player.isFallFlying() &&
                !player.hasEffect(MobEffects.BLINDNESS) &&
                player.getDeltaMovement().y < -0.02 && player.fallDistance > 0.0F;
    }

    private static int weaponCooldown(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return 4;
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().toLowerCase(Locale.ROOT);
        if (id.endsWith("_axe")) return 12;
        if (id.endsWith("_sword")) return 7;
        if (id.endsWith("_pickaxe") || id.endsWith("_shovel")) return 11;
        return 6;
    }

    private static void performAutoSwap(Minecraft client) {
        if (client.player == null || client.gameMode == null) return;
        ItemStack offhand = client.player.getOffhandItem();
        boolean offTalisman = isTalisman(offhand);
        boolean offSphere = isSphere(offhand);
        int slot = switch (swapMode) {
            case TALISMAN_SPHERE -> offTalisman
                    ? findSwapItem(client, true, false, offhand)
                    : findSwapItem(client, false, true, offhand);
            case TALISMAN_TALISMAN -> findSwapItem(client, false, true, offhand);
            case SPHERE_SPHERE -> findSwapItem(client, true, false, offhand);
        };
        if (slot < 0) slot = findSwapItem(client, !offSphere, offTalisman, offhand);
        if (slot < 0) { message(client, "AutoSwap: предмет не найден"); return; }
        int menuSlot = slot < 9 ? slot + 36 : slot;
        client.gameMode.handleInventoryMouseClick(client.player.inventoryMenu.containerId,
                menuSlot, 40, ClickType.SWAP, client.player);
        message(client, "AutoSwap: " + client.player.getOffhandItem().getHoverName().getString());
    }

    private static int findSwapItem(Minecraft client, boolean sphere, boolean talisman, ItemStack exclude) {
        for (int i = 0; i < 36; i++) {
            ItemStack stack = client.player.getInventory().getItem(i);
            if (stack.isEmpty() || ItemStack.isSameItemSameComponents(stack, exclude)) continue;
            if (sphere && isSphere(stack)) return i;
            if (talisman && isTalisman(stack)) return i;
        }
        return -1;
    }

    private static boolean isTalisman(ItemStack stack) {
        if (stack.isEmpty()) return false;
        String name = stack.getHoverName().getString().toLowerCase(Locale.ROOT);
        return name.contains("талисман") || name.contains("talisman") || name.contains("талик");
    }

    private static boolean isSphere(ItemStack stack) {
        if (stack.isEmpty()) return false;
        String name = stack.getHoverName().getString().toLowerCase(Locale.ROOT);
        return name.contains("сфер") || name.contains("sphere") || name.contains("орб");
    }

    private static void usePearl(Minecraft client) {
        if (client.player == null || client.gameMode == null) return;
        int previous = client.player.getInventory().getSelectedSlot();
        for (int i = 0; i < 9; i++) {
            if (client.player.getInventory().getItem(i).is(Items.ENDER_PEARL)) {
                client.player.getInventory().setSelectedSlot(i);
                client.gameMode.useItem(client.player, InteractionHand.MAIN_HAND);
                if (pearlReturnSlot) client.player.getInventory().setSelectedSlot(previous);
                return;
            }
        }
        int inventorySlot = -1;
        for (int i = 9; i < 36; i++) {
            if (client.player.getInventory().getItem(i).is(Items.ENDER_PEARL)) { inventorySlot = i; break; }
        }
        if (inventorySlot < 0) { message(client, "Перл не найден"); return; }
        client.gameMode.handleInventoryMouseClick(client.player.inventoryMenu.containerId,
                inventorySlot, previous, ClickType.SWAP, client.player);
        client.player.getInventory().setSelectedSlot(previous);
        client.gameMode.useItem(client.player, InteractionHand.MAIN_HAND);
        if (pearlReturnSlot) {
            client.gameMode.handleInventoryMouseClick(client.player.inventoryMenu.containerId,
                    inventorySlot, previous, ClickType.SWAP, client.player);
            client.player.getInventory().setSelectedSlot(previous);
        }
    }

    private static void useFunTimeItem(Minecraft client, String... keywords) {
        if (client.player == null || client.gameMode == null) return;
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = client.player.getInventory().getItem(slot);
            if (stack.isEmpty()) continue;
            String name = stack.getHoverName().getString().toLowerCase(Locale.ROOT);
            for (String keyword : keywords) {
                if (name.contains(keyword.toLowerCase(Locale.ROOT))) {
                    client.player.getInventory().setSelectedSlot(slot);
                    client.gameMode.useItem(client.player, InteractionHand.MAIN_HAND);
                    return;
                }
            }
        }
        message(client, "Предмет FunTime не найден в хотбаре");
    }

    private static void message(Minecraft client, String text) {
        if (client.player != null) client.player.displayClientMessage(Component.literal(text), true);
    }

    private static void loadConfig() {
        if (!Files.exists(CONFIG)) return;
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(CONFIG)) {
            p.load(in);
            swapMode = SwapMode.valueOf(p.getProperty("swapMode", swapMode.name()));
            airHelperEnabled = Boolean.parseBoolean(p.getProperty("airHelper", "false"));
            pearlReturnSlot = Boolean.parseBoolean(p.getProperty("pearlReturn", "true"));
            trapEnabled = Boolean.parseBoolean(p.getProperty("trap", "true"));
            desorEnabled = Boolean.parseBoolean(p.getProperty("desor", "true"));
            plastEnabled = Boolean.parseBoolean(p.getProperty("plast", "true"));
            extraEnabled = Boolean.parseBoolean(p.getProperty("extra", "true"));
            for (Bind bind : Bind.values()) {
                bind.key = Integer.parseInt(p.getProperty("bind." + bind.name(), Integer.toString(bind.key)));
                KeyMapping mapping = KEY_MAPPINGS.get(bind);
                if (mapping != null) mapping.setKey(InputConstants.Type.KEYSYM.getOrCreate(bind.key));
            }
        } catch (Exception e) {
            System.err.println("[SILENT] Config load error: " + e.getMessage());
        }
    }

    private static void saveConfig() {
        Properties p = new Properties();
        p.setProperty("swapMode", swapMode.name());
        p.setProperty("airHelper", Boolean.toString(airHelperEnabled));
        p.setProperty("pearlReturn", Boolean.toString(pearlReturnSlot));
        p.setProperty("trap", Boolean.toString(trapEnabled));
        p.setProperty("desor", Boolean.toString(desorEnabled));
        p.setProperty("plast", Boolean.toString(plastEnabled));
        p.setProperty("extra", Boolean.toString(extraEnabled));
        for (Bind bind : Bind.values()) p.setProperty("bind." + bind.name(), Integer.toString(bind.key));
        try {
            Files.createDirectories(CONFIG.getParent());
            try (OutputStream out = Files.newOutputStream(CONFIG)) { p.store(out, "SILENT minimal settings"); }
        } catch (IOException e) {
            System.err.println("[SILENT] Config save error: " + e.getMessage());
        }
    }

    private static String keyName(int key) {
        if (key == GLFW.GLFW_KEY_RIGHT_SHIFT) return "RSHIFT";
        if (key == GLFW.GLFW_KEY_GRAVE_ACCENT) return "Ё / `";
        String name = GLFW.glfwGetKeyName(key, 0);
        return name == null ? "KEY " + key : name.toUpperCase(Locale.ROOT);
    }

    private static class BindMenuScreen extends Screen {
        private static final int ROW_H = 23;
        private static final int PANEL_W = 300;
        private static final int PANEL_H = 300;
        private BindMenuScreen() { super(Component.literal("SILENT Binds")); }

        @Override
        public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            g.fill(0, 0, width, height, 0x99000000);
            int left = (width - PANEL_W) / 2;
            int top = (height - PANEL_H) / 2;
            g.fill(left, top, left + PANEL_W, top + PANEL_H, 0xF0181818);
            g.fill(left, top, left + PANEL_W, top + 2, 0xFFFFFFFF);
            g.drawString(font, "SILENT | BINDS", left + 14, top + 12, 0xFFFFFFFF, false);
            g.drawString(font, "Нажми на строку, затем нужную клавишу", left + 14, top + 29, 0xFFAAAAAA, false);

            int y = top + 53;
            for (Bind bind : Bind.values()) {
                boolean selected = listening == bind;
                int color = selected ? 0xFF3D3D3D : (mouseX >= left + 10 && mouseX <= left + PANEL_W - 10 && mouseY >= y && mouseY <= y + ROW_H - 2 ? 0xFF303030 : 0xFF242424);
                g.fill(left + 10, y, left + PANEL_W - 10, y + ROW_H - 2, color);
                g.drawString(font, bind.title, left + 18, y + 7, 0xFFFFFFFF, false);
                String value = selected ? "НАЖМИ КЛАВИШУ..." : keyName(bind.key);
                g.drawString(font, value, left + PANEL_W - 18 - font.width(value), y + 7, selected ? 0xFFFFFF55 : 0xFFBBBBBB, false);
                y += ROW_H;
            }
            int modeY = top + 53 + Bind.values().length * ROW_H + 2;
            g.fill(left + 10, modeY, left + PANEL_W - 10, modeY + 25, 0xFF292929);
            g.drawString(font, "AutoSwap режим: " + swapMode.title, left + 18, modeY + 8, 0xFFFFFFFF, false);
            g.drawCenteredString(font, "ЛКМ — сменить режим | ESC — закрыть", width / 2, top + PANEL_H - 17, 0xFFAAAAAA);
            super.render(g, mouseX, mouseY, partialTick);
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
            if (event.button() != 0) return super.mouseClicked(event, doubleClick);
            int left = (width - PANEL_W) / 2;
            int top = (height - PANEL_H) / 2;
            int y = top + 53;
            for (Bind bind : Bind.values()) {
                if (event.x() >= left + 10 && event.x() <= left + PANEL_W - 10 && event.y() >= y && event.y() <= y + ROW_H - 2) {
                    listening = bind;
                    return true;
                }
                y += ROW_H;
            }
            int modeY = top + 53 + Bind.values().length * ROW_H + 2;
            if (event.x() >= left + 10 && event.x() <= left + PANEL_W - 10 && event.y() >= modeY && event.y() <= modeY + 25) {
                SwapMode[] values = SwapMode.values();
                swapMode = values[(swapMode.ordinal() + 1) % values.length];
                saveConfig();
                return true;
            }
            return true;
        }

        @Override
        public boolean keyPressed(KeyEvent event) {
            if (listening != null) {
                if (event.key() != GLFW.GLFW_KEY_ESCAPE) {
                    listening.key = event.key();
                    KeyMapping mapping = KEY_MAPPINGS.get(listening);
                    if (mapping != null) mapping.setKey(InputConstants.Type.KEYSYM.getOrCreate(event.key()));
                    saveConfig();
                }
                listening = null;
                return true;
            }
            if (event.key() == GLFW.GLFW_KEY_ESCAPE) { onClose(); return true; }
            return super.keyPressed(event);
        }

        @Override
        public void onClose() {
            listening = null;
            saveConfig();
            Minecraft.getInstance().setScreen(null);
        }
    }
}
package com.example;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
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
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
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
import java.util.Properties;
import java.nio.file.Files;
import java.nio.file.Path;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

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
	private static final Identifier SILENT_ICON_FONT = Identifier.fromNamespaceAndPath("silent", "icons");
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
	private static void beginHudScale(GuiGraphics g, HudPart p) { g.pose().pushMatrix(); g.pose().translate(p.x, p.y); g.pose().scale(p.scale, p.scale); g.pose().translate(-p.x, -p.y); }
	private static void endHudScale(GuiGraphics g) { g.pose().popMatrix(); }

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

	private static String configSnapshot() {
		StringBuilder b = new StringBuilder();
		b.append(activeTheme.name()).append('|').append(activeSwapMode.name()).append('|').append(colorFlowEnabled).append('|').append(flowSpeedLevel).append('|').append(customColorsEnabled).append('|').append(customColorA).append('|').append(customColorB);
		b.append('|').append(hudVisible).append('|').append(showWatermark).append('|').append(showPotions).append('|').append(showTargetHud).append('|').append(showCombo).append('|').append(showSwapStatus).append('|').append(soundOnToggle).append('|').append(airHelperEnabled);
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
			showWatermark = Boolean.parseBoolean(p.getProperty("showWatermark", "true")); showPotions = Boolean.parseBoolean(p.getProperty("showPotions", "true")); showTargetHud = Boolean.parseBoolean(p.getProperty("showTargetHud", "true")); showCombo = Boolean.parseBoolean(p.getProperty("showCombo", "true")); showSwapStatus = Boolean.parseBoolean(p.getProperty("showSwapStatus", "true")); soundOnToggle = Boolean.parseBoolean(p.getProperty("soundOnToggle", "true")); airHelperEnabled = Boolean.parseBoolean(p.getProperty("airHelperEnabled", "false"));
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
		p.setProperty("hudVisible", Boolean.toString(hudVisible)); p.setProperty("showWatermark", Boolean.toString(showWatermark)); p.setProperty("showPotions", Boolean.toString(showPotions)); p.setProperty("showTargetHud", Boolean.toString(showTargetHud)); p.setProperty("showCombo", Boolean.toString(showCombo)); p.setProperty("showSwapStatus", Boolean.toString(showSwapStatus)); p.setProperty("soundOnToggle", Boolean.toString(soundOnToggle)); p.setProperty("airHelperEnabled", Boolean.toString(airHelperEnabled));
		p.setProperty("bindTrapEnabled", Boolean.toString(bindTrapEnabled)); p.setProperty("bindDesorEnabled", Boolean.toString(bindDesorEnabled)); p.setProperty("bindPlastEnabled", Boolean.toString(bindPlastEnabled)); p.setProperty("bindExtraFtEnabled", Boolean.toString(bindExtraFtEnabled)); p.setProperty("pearlReturnSlot", Boolean.toString(pearlReturnSlot));
		for (BindSlot slot : BindSlot.values()) p.setProperty("bind."+slot.name(), Integer.toString(slot.keyCode));
		for (Map.Entry<String,HudPart> e : HUD_PARTS.entrySet()) { HudPart h=e.getValue(); p.setProperty("hud."+e.getKey(), h.x+","+h.y+","+h.scale); }
		try { Files.createDirectories(CONFIG_FILE.getParent()); try(OutputStream out=Files.newOutputStream(CONFIG_FILE)){p.store(out,"SILENT client settings");} lastSavedConfig=snapshot; } catch(IOException ex) { System.err.println("[SILENT] Config save failed: "+ex.getMessage()); }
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
		if (showTargetHud) { HudPart p = hudPart("Target"); if (p.x < 0) p.x = (client.getWindow().getGuiScaledWidth() - 286) / 2; if (p.y < 0) p.y = client.getWindow().getGuiScaledHeight() - 126; beginHudScale(graphics, p); renderTargetHud(client, graphics, dt); endHudScale(graphics); }
	}

	private static void drawSilentIcon(GuiGraphics graphics, net.minecraft.client.gui.Font font, String glyph, int x, int y, int color) {
		Component icon = Component.literal(glyph).setStyle(Style.EMPTY.withFont(new FontDescription.Resource(SILENT_ICON_FONT)));
		graphics.drawString(font, icon, x, y, color, false);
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
		final int size = 64;
		final int b = 10;
		int[] dx = {x, x + b, x + w - b, x + w};
		int[] dy = {y, y + b, y + h - b, y + h};
		int[] uv = {0, b, size - b, size};
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 3; col++) {
				int dw = dx[col + 1] - dx[col];
				int dh = dy[row + 1] - dy[row];
				if (dw <= 0 || dh <= 0) continue;
				g.blit(texture, dx[col], dy[row], dx[col + 1], dy[row + 1],
						(float) uv[col] / size, (float) uv[col + 1] / size,
						(float) uv[row] / size, (float) uv[row + 1] / size);
			}
		}
	}

	private static void drawUiStretch(GuiGraphics g, Identifier texture, int x, int y, int w, int h,
			int fallbackFill, int fallbackBorder, int radius) {
		if (w <= 0 || h <= 0) return;
		if (!hasUiTexture(texture)) {
			drawRoundPanel(g, x, y, w, h, radius, fallbackFill, fallbackBorder);
			return;
		}
		g.blit(texture, x, y, x + w, y + h, 0.0F, 1.0F, 0.0F, 1.0F);
	}

	private void renderWatermark(Minecraft client, GuiGraphics graphics) {
		String timeStr = LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH));
		String uuid = client.player.getUUID().toString().replace("-", "");
		String uid = uuid.substring(0, Math.min(6, uuid.length())).toUpperCase(Locale.ROOT);
		String text = "SILENT / " + client.player.getName().getString() + " / UID: " + uid + " / " + timeStr;
		int h = 20;
		int w = Math.max(190, client.font.width(text) + 24);
		HudPart p = hudPart("Watermark"); drawGlowPill(graphics, p.x, p.y, w, h, 6, 0.0F, 1.0F);
		graphics.drawString(client.font, text, hudPart("Watermark").x + 8, hudPart("Watermark").y + 6, TEXT_PRIMARY, true);
	}

	private void renderSwapPill(Minecraft client, GuiGraphics graphics) {
		String text = "SWAP / " + activeSwapMode.label + " [" + lastSwapNote + "]";
		int w = client.font.width(text) + 22;
		HudPart p = hudPart("Swap"); drawGlowPill(graphics, p.x, p.y, w, 20, 6, 0.45F, 1.0F);
		graphics.drawString(client.font, text, p.x + 10, p.y + 6, TEXT_PRIMARY, true);
	}

	private void renderComboPill(Minecraft client, GuiGraphics graphics, float dt) {
		comboAlpha = damp(comboAlpha, comboCount > 0 ? 1.0F : 0.0F, 12.0F, dt);
		if (comboAlpha < 0.02F) {
			return;
		}
		float eased = easeOutCubic(comboAlpha);
		String text = "COMBO / " + Math.max(1, comboCount) + "x";
		int w = client.font.width(text) + 22;
		HudPart p = hudPart("Combo"); int y = Math.round(p.y - (1.0F - eased) * 6.0F);
		drawGlowPill(graphics, p.x, y, w, 20, 6, 0.8F, eased);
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
			drawGlowPill(graphics, part.x, y, 142, 36, 7, phase, eased);

			String title = formatEffectName(rawName, effect.getAmplifier());
			String duration = formatDuration(effect.getDuration());

			drawCircle(graphics, part.x + 19, y + 19, 13, withAlpha(activeTheme.glassInner, eased));
			Identifier iconTexture = Identifier.fromNamespaceAndPath("minecraft", "textures/mob_effect/" + rawName + ".png");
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

		if (targetAlpha < 0.02F || target == null) return;
		float eased = easeOutCubic(targetAlpha);
		int screenH = client.getWindow().getGuiScaledHeight();
		int w = 286;
		int h = 86;
		HudPart part = hudPart("Target");
		int x = part.x < 0 ? (client.getWindow().getGuiScaledWidth() - w) / 2 : part.x;
		int y = part.y < 0 ? Math.round(screenH - 126 + (1.0F - eased) * 10.0F) : Math.round(part.y + (1.0F - eased) * 10.0F);

		drawUiPanel(graphics, UI_HUD_PANEL, x, y, w, h,
				withAlpha(activeTheme.glassBg, eased), flowAccent(1.4F, 0.78F * eased));
		graphics.fill(x + 12, y + 10, x + 15, y + h - 10, flowAccent(1.1F, eased));

		float hitMix = Math.max(damageFlash, target.hurtTime > 0 ? 0.75F : 0.0F);
		int orbColor = hitMix > 0.05F ? lerpColor(0xFF20283B, 0xFFB91C3B, hitMix) : 0xFF20283B;
		drawCircle(graphics, x + 39, y + 40, 22, withAlpha(flowAccent(1.4F, 0.95F * eased), eased));
		drawCircle(graphics, x + 39, y + 40, 19, withAlpha(orbColor, eased));
		graphics.drawCenteredString(client.font, getInitials(target.getName().getString()), x + 39, y + 35,
				withAlpha(TEXT_PRIMARY, eased));

		int tx = x + 69;
		String targetName = trimToWidth(client.font, target.getName().getString(), w - 88);
		graphics.drawString(client.font, targetName, tx, y + 12, withAlpha(TEXT_PRIMARY, eased), true);

		float hp = Math.max(0.0F, target.getHealth());
		float maxHp = Math.max(1.0F, target.getMaxHealth());
		float absorption = Math.max(0.0F, target.getAbsorptionAmount());
		String hpText = String.format(Locale.ROOT, "%.1f / %.1f HP", hp, maxHp);
		if (absorption > 0.05F) hpText += String.format(Locale.ROOT, "  +%.1f", absorption);
		graphics.drawString(client.font, hpText, tx, y + 29, withAlpha(TEXT_MUTED, eased), false);

		int barX = tx;
		int barY = y + 52;
		int barW = w - 88;
		int barH = 10;
		float hpRatio = Math.min(1.0F, hp / maxHp);
		displayedHpRatio = damp(displayedHpRatio, hpRatio, 10.0F, dt);
		drawRoundFill(graphics, barX, barY, barW, barH, 5, withAlpha(0xFF0B101B, eased));
		int fillW = Math.round((barW - 2) * displayedHpRatio);
		if (fillW > 0) {
			int leftColor = hpRatio <= 0.25F ? 0xFFFF5268 : 0xFF16B89A;
			int rightColor = hpRatio <= 0.25F ? 0xFFFF8A50 : flowAccent(2.4F, 1.0F);
			drawGradientBar(graphics, barX + 1, barY + 1, fillW, barH - 2,
					withAlpha(leftColor, eased), withAlpha(rightColor, eased));
		}
		if (absorption > 0.05F) {
			graphics.drawString(client.font, "ABSORPTION", barX, y + 69, withAlpha(0xFFFFD36A, eased), false);
		}
	}

	private static void drawGlowPill(GuiGraphics graphics, int x, int y, int w, int h, int radius, float phase, float alpha01) {
		if (hasUiTexture(UI_HUD_PANEL)) {
			drawUiPanel(graphics, UI_HUD_PANEL, x, y, w, h, withAlpha(activeTheme.glassBg, alpha01), flowAccent(phase, 0.8F * alpha01));
		} else {
			drawRoundFill(graphics, x - 1, y - 1, w + 2, h + 2, radius + 1, flowAccent(phase + 0.4F, 0.16F * alpha01));
			drawRoundPanel(graphics, x, y, w, h, radius, withAlpha(activeTheme.glassBg, alpha01), flowAccent(phase + 0.35F, 0.78F * alpha01));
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
		int radius = Math.min(4, h / 2);
		for (int row = 0; row < h; row++) {
			int inset = 0;
			if (row < radius || row >= h - radius) {
				int dy = row < radius ? radius - row : row - (h - radius - 1);
				inset = Math.max(0, (int) Math.ceil(radius - Math.sqrt((double) radius * radius - (double) (radius - dy) * (radius - dy))));
			}
			int rowX = x + inset;
			int rowW = w - inset * 2;
			int steps = Math.max(1, Math.min(32, rowW));
			for (int i = 0; i < steps; i++) {
				int sx0 = rowX + (rowW * i) / steps;
				int sx1 = rowX + (rowW * (i + 1)) / steps;
				if (sx1 <= sx0) continue;
				float t = (i + 0.5F) / steps;
				graphics.fill(sx0, y + row, sx1, y + row + 1, lerpColor(left, right, t));
			}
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
			return "INF";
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
		private final String[] ids = {"Watermark", "Swap", "Combo", "Effects", "Target"};

		protected HudEditorScreen(Screen parent) {
			super(Component.literal("SILENT HUD Editor"));
			this.parent = parent;
		}

		@Override
		protected void init() {
			HudPart target = hudPart("Target");
			if (target.x < 0) target.x = (width - 286) / 2;
			if (target.y < 0) target.y = height - 126;
		}

		private int previewWidth(String id) {
			return switch (id) {
				case "Watermark" -> 236;
				case "Swap" -> 220;
				case "Combo" -> 132;
				case "Effects" -> 164;
				default -> 286;
			};
		}

		private int previewHeight(String id) {
			if (id.equals("Effects")) {
				Minecraft client = Minecraft.getInstance();
				int count = client.player == null ? 1 : Math.max(1, Math.min(6, client.player.getActiveEffects().size()));
				return count * 40;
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
			if (!id.equals("Effects")) {
				drawUiPanel(g, UI_HUD_PANEL, x, y, w, h, withAlpha(activeTheme.glassBg, 0.96F),
						active ? flowAccent(1.0F, 1.0F) : flowAccent(0.6F, 0.75F));
			}
			switch (id) {
				case "Watermark" -> g.drawString(font, "SILENT CLIENT   /   PLAYER   /   12:48", x + 10, y + 8, TEXT_PRIMARY, true);
				case "Swap" -> g.drawString(font, "AUTOSWAP   /   TALISMAN", x + 10, y + 8, TEXT_PRIMARY, true);
				case "Combo" -> g.drawString(font, "COMBO   5x", x + 10, y + 8, TEXT_PRIMARY, true);
				case "Effects" -> {
					Minecraft client = Minecraft.getInstance();
					List<MobEffectInstance> effects = client.player == null ? List.of() : new ArrayList<>(client.player.getActiveEffects());
					int count = Math.max(1, Math.min(6, effects.size()));
					for (int i = 0; i < count; i++) {
						int cy = y + i * 40;
						drawUiPanel(g, UI_HUD_PANEL, x, cy, 142, 36, withAlpha(activeTheme.glassBg, 0.96F), flowAccent(i * 0.55F, active ? 1.0F : 0.75F));
						drawCircle(g, x + 20, cy + 18, 12, flowAccent(i * 0.6F, 0.95F));
						String title = i < effects.size() ? formatEffectName(effects.get(i).getEffect().unwrapKey().map(key -> key.identifier().getPath()).orElse("effect"), effects.get(i).getAmplifier()) : "Strength II";
						String duration = i < effects.size() ? formatDuration(effects.get(i).getDuration()) : "2:34";
						g.drawCenteredString(font, "II", x + 20, cy + 13, TEXT_PRIMARY);
						g.drawString(font, trimToWidth(font, title, 96), x + 39, cy + 7, TEXT_PRIMARY, true);
						g.drawString(font, duration, x + 39, cy + 20, TEXT_MUTED, false);
					}
				}
				case "Target" -> {
					drawCircle(g, x + 39, y + 40, 21, flowAccent(1.2F, 0.95F));
					drawCircle(g, x + 39, y + 40, 18, 0xFF20283B);
					g.drawCenteredString(font, "OP", x + 39, y + 35, TEXT_PRIMARY);
					g.drawString(font, "Opponent", x + 69, y + 12, TEXT_PRIMARY, true);
					g.drawString(font, "18.0 / 20.0 HP", x + 69, y + 29, TEXT_MUTED, false);
					drawRoundFill(g, x + 69, y + 52, w - 88, 10, 5, 0xFF0B101B);
					drawGradientBar(g, x + 70, y + 53, w - 91, 8, 0xFF16B89A, flowAccent(2.4F, 1.0F));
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
			g.fill(0, 0, width, height, 0x73060912);
			drawUiPanel(g, UI_WINDOW, 12, 12, 310, 50, 0xEA101725, flowAccent(0.4F, 0.85F));
			g.drawString(font, "SILENT  /  РЕДАКТОР HUD", 27, 22, TEXT_PRIMARY, true);
			g.drawString(font, "ЗАЖМИ ЛКМ И ПЕРЕТАСКИВАЙ   /   КОЛЕСО МЕНЯЕТ РАЗМЕР", 27, 38, TEXT_MUTED, false);

			for (String id : ids) drawPreview(g, id, hudPart(id));

			String selectedText = selected == null ? "Select a HUD element" : selected + "  |  " + Math.round(hudPart(selected).scale * 100.0F) + "%";
			drawUiPanel(g, UI_FOOTER, 12, height - 48, 310, 34, 0xE9101725, flowAccent(1.1F, 0.65F));
			g.drawString(font, selectedText, 25, height - 36, TEXT_PRIMARY, true);
			g.drawCenteredString(font, "ЛКМ + ПЕРЕТАСКИВАНИЕ: ДВИЖЕНИЕ     КОЛЕСО: РАЗМЕР     R: СБРОС     ESC: ВЫХОД", width / 2, height - 18, 0xFFE8EAF4);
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
			HUD("HUD"), FUNTIME("FunTime"), BINDS("Binds"), THEMES("Themes");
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
			super(Component.literal("SILENT CLIENT"));
			this.parent = parent;
		}

		private int panelWidth() { return Math.min(780, width - 32); }
		private int panelHeight() { return Math.min(450, height - 32); }
		private int panelLeft() { return (width - panelWidth()) / 2; }
		private int panelTop() { return (height - panelHeight()) / 2; }
		private int sidebarWidth() { return 184; }
		private int contentX() { return panelLeft() + sidebarWidth() + 22; }

		@Override
		protected void init() {
			clearWidgets();
			int left = panelLeft();
			int top = panelTop();
			int sx = contentX();
			searchBox = new EditBox(font, sx, top + 17, Math.max(130, panelWidth() - sidebarWidth() - 190), 23, Component.literal("Поиск модулей"));
			searchBox.setHint(Component.literal("Поиск модулей..."));
			searchBox.setBordered(false);
			addRenderableWidget(searchBox);
			customColorABox = new EditBox(font, sx, top + 103, 88, 21, Component.literal("Color A"));
			customColorABox.setMaxLength(7);
			customColorABox.setBordered(false);
			customColorABox.setValue(String.format("#%06X", customColorA & 0xFFFFFF));
			customColorABox.setVisible(false);
			addRenderableWidget(customColorABox);
			customColorBBox = new EditBox(font, sx + 98, top + 103, 88, 21, Component.literal("Color B"));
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
			int exitY = top + panelH - 48;
			if (mx >= left + 18 && mx <= left + sidebarWidth() - 18 && my >= exitY && my <= exitY + 30) {
				onClose();
				return true;
			}
			if (activeTab == Tab.THEMES) {
				int ax = contentX() + 196;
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
			g.fill(0, 0, width, height, withAlpha(0xE8060912, 0.94F * a));
			if (hasUiTexture(UI_BACKDROP)) g.blit(UI_BACKDROP, 0, 0, width, height, 0.0F, 1.0F, 0.0F, 1.0F);

			int panelW = panelWidth();
			int panelH = panelHeight();
			int left = panelLeft();
			int top = Math.round(panelTop() + (1.0F - a) * 13.0F);
			int sideW = sidebarWidth();
			int cx = left + sideW + 22;

			// Celestial-inspired skin: dark glass window, violet edge light and a recessed navigation rail.
			drawUiPanel(g, UI_WINDOW, left, top, panelW, panelH, withAlpha(0xF20D121F, a), flowAccent(0.35F, 0.72F * a));
			drawUiPanel(g, UI_SIDEBAR, left + 8, top + 8, sideW + 5, panelH - 16, withAlpha(0xF70A0F1A, a), flowAccent(0.35F, 0.45F * a));
			g.fill(left + sideW + 13, top + 22, left + sideW + 14, top + panelH - 22, withAlpha(0x334C5A77, a));
			drawUiStretch(g, UI_LOGO_TILE, left + 20, top + 20, 43, 43, flowDark(0.2F, a), flowAccent(0.4F, a), 9);
			drawSilentIcon(g, font, "\uE004", left + 33, top + 33, TEXT_PRIMARY);
			g.drawString(font, "SILENT", left + 73, top + 25, TEXT_PRIMARY, true);
			g.drawString(font, "CLIENT  /  CONTROL HUB", left + 73, top + 41, withAlpha(TEXT_MUTED, a), false);

			// Sidebar categories.
			tabRects.clear();
			int navY = top + 100;
			g.drawString(font, "РАЗДЕЛЫ", left + 22, navY - 17, withAlpha(0xFF75829B, a), false);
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
				navY += 42;
			}
			drawUiPanel(g, UI_TAB_ACTIVE, left + 17, Math.round(tabIndicatorY), sideW - 34, 34, flowDark(0.45F, 0.78F * a), flowAccent(0.7F, 0.65F * a));
			for (CardRect tab : tabRects) {
				boolean hover = mouseX >= tab.x && mouseX <= tab.x + tab.w && mouseY >= tab.y && mouseY <= tab.y + tab.h;
				int color = tab.active ? TEXT_PRIMARY : (hover ? flowAccent(0.2F, a) : TEXT_MUTED);
				String glyph = switch (tab.title) {
					case "HUD" -> "\uE000";
					case "FunTime" -> "\uE001";
					case "Binds" -> "\uE002";
					case "Themes" -> "\uE003";
					default -> "\uE000";
				};
				drawSilentIcon(g, font, glyph, tab.x + 12, tab.y + 9, color);
				g.drawString(font, tab.title, tab.x + 36, tab.y + 12, color, tab.active);
			}

			// Sidebar footer.
			int footerY = top + panelH - 91;
			drawUiPanel(g, UI_FOOTER, left + 17, footerY, sideW - 34, 45, withAlpha(0xB9161E2C, a), flowAccent(1.1F, 0.45F * a));
			g.drawString(font, "RSHIFT", left + 29, footerY + 9, flowAccent(0.4F, a), true);
			g.drawString(font, "ОТКРЫТЬ МЕНЮ", left + 83, footerY + 9, TEXT_MUTED, false);
			g.drawString(font, "J", left + 29, footerY + 25, flowAccent(1.2F, a), true);
			g.drawString(font, "РЕДАКТОР HUD", left + 83, footerY + 25, TEXT_MUTED, false);
			int exitY = top + panelH - 38;
			drawUiPanel(g, UI_MODULE, left + 17, exitY, sideW - 34, 26, withAlpha(0xFF171E2B, a), withAlpha(0x334E456B, a));
			g.drawString(font, "ЗАКРЫТЬ МЕНЮ", left + 29, exitY + 9, withAlpha(TEXT_MUTED, a), false);

			// Header, current section and search.
			String header = switch (activeTab) {
				case HUD -> "МОДУЛИ HUD";
				case FUNTIME -> "ИНСТРУМЕНТЫ FUNTIME";
				case BINDS -> "КЛАВИШИ";
				case THEMES -> "ВНЕШНИЙ ВИД";
			};
			g.drawString(font, header, cx, top + 55, TEXT_PRIMARY, true);
			g.drawString(font, "Настрой внешний вид и функции клиента", cx, top + 69, TEXT_MUTED, false);
			if (searchBox != null) {
				searchBox.setX(cx + panelW - sideW - 210);
				searchBox.setY(top + 23);
				searchBox.setWidth(180);
				drawUiPanel(g, UI_SEARCH, searchBox.getX(), searchBox.getY(), searchBox.getWidth(), searchBox.getHeight(), 0xF20D0A15, 0xFF6A4787);
			}

			boolean themes = activeTab == Tab.THEMES;
			if (customColorABox != null) customColorABox.setVisible(themes);
			if (customColorBBox != null) customColorBBox.setVisible(themes);
			if (themes) {
				g.drawString(font, "СВОЯ ЦВЕТОВАЯ ПАЛИТРА", cx, top + 87, withAlpha(TEXT_MUTED, a), false);
				customColorABox.setX(cx);
				customColorABox.setY(top + 103);
				customColorBBox.setX(cx + 98);
				customColorBBox.setY(top + 103);
				drawUiPanel(g, UI_SEARCH, cx, top + 103, 88, 21, 0xF20D0A15, 0xFF6A4787);
				drawUiPanel(g, UI_SEARCH, cx + 98, top + 103, 88, 21, 0xF20D0A15, 0xFF6A4787);
				drawUiPanel(g, UI_BADGE_ON, cx + 196, top + 103, 70, 22, flowDark(0.4F, 0.9F * a), flowAccent(0.5F, 0.8F * a));
				g.drawCenteredString(font, "APPLY", cx + 231, top + 110, TEXT_PRIMARY);
				drawRoundFill(g, cx + 278, top + 103, 23, 22, 7, customColorA);
				drawRoundFill(g, cx + 306, top + 103, 23, 22, 7, customColorB);
			}

			cards.clear();
			String query = searchBox == null ? "" : searchBox.getValue().trim().toLowerCase(Locale.ROOT);
			int contentY = top + (themes ? 142 : 91);
			int gap = 8;
			int cardW = (panelW - sideW - 64 - gap) / 2;
			int cardH = 50;
			List<CardRect> definitions = buildDefinitions(cx, contentY, cardW, cardH, gap, query);
			int rows = (definitions.size() + 1) / 2;
			int visibleH = top + panelH - 22 - contentY;
			int maxScroll = Math.max(0, rows * (cardH + gap) - visibleH);
			targetScroll = Math.min(targetScroll, maxScroll);

			g.enableScissor(cx - 2, contentY - 2, left + panelW - 15, top + panelH - 14);
			for (CardRect def : definitions) {
				int y = def.y - Math.round(smoothScroll);
				boolean hover = mouseX >= def.x && mouseX <= def.x + def.w && mouseY >= y && mouseY <= y + def.h
						&& mouseY >= contentY && mouseY <= top + panelH - 14;
				int bg = def.active ? withAlpha(0xFF21152D, 0.94F * a) : withAlpha(hover ? 0xFF17131F : 0xFF0D0B13, 0.94F * a);
				int border = def.active ? flowAccent(0.8F, 0.86F * a) : withAlpha(hover ? 0x664E3C70 : 0x332D263A, a);
				Identifier cardTexture = def.active ? UI_MODULE_ACTIVE : (hover ? UI_MODULE_HOVER : UI_MODULE);
				drawUiPanel(g, cardTexture, def.x, y, def.w, def.h, bg, border);
				if (def.active) drawRoundFill(g, def.x + 7, y + 10, 2, def.h - 20, 1, flowAccent(0.45F, 0.92F * a));
				g.drawString(font, trimToWidth(font, def.title, def.w - 100), def.x + 17, y + 9, TEXT_PRIMARY, true);
				g.drawString(font, trimToWidth(font, def.sub, def.w - 32), def.x + 17, y + 27, TEXT_MUTED, false);
				if (!def.badge.isEmpty()) {
					int badgeW = Math.max(38, font.width(def.badge) + 16);
					Identifier badgeTexture = def.active ? UI_BADGE_ON : UI_BADGE;
					drawUiPanel(g, badgeTexture, def.x + def.w - badgeW - 10, y + 7, badgeW, 18,
							def.active ? flowDark(0.65F, 0.88F * a) : withAlpha(0xFF15111F, a),
							def.active ? flowAccent(0.7F, 0.7F * a) : withAlpha(0x333E3553, a));
					g.drawCenteredString(font, def.badge, def.x + def.w - badgeW / 2 - 10, y + 12,
							def.active ? TEXT_PRIMARY : TEXT_MUTED);
				}
				cards.add(new CardRect(def.x, y, def.w, def.h, def.action, def.title, def.sub, def.badge, def.active));
			}
			g.disableScissor();
			super.render(g, mouseX, mouseY, partialTick);
		}

		private List<CardRect> buildDefinitions(int x, int y, int w, int h, int gap, String q) {
			List<Object[]> entries = new ArrayList<>();
			if (activeTab == Tab.HUD || !q.isEmpty()) {
				entries.add(new Object[]{"HUD Studio", "Move and resize every HUD element", "OPEN", false, (Runnable) () -> this.minecraft.setScreen(new HudEditorScreen(this))});
				entries.add(new Object[]{"Watermark", "Client name, player and time", showWatermark ? "ON" : "OFF", showWatermark, (Runnable) () -> showWatermark = !showWatermark});
				entries.add(new Object[]{"Swap Status", "Current AutoSwap state", showSwapStatus ? "ON" : "OFF", showSwapStatus, (Runnable) () -> showSwapStatus = !showSwapStatus});
				entries.add(new Object[]{"Effects HUD", "Active potion effects and timers", showPotions ? "ON" : "OFF", showPotions, (Runnable) () -> showPotions = !showPotions});
				entries.add(new Object[]{"Target HUD", "Target name and continuous health bar", showTargetHud ? "ON" : "OFF", showTargetHud, (Runnable) () -> showTargetHud = !showTargetHud});
				entries.add(new Object[]{"Combo Counter", "Hit streak indicator", showCombo ? "ON" : "OFF", showCombo, (Runnable) () -> showCombo = !showCombo});
				entries.add(new Object[]{"Color Flow", "Animated accent colors", colorFlowEnabled ? "ON" : "OFF", colorFlowEnabled, (Runnable) () -> colorFlowEnabled = !colorFlowEnabled});
				entries.add(new Object[]{"Flow Speed", "Accent animation speed", flowSpeedLabel(), colorFlowEnabled, (Runnable) ExampleMod::cycleFlowSpeed});
				entries.add(new Object[]{"Toggle Sound", "Sound on module toggles", soundOnToggle ? "ON" : "OFF", soundOnToggle, (Runnable) () -> soundOnToggle = !soundOnToggle});
			}
			if (activeTab == Tab.FUNTIME || !q.isEmpty()) {
				entries.add(new Object[]{"Air Helper", "Automatic air hit assist", airHelperEnabled ? "ON" : "OFF", airHelperEnabled, (Runnable) () -> { airHelperEnabled = !airHelperEnabled; resetAirHelperState(); }});
				entries.add(new Object[]{"AutoSwap Mode", "Choose the swap behavior", activeSwapMode.label, true, (Runnable) ExampleMod::cycleSwapMode});
				entries.add(new Object[]{"Pearl Return", "Restore previous hotbar slot", pearlReturnSlot ? "ON" : "OFF", pearlReturnSlot, (Runnable) () -> pearlReturnSlot = !pearlReturnSlot});
				entries.add(new Object[]{"Bind Trap", "Use trap item from hotbar", bindTrapEnabled ? "ON" : "OFF", bindTrapEnabled, (Runnable) () -> bindTrapEnabled = !bindTrapEnabled});
				entries.add(new Object[]{"Bind Desor", "Use disorient item from hotbar", bindDesorEnabled ? "ON" : "OFF", bindDesorEnabled, (Runnable) () -> bindDesorEnabled = !bindDesorEnabled});
				entries.add(new Object[]{"Bind Plast", "Use plastic item from hotbar", bindPlastEnabled ? "ON" : "OFF", bindPlastEnabled, (Runnable) () -> bindPlastEnabled = !bindPlastEnabled});
				entries.add(new Object[]{"Bind FT Extra", "Use extra FunTime item", bindExtraFtEnabled ? "ON" : "OFF", bindExtraFtEnabled, (Runnable) () -> bindExtraFtEnabled = !bindExtraFtEnabled});
			}
			if (activeTab == Tab.BINDS || !q.isEmpty()) {
				for (BindSlot slot : BindSlot.values()) {
					boolean waiting = listeningBind == slot;
					String keyName = waiting ? "PRESS KEY" : GLFW.glfwGetKeyName(slot.keyCode, 0);
					if (keyName == null) keyName = slot == BindSlot.MENU ? "R-SHIFT" : "KEY " + slot.keyCode;
					entries.add(new Object[]{slot.title, "Click to assign a new key", keyName.toUpperCase(Locale.ROOT), waiting, (Runnable) () -> listeningBind = slot});
				}
			}
			if (activeTab == Tab.THEMES || !q.isEmpty()) {
				entries.add(new Object[]{"Custom Colors", "Use your own two accent colors", customColorsEnabled ? "ON" : "OFF", customColorsEnabled, (Runnable) () -> customColorsEnabled = !customColorsEnabled});
				for (ThemeMode theme : ThemeMode.values()) {
					entries.add(new Object[]{theme.label, "SILENT color preset", activeTheme == theme ? "ACTIVE" : "SELECT", activeTheme == theme, (Runnable) () -> activeTheme = theme});
				}
			}
			List<CardRect> out = new ArrayList<>();
			int index = 0;
			for (Object[] entry : entries) {
				String title = (String) entry[0];
				String sub = (String) entry[1];
				if (!q.isEmpty() && !title.toLowerCase(Locale.ROOT).contains(q) && !sub.toLowerCase(Locale.ROOT).contains(q)) continue;
				int col = index % 2;
				int row = index / 2;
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
