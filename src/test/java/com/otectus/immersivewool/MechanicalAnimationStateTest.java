package com.otectus.immersivewool;

import com.otectus.immersivewool.client.animation.MechanicalAnimationState;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MechanicalAnimationStateTest {
    @Test
    void rotorEasesInAndStopsAfterActiveSamplesGoStale() {
        MechanicalAnimationState.Rotor rotor = new MechanicalAnimationState.Rotor();
        rotor.update(0, 0, true, false, 20, false);
        rotor.update(1, 1, true, false, 20, false);
        assertTrue(rotor.speed() > 0 && rotor.speed() < 20, "start is eased");
        for (int tick = 2; tick <= 12; tick++) rotor.update(tick, tick, true, false, 20, false);
        double running = rotor.speed();
        for (int tick = 13; tick <= 35; tick++) rotor.update(tick, 12, true, false, 20, false);
        assertTrue(running > 15, "reaches a believable running speed");
        assertTrue(rotor.speed() < running, "a paused authoritative sample decelerates");
        for (int tick = 36; tick <= 60; tick++) rotor.update(tick, 12, true, false, 20, false);
        assertEquals(0, rotor.speed(), 0.0001);
    }

    @Test
    void rotorMovesBetweenPacketsAndEasesToRestWithoutSnappingItsAngle() {
        MechanicalAnimationState.Rotor rotor = new MechanicalAnimationState.Rotor();
        rotor.update(0, 0, true, false, 20, false);
        for (int tick = 1; tick <= 10; tick++) rotor.update(tick, tick, true, false, 20, false);
        double a = rotor.update(10.10, 10, true, false, 20, false);
        double b = rotor.update(10.35, 10, true, false, 20, false);
        assertTrue((b - a + 360) % 360 > 4, "fractional frames keep rotating between unchanged packet samples");
        double stoppedRequest = rotor.update(10.60, 10, false, false, 20, false);
        assertTrue(rotor.speed() > 0, "stopping work coasts rather than snapping");
        assertTrue((stoppedRequest - b + 360) % 360 > 0);
        for (int tick = 11; tick <= 40; tick++) rotor.update(tick, 10, false, false, 20, false);
        double resting = rotor.update(41, 10, false, false, 20, false);
        assertEquals(resting, rotor.update(42.75, 10, false, false, 20, false), .0001);
    }

    @Test
    void passiveRotorDoesNotMistakeCoarselyQuantizedProgressForAPause() {
        MechanicalAnimationState.Rotor rotor = new MechanicalAnimationState.Rotor();
        rotor.update(0, 4, true, true, 12, false);
        for (int tick = 1; tick <= 40; tick++) rotor.update(tick, 4, true, true, 12, false);
        assertEquals(12, rotor.speed(), 0.0001);
    }

    @Test
    void reducedMotionSuppressesRotationAndFollowerIsRateBounded() {
        MechanicalAnimationState.Rotor rotor = new MechanicalAnimationState.Rotor();
        rotor.update(0, 0, true, false, 20, false);
        rotor.update(5, 5, true, false, 20, false);
        assertEquals(0, rotor.update(6, 6, true, false, 20, true), 0.0001);
        assertEquals(0, rotor.speed(), 0.0001);

        MechanicalAnimationState.Follower follower = new MechanicalAnimationState.Follower();
        assertEquals(0, follower.update(0, 0, 1.25), 0.0001);
        assertEquals(1.25, follower.update(1, 10, 1.25), 0.0001);
        assertEquals(2.5, follower.update(2, 10, 1.25), 0.0001);
    }
}
