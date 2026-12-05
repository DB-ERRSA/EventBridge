package com.eventbridge.velocity.schedule;

import com.eventbridge.common.model.ScheduledAction;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public final class ScheduleStore {

    private final CopyOnWriteArrayList<ScheduledAction> actions = new CopyOnWriteArrayList<>();

    public void add(ScheduledAction action) {
        actions.add(action);
    }

    public boolean deleteById(String id) {
        return actions.removeIf(a -> a != null && a.id != null && a.id.equals(id));
    }

    public List<ScheduledAction> upcomingSorted() {
        List<ScheduledAction> copy = new ArrayList<>(actions);
        copy.sort(Comparator.comparingLong(a -> a.executeAtEpochMillis));
        return copy;
    }
}

