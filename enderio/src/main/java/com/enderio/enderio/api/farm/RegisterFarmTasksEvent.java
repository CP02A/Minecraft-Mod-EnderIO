package com.enderio.enderio.api.farm;

import com.enderio.enderio.api.event.ApiEventListeners;
import com.google.common.collect.Lists;
import it.unimi.dsi.fastutil.Pair;
import org.jetbrains.annotations.ApiStatus;

import java.util.List;

/**
 * Registers farming station tasks. Add a listener to {@link #LISTENERS} during mod construction.
 */
@ApiStatus.Experimental
public class RegisterFarmTasksEvent {
    public static final ApiEventListeners<RegisterFarmTasksEvent> LISTENERS = new ApiEventListeners<>();

    private final List<Pair<FarmTaskType, FarmTask>> tasks = Lists.newArrayList();

    public void register(FarmTaskType type, FarmTask task) {
        tasks.add(Pair.of(type, task));
    }

    public List<Pair<FarmTaskType, FarmTask>> getTasks() {
        return List.copyOf(tasks);
    }
}
