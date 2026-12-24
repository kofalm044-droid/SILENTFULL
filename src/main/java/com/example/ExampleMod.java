package com.example;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.EntityHitResult;
import org.lwjgl.glfw.GLFW;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/** Minimal client utility mod: Air Helper, AutoSwap, Pearl-from-inventory and FunTime item binds. */
public class ExampleMod implements ClientModInitializer {
    private enum Bind {
        PANIC("Panic hide / restore", GLFW.GLFW_KEY_PAGE_UP),
        AIR_HELPER("Air Helper toggle", GLFW.GLFW_KEY_H),
        AUTO_SWAP("AutoSwap", GLFW.GLFW_KEY_R),
        PEARL("Pearl from inventory", GLFW.GLFW_KEY_GRAVE_ACCENT),
        TRAP("FunTime: Trap", GLFW.GLFW_KEY_Z),
        DESOR("FunTime: Disorient", GLFW.GLFW_KEY_X),
        PLAST("FunTime: Plast", GLFW.GLFW_KEY_C),
        EXTRA("FunTime: Extra item", GLFW.GLFW_KEY_B);

        final String description;
        final int defaultKey;
        KeyMapping mapping;
        boolean wasDown;
        Bind(String description, int defaultKey) {
            this.description = description;
            this.defaultKey = defaultKey;
        }
    }

    private enum SwapMode { TALISMAN_TO_SPHERE, TALISMAN_TO_TALISMAN, SPHERE_TO_SPHERE }
    private enum AirMode { SNAP, MATRIX, NATURAL }

    private static final Map<Bind, KeyMapping> KEYS = new EnumMap<>(Bind.class);
    private static KeyMapping menuKey;
    private static SwapMode swapMode = SwapMode.TALISMAN_TO_SPHERE;
    private static boolean airHelperEnabled;
    private static boolean panicHidden;
    private static boolean savedAirHelper;
    private static int targetMessageCooldown;
    private static boolean pearlReturnSlot = true;
    private static AirMode airMode = AirMode.NATURAL;
    private static double airRange = 3.6;
    // Line-of-sight is intentionally always required; targets behind blocks are ignored.
    private static final boolean AIR_WALL_CHECK = true;

    @Override
    public void onInitializeClient() {
        menuKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.utilitymod.open_menu", InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT, KeyMapping.Category.MISC));

        for (Bind bind : Bind.values()) {
            KeyMapping key = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                    "key.utilitymod." + bind.name().toLowerCase(Locale.ROOT),
                    InputConstants.Type.KEYSYM,
                    bind.defaultKey,
                    KeyMapping.Category.MISC));
            bind.mapping = key;
            KEYS.put(bind, key);
        }

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (menuKey != null && menuKey.consumeClick() && client.screen == null) {
                client.setScreen(new BindScreen());
            }
            if (client.screen instanceof BindScreen) return;

            if (pressed(client, Bind.PANIC)) {
                panicHidden = !panicHidden;
                if (panicHidden) {
                    savedAirHelper = airHelperEnabled;
                    airHelperEnabled = false;
                    action(client, "UtilityMod скрыт (PgUp — вернуть)");
                } else {
                    airHelperEnabled = savedAirHelper;
                    action(client, "UtilityMod восстановлен");
                }
            }
            if (panicHidden) return;

            if (pressed(client, Bind.AIR_HELPER)) {
                airHelperEnabled = !airHelperEnabled;
                resetAirHelper();
                action(client, "Air Helper: " + (airHelperEnabled ? "ON" : "OFF"));
            }
            if (pressed(client, Bind.AUTO_SWAP)) autoSwap(client);
            if (pressed(client, Bind.PEARL)) usePearlFromInventory(client);
            if (pressed(client, Bind.TRAP)) useFunTimeItem(client, "трап", "trap", "огнебор");
            if (pressed(client, Bind.DESOR)) useFunTimeItem(client, "дез", "дезориент", "disorient");
            if (pressed(client, Bind.PLAST)) useFunTimeItem(client, "пласт", "plast", "блок");
            if (pressed(client, Bind.EXTRA)) useFunTimeItem(client, "аура", "пыль", "стан", "взрыв");

            if (client.player == null || client.level == null) {
                resetAirHelper();
                return;
            }
            if (airHelperEnabled) tickAirHelper(client, client.player);
        });
    }

    private static boolean pressed(Minecraft client, Bind bind) {
        KeyMapping key = bind.mapping;
        boolean down = key != null && key.isDown();
        boolean result = down && !bind.wasDown;
        bind.wasDown = down;
        if (key != null) while (key.consumeClick()) { /* clear queued presses */ }
        return result;
    }

    private static void action(Minecraft client, String message) {
        if (client.player != null) client.player.displayClientMessage(Component.literal(message), true);
    }

    private static void resetAirHelper() {
        targetMessageCooldown = 0;
    }

    /** Manual target assistance only: it never attacks or sends attack packets. */
    private static void tickAirHelper(Minecraft client, Player player) {
        if (targetMessageCooldown > 0) targetMessageCooldown--;
        if (client.level == null || client.screen != null) return;

        double rangeSq = airRange * airRange;
        var candidates = client.level.getEntitiesOfClass(
                LivingEntity.class,
                player.getBoundingBox().inflate(airRange),
                entity -> entity.isAlive() && entity != player
                        && entity.distanceToSqr(player) <= rangeSq
                        && (!AIR_WALL_CHECK || player.hasLineOfSight(entity)));

        LivingEntity target = candidates.stream().min((a, b) -> {
            if (airMode == AirMode.SNAP) {
                return Double.compare(a.distanceToSqr(player), b.distanceToSqr(player));
            }
            double aDot = player.getLookAngle().dot(a.getBoundingBox().getCenter()
                    .subtract(player.getEyePosition()).normalize());
            double bDot = player.getLookAngle().dot(b.getBoundingBox().getCenter()
                    .subtract(player.getEyePosition()).normalize());
            if (airMode == AirMode.MATRIX) return Double.compare(bDot, aDot);
            // NATURAL balances view direction and distance instead of snapping to one criterion.
            double aScore = (1.0 - aDot) * 4.0 + a.distanceToSqr(player) / rangeSq * 0.5;
            double bScore = (1.0 - bDot) * 4.0 + b.distanceToSqr(player) / rangeSq * 0.5;
            return Double.compare(aScore, bScore);
        }).orElse(null);

        // A small action-bar hint leaves the actual attack under the player's control.
        if (target != null && targetMessageCooldown == 0) {
            player.displayClientMessage(Component.literal("Air Helper • " + target.getDisplayName().getString()), true);
            targetMessageCooldown = 12;
        }
    }

    private static void autoSwap(Minecraft client) {
        if (client.player == null || client.gameMode == null) return;
        ItemStack offhand = client.player.getOffhandItem();
        boolean wantSphere;
        boolean wantTalisman;

        switch (swapMode) {
            case TALISMAN_TO_SPHERE -> {
                // Alternate between a talisman and a sphere, based on the current offhand item.
                if (isTalisman(offhand)) {
                    wantSphere = true;
                    wantTalisman = false;
                } else {
                    wantSphere = false;
                    wantTalisman = true;
                }
            }
            case TALISMAN_TO_TALISMAN -> {
                wantSphere = false;
                wantTalisman = true;
            }
            case SPHERE_TO_SPHERE -> {
                wantSphere = true;
                wantTalisman = false;
            }
            default -> { return; }
        }

        int target = findSlot(client, wantSphere, wantTalisman, offhand);
        if (target < 0) {
            action(client, wantSphere
                    ? "AutoSwap: сфера не найдена в инвентаре"
                    : "AutoSwap: талисман не найден в инвентаре");
            return;
        }

        int syncSlot = target < 9 ? target + 36 : target;
        client.gameMode.handleInventoryMouseClick(client.player.inventoryMenu.containerId,
                syncSlot, 40, ClickType.SWAP, client.player);
    }

    private static int findSlot(Minecraft client, boolean preferSphere, boolean preferTalisman, ItemStack exclude) {
        for (int i = 0; i < 36; i++) {
            ItemStack stack = client.player.getInventory().getItem(i);
            if (stack.isEmpty() || ItemStack.isSameItemSameComponents(stack, exclude)) continue;
            if (preferSphere && isSphere(stack)) return i;
            if (preferTalisman && isTalisman(stack)) return i;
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

    private static void usePearlFromInventory(Minecraft client) {
        if (client.player == null || client.gameMode == null) return;
        int previous = client.player.getInventory().getSelectedSlot();
        for (int slot = 0; slot < 9; slot++) {
            if (client.player.getInventory().getItem(slot).is(Items.ENDER_PEARL)) {
                client.player.getInventory().setSelectedSlot(slot);
                client.gameMode.useItem(client.player, InteractionHand.MAIN_HAND);
                if (pearlReturnSlot) client.player.getInventory().setSelectedSlot(previous);
                return;
            }
        }
        int inventorySlot = -1;
        for (int slot = 9; slot < 36; slot++) {
            if (client.player.getInventory().getItem(slot).is(Items.ENDER_PEARL)) {
                inventorySlot = slot;
                break;
            }
        }
        if (inventorySlot < 0) {
            action(client, "Перл не найден в инвентаре");
            return;
        }
        int container = client.player.inventoryMenu.containerId;
        client.gameMode.handleInventoryMouseClick(container, inventorySlot, previous, ClickType.SWAP, client.player);
        client.player.getInventory().setSelectedSlot(previous);
        client.gameMode.useItem(client.player, InteractionHand.MAIN_HAND);
        if (pearlReturnSlot) {
            client.gameMode.handleInventoryMouseClick(container, inventorySlot, previous, ClickType.SWAP, client.player);
            client.player.getInventory().setSelectedSlot(previous);
        }
    }

    private static void useFunTimeItem(Minecraft client, String... keywords) {
        if (client.player == null || client.gameMode == null) return;
        int found = -1;
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = client.player.getInventory().getItem(slot);
            if (stack.isEmpty()) continue;
            String name = stack.getHoverName().getString().toLowerCase(Locale.ROOT);
            for (String keyword : keywords) {
                if (name.contains(keyword.toLowerCase(Locale.ROOT))) {
                    found = slot;
                    break;
                }
            }
            if (found >= 0) break;
        }
        if (found < 0) {
            action(client, "Предмет FunTime не найден в хотбаре");
            return;
        }
        client.player.getInventory().setSelectedSlot(found);
        client.gameMode.useItem(client.player, InteractionHand.MAIN_HAND);
    }

    /** Compact keybind editor opened with Right Shift. */
    private static final class BindScreen extends Screen {
        private Bind waitingFor;
        private final Map<Bind, Button> bindButtons = new EnumMap<>(Bind.class);
        private Button swapModeButton;
        private Button airModeButton;
        private Button airRangeButton;

        private BindScreen() {
            super(Component.literal("UtilityMod — бинды"));
        }

        @Override
        protected void init() {
            bindButtons.clear();
            int panelWidth = 310;
            int rowHeight = 25;
            int panelHeight = 140 + Bind.values().length * rowHeight + 34;
            int left = (this.width - panelWidth) / 2;
            int top = (this.height - panelHeight) / 2;
            swapModeButton = addRenderableWidget(Button.builder(
                    Component.literal(swapModeName()), button -> {
                        swapMode = SwapMode.values()[(swapMode.ordinal() + 1) % SwapMode.values().length];
                        button.setMessage(Component.literal(swapModeName()));
                    }).bounds(left + 12, top + 35, panelWidth - 24, 21).build());

            airModeButton = addRenderableWidget(Button.builder(
                    Component.literal(airModeName()), button -> {
                        airMode = AirMode.values()[(airMode.ordinal() + 1) % AirMode.values().length];
                        button.setMessage(Component.literal(airModeName()));
                    }).bounds(left + 12, top + 60, panelWidth - 24, 21).build());
            airRangeButton = addRenderableWidget(Button.builder(
                    Component.literal(airRangeName()), button -> {
                        airRange = airRange >= 6.0 ? 2.0 : Math.min(6.0, airRange + 0.5);
                        button.setMessage(Component.literal(airRangeName()));
                    }).bounds(left + 12, top + 85, panelWidth - 24, 21).build());

            int y = top + 120;

            for (Bind bind : Bind.values()) {
                final Bind selected = bind;
                addRenderableWidget(Button.builder(
                        Component.literal(bind.description), button -> {
                            waitingFor = selected;
                            refreshButtons();
                        }).bounds(left + 12, y, 190, 21).build());
                Button keyButton = addRenderableWidget(Button.builder(
                        Component.literal(keyName(bind)), button -> {
                            waitingFor = selected;
                            refreshButtons();
                        }).bounds(left + 208, y, 90, 21).build());
                bindButtons.put(bind, keyButton);
                y += rowHeight;
            }

            addRenderableWidget(Button.builder(Component.literal("Закрыть"), button -> onClose())
                    .bounds(left + panelWidth - 102, top + panelHeight - 29, 90, 20).build());
            refreshButtons();
        }

        private void refreshButtons() {
            for (Bind bind : Bind.values()) {
                Button button = bindButtons.get(bind);
                if (button != null) {
                    button.setMessage(Component.literal(waitingFor == bind
                            ? "Нажми клавишу…" : keyName(bind)));
                }
            }
        }

        @Override
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            this.renderBackground(graphics, mouseX, mouseY, partialTick);
            int panelWidth = 310;
            int panelHeight = 140 + Bind.values().length * 25 + 34;
            int left = (this.width - panelWidth) / 2;
            int top = (this.height - panelHeight) / 2;
            graphics.fill(left, top, left + panelWidth, top + panelHeight, 0xF0181818);
            graphics.fill(left, top, left + panelWidth, top + 2, 0xFFFFFFFF);
            graphics.drawCenteredString(this.font, "UTILITY MOD  /  KEYBINDS", this.width / 2, top + 12, 0xFFFFFFFF);
            graphics.drawCenteredString(this.font, "AUTOSWAP MODE", this.width / 2, top + 25, 0xFFB8B8B8);
            graphics.drawCenteredString(this.font, "AIR HELPER  /  MANUAL ASSIST", this.width / 2, top + 48, 0xFFB8B8B8);
            graphics.drawCenteredString(this.font, "Wall Check: ON  •  Attack: MANUAL", this.width / 2, top + 108, 0xFFB8B8B8);
            graphics.drawCenteredString(this.font, waitingFor == null
                    ? "Нажми на клавишу справа, чтобы изменить бинт"
                    : "Нажми новую клавишу (ESC — отмена)", this.width / 2, top + panelHeight - 43, 0xFFB8B8B8);
            super.render(graphics, mouseX, mouseY, partialTick);
        }

        @Override
        public boolean keyPressed(KeyEvent event) {
            int keyCode = event.key();
            if (waitingFor != null) {
                if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                    waitingFor = null;
                    refreshButtons();
                    return true;
                }
                waitingFor.mapping.setKey(InputConstants.getKey(event));
                KeyMapping.resetMapping();
                Minecraft.getInstance().options.save();
                waitingFor = null;
                refreshButtons();
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_RIGHT_SHIFT || keyCode == GLFW.GLFW_KEY_ESCAPE) {
                onClose();
                return true;
            }
            return super.keyPressed(event);
        }

        @Override
        public void onClose() {
            Minecraft.getInstance().setScreen(null);
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }

        private static String swapModeName() {
            return switch (swapMode) {
                case TALISMAN_TO_SPHERE -> "Талисман ↔ Сфера";
                case TALISMAN_TO_TALISMAN -> "Талисман ↔ Талисман";
                case SPHERE_TO_SPHERE -> "Сфера ↔ Сфера";
            };
        }

        private static String airModeName() {
            return "Air Helper Mode: " + airMode.name();
        }

        private static String airRangeName() {
            return String.format(Locale.ROOT, "Target Range: %.1f blocks", airRange);
        }

        private static String keyName(Bind bind) {
            return bind.mapping == null ? "—" : bind.mapping.getTranslatedKeyMessage().getString();
        }
    }

}
