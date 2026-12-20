package com.otectus.immersivewool.session;

import com.otectus.immersivewool.job.Operation;
import com.otectus.immersivewool.minigame.SpinningParams;
import com.otectus.immersivewool.minigame.SpinningSimulation;
import com.otectus.immersivewool.minigame.TextileSimulation;
import com.otectus.immersivewool.minigame.WeavingParams;
import com.otectus.immersivewool.minigame.WeavingSimulation;
import net.minecraft.core.GlobalPos;

import java.util.Arrays;
import java.util.UUID;

/**
 * One server-side session: the controller, the station, the authoritative simulation and a bounded, step-tagged input
 * history. Frames are held state per step; a step with no frame by the time it is simulated is neutral (no keys held),
 * never a retroactive perfect input.
 */
public final class ActiveSession {
    /** Input history window; frames further ahead than this are refused. */
    public static final int RING = 128;
    public static final int MIN_BUFFER = 3;
    public static final int MAX_BUFFER = 6;
    /** How far ahead of the simulation a frame may be. */
    public static final int MAX_AHEAD = 48;

    final int id;
    final UUID controller;
    final String controllerName;
    final GlobalPos station;
    final UUID jobId;
    final Operation operation;
    final TextileSimulation sim;
    final int resumeCountIn;
    int countIn;
    boolean paused;
    int pauses;
    int elapsed;
    int buffer = MIN_BUFFER;
    int lastSeq = -1;
    long packetTick = Long.MIN_VALUE;
    int packetsThisTick;
    int violations;
    private final int[] ringStep = new int[RING];
    private final byte[] ringBits = new byte[RING];

    ActiveSession(int id, UUID controller, String controllerName, GlobalPos station, UUID jobId, Operation operation,
                  TextileSimulation sim, int countIn, int resumeCountIn) {
        this.id = id;
        this.controller = controller;
        this.controllerName = controllerName;
        this.station = station;
        this.jobId = jobId;
        this.operation = operation;
        this.sim = sim;
        this.countIn = countIn;
        this.resumeCountIn = resumeCountIn;
        Arrays.fill(ringStep, -1);
    }

    public int id() {
        return id;
    }

    public UUID controller() {
        return controller;
    }

    public String controllerName() {
        return controllerName;
    }

    public GlobalPos station() {
        return station;
    }

    public TextileSimulation sim() {
        return sim;
    }

    public boolean paused() {
        return paused;
    }

    public int countIn() {
        return countIn;
    }

    /** Stores a frame. Returns false for a frame that is a protocol violation (bad bits or too far ahead). */
    boolean store(int step, int bits) {
        if ((bits & ~sim.inputMask()) != 0) return false;
        if (step < sim.step()) return true; // already simulated: late frames are ignored, not applied retroactively
        if (step > sim.step() + MAX_AHEAD) return false;
        int slot = step % RING;
        ringStep[slot] = step;
        ringBits[slot] = (byte) bits;
        return true;
    }

    int take(int step) {
        int slot = step % RING;
        return ringStep[slot] == step ? ringBits[slot] : 0;
    }

    /** Neutralises every buffered frame (pause/resume: held input never carries across a pause). */
    void clearInputs() {
        Arrays.fill(ringStep, -1);
    }

    /** Builds the simulation for a job snapshot. */
    static TextileSimulation simulation(Operation operation, int[] params, long seed, int assist) {
        return com.otectus.immersivewool.minigame.Simulations.create(operation, params, seed, assist);
    }

    static int countIn(Operation operation, int[] params, boolean resumed) {
        if (operation == Operation.SPINNING) {
            SpinningParams p = SpinningParams.fromArray(params);
            return resumed ? p.resumeCountInTicks() : p.countInTicks();
        }
        WeavingParams p = WeavingParams.fromArray(params);
        return resumed ? p.resumeCountInTicks() : p.countInTicks();
    }

    /** A compact visual of the session for nearby renderers. */
    int[] visual() {
        if (sim instanceof SpinningSimulation spin) {
            int center = spin.center(Math.min(spin.spinStep(), spin.params().spinTicks() - 1));
            return new int[]{0, spin.phase(), spin.tension(), center, spin.cardingProgress(), spin.bandHalfWidth(),
                    spin.spinningProgress(), spin.spinStep()};
        }
        WeavingSimulation weave = (WeavingSimulation) sim;
        int loose = 0;
        int resolved = 0;
        for (int r = 0; r < weave.params().rows(); r++) {
            if (weave.packCredit(r) != WeavingSimulation.PENDING) resolved++;
            if (weave.looseRow(r)) loose |= 1 << r;
        }
        int row = Math.min(weave.rowAt(weave.step()), weave.params().rows() - 1);
        return new int[]{1, weave.step(), resolved, loose, weave.totalSteps(), weave.params().rowTicks(),
                weave.params().rows(), weave.shuttleOpen(row), weave.shuttleClose(row), weave.packIdeal(row),
                weave.expectedSide(row), weave.shuttleCredit(row), weave.packCredit(row)};
    }
}
