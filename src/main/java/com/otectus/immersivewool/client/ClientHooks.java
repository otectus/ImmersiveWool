package com.otectus.immersivewool.client;

import com.otectus.immersivewool.client.screen.GuideScreen;
import com.otectus.immersivewool.client.screen.PracticeScreen;
import com.otectus.immersivewool.job.Operation;
import net.minecraft.client.Minecraft;
import org.jetbrains.annotations.Nullable;

/** Client-only entry points reached from common code through DistExecutor. */
public final class ClientHooks {
    public static void openGuide(@Nullable String page) {
        Minecraft mc = Minecraft.getInstance();
        mc.setScreen(new GuideScreen(mc.screen, page));
    }

    public static void openPractice(Operation operation) {
        Minecraft mc = Minecraft.getInstance();
        mc.setScreen(new PracticeScreen(mc.screen, operation));
    }

    private ClientHooks() {}
}
