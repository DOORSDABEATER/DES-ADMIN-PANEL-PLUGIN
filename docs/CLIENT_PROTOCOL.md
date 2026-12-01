# Admin Panel Client Protocol

Status: the Paper-side transport handshake and first Fabric 26.2 client shell are implemented. Server page-data and feature/action handlers are not implemented yet.

## Scope

- This protocol belongs only to Dragon Empire Admin Panel.
- Plugin message channel: `desadmin:ui`.
- Paper remains authoritative for permissions, player lookup, state changes, command execution, persistence, and audit logging.
- The Fabric client only renders screens and sends user intent. It never grants permissions or performs privileged actions locally.
- Keep the existing inventory UI as the fallback for clients without the companion mod.

## Current packet format (implemented)

Packets are UTF-8 text. Fields are separated by tab characters.

| Direction | Packet | Meaning |
|---|---|---|
| Client → Paper | `HELLO<TAB>1` | Companion client announces protocol version 1. |
| Paper → Client | `READY<TAB>1` | Server accepted the handshake for an admin. |
| Paper → Client | `OPEN<TAB>1` | Open the custom Admin Panel screen. |
| Client → Paper | `PAGE<TAB>...` | Reserved; currently rejected as not implemented. |
| Client → Paper | `ACTION<TAB>...` | Reserved; currently rejected as not implemented. |
| Paper → Client | `ERROR<TAB>NOT_IMPLEMENTED` | Requested feature handler is not available yet. |

The Paper bridge rejects empty or oversized packets and ignores unknown protocol handshakes. Only players with `dragonempire.admin` are accepted. A successful handshake is tracked per online player; it is cleared on disconnect.

## Connection flow

1. An admin runs `/adminpanel` (or `/ap`).
2. Paper checks `dragonempire.admin`.
3. If the client previously completed the protocol handshake, Paper sends `OPEN<TAB>1`.
4. Otherwise Paper opens the existing inventory panel.
5. The client UI will request page data once page handlers are implemented.
6. Every future action request must be revalidated on the Paper main thread before it is applied.

## Planned screen map

- `home`: Admin Abuse, Command Chains, Daily Use, Account Management, Activity Log.
- `abuse`: built-in actions, private commands, shared commands, command detail/editor.
- `chains`: per-admin chains, create/edit/rename/reorder/run.
- `daily`: teleport, waypoints, weather, time, gamerules.
- `accounts`: player list, player detail, kick, mute, ban/unban, whitelist controls, account information.
- `activity`: paginated audit history.

## Planned action identifiers

- Navigation: `page.open`
- Abuse: `abuse.list`, `abuse.run_builtin`, `abuse.command.create`, `abuse.command.run`, `abuse.command.update`, `abuse.command.visibility`, `abuse.command.delete`
- Chains: `chain.list`, `chain.create`, `chain.update`, `chain.delete`, `chain.run`
- Teleport: `teleport.players`, `teleport.waypoints`, `teleport.execute`, `waypoint.create`, `waypoint.delete`
- World controls: `world.weather`, `world.time`, `world.gamerule`
- Accounts: `account.list`, `account.info`, `account.kick`, `account.mute`, `account.ban`, `account.whitelist`
- Audit: `activity.list`

## Security and reliability requirements

- Check `dragonempire.admin` on every request, not just when opening the screen.
- Check command ownership / owner permission before editing, changing visibility, or deleting an Admin Abuse command.
- Keep command-chain data private to the requesting admin.
- Sanitize and bound all strings, page numbers, coordinates, delays, and list sizes.
- Resolve player targets server-side; never trust client-supplied identity.
- Execute Bukkit/Paper state changes on the server main thread.
- Log privileged changes using the existing activity log.
- Return explicit failure responses; do not optimistically show that an action succeeded.
- Do not replace global Minecraft GUI textures, fonts, or other plugins' inventories. Any visual assets must be namespaced and used only by the Admin Panel screen.

## Current Fabric 26.2 client shell\n\nThe first companion client artifact is built from `fabric-client-26.2/`. It registers the `desadmin:ui` raw plugin-message payload, sends `HELLO<TAB>1` on connection, accepts `READY<TAB>1` and `OPEN<TAB>1`, and displays a custom dark graphite/cyan Admin Panel screen. The navigation tabs currently switch local placeholder pages only; no privileged action is sent until its matching Paper handler exists. The screen uses vanilla GUI rendering APIs and does not replace global textures or fonts.\n\n## Versioned client artifacts

Build separate Fabric artifacts for:
- Fabric 1.21.11 (Java 21; remapped Loom line).
- Fabric 26.2 (Java 25; unobfuscated Loom line).
- Fabric 26.3 (Java 25; unobfuscated Loom line).

Do not advertise one client JAR as compatible with all three versions.
