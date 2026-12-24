package com.ultramega.stepcrafter.common.support;

import com.refinedmods.refinedstorage.common.RefinedStorageApiImpl;
import com.refinedmods.refinedstorage.common.api.RefinedStorageApi;
import com.refinedmods.refinedstorage.common.api.RefinedStorageApiProxy;
import com.refinedmods.refinedstorage.common.support.resource.ResourceTypes;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;

import static com.refinedmods.refinedstorage.common.util.IdentifierUtil.createIdentifier;

public final class MinecraftTestSetup {
    private static boolean initialized;

    private MinecraftTestSetup() {
    }

    public static synchronized void initialize() {
        if (initialized) {
            return;
        }
        initialized = true;
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        ((RefinedStorageApiProxy) RefinedStorageApi.INSTANCE).setDelegate(new RefinedStorageApiImpl());
        RefinedStorageApi.INSTANCE.getResourceTypeRegistry().register(createIdentifier("item"), ResourceTypes.ITEM);
    }
}
