package com.otectus.immersivewool.api;

import com.otectus.immersivewool.harvest.HarvestPath;

import java.util.Set;

/**
 * A third-party harvest adapter's declaration for diagnostics: which mod and versions it supports and which harvest
 * paths it actually hooks (calling {@link ImmersiveWoolAPI#convertHarvest}). Declaring an adapter adds no hook; it
 * only lets {@code /immersivewool sources} report "mapping defined" versus "path implemented" honestly.
 */
public record SourceAdapterDeclaration(String modId, String supportedVersions, Set<HarvestPath> implementedPaths,
                                       boolean tested, String description) {}
