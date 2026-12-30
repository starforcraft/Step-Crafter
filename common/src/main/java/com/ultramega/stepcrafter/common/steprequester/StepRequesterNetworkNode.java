package com.ultramega.stepcrafter.common.steprequester;

import com.ultramega.stepcrafter.common.mixin.AutocraftingNetworkComponentImplInvoker;
import com.ultramega.stepcrafter.common.support.ResourceMinMaxAmount;
import com.ultramega.stepcrafter.common.support.ResourceStatus;
import com.ultramega.stepcrafter.common.support.StepCrafterNetworkNodeTypes;
import com.ultramega.stepcrafter.common.support.patternresource.PatternResourceContainerImpl;

import com.refinedmods.refinedstorage.api.autocrafting.task.TaskId;
import com.refinedmods.refinedstorage.api.network.autocrafting.AutocraftingNetworkComponent;
import com.refinedmods.refinedstorage.api.network.autocrafting.PatternProvider;
import com.refinedmods.refinedstorage.api.network.impl.autocrafting.TimeoutableCancellationToken;
import com.refinedmods.refinedstorage.api.network.impl.node.ConfigurableEnergyNetworkNode;
import com.refinedmods.refinedstorage.api.network.node.NetworkNodeActor;
import com.refinedmods.refinedstorage.api.network.storage.StorageNetworkComponent;
import com.refinedmods.refinedstorage.api.storage.Actor;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public class StepRequesterNetworkNode extends ConfigurableEnergyNetworkNode {
    private static final int FAILED_TASK_TIMEOUT_TICKS = 20;
    private static final int RESTORED_TASK_TIMEOUT_TICKS = 100;

    private final Actor actor = new NetworkNodeActor(this);
    private final Map<Integer, TaskId> runningTasks = new HashMap<>();
    // After loading, the autocrafter of a task can take a moment to join the network
    private final Map<Integer, Integer> restoredTaskTimeouts = new HashMap<>();
    private final Map<Integer, Integer> failedTaskTimeouts = new HashMap<>();

    private StepRequesterBlockEntity blockEntity;

    public StepRequesterNetworkNode(final long energyUsage) {
        super(StepCrafterNetworkNodeTypes.STEP_REQUESTER, energyUsage);
    }

    @Override
    public void doWork() {
        super.doWork();

        if (this.network == null || !this.isActive()) {
            return;
        }

        tickTimeouts(this.failedTaskTimeouts);
        tickTimeouts(this.restoredTaskTimeouts);

        final AutocraftingNetworkComponent autocraftingComponent = this.network.getComponent(AutocraftingNetworkComponent.class);
        final StorageNetworkComponent storageComponent = this.network.getComponent(StorageNetworkComponent.class);
        final PatternResourceContainerImpl filterContainer = this.blockEntity.getFilterContainer();
        for (int i = 0; i < filterContainer.getContainerSize(); i++) {
            final ResourceMinMaxAmount resource = filterContainer.get(i);
            if (resource == null || resource.batchSize() == 0 || !filterContainer.isActive(i)) {
                this.failedTaskTimeouts.remove(i);
                continue;
            }

            for (int j = 0; j < this.blockEntity.getSpeed() + 1; j++) {
                final long stored = storageComponent.get(resource.resource());
                if (resource.isSatisfied(stored)) {
                    if (resource.status() != ResourceStatus.FINISHED) {
                        filterContainer.set(i, resource.toBuilder().status(ResourceStatus.FINISHED).build());
                    }
                    break;
                }
                if (this.failedTaskTimeouts.containsKey(i)) {
                    break;
                }

                try {
                    if (this.isAlreadyRunningTask(i, autocraftingComponent)) {
                        break;
                    }

                    final long needed = resource.maxAmount() - stored;
                    final long batchSize = Math.min(needed, resource.batchSize());

                    final Optional<TaskId> task = autocraftingComponent.startTask(resource.resource(), batchSize, this.actor, false, new TimeoutableCancellationToken());
                    if (task.isEmpty()) {
                        this.failedTaskTimeouts.put(i, FAILED_TASK_TIMEOUT_TICKS);
                        filterContainer.set(i, resource.toBuilder().status(ResourceStatus.NOT_ENOUGH_INGREDIENTS).build());
                        break;
                    } else {
                        this.runningTasks.put(i, task.get());
                        this.blockEntity.setChanged();
                        this.failedTaskTimeouts.remove(i);
                        if (resource.status() != ResourceStatus.CRAFTING) {
                            filterContainer.set(i, resource.toBuilder().status(ResourceStatus.CRAFTING).build());
                        }
                    }
                } catch (final IllegalStateException ignored) {
                    this.failedTaskTimeouts.put(i, FAILED_TASK_TIMEOUT_TICKS);
                    // The pattern may only be gone temporarily, so the task is kept and crafting continues once it's back
                    if (resource.status() == ResourceStatus.CRAFTING) {
                        filterContainer.set(i, resource.toBuilder().status(ResourceStatus.NOT_ENOUGH_INGREDIENTS).build());
                    }
                    break;
                }
            }
        }
    }

    private boolean isAlreadyRunningTask(final int index, final AutocraftingNetworkComponent autocraftingComponent) {
        final TaskId taskId = this.runningTasks.get(index);
        if (taskId == null) {
            return false;
        }

        if (autocraftingComponent instanceof AutocraftingNetworkComponentImplInvoker autocrafting) {
            final PatternProvider patternProvider = autocrafting.stepcrafter$getProviderByTaskId().get(taskId);
            if (patternProvider != null) {
                this.restoredTaskTimeouts.remove(index);
                return true;
            }
            return this.restoredTaskTimeouts.containsKey(index);
        }

        return false;
    }

    private static void tickTimeouts(final Map<Integer, Integer> timeouts) {
        timeouts.replaceAll((index, ticks) -> ticks - 1);
        timeouts.values().removeIf(ticks -> ticks <= 0);
    }

    Map<Integer, TaskId> getRunningTasks() {
        return Collections.unmodifiableMap(this.runningTasks);
    }

    void restoreRunningTask(final int index, final TaskId taskId) {
        this.runningTasks.put(index, taskId);
        this.restoredTaskTimeouts.put(index, RESTORED_TASK_TIMEOUT_TICKS);
    }

    public void setBlockEntity(final StepRequesterBlockEntity blockEntity) {
        this.blockEntity = blockEntity;
    }
}
