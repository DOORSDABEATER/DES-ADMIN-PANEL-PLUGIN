# DES Admin Panel — Custom UI Rework

## Scope lock

This rework changes only the Dragon Empire Admin Panel. Do not restyle, replace, intercept, or otherwise modify any other server plugin GUI.

The original Paper plugin remains the source of truth for permissions, player data, command execution, and server actions. Preserve its existing data files and command compatibility.

## Target experience

A fully custom in-game screen inspired by modern operating-system dashboards:
- Dark graphite surfaces with restrained cyan highlights.
- Clear clickable navigation and page-level back/home controls.
- Distinct pages for Daily Use, Account Management, Saved Commands, and Admin Abuse.
- No decorative complexity that makes the buttons hard to use.
- Designed for common desktop and mobile Java-client GUI scales.

This is a real client-rendered screen, not a chest inventory with renamed items.

## Client compatibility

Build separate Fabric client artifacts for:
- Minecraft 1.21.11 (obfuscated-era/remapped Loom build, Java 21).
- Minecraft 26.2 (unobfuscated Loom build, Java 25).
- Minecraft 26.3 (unobfuscated Loom build, Java 25).

Do not label one client JAR as compatible with all three unless each target is compiled and tested. Keep the UI design and wire protocol shared; isolate version-specific Minecraft/Fabric API code.

## Architecture

1. **Paper plugin** — authoritative backend. It validates `dragonempire.admin` and any more-specific permission on every action. It owns all existing persistence and operations.
2. **Fabric client companion** — renders the custom screen and sends user intent to the Paper plugin. It never performs privileged actions locally.
3. **Admin Panel resource assets** — textures/icons/fonts consumed only by the custom Admin Panel screen. Do not globally replace vanilla GUI textures or fonts.
4. **Compatibility fallback** — retain the current inventory interface as a fallback for admins who do not have the matching companion mod installed.

## Existing functionality to preserve

- `/adminpanel` and `/ap`.
- Personal saved command chains, editing, delays, and execution.
- Admin Abuse actions and custom commands, with private/shared visibility and ownership rules.
- Daily Use: teleport selection, coordinates, shared waypoints, weather, time, gamerules.
- Account Management and offline account information.
- Server-wide mute state.
- Activity log and god-mode repair.
- Existing YAML data formats and saved player profiles.

The source currently also contains ban/whitelist controls; do not silently delete existing working controls during the UI migration. Any later scope change must be explicit.

## Interaction contract

- Navigation changes the visible client page.
- A button action is sent to the server as a request, never trusted as an authorization decision.
- The Paper plugin re-checks the sender's permission and validates every argument before acting.
- The server returns authoritative page data and action results.
- Closing the screen or disconnecting clears transient UI state.
- Client-mod absence or version mismatch must leave `/adminpanel` usable through the existing fallback.

## Release gates

Do not call the rework complete until:
- The Paper plugin builds and starts on the target Paper 26.2 server.
- Each Fabric target builds independently and loads on its exact Minecraft version.
- A modded admin can open the custom screen, navigate every page, and invoke the preserved actions.
- An unmodded admin still receives the fallback UI.
- Other plugin GUIs are unchanged.
- Resource-pack assets are namespaced to the Admin Panel and do not replace global vanilla GUI assets.