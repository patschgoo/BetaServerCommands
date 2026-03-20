package com.patschgo.betaservercommands;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.lang.reflect.Method;
import java.util.Properties;

import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public class BetaServerCommandsPlugin extends JavaPlugin {

    private final Properties restartConfig = new Properties();
    private File restartConfigFile;

    @Override
    public void onEnable() {
        loadRestartConfig();
        System.out.println("[BetaServerCommands] enabled.");
    }

    @Override
    public void onDisable() {
        System.out.println("[BetaServerCommands] disabled.");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String commandName = command.getName().toLowerCase();

        if ("restart".equals(commandName)) {
            return handleRestartCommand(sender, args);
        }

        if ("server".equals(commandName)) {
            return handleServerCommand(sender, args);
        }

        return false;
    }

    private boolean handleServerCommand(CommandSender sender, String[] args) {
        if (!canUseAdminCommand(sender, "betaservercommands.server")) {
            sender.sendMessage(ChatColor.RED + "You do not have permission to use this command.");
            return true;
        }

        if (args.length < 1) {
            sender.sendMessage(ChatColor.YELLOW + "Server command list:");
            sender.sendMessage(ChatColor.YELLOW + "/server monsters <on|off>");
            sender.sendMessage(ChatColor.YELLOW + "/server animals <on|off>");
            sender.sendMessage(ChatColor.YELLOW + "/server online <on|off>");
            sender.sendMessage(ChatColor.YELLOW + "/server pvp <on|off>");
            sender.sendMessage(ChatColor.YELLOW + "/server flight <on|off>");
            sender.sendMessage(ChatColor.YELLOW + "/server whitelist <on|off>");
            sender.sendMessage(ChatColor.YELLOW + "/server viewdistance <number>");
            return true;
        }

        String option = args[0].toLowerCase();

        if ("viewdistance".equals(option)) {
            return handleViewDistance(sender, args);
        }

        if (args.length != 2) {
            sender.sendMessage(ChatColor.YELLOW + "Usage: /server " + option + " <on|off>");
            return true;
        }

        Boolean parsed = parseOnOff(args[1]);
        if (parsed == null) {
            sender.sendMessage(ChatColor.RED + "Value must be on or off.");
            return true;
        }

        if ("monsters".equals(option)) {
            return setMonsters(sender, parsed.booleanValue());
        }

        if ("animals".equals(option)) {
            return setAnimals(sender, parsed.booleanValue());
        }

        if ("online".equals(option)) {
            return setSimpleProperty(sender, "online-mode", parsed.booleanValue(), false);
        }

        if ("pvp".equals(option)) {
            return setSimpleProperty(sender, "pvp", parsed.booleanValue(), true);
        }

        if ("flight".equals(option)) {
            return setSimpleProperty(sender, "allow-flight", parsed.booleanValue(), true);
        }

        if ("whitelist".equals(option)) {
            return setSimpleProperty(sender, "white-list", parsed.booleanValue(), true);
        }

        sender.sendMessage(ChatColor.RED + "Unknown server option: " + option);
        return true;
    }

    private boolean handleViewDistance(CommandSender sender, String[] args) {
        if (args.length == 1) {
            Properties props = loadServerProperties();
            String current = props.getProperty("view-distance", "10");
            sender.sendMessage(ChatColor.GREEN + "Current view distance: " + current);
            sender.sendMessage(ChatColor.YELLOW + "Usage: /server viewdistance <number>");
            return true;
        }

        if (args.length != 2) {
            sender.sendMessage(ChatColor.YELLOW + "Usage: /server viewdistance <number>");
            return true;
        }

        int value;
        try {
            value = Integer.parseInt(args[1]);
        } catch (NumberFormatException ex) {
            sender.sendMessage(ChatColor.RED + "View distance must be a number.");
            return true;
        }

        if (value < 3 || value > 15) {
            sender.sendMessage(ChatColor.RED + "View distance must be between 3 and 15.");
            return true;
        }

        Properties props = loadServerProperties();
        props.setProperty("view-distance", String.valueOf(value));
        if (!saveServerProperties(props)) {
            sender.sendMessage(ChatColor.RED + "Failed to write server.properties.");
            return true;
        }

        boolean liveApplied = invokeServerIntMethod("setViewDistance", value);
        sender.sendMessage(ChatColor.GREEN + "Set view-distance=" + value + " in server.properties.");
        if (!liveApplied) {
            sender.sendMessage(ChatColor.YELLOW + "Live apply unavailable on this server build. Restart required.");
        }

        return true;
    }

    private boolean setMonsters(CommandSender sender, boolean enabled) {
        Properties props = loadServerProperties();
        props.setProperty("spawn-monsters", enabled ? "true" : "false");
        if (!saveServerProperties(props)) {
            sender.sendMessage(ChatColor.RED + "Failed to write server.properties.");
            return true;
        }

        boolean animals = parseBoolean(props.getProperty("spawn-animals", "true"));
        boolean liveApplied = invokeServerSpawnFlags(enabled, animals);
        sender.sendMessage(ChatColor.GREEN + "Set spawn-monsters=" + enabled + " in server.properties.");
        if (!liveApplied) {
            sender.sendMessage(ChatColor.YELLOW + "Live apply unavailable on this server build. Restart required.");
        }
        return true;
    }

    private boolean setAnimals(CommandSender sender, boolean enabled) {
        Properties props = loadServerProperties();
        props.setProperty("spawn-animals", enabled ? "true" : "false");
        if (!saveServerProperties(props)) {
            sender.sendMessage(ChatColor.RED + "Failed to write server.properties.");
            return true;
        }

        boolean monsters = parseBoolean(props.getProperty("spawn-monsters", "true"));
        boolean liveApplied = invokeServerSpawnFlags(monsters, enabled);
        sender.sendMessage(ChatColor.GREEN + "Set spawn-animals=" + enabled + " in server.properties.");
        if (!liveApplied) {
            sender.sendMessage(ChatColor.YELLOW + "Live apply unavailable on this server build. Restart required.");
        }
        return true;
    }

    private boolean setSimpleProperty(CommandSender sender, String key, boolean enabled, boolean tryLiveApply) {
        Properties props = loadServerProperties();
        props.setProperty(key, enabled ? "true" : "false");
        if (!saveServerProperties(props)) {
            sender.sendMessage(ChatColor.RED + "Failed to write server.properties.");
            return true;
        }

        boolean liveApplied = false;
        if (tryLiveApply) {
            if ("pvp".equals(key)) {
                liveApplied = invokeServerBooleanMethod("setPVP", enabled);
            } else if ("allow-flight".equals(key)) {
                liveApplied = invokeServerBooleanMethod("setAllowFlight", enabled);
            } else if ("white-list".equals(key)) {
                liveApplied = invokeServerBooleanMethod("setWhitelist", enabled);
            }
        }

        sender.sendMessage(ChatColor.GREEN + "Set " + key + "=" + enabled + " in server.properties.");
        if (!liveApplied) {
            sender.sendMessage(ChatColor.YELLOW + "Restart required for this change to fully apply.");
        }

        return true;
    }

    private Properties loadServerProperties() {
        Properties props = new Properties();
        File propsFile = new File("server.properties");

        FileInputStream in = null;
        try {
            if (propsFile.exists()) {
                in = new FileInputStream(propsFile);
                props.load(in);
            }
        } catch (IOException ex) {
            System.out.println("[BetaServerCommands] Failed to read server.properties: " + ex.getMessage());
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (IOException ignored) {
                    // no-op
                }
            }
        }

        return props;
    }

    private boolean saveServerProperties(Properties props) {
        File propsFile = new File("server.properties");
        FileOutputStream out = null;

        try {
            out = new FileOutputStream(propsFile);
            props.store(out, "Minecraft server properties");
            return true;
        } catch (IOException ex) {
            System.out.println("[BetaServerCommands] Failed to write server.properties: " + ex.getMessage());
            return false;
        } finally {
            if (out != null) {
                try {
                    out.close();
                } catch (IOException ignored) {
                    // no-op
                }
            }
        }
    }

    private boolean invokeServerBooleanMethod(String methodName, boolean value) {
        try {
            Method m = getServer().getClass().getMethod(methodName, new Class[] { Boolean.TYPE });
            m.invoke(getServer(), new Object[] { Boolean.valueOf(value) });
            return true;
        } catch (Exception ex) {
            return false;
        }
    }

    private boolean invokeServerIntMethod(String methodName, int value) {
        try {
            Method m = getServer().getClass().getMethod(methodName, new Class[] { Integer.TYPE });
            m.invoke(getServer(), new Object[] { Integer.valueOf(value) });
            return true;
        } catch (Exception ex) {
            return false;
        }
    }

    private boolean invokeServerSpawnFlags(boolean monsters, boolean animals) {
        try {
            Method m = getServer().getClass().getMethod("setSpawnFlags", new Class[] { Boolean.TYPE, Boolean.TYPE });
            m.invoke(getServer(), new Object[] { Boolean.valueOf(monsters), Boolean.valueOf(animals) });
            return true;
        } catch (Exception ex) {
            return false;
        }
    }

    private Boolean parseOnOff(String raw) {
        String v = raw.toLowerCase();
        if ("on".equals(v) || "true".equals(v)) {
            return Boolean.TRUE;
        }

        if ("off".equals(v) || "false".equals(v)) {
            return Boolean.FALSE;
        }

        return null;
    }

    private boolean parseBoolean(String raw) {
        return "true".equalsIgnoreCase(raw) || "on".equalsIgnoreCase(raw);
    }

    private boolean handleRestartCommand(final CommandSender sender, String[] args) {
        if (!canUseAdminCommand(sender, "betaservercommands.restart")) {
            sender.sendMessage(ChatColor.RED + "You do not have permission to use this command.");
            return true;
        }

        int delaySeconds = 0;
        if (args.length > 1) {
            sender.sendMessage(ChatColor.YELLOW + "Usage: /restart [delaySeconds]");
            return true;
        }

        if (args.length == 1) {
            try {
                delaySeconds = Integer.parseInt(args[0]);
                if (delaySeconds < 0) {
                    sender.sendMessage(ChatColor.RED + "Delay must be 0 or greater.");
                    return true;
                }
            } catch (NumberFormatException ex) {
                sender.sendMessage(ChatColor.RED + "Delay must be a number.");
                return true;
            }
        }

        if (delaySeconds == 0) {
            performRestart(sender);
            return true;
        }

        getServer().broadcastMessage(ChatColor.GOLD + "Server restart in " + delaySeconds + " seconds.");
        final long delayTicks = delaySeconds * 20L;
        getServer().getScheduler().scheduleSyncDelayedTask(this, new Runnable() {
            @Override
            public void run() {
                performRestart(sender);
            }
        }, delayTicks);

        return true;
    }

    private void performRestart(CommandSender sender) {
        if (!prepareAutoStartIfEnabled(sender)) {
            return;
        }

        getServer().broadcastMessage(ChatColor.RED + "Server restarting now...");
        getServer().dispatchCommand(sender, "save-all");
        getServer().dispatchCommand(sender, "stop");

        if (sender != null) {
            if (isAutoStartEnabled()) {
                sender.sendMessage(ChatColor.GRAY + "Restart command launched, then stop command sent.");
            } else {
                sender.sendMessage(ChatColor.GRAY + "Stop command sent. Enable auto-start in restart.properties for true restart.");
            }
        }
    }

    private void loadRestartConfig() {
        File dataFolder = getDataFolder();
        if (!dataFolder.exists()) {
            dataFolder.mkdirs();
        }

        restartConfigFile = new File(dataFolder, "restart.properties");
        if (!restartConfigFile.exists()) {
            writeDefaultRestartConfig();
        }

        FileInputStream in = null;
        try {
            in = new FileInputStream(restartConfigFile);
            restartConfig.load(in);
        } catch (IOException ex) {
            System.out.println("[BetaServerCommands] Failed to load restart.properties: " + ex.getMessage());
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (IOException ignored) {
                    // no-op
                }
            }
        }
    }

    private void writeDefaultRestartConfig() {
        restartConfig.setProperty("enabled", "false");
        restartConfig.setProperty("command", "nohup ./start.sh > restart.log 2>&1 &");
        restartConfig.setProperty("workingDirectory", "../..");

        FileOutputStream out = null;
        try {
            out = new FileOutputStream(restartConfigFile);
            restartConfig.store(out, "BetaServerCommands restart config");
        } catch (IOException ex) {
            System.out.println("[BetaServerCommands] Failed to write default restart.properties: " + ex.getMessage());
        } finally {
            if (out != null) {
                try {
                    out.close();
                } catch (IOException ignored) {
                    // no-op
                }
            }
        }
    }

    private boolean isAutoStartEnabled() {
        String value = restartConfig.getProperty("enabled", "false");
        return "true".equalsIgnoreCase(value);
    }

    private boolean prepareAutoStartIfEnabled(CommandSender sender) {
        if (!isAutoStartEnabled()) {
            return true;
        }

        String command = restartConfig.getProperty("command", "").trim();
        if (command.length() == 0) {
            if (sender != null) {
                sender.sendMessage(ChatColor.RED + "Auto-start is enabled but command is empty in restart.properties.");
            }
            return false;
        }

        String workingDirSetting = restartConfig.getProperty("workingDirectory", "../..").trim();
        File workingDir = resolveWorkingDirectory(workingDirSetting);
        if (workingDir == null || !workingDir.exists() || !workingDir.isDirectory()) {
            if (sender != null) {
                sender.sendMessage(ChatColor.RED + "Invalid workingDirectory in restart.properties: " + workingDirSetting);
            }
            return false;
        }

        try {
            new ProcessBuilder("/bin/sh", "-c", command).directory(workingDir).start();
            getServer().broadcastMessage(ChatColor.GOLD + "Auto-start command launched.");
            return true;
        } catch (IOException ex) {
            if (sender != null) {
                sender.sendMessage(ChatColor.RED + "Failed to launch auto-start command: " + ex.getMessage());
                sender.sendMessage(ChatColor.RED + "Server was NOT stopped.");
            }
            return false;
        }
    }

    private File resolveWorkingDirectory(String configuredValue) {
        File candidate = new File(configuredValue);
        if (candidate.isAbsolute()) {
            return candidate;
        }

        File base = getDataFolder();
        return new File(base, configuredValue);
    }

    private boolean canUseAdminCommand(CommandSender sender, String permission) {
        if (sender.hasPermission(permission)) {
            return true;
        }

        if (sender instanceof Player) {
            return ((Player) sender).isOp();
        }

        return true;
    }
}
