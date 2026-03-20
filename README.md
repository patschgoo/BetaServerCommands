# BetaServerCommands

A simple CraftBukkit 1060-era plugin that adds these in-game chat commands:

- /restart [delaySeconds]
- /server monsters <on|off>
- /server animals <on|off>
- /server online <on|off>
- /server pvp <on|off>
- /server flight <on|off>
- /server whitelist <on|off>
- /server viewdistance <number>

## Command Notes

- /restart keeps the existing auto-start support via plugins/BetaServerCommands/restart.properties.
- /server writes values into server.properties.
- Some options are applied live when supported by the server build.
- For options that cannot be applied live, the command tells you restart is required.

## Permissions

- betaservercommands.restart (default: op) - Allows using /restart.
- betaservercommands.server (default: op) - Allows using /server.

## Build

```bash
bash ./build.sh
```

Output jar:

- build/BetaServerCommands.jar

## Install

1. Copy build/BetaServerCommands.jar into your server plugins/ folder.
2. Start or restart the server.
3. Use commands in game (OP by default).

## True Restart (Auto-Start)

On first startup, the plugin creates this file:

- plugins/BetaServerCommands/restart.properties

Default content is equivalent to:

```properties
enabled=false
command=nohup ./start.sh > restart.log 2>&1 &
workingDirectory=../..
```

To make /restart actually restart:

1. Set enabled=true.
2. Set command to your server start command/script.
3. Set workingDirectory to where that command should run.

Notes:

- workingDirectory is relative to plugins/BetaServerCommands unless absolute.
- ../.. usually points to the server root.
- If auto-start is enabled but launch fails, the plugin cancels stopping the server to avoid downtime.
