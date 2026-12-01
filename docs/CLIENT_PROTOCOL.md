# Admin Panel Client Protocol

Status: implementation contract for the custom Fabric screen. This document does not claim that the client mod or network bridge is implemented.

## Scope

- The protocol belongs only to Dragon Empire Admin Panel.
- Namespace/channel: `desadmin:ui`.
- Paper remains authoritative for permissions, player lookup, state changes, command execution, persistence, and audit logging.
- The Fabric client only renders screens and sends user intent. It never grants permissions or performs privileged actions locally.
- Keep the existing inventory UI as the fallback for clients without the companion mod.

## Connection flow

1. An admin runs `/adminpanel` (or `/ap`).
2. Paper checks `dragonempire.admin`.
3. If the client has announced the Admin Panel UI protocol, Paper sends an `open` message with protocol version and a screen identifier.
4. Otherwise Paper opens the existing inventory panel.
5. The client requests page data; Paper responds with only the data needed for that page.
6. Every action request is revalidated on the Paper main thread before it is applied.

## Message envelope

Messages are UTF-8 JSON objects with these required fields:

```json
{
  "protocol": 1,
  "type": "request",
  "requestId": "unique-client-request-id",
  "action": "page.open",
  "data": {}
}
```

Server responses use `type: "response"`, echo `requestId`, and include `ok` plus either `data` or a safe `error` string. The server must reject malformed JSON, unknown protocol versions, unknown action names, oversized messages, and invalid field values.

## Initial screen map

- `home`: Admin Abuse, Command Chains, Daily Use, Account Management, Activity Log.
- `abuse`: built-in actions, private commands, shared commands, command detail/editor.
- `chains`: per-admin chains, create/edit/rename/reorder/run.
- `daily`: teleport, waypoints, weather, time, gamerules.
- `accounts`: player list, player detail, kick, mute, ban/unban, whitelist controls, account information.
- `activity`: paginated audit history.

## Action identifiers

The client should use stable identifiers, not display labels:

| Area | Action |
|---|---|
| Navigation | `page.open` |
| Abuse | `abuse.list`, `abuse.run_builtin`, `abuse.command.create`, `abuse.command.run`, `abuse.command.update`, `abuse.command.visibility`, `abuse.command.delete` |
| Chains | `chain.list`, `chain.create`, `chain.update`, `chain.delete`, `chain.run` |
| Teleport | `teleport.players`, `teleport.waypoints`, `teleport.execute`, `waypoint.create`, `waypoint.delete` |
| World controls | `world.weather`, `world.time`, `world.gamerule` |
| Accounts | `account.list`, `account.info`, `account.kick`, `account.mute`, `account.ban`, `account.whitelist` |
| Audit | `activity.list` |

## Security and reliability requirements

- Check `dragonempire.admin` on every request, not just when opening the screen.
- Check command ownership / owner permission before editing, changing visibility, or deleting an Admin Abuse command.
- Keep command-chain data private to the requesting admin.
- Sanitize and bound all strings, page numbers, coordinates, delays, and list sizes.
- Never accept arbitrary client-supplied player names as proof of identity; resolve targets server-side.
- Execute Bukkit/Paper state changes on the server main thread.
- Log privileged changes using the existing activity log.
- Return explicit failure responses; do not optimistically show that an action succeeded.
- Do not replace global Minecraft GUI textures, fonts, or other plugins' inventories. Any visual assets must be namespaced and used only by the Admin Panel screen.

## Versioned client artifacts

Build separate Fabric artifacts for:
- Fabric 1.21.11 (Java 21; remapped Loom line).
- Fabric 26.2 (Java 25; unobfuscated Loom line).
- Fabric 26.3 (Java 25; unobfuscated Loom line).

Do not advertise one client JAR as compatible with all three versions.