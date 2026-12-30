package com.ultramega.stepcrafter.common.support;

import com.refinedmods.refinedstorage.api.core.CoreValidations;
import com.refinedmods.refinedstorage.api.resource.ResourceKey;
import com.refinedmods.refinedstorage.common.api.support.resource.PlatformResourceKey;
import com.refinedmods.refinedstorage.common.support.resource.ResourceCodecs;

import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.handler.codec.DecoderException;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public record ResourceMinMaxAmount(ResourceKey resource, long minAmount, long maxAmount, long batchSize, ResourceStatus status) {
    public static final StreamCodec<RegistryFriendlyByteBuf, ResourceMinMaxAmount> STREAM_CODEC = StreamCodec.of(
        (buf, resourceAmount) -> {
            final ResourceKey resourceKey = resourceAmount.resource();
            if (!(resourceKey instanceof PlatformResourceKey platformResourceKey)) {
                throw new DecoderException("Cannot encode non-platform resource key");
            }
            ResourceCodecs.STREAM_CODEC.encode(buf, platformResourceKey);
            buf.writeLong(resourceAmount.minAmount());
            buf.writeLong(resourceAmount.maxAmount());
            buf.writeLong(resourceAmount.batchSize());
            buf.writeEnum(resourceAmount.status());
        },
        buf -> {
            final PlatformResourceKey resourceKey = ResourceCodecs.STREAM_CODEC.decode(buf);
            final long minAmount = buf.readLong();
            final long maxAmount = buf.readLong();
            final long batchSize = buf.readLong();
            final ResourceStatus status = buf.readEnum(ResourceStatus.class);
            return new ResourceMinMaxAmount(resourceKey, minAmount, maxAmount, batchSize, status);
        }
    );
    public static final StreamCodec<RegistryFriendlyByteBuf, Optional<ResourceMinMaxAmount>> STREAM_OPTIONAL_CODEC = ByteBufCodecs.optional(STREAM_CODEC);

    public static final Codec<ResourceMinMaxAmount> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        ResourceCodecs.CODEC.fieldOf("resource").forGetter(resourceAmount -> (PlatformResourceKey) resourceAmount.resource()),
        Codec.LONG.fieldOf("minAmount").forGetter(ResourceMinMaxAmount::minAmount),
        Codec.LONG.fieldOf("maxAmount").forGetter(ResourceMinMaxAmount::maxAmount),
        Codec.LONG.fieldOf("batchSize").forGetter(ResourceMinMaxAmount::batchSize),
        ResourceStatus.CODEC.fieldOf("status").forGetter(ResourceMinMaxAmount::status)
    ).apply(instance, ResourceMinMaxAmount::new));

    public static final Codec<Optional<ResourceMinMaxAmount>> OPTIONAL_CODEC = CODEC.optionalFieldOf("resource").codec();

    /**
     * @param resource the resource, must be non-null
     * @param minAmount the minAmount, must be non-negative
     * @param maxAmount the maxAmount, must be non-negative, raised to the minAmount if it's lower
     * @param batchSize the batchSize, must be non-negative
     * @param status if the resource is currently being crafted, needed for the min max functionality
     */
    public ResourceMinMaxAmount {
        validate(resource, minAmount, maxAmount, batchSize);
        maxAmount = Math.max(minAmount, maxAmount);
    }

    public static void validate(final ResourceKey resource, final long minAmount, final long maxAmount, final long batchSize) {
        CoreValidations.validateNotNegative(minAmount, "Min amount must be non-negative");
        CoreValidations.validateNotNegative(maxAmount, "Max amount must be non-negative");
        CoreValidations.validateNotNegative(batchSize, "Batch Size must be non-negative");
        CoreValidations.validateNotNull(resource, "Resource must not be null");
    }

    /**
     * @return whether an amount is kept in stock, otherwise it's only craftable on request
     */
    public boolean isMaintained() {
        return this.maxAmount > 0;
    }

    /**
     * Crafting starts below the min amount and continues until the max amount is reached, even if it can't continue in the meantime.
     *
     * @param stored the amount that is currently stored
     * @return whether nothing has to be crafted at the moment
     */
    public boolean isSatisfied(final long stored) {
        return stored >= (this.status == ResourceStatus.FINISHED ? this.minAmount : this.maxAmount);
    }

    public Builder toBuilder() {
        return new Builder()
            .resource(this.resource)
            .minAmount(this.minAmount)
            .maxAmount(this.maxAmount)
            .batchSize(this.batchSize)
            .status(this.status);
    }

    public static final class Builder {
        private ResourceKey resource;
        private long minAmount;
        private long maxAmount;
        private long batchSize;
        private ResourceStatus status;

        private Builder() {
        }

        public Builder resource(final ResourceKey newResource) {
            this.resource = newResource;
            return this;
        }

        public Builder minAmount(final long newMinAmount) {
            this.minAmount = newMinAmount;
            return this;
        }

        public Builder maxAmount(final long newMaxAmount) {
            this.maxAmount = newMaxAmount;
            return this;
        }

        public Builder batchSize(final long newBatchSize) {
            this.batchSize = newBatchSize;
            return this;
        }

        public Builder status(final ResourceStatus newStatus) {
            this.status = newStatus;
            return this;
        }

        public ResourceMinMaxAmount build() {
            return new ResourceMinMaxAmount(
                this.resource,
                this.minAmount,
                this.maxAmount,
                this.batchSize,
                this.status
            );
        }
    }
}
