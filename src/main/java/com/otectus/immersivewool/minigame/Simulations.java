package com.otectus.immersivewool.minigame;

import com.otectus.immersivewool.job.Operation;

/** Builds the simulation for a snapshotted job: the same factory on server, client prediction and practice. */
public final class Simulations {
    public static TextileSimulation create(Operation operation, int[] params, long seed, int assist) {
        return operation == Operation.SPINNING
                ? new SpinningSimulation(SpinningParams.fromArray(params), seed, assist)
                : new WeavingSimulation(WeavingParams.fromArray(params), seed, assist);
    }

    public static int resumeCountIn(Operation operation, int[] params) {
        return operation == Operation.SPINNING
                ? SpinningParams.fromArray(params).resumeCountInTicks()
                : WeavingParams.fromArray(params).resumeCountInTicks();
    }

    private Simulations() {}
}
