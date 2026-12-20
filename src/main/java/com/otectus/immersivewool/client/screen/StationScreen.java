package com.otectus.immersivewool.client.screen;

import com.otectus.immersivewool.blockentity.StationBlockEntity;
import com.otectus.immersivewool.client.KeyBindings;
import com.otectus.immersivewool.client.session.ClientSession;
import com.otectus.immersivewool.job.JobState;
import com.otectus.immersivewool.job.Operation;
import com.otectus.immersivewool.material.YarnGrade;
import com.otectus.immersivewool.menu.StationAction;
import com.otectus.immersivewool.menu.StationMenu;
import com.otectus.immersivewool.network.packet.SessionEndPacket;
import com.otectus.immersivewool.session.SessionResult;
import com.otectus.immersivewool.station.JobPlan;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * Shared station screen. The first view answers, in order: what can I make here (headline), what will it cost
 * (costs), what is missing (the blocker, in words), and what do I do next (hint). It is computed every frame from the
 * menu's synced slots with the same planner the server uses at Start. While a skill session runs the station slots
 * hide and the session panel takes their place; Help pauses the session, Esc saves it.
 */
public abstract class StationScreen<M extends StationMenu> extends AbstractContainerScreen<M> {
    public static final int W = 300;
    public static final int H = 236;
    protected static final int TOP_Y = 28;
    protected static final int BUTTON_Y = 126;

    protected final List<Spec> specs = new ArrayList<>();
    @Nullable protected ClientSession session;
    @Nullable protected SessionResult shownResult;
    @Nullable protected Operation shownOperation;
    private JobPlan preview;
    private final java.util.Map<String, com.otectus.immersivewool.client.animation.MechanicalAnimationState.Follower> visualValues = new java.util.HashMap<>();

    /** Display-only smoothing of synchronized gauges, never extrapolating beyond received progress. */
    protected float visualValue(String key, float target, float maxPerTick) {
        var value = visualValues.computeIfAbsent(key, k -> new com.otectus.immersivewool.client.animation.MechanicalAnimationState.Follower());
        double time = minecraft.level.getGameTime() + minecraft.getFrameTime();
        if (com.otectus.immersivewool.config.ClientConfig.REDUCED_MOTION.get()) value.snap(time, target);
        return (float) value.update(time, target, maxPerTick);
    }
    private final java.util.Map<Button, StationAction> actions = new java.util.HashMap<>();
    @Nullable protected Component endMessage;
    protected int endMessageTicks;

    protected record Spec(Button button, BooleanSupplier visible, Supplier<Component> label) {}

    protected StationScreen(M menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = W;
        this.imageHeight = H;
        this.inventoryLabelX = StationMenu.PLAYER_INV_X;
        this.inventoryLabelY = StationMenu.PLAYER_INV_Y - 11;
    }

    /** Client preview from the menu's synced slots. */
    protected abstract JobPlan plan();

    /** Left edge of the information panel (relative). */
    protected abstract int infoX();

    protected abstract void addStationButtons();

    /** Draws job status lines (progress, sealed, held...) and returns the y below them. */
    protected abstract int renderJobState(GuiGraphics g, int x, int y, int w);

    /** Colour of the material in this station, for session drawing. */
    protected int materialRgb() {
        return 0xF0F0F0;
    }

    @Override
    protected void init() {
        super.init();
        AccessibilityScreen.sendAssistRequest();
        specs.clear();
        actions.clear();
        addStationButtons();
        addSpec(Component.translatable("button.immersive_wool.next_batch"), 6, BUTTON_Y, 88,
                () -> { shownResult = null; updateButtons(); }, () -> shownResult != null && !hasJob(), null);
        addSpec(Component.translatable("button.immersive_wool.help"), W - 32, 5, 24, this::openHelp, () -> true, null);
        ClientSession current = ClientSession.current();
        if (current != null && current.pos().equals(menu.pos())) session = current;
        if (session != null && session.paused()) session.resume();
        updateButtons();
    }

    protected Button addSpec(Component label, int x, int y, int w, Runnable action, BooleanSupplier visible, @Nullable Supplier<Component> dynamic) {
        Button button = Button.builder(label, b -> action.run()).bounds(leftPos + x, topPos + y, w, 18).build(ArtButton::new);
        addRenderableWidget(button);
        specs.add(new Spec(button, visible, dynamic == null ? () -> label : dynamic));
        button.setTooltip(net.minecraft.client.gui.components.Tooltip.create(label));
        return button;
    }

    protected Button actionButton(Component label, int x, int w, StationAction action, BooleanSupplier visible) {
        Button button = addSpec(label, x, BUTTON_Y, w, () -> send(action), visible, null);
        actions.put(button, action);
        return button;
    }

    protected Button actionButton(Supplier<Component> label, int x, int w, StationAction action, BooleanSupplier visible) {
        Button button = addSpec(label.get(), x, BUTTON_Y, w, () -> send(action), visible, label);
        actions.put(button, action);
        return button;
    }

    protected void send(StationAction action) {
        shownResult = null;
        if (minecraft != null && minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, action.id());
    }

    public void attachSession(ClientSession attached) {
        this.session = attached;
        this.shownResult = null;
        updateButtons();
    }

    public void sessionEnded(SessionEndPacket packet) {
        if (session != null && session.id() == packet.sessionId()) {
            if (packet.result() != null) {
                shownResult = packet.result();
                shownOperation = session.operation();
            }
            if (!packet.notice().isEmpty()) {
                endMessage = Component.translatable("notice.immersive_wool." + packet.notice());
                endMessageTicks = 120;
            }
            session = null;
            updateButtons();
        }
    }

    protected boolean inSession() {
        return session != null && !session.ended() && menu.sessionView();
    }

    protected int jobState() {
        return menu.value(0);
    }

    protected boolean hasJob() {
        return jobState() != 0;
    }

    protected boolean jobIs(JobState state) {
        return jobState() == state.ordinal() + 1;
    }

    protected void updateButtons() {
        boolean sessionShown = session != null && !session.ended();
        preview = !hasJob() && minecraft != null && minecraft.level != null ? plan() : null;
        for (Spec spec : specs) {
            spec.button.visible = !sessionShown && spec.visible.getAsBoolean();
            spec.button.setMessage(spec.label.get());
            StationAction action = actions.get(spec.button);
            String tip = action == StationAction.TOGGLE_AUTO ? "auto" : action == StationAction.TOGGLE_MIX_GRADES ? "mix"
                    : action == StationAction.PACKAGE ? "package" : action == StationAction.TOGGLE_MODE ? "mode" : null;
            if (tip != null) spec.button.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("tooltip.immersive_wool." + tip)));
            if (action == StationAction.START) {
                spec.button.visible &= shownResult == null;
                spec.button.active = preview != null && preview.ready();
                if (preview != null) spec.button.setTooltip(net.minecraft.client.gui.components.Tooltip.create(planDescription(preview)));
            }
        }
        // Help stays available during a session.
        if (!specs.isEmpty()) specs.get(specs.size() - 1).button.visible = true;
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (session != null) {
            session.tick();
            tickSessionView();
            if (session.ended()) session = null;
        }
        // Results remain until the next action or closing the screen; no reading deadline.
        if (endMessageTicks > 0) endMessageTicks--;
        updateButtons();
    }

    protected void tickSessionView() {
    }

    // -------------------------------------------------------------------------------------------------- render

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        Panels.panel(g, leftPos, topPos, imageWidth, imageHeight);
        Panels.header(g, leftPos, topPos, imageWidth);
        if (!menu.sessionView()) {
            int panelX = separateInformationPanel() ? 104 : 7;
            GuiArt.frame(g, "paper", leftPos + panelX, topPos + 28, W - 7 - panelX, 94);
            int divider = Panels.highContrast() ? 0xFF999999 : 0xFF978B77;
            g.fill(leftPos + 6, topPos + 147, leftPos + inventoryLabelX - 4, topPos + 148, divider);
            g.fill(leftPos + inventoryLabelX + font.width(playerInventoryTitle) + 4, topPos + 147, leftPos + W - 6, topPos + 148, divider);
        }
        for (Slot slot : menu.slots) {
            if (!slot.isActive()) continue;
            if (slot instanceof StationMenu.StationSlot stationSlot && stationSlot.output()) Panels.outputSlot(g, leftPos + slot.x, topPos + slot.y);
            else Panels.slot(g, leftPos + slot.x, topPos + slot.y);
            if (slot instanceof StationMenu.StationSlot stationSlot) {
                if (!slot.hasItem() && !stationSlot.output()) {
                    net.minecraft.world.item.ItemStack ghost = slotGhost(stationSlot.stationIndex());
                    if (!ghost.isEmpty()) {
                        g.renderItem(ghost, leftPos + slot.x, topPos + slot.y);
                        g.fill(leftPos + slot.x, topPos + slot.y, leftPos + slot.x + 16, topPos + slot.y + 16, 0xA08B8B8B);
                    }
                }
                if (inBounds(mouseX, mouseY, leftPos + slot.x - 1, topPos + slot.y - 1, 18, 18) && !slot.hasItem()) {
                    setTooltipForNextRenderPass(slotHint(stationSlot.stationIndex()));
                }
            }
        }
        if (session != null && !session.ended() && menu.sessionView()) {
            renderSession(g, leftPos + 6, topPos + TOP_Y, mouseX, mouseY, partialTick);
            return;
        }
        if (menu.sessionView()) {
            renderObserved(g, leftPos + 6, topPos + TOP_Y);
            return;
        }
        renderStationBackground(g, mouseX, mouseY);
        int x = leftPos + infoX();
        int w = W - infoX() - 6;
        int y = topPos + TOP_Y + 3;
        if (shownResult != null) {
            renderResult(g, x, y, w, shownResult);
            return;
        }
        y = renderJobState(g, x, y, w);
        if (endMessage != null && endMessageTicks > 0) y = Panels.wrapped(g, font, endMessage, x, y, w, Panels.accent()) + 2;
        if (!hasJob() || canStageWhileBusy()) {
            JobPlan plan = preview != null ? preview : plan();
            renderPlan(g, plan, x, y, w);
            GuiArt.icon(g, "info", x + w - 12, topPos + TOP_Y + 1);
            if (inBounds(mouseX, mouseY, x + w - 13, topPos + TOP_Y, 13, 14))
                setTooltipForNextRenderPass(planDescription(plan));
        }
    }

    /** Stations whose next batch can be staged while a job runs (the plan stays visible). */
    protected boolean canStageWhileBusy() {
        return false;
    }

    protected boolean separateInformationPanel() {
        return true;
    }

    protected void renderStationBackground(GuiGraphics g, int mouseX, int mouseY) {
    }

    protected void renderSession(GuiGraphics g, int x, int y, int mouseX, int mouseY, float partialTick) {
    }

    /** Another player's session: show who is working and that the station can only be inspected. */
    protected void renderObserved(GuiGraphics g, int x, int y) {
        Panels.inset(g, x, y, W - 12, 112);
        StationBlockEntity station = menu.station();
        String controller = station instanceof com.otectus.immersivewool.blockentity.ActiveStationBlockEntity active && active.view() != null
                ? active.view().controller() : "";
        Component who = controller.isEmpty() ? Component.translatable("notice.immersive_wool.in_use_unknown")
                : Component.translatable("notice.immersive_wool.in_use", controller);
        g.drawCenteredString(font, who, x + (W - 12) / 2, y + 44, 0xFFE0A0);
        g.drawCenteredString(font, Component.translatable("session.immersive_wool.observe"), x + (W - 12) / 2, y + 58, 0xD0D0D0);
    }

    protected Component slotHint(int index) {
        var slot = menu.stationSlot(index);
        return Component.translatable(slot != null && slot.output() ? "tooltip.immersive_wool.slot_output" : "tooltip.immersive_wool.slot_material");
    }

    protected net.minecraft.world.item.ItemStack slotGhost(int index) {
        return net.minecraft.world.item.ItemStack.EMPTY;
    }

    private Component planDescription(JobPlan plan) {
        var text = Component.empty();
        if (plan.headline != null) text.append(plan.headline).append("\n");
        for (Component cost : plan.costs) text.append(cost).append("\n");
        for (Component note : plan.notes) text.append(note).append("\n");
        if (plan.blocker != null) text.append(plan.blocker.component());
        else if (plan.hint != null) text.append(plan.hint.component());
        return text;
    }

    protected void renderPlan(GuiGraphics g, JobPlan plan, int x, int y, int w) {
        int bottom = topPos + BUTTON_Y - 7;
        Component next = plan.blocker != null ? plan.blocker.component() : plan.hint != null ? plan.hint.component() : Component.empty();
        int nextLines = Math.min(3, Math.max(1, Panels.lineCount(font, next, w - 15)));
        int statusY = bottom - nextLines * 10;
        // Reserve room for the blocker first; costs can never hide the way forward.
        if (plan.headline != null) y = Panels.bounded(g, font, plan.headline, x, y, w - 14, 2, Panels.accent()) + 3;
        for (Component cost : plan.costs) {
            if (y + 10 > statusY - 3) break;
            y = Panels.bounded(g, font, cost, x, y, w, Math.min(2, (statusY - 3 - y) / 10), Panels.text());
        }
        for (Component note : plan.notes) {
            if (y + 10 > statusY - 3) break;
            y = Panels.bounded(g, font, note, x, y, w, 1, Panels.dim());
        }
        g.fill(x, statusY - 3, x + w, statusY - 2, Panels.highContrast() ? 0xFF888888 : 0xFFB6A98F);
        GuiArt.icon(g, plan.blocker != null ? "warning" : "good", x, statusY - 2);
        Panels.bounded(g, font, next, x + 15, statusY, w - 15, nextLines, plan.blocker != null ? Panels.warn() : Panels.good());
    }

    protected void renderResult(GuiGraphics g, int x, int y, int w, SessionResult result) {
        GuiArt.icon(g, "good", x, y - 1);
        y = Panels.wrapped(g, font, Component.translatable("result.immersive_wool.title"), x + 15, y, w - 15, Panels.accent()) + 2;
        if (result.kind() == SessionResult.SPINNING) {
            y = Panels.wrapped(g, font, Component.translatable("result.immersive_wool.spin_score", result.score()), x, y, w, Panels.text());
            if (result.grade() >= 0) {
                YarnGrade grade = YarnGrade.values()[result.grade()];
                y = Panels.wrapped(g, font, Component.translatable("result.immersive_wool.grade", Component.translatable(grade.translationKey())), x, y, w, Panels.text());
            }
            y = Panels.wrapped(g, font, Component.translatable("result.immersive_wool.yarn", result.baseOutput()), x, y, w, Panels.good());
        } else {
            y = Panels.wrapped(g, font, Component.translatable("result.immersive_wool.yarn_score", result.yarnScore()), x, y, w, Panels.text());
            y = Panels.wrapped(g, font, Component.translatable("result.immersive_wool.weave_score", result.weavingScore()), x, y, w, Panels.text());
            y = Panels.wrapped(g, font, Component.translatable("result.immersive_wool.craftsmanship", result.craftsmanship()), x, y, w, Panels.text());
            y = Panels.wrapped(g, font, Component.translatable("result.immersive_wool.base", result.baseOutput()), x, y, w, Panels.good());
            y = Panels.wrapped(g, font, result.bonusOutput() > 0
                    ? Component.translatable("result.immersive_wool.bonus", result.bonusOutput(), result.maxBonus())
                    : Component.translatable("result.immersive_wool.no_bonus", result.maxBonus()), x, y, w, Panels.good());
        }
        Panels.wrapped(g, font, Component.translatable("result.immersive_wool.collect"), x, y + 2, w, Panels.dim());
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, 9, 9, 0xFFF1D8, false);
        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, Panels.text(), false);
    }

    /** The comparator toggle: short label, full explanation on hover. */
    protected void signalButton(int x, int y, int w) {
        Button button = addSpec(signalLabel(), x, y, w, () -> send(StationAction.TOGGLE_COMPARATOR), () -> true, this::signalLabel);
        button.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("tooltip.immersive_wool.signal_output")
                .append("\n").append(Component.translatable("tooltip.immersive_wool.signal_state"))));
    }

    private Component signalLabel() {
        return Component.translatable((menu.value(4) & StationBlockEntity.FLAG_COMPARATOR_STATE) != 0
                ? "button.immersive_wool.signal_state" : "button.immersive_wool.signal_output");
    }

    @Override
    public Component getNarrationMessage() {
        Component base = super.getNarrationMessage();
        if (shownResult != null) return base.copy().append(". ").append(Component.translatable("result.immersive_wool.title"))
                .append(". ").append(Component.translatable(shownResult.kind() == SessionResult.SPINNING
                        ? "result.immersive_wool.yarn" : "result.immersive_wool.base", shownResult.baseOutput()))
                .append(". ").append(Component.translatable("result.immersive_wool.collect"));
        if (preview != null) return base.copy().append(". ").append(planDescription(preview));
        if (inSession()) return base.copy().append(". ").append(Component.translatable("session.immersive_wool.legend", KeyBindings.HELP.getTranslatedKeyMessage()));
        return base;
    }

    // --------------------------------------------------------------------------------------------------- input

    protected void openHelp() {
        if (session != null && !session.ended()) session.pause();
        if (minecraft != null) minecraft.setScreen(new GuideScreen(this, helpPage()));
    }

    protected String helpPage() {
        return null;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (KeyBindings.HELP.matches(keyCode, scanCode)) {
            openHelp();
            return true;
        }
        if (session != null && !session.ended() && keyCode != GLFW.GLFW_KEY_ESCAPE && session.input.keyPressed(keyCode, scanCode)) return true;
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
        if (session != null && session.input.keyReleased(keyCode, scanCode)) return true;
        return super.keyReleased(keyCode, scanCode, modifiers);
    }

    @Override
    public void onClose() {
        if (session != null && !session.ended()) session.seal();
        super.onClose();
    }

    protected boolean inBounds(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
