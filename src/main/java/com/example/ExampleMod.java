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
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

import java.util.Comparator;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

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

    private enum AirMode { MATRIX, SNAP, MATRIX_SNAP, LOCK_HIT }

    private static final Map<Bind, KeyMapping> KEYS = new EnumMap<>(Bind.class);
    private static KeyMapping menuKey;
    private static SwapMode swapMode = SwapMode.TALISMAN_TO_SPHERE;
    private static AirMode airMode = AirMode.MATRIX;
    private static boolean airHelperEnabled;
    private static boolean panicHidden;
    private static boolean savedAirHelper;
    private static int airCooldown;
    private static int sprintBlockTicks;
    private static boolean hitThisFall;
    private static boolean pearlReturnSlot = true;
    private static final double AIR_RANGE = 3.6;
    private static final float MAX_STEP_YAW = 18.0F;
    private static final float MAX_STEP_PITCH = 12.0F;

    @Override
    public void onInitializeClient() {
        menuKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.silenthud.open_menu", InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT, KeyMapping.Category.MISC));

        for (Bind bind : Bind.values()) {
            KeyMapping key = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                    "key.silenthud." + bind.name().toLowerCase(Locale.ROOT),
                    InputConstants.Type.KEYSYM,
                    bind.defaultKey,
                    KeyMapping.Category.MISC));
            bind.mapping = key;
            KEYS.put(bind, key);
        }

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            RotationManager.clear();

            if (sprintBlockTicks > 0) {
                sprintBlockTicks--;
                if (client.player != null) {
                    client.player.setSprinting(false);
                }
                if (sprintBlockTicks == 0 && client.options != null && client.options.keySprint != null) {
                    client.options.keySprint.setDown(false);
                }
            }

            if (menuKey != null && menuKey.consumeClick() && client.screen == null) {
                client.setScreen(new BindScreen());
            }
            if (client.screen instanceof BindScreen) return;

            if (pressed(client, Bind.PANIC)) {
                panicHidden = !panicHidden;
                if (panicHidden) {
                    savedAirHelper = airHelperEnabled;
                    airHelperEnabled = false;
                    sprintBlockTicks = 0;
                    action(client, "Мод скрыт (PgUp — вернуть)");
                } else {
                    airHelperEnabled = savedAirHelper;
                    action(client, "Мод восстановлен");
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

            if (client.player == null || client.level == null || !airHelperEnabled) {
                resetAirHelper();
                return;
            }
            tickAirHelper(client, client.player);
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
        airCooldown = 0;
        sprintBlockTicks = 0;
        hitThisFall = false;
    }

    private static void blockSprintAfterHit(Minecraft client, Player player, int ticks) {
        sprintBlockTicks = Math.max(sprintBlockTicks, ticks);
        player.setSprinting(false);
        if (client.options != null && client.options.keySprint != null) {
            client.options.keySprint.setDown(false);
        }
    }

    private static void tickAirHelper(Minecraft client, Player player) {
        if (airCooldown > 0) airCooldown--;
        if (player.onGround()) hitThisFall = false;
        if (client.level == null || client.gameMode == null || client.screen != null) return;

        double rangeSq = AIR_RANGE * AIR_RANGE;
        LivingEntity target = client.level.getEntitiesOfClass(
                LivingEntity.class,
                player.getBoundingBox().inflate(AIR_RANGE),
                entity -> entity.isAlive() && entity != player
                        && entity.distanceToSqr(player) <= rangeSq
                        && player.hasLineOfSight(entity)
                        && (airMode == AirMode.SNAP || airMode == AirMode.LOCK_HIT || isTargetInView(client, player, entity)))
                .stream().min(Comparator.comparingDouble(entity -> entity.distanceToSqr(player))).orElse(null);

        if (target == null) return;

        Vec3 aimPoint = target.getBoundingBox().getCenter();

        if (airMode == AirMode.LOCK_HIT) {
            instantLookAt(player, aimPoint);
        }

        if (player.onGround() || hitThisFall || airCooldown > 0
                || player.getAttackStrengthScale(0.5F) < 0.88F || !canAirStrike(player)) return;

        if (airMode == AirMode.SNAP) {
            snapLookAt(player, aimPoint, 0.45F);
        } else if (airMode == AirMode.MATRIX_SNAP) {
            snapLookAt(player, aimPoint, 0.25F);
        }

        if (player.isSprinting()) player.setSprinting(false);
        client.gameMode.attack(player, target);
        player.swing(InteractionHand.MAIN_HAND);
        blockSprintAfterHit(client, player, 6);
        hitThisFall = true;
        airCooldown = weaponCooldown(player.getMainHandItem());
    }

    private static void instantLookAt(Player player, Vec3 targetPos) {
        Vec3 eyePos = player.getEyePosition(1.0F);
        double dx = targetPos.x - eyePos.x;
        double dy = targetPos.y - eyePos.y;
        double dz = targetPos.z - eyePos.z;
        double horiz = Math.sqrt(dx * dx + dz * dz);

        float targetYaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float targetPitch = Mth.clamp((float) (-Math.toDegrees(Math.atan2(dy, horiz))), -90.0F, 90.0F);

        player.setYRot(targetYaw);
        player.setXRot(targetPitch);
        player.yRotO = targetYaw;
        player.xRotO = targetPitch;
    }

    private static void snapLookAt(Player player, Vec3 targetPos, float factor) {
        Vec3 eyePos = player.getEyePosition(1.0F);
        double dx = targetPos.x - eyePos.x;
        double dy = targetPos.y - eyePos.y;
        double dz = targetPos.z - eyePos.z;
        double horiz = Math.sqrt(dx * dx + dz * dz);

        float targetYaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float targetPitch = (float) (-Math.toDegrees(Math.atan2(dy, horiz)));

        float yawDiff = Mth.wrapDegrees(targetYaw - player.getYRot());
        float pitchDiff = Mth.wrapDegrees(targetPitch - player.getXRot());

        float yawStep = Mth.clamp(yawDiff * factor, -MAX_STEP_YAW, MAX_STEP_YAW);
        float pitchStep = Mth.clamp(pitchDiff * factor, -MAX_STEP_PITCH, MAX_STEP_PITCH);

        player.setYRot(player.getYRot() + yawStep);
        player.setXRot(Mth.clamp(player.getXRot() + pitchStep, -90.0F, 90.0F));
    }

    private static boolean isTargetInView(Minecraft client, Player player, LivingEntity target) {
        Vec3 eyePos = player.getEyePosition(1.0F);
        Vec3 lookVec = player.getLookAngle().normalize();

        double fovDeg = client.options.fov().get();
        double halfFovRad = Math.toRadians(Mth.clamp(fovDeg * 0.55, 25.0, 85.0));
        double minDot = Math.cos(halfFovRad);

        AABB box = target.getBoundingBox();
        Vec3[] checkPoints = new Vec3[] {
                box.getCenter(),
                new Vec3((box.minX + box.maxX) * 0.5, box.minY + 0.15, (box.minZ + box.maxZ) * 0.5),
                new Vec3((box.minX + box.maxX) * 0.5, box.maxY - 0.15, (box.minZ + box.maxZ) * 0.5)
        };

        for (Vec3 point : checkPoints) {
            Vec3 toPoint = point.subtract(eyePos);
            double lenSq = toPoint.lengthSqr();
            if (lenSq < 1.0e-6) return true;
            double dot = lookVec.dot(toPoint.scale(1.0 / Math.sqrt(lenSq)));
            if (dot >= minDot) return true;
        }
        return false;
    }

    private static boolean canAirStrike(Player player) {
        return !player.isInWater() && !player.isInLava() && !player.onClimbable()
                && !player.isPassenger() && !player.isFallFlying()
                && player.getDeltaMovement().y < -0.02 && player.fallDistance > 0.0F;
    }

    private static int weaponCooldown(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return 4;
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().toLowerCase(Locale.ROOT);
        if (id.contains("netherite_axe") || id.contains("diamond_axe")) return 12;
        if (id.endsWith("_axe")) return 14;
        if (id.endsWith("_sword")) return 7;
        if (id.contains("trident") || id.contains("spear")) return 10;
        if (id.endsWith("_pickaxe") || id.endsWith("_shovel")) return 11;
        return 6;
    }

    private static void autoSwap(Minecraft client) {
        if (client.player == null || client.gameMode == null) return;
        ItemStack offhand = client.player.getOffhandItem();
        boolean wantSphere;
        boolean wantTalisman;

        switch (swapMode) {
            case TALISMAN_TO_SPHERE -> {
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

    private static final class BindScreen extends Screen {
        private Bind waitingFor;
        private final Map<Bind, Button> bindButtons = new EnumMap<>(Bind.class);
        private Button swapModeButton;
        private Button airModeButton;

        private BindScreen() {
            super(Component.literal("Бинды"));
        }

        @Override
        protected void init() {
            bindButtons.clear();
            int panelWidth = 310;
            int rowHeight = 25;
            int panelHeight = 108 + Bind.values().length * rowHeight + 34;
            int left = (this.width - panelWidth) / 2;
            int top = (this.height - panelHeight) / 2;

            swapModeButton = addRenderableWidget(Button.builder(
                    Component.literal(swapModeName()), button -> {
                        swapMode = SwapMode.values()[(swapMode.ordinal() + 1) % SwapMode.values().length];
                        button.setMessage(Component.literal(swapModeName()));
                    }).bounds(left + 12, top + 35, panelWidth - 24, 20).build());

            airModeButton = addRenderableWidget(Button.builder(
                    Component.literal("Air Helper: " + airModeName()), button -> {
                        airMode = AirMode.values()[(airMode.ordinal() + 1) % AirMode.values().length];
                        button.setMessage(Component.literal("Air Helper: " + airModeName()));
                    }).bounds(left + 12, top + 60, panelWidth - 24, 20).build());

            int y = top + 89;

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
            int panelHeight = 108 + Bind.values().length * 25 + 34;
            int left = (this.width - panelWidth) / 2;
            int top = (this.height - panelHeight) / 2;
            graphics.fill(left, top, left + panelWidth, top + panelHeight, 0xF0181818);
            graphics.fill(left, top, left + panelWidth, top + 2, 0xFFFFFFFF);
            graphics.drawCenteredString(this.font, "KEYBINDS", this.width / 2, top + 12, 0xFFFFFFFF);
            graphics.drawCenteredString(this.font, "AUTOSWAP MODE", this.width / 2, top + 25, 0xFFB8B8B8);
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
            return switch (airMode) {
                case MATRIX -> "Matrix";
                case SNAP -> "Snap";
                case MATRIX_SNAP -> "Matrix + Snap";
                case LOCK_HIT -> "Lock + Hit";
            };
        }

        private static String keyName(Bind bind) {
            return bind.mapping == null ? "—" : bind.mapping.getTranslatedKeyMessage().getString();
        }
    }
}package com.example;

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
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

import java.util.Comparator;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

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

    private enum AirMode { MATRIX, SNAP, MATRIX_SNAP, LOCK_HIT }

    private static final Map<Bind, KeyMapping> KEYS = new EnumMap<>(Bind.class);
    private static KeyMapping menuKey;
    private static SwapMode swapMode = SwapMode.TALISMAN_TO_SPHERE;
    private static AirMode airMode = AirMode.MATRIX;
    private static boolean airHelperEnabled;
    private static boolean panicHidden;
    private static boolean savedAirHelper;
    private static int airCooldown;
    private static boolean hitThisFall;
    private static boolean pearlReturnSlot = true;
    private static final double AIR_RANGE = 3.6;
    private static final float MAX_STEP_YAW = 18.0F;
    private static final float MAX_STEP_PITCH = 12.0F;

    @Override
    public void onInitializeClient() {
        menuKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.silenthud.open_menu", InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT, KeyMapping.Category.MISC));

        for (Bind bind : Bind.values()) {
            KeyMapping key = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                    "key.silenthud." + bind.name().toLowerCase(Locale.ROOT),
                    InputConstants.Type.KEYSYM,
                    bind.defaultKey,
                    KeyMapping.Category.MISC));
            bind.mapping = key;
            KEYS.put(bind, key);
        }

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            RotationManager.clear();

            if (menuKey != null && menuKey.consumeClick() && client.screen == null) {
                client.setScreen(new BindScreen());
            }
            if (client.screen instanceof BindScreen) return;

            if (pressed(client, Bind.PANIC)) {
                panicHidden = !panicHidden;
                if (panicHidden) {
                    savedAirHelper = airHelperEnabled;
                    airHelperEnabled = false;
                    action(client, "Мод скрыт (PgUp — вернуть)");
                } else {
                    airHelperEnabled = savedAirHelper;
                    action(client, "Мод восстановлен");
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

            if (client.player == null || client.level == null || !airHelperEnabled) {
                resetAirHelper();
                return;
            }
            tickAirHelper(client, client.player);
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
        airCooldown = 0;
        hitThisFall = false;
    }

    private static void tickAirHelper(Minecraft client, Player player) {
        if (airCooldown > 0) airCooldown--;
        if (player.onGround()) hitThisFall = false;
        if (client.level == null || client.gameMode == null || client.screen != null) return;

        double rangeSq = AIR_RANGE * AIR_RANGE;
        LivingEntity target = client.level.getEntitiesOfClass(
                LivingEntity.class,
                player.getBoundingBox().inflate(AIR_RANGE),
                entity -> entity.isAlive() && entity != player
                        && entity.distanceToSqr(player) <= rangeSq
                        && player.hasLineOfSight(entity)
                        && (airMode == AirMode.SNAP || airMode == AirMode.LOCK_HIT || isTargetInView(client, player, entity)))
                .stream().min(Comparator.comparingDouble(entity -> entity.distanceToSqr(player))).orElse(null);

        if (target == null) return;

        Vec3 aimPoint = target.getBoundingBox().getCenter();

        if (airMode == AirMode.LOCK_HIT) {
            instantLookAt(player, aimPoint);
        }

        if (player.onGround() || hitThisFall || airCooldown > 0
                || player.getAttackStrengthScale(0.5F) < 0.88F || !canAirStrike(player)) return;

        if (airMode == AirMode.SNAP) {
            snapLookAt(player, aimPoint, 0.45F);
        } else if (airMode == AirMode.MATRIX_SNAP) {
            snapLookAt(player, aimPoint, 0.25F);
        }

        if (player.isSprinting()) player.setSprinting(false);
        client.gameMode.attack(player, target);
        player.swing(InteractionHand.MAIN_HAND);
        hitThisFall = true;
        airCooldown = weaponCooldown(player.getMainHandItem());
    }

    private static void instantLookAt(Player player, Vec3 targetPos) {
        Vec3 eyePos = player.getEyePosition(1.0F);
        double dx = targetPos.x - eyePos.x;
        double dy = targetPos.y - eyePos.y;
        double dz = targetPos.z - eyePos.z;
        double horiz = Math.sqrt(dx * dx + dz * dz);

        float targetYaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float targetPitch = Mth.clamp((float) (-Math.toDegrees(Math.atan2(dy, horiz))), -90.0F, 90.0F);

        player.setYRot(targetYaw);
        player.setXRot(targetPitch);
        player.yRotO = targetYaw;
        player.xRotO = targetPitch;
    }

    private static void snapLookAt(Player player, Vec3 targetPos, float factor) {
        Vec3 eyePos = player.getEyePosition(1.0F);
        double dx = targetPos.x - eyePos.x;
        double dy = targetPos.y - eyePos.y;
        double dz = targetPos.z - eyePos.z;
        double horiz = Math.sqrt(dx * dx + dz * dz);

        float targetYaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float targetPitch = (float) (-Math.toDegrees(Math.atan2(dy, horiz)));

        float yawDiff = Mth.wrapDegrees(targetYaw - player.getYRot());
        float pitchDiff = Mth.wrapDegrees(targetPitch - player.getXRot());

        float yawStep = Mth.clamp(yawDiff * factor, -MAX_STEP_YAW, MAX_STEP_YAW);
        float pitchStep = Mth.clamp(pitchDiff * factor, -MAX_STEP_PITCH, MAX_STEP_PITCH);

        player.setYRot(player.getYRot() + yawStep);
        player.setXRot(Mth.clamp(player.getXRot() + pitchStep, -90.0F, 90.0F));
    }

    private static boolean isTargetInView(Minecraft client, Player player, LivingEntity target) {
        Vec3 eyePos = player.getEyePosition(1.0F);
        Vec3 lookVec = player.getLookAngle().normalize();

        double fovDeg = client.options.fov().get();
        double halfFovRad = Math.toRadians(Mth.clamp(fovDeg * 0.55, 25.0, 85.0));
        double minDot = Math.cos(halfFovRad);

        AABB box = target.getBoundingBox();
        Vec3[] checkPoints = new Vec3[] {
                box.getCenter(),
                new Vec3((box.minX + box.maxX) * 0.5, box.minY + 0.15, (box.minZ + box.maxZ) * 0.5),
                new Vec3((box.minX + box.maxX) * 0.5, box.maxY - 0.15, (box.minZ + box.maxZ) * 0.5)
        };

        for (Vec3 point : checkPoints) {
            Vec3 toPoint = point.subtract(eyePos);
            double lenSq = toPoint.lengthSqr();
            if (lenSq < 1.0e-6) return true;
            double dot = lookVec.dot(toPoint.scale(1.0 / Math.sqrt(lenSq)));
            if (dot >= minDot) return true;
        }
        return false;
    }

    private static boolean canAirStrike(Player player) {
        return !player.isInWater() && !player.isInLava() && !player.onClimbable()
                && !player.isPassenger() && !player.isFallFlying()
                && player.getDeltaMovement().y < -0.02 && player.fallDistance > 0.0F;
    }

    private static int weaponCooldown(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return 4;
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().toLowerCase(Locale.ROOT);
        if (id.contains("netherite_axe") || id.contains("diamond_axe")) return 12;
        if (id.endsWith("_axe")) return 14;
        if (id.endsWith("_sword")) return 7;
        if (id.contains("trident") || id.contains("spear")) return 10;
        if (id.endsWith("_pickaxe") || id.endsWith("_shovel")) return 11;
        return 6;
    }

    private static void autoSwap(Minecraft client) {
        if (client.player == null || client.gameMode == null) return;
        ItemStack offhand = client.player.getOffhandItem();
        boolean wantSphere;
        boolean wantTalisman;

        switch (swapMode) {
            case TALISMAN_TO_SPHERE -> {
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

    private static final class BindScreen extends Screen {
        private Bind waitingFor;
        private final Map<Bind, Button> bindButtons = new EnumMap<>(Bind.class);
        private Button swapModeButton;
        private Button airModeButton;

        private BindScreen() {
            super(Component.literal("Бинды"));
        }

        @Override
        protected void init() {
            bindButtons.clear();
            int panelWidth = 310;
            int rowHeight = 25;
            int panelHeight = 108 + Bind.values().length * rowHeight + 34;
            int left = (this.width - panelWidth) / 2;
            int top = (this.height - panelHeight) / 2;

            swapModeButton = addRenderableWidget(Button.builder(
                    Component.literal(swapModeName()), button -> {
                        swapMode = SwapMode.values()[(swapMode.ordinal() + 1) % SwapMode.values().length];
                        button.setMessage(Component.literal(swapModeName()));
                    }).bounds(left + 12, top + 35, panelWidth - 24, 20).build());

            airModeButton = addRenderableWidget(Button.builder(
                    Component.literal("Air Helper: " + airModeName()), button -> {
                        airMode = AirMode.values()[(airMode.ordinal() + 1) % AirMode.values().length];
                        button.setMessage(Component.literal("Air Helper: " + airModeName()));
                    }).bounds(left + 12, top + 60, panelWidth - 24, 20).build());

            int y = top + 89;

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
            int panelHeight = 108 + Bind.values().length * 25 + 34;
            int left = (this.width - panelWidth) / 2;
            int top = (this.height - panelHeight) / 2;
            graphics.fill(left, top, left + panelWidth, top + panelHeight, 0xF0181818);
            graphics.fill(left, top, left + panelWidth, top + 2, 0xFFFFFFFF);
            graphics.drawCenteredString(this.font, "KEYBINDS", this.width / 2, top + 12, 0xFFFFFFFF);
            graphics.drawCenteredString(this.font, "AUTOSWAP MODE", this.width / 2, top + 25, 0xFFB8B8B8);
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
            return switch (airMode) {
                case MATRIX -> "Matrix";
                case SNAP -> "Snap";
                case MATRIX_SNAP -> "Matrix + Snap";
                case LOCK_HIT -> "Lock + Hit";
            };
        }

        private static String keyName(Bind bind) {
            return bind.mapping == null ? "—" : bind.mapping.getTranslatedKeyMessage().getString();
        }
    }
}
