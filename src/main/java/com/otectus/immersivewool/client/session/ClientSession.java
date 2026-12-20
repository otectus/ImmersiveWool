package com.otectus.immersivewool.client.session;

import com.otectus.immersivewool.client.ClientHistory;
import com.otectus.immersivewool.job.Operation;
import com.otectus.immersivewool.minigame.Simulations;
import com.otectus.immersivewool.minigame.TextileSimulation;
import com.otectus.immersivewool.network.ModNetwork;
import com.otectus.immersivewool.network.packet.SessionControlPacket;
import com.otectus.immersivewool.network.packet.SessionEndPacket;
import com.otectus.immersivewool.network.packet.SessionInputPacket;
import com.otectus.immersivewool.network.packet.SessionSnapshotPacket;
import com.otectus.immersivewool.network.packet.SessionStartPacket;
import com.otectus.immersivewool.session.SessionResult;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;

/**
 * Client prediction of the controller's own session. The same pure simulation runs locally at one step per client
 * tick; each step's held controls are recorded and sent in small batches. Server snapshots are authoritative: if the
 * server's state at a step differs from the local one, the client adopts it and replays its recorded inputs. The
 * client never runs more than a few steps ahead of the last snapshot, so a slow server slows the session down.
 * Practice sessions use the same class with no server at all.
 */
public final class ClientSession {
    private static final int HISTORY = 128;
    private static final int MAX_LEAD = 16;
    @Nullable private static ClientSession current;

    private final BlockPos pos;
    private final int id;
    private final Operation operation;
    private final int[] params;
    private final long seed;
    private final int assist;
    private final boolean practice;
    private final boolean shared;
    private TextileSimulation sim;
    private int countIn;
    private boolean paused;
    private boolean ended;
    private int sequence;
    private int lastServerStep = -1;
    private int serverBuffer = 3;
    private final int[] historyStep = new int[HISTORY];
    private final byte[] historyBits = new byte[HISTORY];
    private final byte[] pending = new byte[SessionInputPacket.MAX_FRAMES];
    private int pendingCount;
    private int pendingFirst;
    @Nullable private SessionResult result;
    private String endNotice = "";
    private int endOutcome = -1;
    public final SessionInput input = new SessionInput();

    private ClientSession(BlockPos pos, int id, Operation operation, int[] params, long seed, int assist, int[] state,
                          int countIn, boolean practice, boolean shared) {
        this.pos = pos;
        this.id = id;
        this.operation = operation;
        this.params = params;
        this.seed = seed;
        this.assist = assist;
        this.practice = practice;
        this.shared = shared;
        this.sim = Simulations.create(operation, params, seed, assist);
        if (state.length > 0) sim.loadState(state);
        this.countIn = countIn;
        Arrays.fill(historyStep, -1);
    }

    public static ClientSession start(SessionStartPacket packet) {
        current = new ClientSession(packet.pos(), packet.sessionId(), packet.operation(), packet.params(), packet.seed(),
                packet.assist(), packet.state(), packet.countIn(), false, packet.shared());
        return current;
    }

    /** A local, no-cost practice session: never sends a packet and never produces anything. */
    public static ClientSession practice(Operation operation, int[] params, long seed, int assist, int countIn) {
        return new ClientSession(BlockPos.ZERO, -1, operation, params, seed, assist, new int[0], countIn, true, false);
    }

    @Nullable
    public static ClientSession current() {
        return current;
    }

    public static void clear() {
        current = null;
    }

    public BlockPos pos() {
        return pos;
    }

    public int id() {
        return id;
    }

    public Operation operation() {
        return operation;
    }

    public TextileSimulation sim() {
        return sim;
    }

    public int assist() {
        return assist;
    }

    public int countIn() {
        return countIn;
    }

    public boolean paused() {
        return paused;
    }

    public boolean ended() {
        return ended;
    }

    public boolean practice() {
        return practice;
    }

    public boolean shared() {
        return shared;
    }

    @Nullable
    public SessionResult result() {
        return result;
    }

    public String endNotice() {
        return endNotice;
    }

    public int endOutcome() {
        return endOutcome;
    }

    /** One client tick. */
    public void tick() {
        if (paused || ended) return;
        if (countIn > 0) {
            countIn--;
            return;
        }
        if (sim.finished()) {
            if (practice && !ended) finishPractice();
            return;
        }
        if (!practice && lastServerStep >= 0 && sim.step() - lastServerStep > serverBuffer + MAX_LEAD) return;
        int step = sim.step();
        int bits = input.bits(sim) & sim.inputMask();
        int slot = step % HISTORY;
        historyStep[slot] = step;
        historyBits[slot] = (byte) bits;
        int[] before = sim.saveState();
        sim.advance(bits);
        cues(before, bits);
        if (!practice) queue(step, bits);
        flush();
    }

    /** Audible cues with visible equivalents on screen; never required to succeed. */
    private void cues(int[] before, int bits) {
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        if (sim instanceof com.otectus.immersivewool.minigame.WeavingSimulation weave) {
            int rows = weave.params().rows();
            for (int r = 0; r < rows; r++) {
                if (before[2 + r] == com.otectus.immersivewool.minigame.WeavingSimulation.PENDING && weave.shuttleCredit(r) > 0) {
                    play(mc, com.otectus.immersivewool.registry.ModSounds.SHUTTLE_PASS.get(), 1.0F);
                }
                if (before[2 + rows + r] == com.otectus.immersivewool.minigame.WeavingSimulation.PENDING && weave.packCredit(r) > 0) {
                    play(mc, com.otectus.immersivewool.registry.ModSounds.BEATER_PACK.get(), 1.0F);
                }
            }
        } else if (sim instanceof com.otectus.immersivewool.minigame.SpinningSimulation spin && bits != 0) {
            if (spin.phase() == com.otectus.immersivewool.minigame.SpinningSimulation.PHASE_CARDING && spin.step() % 10 == 0) {
                play(mc, com.otectus.immersivewool.registry.ModSounds.FIBER_RUSTLE.get(), 1.2F);
            } else if (spin.step() % 18 == 0) {
                play(mc, com.otectus.immersivewool.registry.ModSounds.WHEEL_WHIR.get(), 1.0F);
            }
        }
    }

    private static void play(net.minecraft.client.Minecraft mc, net.minecraft.sounds.SoundEvent sound, float pitch) {
        mc.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(sound, pitch, 0.6F));
    }

    private void queue(int step, int bits) {
        if (pendingCount == 0) pendingFirst = step;
        pending[pendingCount++] = (byte) bits;
        if (pendingCount == pending.length) flush();
    }

    private void flush() {
        if (practice || pendingCount == 0) return;
        ModNetwork.CHANNEL.sendToServer(new SessionInputPacket(id, ++sequence, pendingFirst, Arrays.copyOf(pending, pendingCount)));
        pendingCount = 0;
    }

    /** Server snapshot: adopt the authoritative state at its step and replay recorded inputs on top of it. */
    public void snapshot(SessionSnapshotPacket packet) {
        if (packet.sessionId() != id || ended) return;
        lastServerStep = packet.step();
        serverBuffer = packet.buffer();
        TextileSimulation authoritative = Simulations.create(operation, params, seed, assist);
        try {
            authoritative.loadState(packet.state());
        } catch (IllegalArgumentException e) {
            return;
        }
        int target = sim.step();
        if (target < authoritative.step()) {
            sim = authoritative;
            return;
        }
        for (int step = authoritative.step(); step < target; step++) {
            int slot = step % HISTORY;
            if (historyStep[slot] != step) return; // history too short: keep the local prediction
            authoritative.advance(historyBits[slot]);
        }
        if (!Arrays.equals(authoritative.saveState(), sim.saveState())) sim = authoritative;
    }

    public void end(SessionEndPacket packet) {
        if (packet.sessionId() != id) return;
        ended = true;
        endOutcome = packet.outcome();
        endNotice = packet.notice();
        result = packet.result();
        input.release();
        if (result != null) ClientHistory.record(operation, result);
        if (current == this) current = null;
    }

    private void finishPractice() {
        ended = true;
        endOutcome = SessionEndPacket.COMPLETED;
    }

    /** Pause while help or settings are open (server stops its clock when the pause arrives). */
    public void pause() {
        if (paused || ended) return;
        paused = true;
        input.release();
        flush();
        if (!practice) ModNetwork.CHANNEL.sendToServer(new SessionControlPacket(id, SessionControlPacket.PAUSE, 0));
    }

    /** Resume after a pause: held input is cleared and a short unscored count-in runs again. */
    public void resume() {
        if (!paused || ended) return;
        paused = false;
        input.release();
        countIn = Math.max(countIn, Simulations.resumeCountIn(operation, params));
        if (!practice) ModNetwork.CHANNEL.sendToServer(new SessionControlPacket(id, SessionControlPacket.RESUME, 0));
    }

    /** Leave the session; the server seals it at its authoritative state. */
    public void seal() {
        if (ended) return;
        flush();
        if (!practice) ModNetwork.CHANNEL.sendToServer(new SessionControlPacket(id, SessionControlPacket.SEAL, 0));
        ended = true;
        if (current == this) current = null;
    }
}
