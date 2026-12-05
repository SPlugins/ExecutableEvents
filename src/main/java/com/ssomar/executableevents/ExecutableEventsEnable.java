package com.ssomar.executableevents;

import com.ssomar.executableevents.api.load.ExecutableEventsPostLoadEvent;
import com.ssomar.executableevents.commands.CommandsClass;
import com.ssomar.executableevents.configs.GeneralConfig;
import com.ssomar.executableevents.configs.Message;
import com.ssomar.executableevents.events.EventsHandler;
import com.ssomar.executableevents.events.optimize.OptimizedEventsHandler;
import com.ssomar.executableevents.executableevents.ExecutableEventLoader;
import com.ssomar.executableevents.executableevents.manager.ExecutableEventsManager;
import com.ssomar.score.SCore;
import com.ssomar.score.configs.messages.MessageMain;
import com.ssomar.score.usedapi.Dependency;
import com.ssomar.score.utils.logging.Utils;
import org.bukkit.Bukkit;

import java.io.File;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;

import static com.ssomar.executableevents.ExecutableEvents.NAME_COLOR;

/** Start, reload and stop of the plugin once {@link ScoreGate} has found SCore. */
final class ExecutableEventsEnable {

    private ExecutableEventsEnable() {
    }

    static void enable(ExecutableEvents main) {
        if (!Dependency.SCORE.isEnabled()) {
            Bukkit.getPluginManager().enablePlugin(Bukkit.getPluginManager().getPlugin("SCore"));
        }
        SExecutableEvents plugin = new SExecutableEvents(main);
        ExecutableEvents.plugin = plugin;
        sendPluginName();

        /* Expose the implementation through the public SCore API */
        com.ssomar.score.api.executableevents.ExecutableEventsAPI.register(ExecutableEventsManager.getInstance());

        CommandsClass commandClass = new CommandsClass(plugin);
        plugin.getPlugin().saveDefaultConfig();

        if (plugin.isLotOfWork() && SCore.is1v11Less()) {
            ExecutableEvents.plugin.getPlugin().getServer().getLogger().severe(ExecutableEvents.plugin.getNameDesign() + " ExecutableEvents for 1.11 and less is only for the premium version !");
            sendPluginName();
            Bukkit.getServer().getPluginManager().disablePlugin(ExecutableEvents.plugin.getPlugin());
            return;
        }

        /* Events instance part */
        EventsHandler.getInstance().setup(main);

        /* Load of the general config */
        GeneralConfig.getInstance();

        /* Delete old backups */
        File backupfolder;
        if ((backupfolder = new File(plugin.getPlugin().getDataFolder() + "/backups")).exists()) {
            if (backupfolder.isDirectory()) {
                for (File f : backupfolder.listFiles()) {
                    try {
                        String name = f.getName();
                        DateTimeFormatter dtf = DateTimeFormatter.ofPattern("yyyy_MM_dd-HH_mm_ss");
                        LocalDateTime now = LocalDateTime.now();
                        if (LocalDateTime.from(dtf.parse(name)).plusDays(GeneralConfig.getInstance().getIntSetting(GeneralConfig.Setting.deleteBackupsAfterDays.name(), 30)).isBefore(now)) {
                            //System.out.println("DELETE BACKUP: " + f.getName());
                            for (File f2 : f.listFiles()) {
                                f2.delete();
                            }
                            f.delete();
                        }
                        //else System.out.println("NOT DELETE BACKUP: " + f.getName());
                    } catch (Exception e) {
                        continue;
                    }
                }
            }
        }

        /* Items parts */
        /* To create backup at each restart / reload but not at /ei reload */
        ExecutableEventLoader.getInstance().setCreateBackup(true);
        ExecutableEventLoader.getInstance().load();

        MessageMain.getInstance().loadMessagesOf(plugin.getPlugin(), new ArrayList<>(Arrays.asList(Message.values())));

        /* Commands part */
        main.getCommand("ee").setExecutor(commandClass);

        /* BStats part */
        int pluginId = 16889;
        @SuppressWarnings("unused")
        MetricsLite metrics = new MetricsLite(main, pluginId);

        sendPluginName();

        ExecutableEventsManager.getInstance().setLoaded(true);
        /* Legacy plugin-side event, kept for backward compatibility */
        Bukkit.getPluginManager().callEvent(new ExecutableEventsPostLoadEvent());
        /* Public SCore API event */
        Bukkit.getPluginManager().callEvent(new com.ssomar.score.api.executableevents.load.ExecutableEventsPostLoadEvent(ExecutableEventsManager.getInstance()));
    }

    static void reload() {
        SExecutableEvents plugin = ExecutableEvents.plugin;
        sendPluginName();
        plugin.getPlugin().saveDefaultConfig();

        OptimizedEventsHandler.getInstance().reload();

        /* Items instance part */
        ExecutableEventLoader.getInstance().reload();

        GeneralConfig.getInstance().reload();

        /* Message instance part */
        MessageMain.getInstance().loadMessagesOf(plugin.getPlugin(), new ArrayList<>(Arrays.asList(Message.values())));

        //OptimizedEventsVerification.getInstance().displayOptimisation();

        sendPluginName();
    }

    static void sendPluginName() {
        if (ExecutableEvents.plugin.isLotOfWork())
            Utils.sendConsoleMsg("&7================ " + NAME_COLOR + " &7================");
        else Utils.sendConsoleMsg("&7========&e*&7======== " + NAME_COLOR + " &7========&e*&7========");
    }

    static void disable() {
        try {
            /* the commands registered for the activators (registerCommand) */
            com.ssomar.executableevents.executableevents.activators.RegisteredCommandActivators.unregisterAll();
        } catch (Throwable ignored) {
        }
    }
}
