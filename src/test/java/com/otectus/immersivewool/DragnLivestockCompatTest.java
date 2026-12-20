package com.otectus.immersivewool;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.otectus.immersivewool.data.ImportMapping;
import com.otectus.immersivewool.data.WoolData;
import com.otectus.immersivewool.data.WoolDataReader;
import com.otectus.immersivewool.material.Stage;
import com.otectus.immersivewool.minigame.SpinningParams;
import com.otectus.immersivewool.minigame.WeavingParams;
import com.otectus.immersivewool.mixin.ImmersiveWoolMixinPlugin;
import com.otectus.immersivewool.recipe.ImportResolver;
import io.netty.buffer.Unpooled;
import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DragnLivestockCompatTest {

    @BeforeAll
    static void bootstrapRegistries() {
        SharedConstants.tryDetectVersion();
        try {
            Bootstrap.bootStrap();
        } catch (Throwable ignored) {
            // Forge's post-bootstrap event walker requires FML modloading; built-in registries are already populated.
        }
        assertTrue(BuiltInRegistries.ITEM.size() > 0 && ForgeRegistries.ITEMS.containsKey(new ResourceLocation("minecraft", "white_wool")));
    }

    @Test
    void importMappingEntryColorSerializesAndResolves() {
        ImportMapping mapping = WoolDataReader.importMapping(
                ImmersiveWool.id("test_entry_color"),
                JsonParser.parseString("""
                        {
                          "mod": "dragnlivestock",
                          "adapter_version": 1,
                          "color_policy": "entry_color",
                          "recognized_metadata": [],
                          "entries": [
                            {"item": "minecraft:cyan_wool", "stage": "raw", "ratio": 1, "operation": "direct", "color": "cyan"}
                          ]
                        }
                        """).getAsJsonObject());

        assertEquals(1, mapping.entries().size());
        assertEquals(DyeColor.CYAN, mapping.entries().get(0).color());

        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        mapping.write(buf);
        ImportMapping decoded = ImportMapping.read(buf);
        assertEquals(mapping.id(), decoded.id());
        assertEquals(1, decoded.entries().size());
        assertEquals(DyeColor.CYAN, decoded.entries().get(0).color());

        WoolData prev = WoolData.client();
        try {
            WoolData.publishClient(new WoolData(1,
                    Map.of(WoolData.DEFAULT_SPINNING, SpinningParams.DEFAULT),
                    Map.of(WoolData.DEFAULT_WEAVING, WeavingParams.DEFAULT),
                    List.of(), List.of(decoded), List.of()));
            ImportResolver.Resolved resolved = ImportResolver.resolve(new ItemStack(Items.CYAN_WOOL), true);
            assertNotNull(resolved);
            assertTrue(resolved.usable());
            assertEquals(DyeColor.CYAN, resolved.color());
            assertEquals(ImportResolver.Status.OK, resolved.status());
        } finally {
            WoolData.publishClient(prev);
        }
    }

    @Test
    void entryColorPolicyRejectsMissingColor() {
        JsonObject missingColor = JsonParser.parseString("""
                {
                  "mod": "example",
                  "adapter_version": 1,
                  "color_policy": "entry_color",
                  "entries": [
                    {"item": "minecraft:white_wool", "stage": "raw", "ratio": 1, "operation": "direct"}
                  ]
                }
                """).getAsJsonObject();
        assertThrows(RuntimeException.class, () -> WoolDataReader.importMapping(ImmersiveWool.id("invalid"), missingColor));
    }

    @Test
    void shippedGuideBookTagAndDragnLivestockJsonMatchContract() throws Exception {
        Path resources = Path.of("src/main/resources");

        JsonObject guideTag = JsonParser.parseString(
                Files.readString(resources.resolve("data/guidetome/tags/items/guide_books.json"))).getAsJsonObject();
        assertFalse(guideTag.get("replace").getAsBoolean());
        Set<String> tagValues = new HashSet<>();
        for (JsonElement el : guideTag.getAsJsonArray("values")) tagValues.add(el.getAsString());
        assertTrue(tagValues.contains("immersive_wool:woolworkers_notes"));

        JsonObject fiberSource = JsonParser.parseString(
                Files.readString(resources.resolve("data/immersive_wool/immersive_wool/fiber_sources/dragnlivestock.json"))).getAsJsonObject();
        assertEquals(4, fiberSource.getAsJsonArray("entities").size());
        JsonObject drops = fiberSource.getAsJsonObject("drops");
        assertEquals(32, drops.size());
        for (DyeColor color : DyeColor.values()) {
            assertEquals(color.getName(), drops.get("dragnlivestock:" + color.getName() + "_wool_staple").getAsString());
            assertEquals(color.getName(), drops.get("minecraft:" + color.getName() + "_wool").getAsString());
        }

        JsonObject importMap = JsonParser.parseString(
                Files.readString(resources.resolve("data/immersive_wool/immersive_wool/import_mappings/dragnlivestock.json"))).getAsJsonObject();
        assertEquals("entry_color", importMap.get("color_policy").getAsString());
        assertEquals(16, importMap.getAsJsonArray("entries").size());
    }

    @Test
    void mixinPluginGatesCompatPackagesOnTargetModPresence() {
        assertTrue(ImmersiveWoolMixinPlugin.shouldApplyCompatMixin(
                "com.otectus.immersivewool.mixin.SheepMixin", id -> false));
        assertFalse(ImmersiveWoolMixinPlugin.shouldApplyCompatMixin(
                "com.otectus.immersivewool.mixin.compat.dragnlivestock.OSheepMixin", "other"::equals));
        assertTrue(ImmersiveWoolMixinPlugin.shouldApplyCompatMixin(
                "com.otectus.immersivewool.mixin.compat.dragnlivestock.OSheepMixin", "dragnlivestock"::equals));
    }

    @Test
    void fourArgEntryConstructorDefaultsColorToNull() {
        ImportMapping.Entry entry = new ImportMapping.Entry(Items.WHITE_WOOL, Stage.RAW, 1, ImportMapping.Operation.DIRECT);
        assertNull(entry.color());
    }
}
