package com.ultramega.stepcrafter.common.support.patternresource;

import com.ultramega.stepcrafter.common.support.ResourceMinMaxAmount;
import com.ultramega.stepcrafter.common.support.ResourceStatus;

import com.refinedmods.refinedstorage.api.core.NullableType;
import com.refinedmods.refinedstorage.api.resource.ResourceAmount;
import com.refinedmods.refinedstorage.api.resource.ResourceKey;
import com.refinedmods.refinedstorage.common.Platform;
import com.refinedmods.refinedstorage.common.api.support.resource.PlatformResourceKey;
import com.refinedmods.refinedstorage.common.api.support.resource.ResourceFactory;
import com.refinedmods.refinedstorage.common.autocrafting.PatternInventory;
import com.refinedmods.refinedstorage.common.autocrafting.PatternState;
import com.refinedmods.refinedstorage.common.autocrafting.patterngrid.PatternType;
import com.refinedmods.refinedstorage.common.content.DataComponents;
import com.refinedmods.refinedstorage.common.support.resource.ItemResource;
import com.refinedmods.refinedstorage.common.util.ContainerUtil;

import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.annotation.Nullable;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import static com.ultramega.stepcrafter.common.DefaultConfig.DEFAULT_BATCH_SIZE;
import static com.ultramega.stepcrafter.common.DefaultConfig.DEFAULT_MAX_AMOUNT;
import static com.ultramega.stepcrafter.common.DefaultConfig.DEFAULT_MIN_AMOUNT;

public class PatternResourceContainerImpl extends PatternInventory {
    private static final Logger LOGGER = LoggerFactory.getLogger(PatternResourceContainerImpl.class);

    private final ResourceMinMaxAmount[] slots;
    @Nullable
    private final ResourceFactory primaryResourceFactory;
    @Nullable
    private final Set<ResourceFactory> alternativeResourceFactories;
    private final boolean isFilter;
    private final Supplier<Integer> slotUpgradesCount;

    private double defaultMinAmount = DEFAULT_MIN_AMOUNT;
    private double defaultMaxAmount = DEFAULT_MAX_AMOUNT;
    private double defaultBatchSize = DEFAULT_BATCH_SIZE;
    private boolean hasDefaultAmounts;

    @Nullable
    private Consumer<Integer> changedListener;

    public PatternResourceContainerImpl(final int size,
                                        final Supplier<@NullableType Level> levelSupplier,
                                        @Nullable final ResourceFactory primaryResourceFactory,
                                        @Nullable final Set<ResourceFactory> alternativeResourceFactories,
                                        final boolean isFilter,
                                        final Supplier<Integer> slotUpgradesCount) {
        super(size, levelSupplier);
        this.slots = new ResourceMinMaxAmount[size];
        this.primaryResourceFactory = primaryResourceFactory;
        this.alternativeResourceFactories = alternativeResourceFactories;
        this.isFilter = isFilter;
        this.slotUpgradesCount = slotUpgradesCount;
    }

    public void setChangedListener(@Nullable final Consumer<Integer> changedListener) {
        this.changedListener = changedListener;
    }

    public void change(final int index, final ItemStack stack, final boolean tryAlternatives) {
        if (tryAlternatives && this.alternativeResourceFactories != null) {
            for (final ResourceFactory resourceFactory : this.alternativeResourceFactories) {
                final Optional<ResourceAmount> result = resourceFactory.create(stack);
                if (result.isPresent()) {
                    this.setNewResource(index, result.get().resource());
                    return;
                }
            }
        }
        if (this.primaryResourceFactory != null) {
            this.primaryResourceFactory.create(stack).ifPresentOrElse(
                resource -> this.setNewResource(index, resource.resource()),
                () -> this.remove(index)
            );
        }
    }

    @Override
    public void setItem(final int slot, final ItemStack stack) {
        super.setItem(slot, stack);
        if (this.isFilter) {
            return;
        }

        if (stack.isEmpty()) {
            this.remove(slot);
            return;
        }
        final ItemResource resource = ItemResource.ofItemStack(stack);
        if (!Objects.equals(resource, this.getResource(slot))) {
            this.setNewResource(slot, resource);
        }
    }

    @Override
    public ItemStack removeItem(final int slot, final int amount) {
        final ItemStack result = super.removeItem(slot, amount);
        if (!this.isFilter && this.getItem(slot).isEmpty()) {
            this.remove(slot);
        }
        return result;
    }

    @Override
    public void clearContent() {
        super.clearContent();
        for (int i = 0; i < this.size(); ++i) {
            this.remove(i);
        }
    }

    public void remove(final int index) {
        this.update(index, null);
    }

    public void setDefaultAmounts(final double minAmount, final double maxAmount, final double batchSize) {
        this.defaultMinAmount = Math.max(0, minAmount);
        this.defaultMaxAmount = Math.max(0, maxAmount);
        this.defaultBatchSize = Math.max(0, batchSize);
        this.hasDefaultAmounts = true;
    }

    public void setNewResource(final int index, final ResourceKey resourceKey) {
        this.set(index, this.createWithDefaultAmounts(resourceKey));
    }

    private ResourceMinMaxAmount createWithDefaultAmounts(final ResourceKey resourceKey) {
        if (this.hasDefaultAmounts && resourceKey instanceof PlatformResourceKey resource) {
            final long minAmount = resource.getResourceType().normalizeAmount(this.defaultMinAmount);
            final long maxAmount = resource.getResourceType().normalizeAmount(this.defaultMaxAmount);
            final long batchSize = resource.getResourceType().normalizeAmount(this.defaultBatchSize);

            return new ResourceMinMaxAmount(resourceKey, minAmount, maxAmount, batchSize, ResourceStatus.FINISHED);
        }
        return new ResourceMinMaxAmount(resourceKey, 0L, 0L, 1L, ResourceStatus.FINISHED);
    }

    public void set(final int index, final ResourceMinMaxAmount resourceAmount) {
        this.update(index, resourceAmount);
    }

    private void update(final int index, @Nullable final ResourceMinMaxAmount resourceAmount) {
        if (Objects.equals(this.slots[index], resourceAmount)) {
            return;
        }
        this.slots[index] = resourceAmount;
        this.changed(index);
    }

    public void setAmounts(final int index, final long minAmount, final long maxAmount, final long batchSize) {
        final ResourceMinMaxAmount slot = this.slots[index];
        if (slot == null) {
            return;
        }

        this.update(index, slot.toBuilder()
            .minAmount(Math.max(0, minAmount))
            .maxAmount(Math.max(0, maxAmount))
            .batchSize(Math.max(0, batchSize))
            .build());
    }

    public long getMinAmount(final int index) {
        final ResourceMinMaxAmount slot = this.slots[index];
        if (slot == null) {
            return 0L;
        }
        return this.slots[index].minAmount();
    }

    public long getMaxAmount(final int index) {
        final ResourceMinMaxAmount slot = this.slots[index];
        if (slot == null) {
            return 0L;
        }
        return this.slots[index].maxAmount();
    }

    public long getBatchSize(final int index) {
        final ResourceMinMaxAmount slot = this.slots[index];
        if (slot == null) {
            return 0L;
        }
        return this.slots[index].batchSize();
    }

    public ResourceStatus getStatus(final int index) {
        final ResourceMinMaxAmount slot = this.slots[index];
        if (slot == null) {
            return ResourceStatus.FINISHED;
        }
        return this.slots[index].status();
    }

    @Nullable
    public ResourceMinMaxAmount get(final int index) {
        return this.slots[index];
    }

    public @Nullable PlatformResourceKey getResource(final int index) {
        final ResourceMinMaxAmount slot = this.slots[index];
        if (slot == null) {
            return null;
        }
        return (PlatformResourceKey) slot.resource();
    }

    @Override
    public boolean canPlaceItem(final int slot, final ItemStack stack) {
        if (this.isFilter) {
            return true;
        }

        // Disallow inputting processing patterns
        final PatternState state = stack.get(DataComponents.INSTANCE.getPatternState());
        return super.canPlaceItem(slot, stack) && state != null && state.type() != PatternType.PROCESSING;
    }

    public int size() {
        return this.getContainerSize();
    }

    public boolean isActive(final int slot) {
        return slot < 9 * (this.slotUpgradesCount.get() + 1);
    }

    @Override
    public long getEnergyUsage() {
        long activePatterns = 0;
        for (int i = 0; i < this.getContainerSize(); ++i) {
            if (this.isActive(i) && !this.getItem(i).isEmpty()) {
                activePatterns++;
            }
        }
        return activePatterns * Platform.INSTANCE.getConfig().getAutocrafter().getEnergyUsagePerPattern();
    }

    public boolean isEmpty(final int index) {
        return this.get(index) == null;
    }

    private void changed(final int index) {
        if (this.changedListener != null) {
            this.changedListener.accept(index);
        }
    }

    @Override
    public ListTag createTag(final Provider provider) {
        final CompoundTag tag1 = ContainerUtil.write(this, provider);

        final CompoundTag tag2 = new CompoundTag();
        for (int i = 0; i < this.size(); ++i) {
            final ResourceMinMaxAmount slot = this.slots[i];
            if (slot == null) {
                continue;
            }
            this.addToTag(tag2, i, slot, provider);
        }

        final ListTag listTag = new ListTag();
        listTag.add(tag1);
        listTag.add(tag2);
        return listTag;
    }

    private void addToTag(final CompoundTag tag,
                          final int index,
                          final ResourceMinMaxAmount slot,
                          final HolderLookup.Provider provider) {
        final Tag serialized = ResourceMinMaxAmount.CODEC.encode(
            slot,
            provider.createSerializationContext(NbtOps.INSTANCE),
            new CompoundTag()
        ).getOrThrow();
        tag.put("s" + index, serialized);
    }

    /**
     * Loads the items together with their saved amounts, without notifying the changed listener for every slot.
     */
    @Override
    public void fromTag(final ListTag tag, final Provider provider) {
        final CompoundTag items = tag.getCompound(0);
        final CompoundTag amounts = tag.getCompound(1);
        for (int i = 0; i < this.size(); ++i) {
            final ItemStack stack = ContainerUtil.getItemInSlot(items, i, provider);
            final ResourceMinMaxAmount saved = this.readAmounts(i, amounts, provider);
            this.getItems().set(i, stack);
            this.slots[i] = this.isFilter ? saved : this.matchWithItem(stack, saved);
        }
        this.setChanged();
    }

    @Nullable
    private ResourceMinMaxAmount readAmounts(final int index, final CompoundTag tag, final HolderLookup.Provider provider) {
        final String key = "s" + index;
        if (!tag.contains(key)) {
            return null;
        }
        final CompoundTag amounts = tag.getCompound(key);
        return ResourceMinMaxAmount.CODEC.parse(provider.createSerializationContext(NbtOps.INSTANCE), amounts)
            .resultOrPartial(error ->
                LOGGER.error("Failed to load resource container slot {} {}: {}", index, amounts, error))
            .orElse(null);
    }

    @Nullable
    private ResourceMinMaxAmount matchWithItem(final ItemStack stack, @Nullable final ResourceMinMaxAmount saved) {
        if (stack.isEmpty()) {
            return null;
        }
        final ItemResource resource = ItemResource.ofItemStack(stack);
        return saved == null ? this.createWithDefaultAmounts(resource) : saved.toBuilder().resource(resource).build();
    }

    @Nullable
    public ResourceFactory getPrimaryResourceFactory() {
        return this.primaryResourceFactory;
    }

    @Nullable
    public Set<ResourceFactory> getAlternativeResourceFactories() {
        return this.alternativeResourceFactories;
    }
}
