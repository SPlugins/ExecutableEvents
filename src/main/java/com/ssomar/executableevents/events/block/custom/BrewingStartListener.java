package com.ssomar.executableevents.events.block.custom;

import com.ssomar.executableevents.events.EventsManager;
import com.ssomar.executableevents.executableevents.activators.Option;
import com.ssomar.score.sobject.sactivator.EventInfo;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BrewingStartEvent;

import java.util.Optional;

public class BrewingStartListener implements Listener {
    @EventHandler
    public void BrewingStartEvent(BrewingStartEvent e) {
        EventInfo eInfo = new EventInfo(e);
        eInfo.setBlock(Optional.of(e.getBlock()));
        int brewingTime;
        int recipeTime;
        try {
            brewingTime = e.getBrewingTime();
            recipeTime = e.getRecipeBrewTime();
        } catch (NoSuchMethodError spigot) {
            // Paper only: Spigot has a single total brew time
            brewingTime = e.getTotalBrewTime();
            recipeTime = brewingTime;
        }
        eInfo.getPlaceholders().put("%brewing_time%", String.valueOf(brewingTime));
        eInfo.getPlaceholders().put("%recipe_time%", String.valueOf(recipeTime));
        eInfo.setOption(Option.BREWING_START);
        EventsManager.getInstance().activeOption(eInfo);
    }
}
