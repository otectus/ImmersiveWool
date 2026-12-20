package com.otectus.immersivewool.minigame;

/**
 * Timing values of one weave-and-pack session, resolved from a weaving profile and snapshotted into the job. All
 * values are ticks within a row unless named otherwise.
 *
 * @param countInTicks       unscored count-in before the first session (2 s)
 * @param resumeCountInTicks unscored count-in before a resumed session
 * @param rows               weaving rows (6)
 * @param rowTicks           length of one row (2 s)
 * @param finishTicks        the unscored packing finish that folds the cloth into wool (2 s)
 * @param shuttleOpen        first tick the shuttle may be sent
 * @param shuttleIdeal       nominal ideal tick for the shuttle
 * @param shuttleClose       last tick the shuttle may be sent
 * @param packOpen           first tick the beater may be packed
 * @param packIdeal          nominal tick the beater reaches its target
 * @param packClose          last tick the beater may be packed
 * @param perfectHalfWidth   ticks either side of the ideal that earn full credit
 * @param idealJitter        server-seeded variation of each row's ideal ticks
 */
public record WeavingParams(int countInTicks, int resumeCountInTicks, int rows, int rowTicks, int finishTicks,
                            int shuttleOpen, int shuttleIdeal, int shuttleClose,
                            int packOpen, int packIdeal, int packClose,
                            int perfectHalfWidth, int idealJitter) {
    public static final WeavingParams DEFAULT = new WeavingParams(40, 30, 6, 40, 40, 3, 11, 20, 21, 30, 38, 3, 2);
    public static final int FIELDS = 13;

    public int[] toArray() {
        return new int[]{countInTicks, resumeCountInTicks, rows, rowTicks, finishTicks, shuttleOpen, shuttleIdeal,
                shuttleClose, packOpen, packIdeal, packClose, perfectHalfWidth, idealJitter};
    }

    public static WeavingParams fromArray(int[] a) {
        if (a.length != FIELDS) throw new IllegalArgumentException("weaving params need " + FIELDS + " values, got " + a.length);
        WeavingParams p = new WeavingParams(a[0], a[1], a[2], a[3], a[4], a[5], a[6], a[7], a[8], a[9], a[10], a[11], a[12]);
        p.validate();
        return p;
    }

    public void validate() {
        SpinningParams.check(countInTicks, 0, 200, "count_in_ticks");
        SpinningParams.check(resumeCountInTicks, 0, 200, "resume_count_in_ticks");
        SpinningParams.check(rows, 1, 16, "rows");
        SpinningParams.check(rowTicks, 10, 200, "row_ticks");
        SpinningParams.check(finishTicks, 0, 200, "finish_ticks");
        SpinningParams.check(shuttleOpen, 0, rowTicks - 1, "shuttle_open");
        SpinningParams.check(shuttleIdeal, shuttleOpen, rowTicks - 1, "shuttle_ideal");
        SpinningParams.check(shuttleClose, shuttleIdeal, rowTicks - 1, "shuttle_close");
        SpinningParams.check(packOpen, shuttleClose + 1, rowTicks - 1, "pack_open");
        SpinningParams.check(packIdeal, packOpen, rowTicks - 1, "pack_ideal");
        SpinningParams.check(packClose, packIdeal, rowTicks - 1, "pack_close");
        SpinningParams.check(perfectHalfWidth, 0, rowTicks / 2, "perfect_half_width");
        SpinningParams.check(idealJitter, 0, rowTicks / 4, "ideal_jitter");
    }

    public int scoredTicks() {
        return rows * rowTicks;
    }

    public int nominalSeconds() {
        return (countInTicks + scoredTicks() + finishTicks) / 20;
    }
}
