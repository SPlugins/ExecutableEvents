package com.ssomar.executableevents;

import org.bukkit.plugin.java.JavaPlugin;

/**
 * Main class. It must load when SCore is missing, so it uses no class of SCore, not even in a method body:
 * {@link ScoreGate} checks for SCore, then {@link ExecutableEventsEnable} starts the plugin and {@link SExecutableEvents}
 * is the SPlugin given to SCore.
 */
public class ExecutableEvents extends JavaPlugin {

    public static final String NAME = "ExecutableEvents";
    public static final String NAME_COLOR = "&dExecutableEvents";

    public static SExecutableEvents plugin;

    /** false when SCore was missing at enable: nothing was started, so nothing is stopped */
    private boolean started;

    public static SExecutableEvents getPluginSt() {
        return plugin;
    }

    @Override
    public void onEnable() {
        if (!ScoreGate.check(this)) {
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        started = true;
        ExecutableEventsEnable.enable(this);
    }

    public void onReload(boolean PluginCommand) {
        ExecutableEventsEnable.reload();
    }

    public void sendPluginName() {
        ExecutableEventsEnable.sendPluginName();
    }

    @Override
    public void onDisable() {
        if (!started) return;
        ExecutableEventsEnable.disable();
    }
}
