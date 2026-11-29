package com.ssomar.executableevents.events.player.plot;

import com.google.common.eventbus.Subscribe;
import com.plotsquared.core.PlotAPI;
import com.plotsquared.core.events.PlayerLeavePlotEvent;
import com.ssomar.executableevents.executableevents.activators.Option;
import com.ssomar.executableevents.events.EventsManager;
import com.ssomar.score.sobject.sactivator.EventInfo;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Optional;

public class PlayerLeavePlotEventEI {

    private static PlayerLeavePlotEventEI instance;
    private static volatile boolean active;

    /**
     * PlotSquared gives no way to remove a listener through its API: the hook is registered once,
     * the first time an event uses PLAYER_LEAVE_HIS_PLOT, then switched off and on at each reload.
     */
    public static void setActive(boolean value) {
        if (value && instance == null) instance = new PlayerLeavePlotEventEI();
        active = value;
    }

    private PlayerLeavePlotEventEI() {
        PlotAPI api = new PlotAPI();
        api.registerListener(this);
    }

    @Subscribe
    public void playerLeavePlotEvent(PlayerLeavePlotEvent e) {
        if (!active) return;
        Player p = Bukkit.getServer().getPlayer(e.getPlotPlayer().getUUID());
        if (p == null || e.getPlot().getOwner() == null || !e.getPlot().getOwner().equals(p.getUniqueId())) return;

        EventInfo eInfo = new EventInfo(null);
        eInfo.setPlayer(Optional.of(p));
        eInfo.setOption(Option.PLAYER_LEAVE_HIS_PLOT);
        EventsManager.getInstance().activeOption(eInfo);
    }
}