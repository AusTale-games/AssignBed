# AssignBed Plugin — Analysis Notes

## Overview

AssignBed is a Hytale server-side plugin that replaces the native bed interaction UI with a custom one. When a player right-clicks/uses a bed, the default behavior is cancelled and a custom "Assign Bed" blackbox UI is shown instead. This UI allows the player to assign the bed's respawn point to themselves or to another online player (with that player's consent).

---

## Architecture

### Package Structure

```
games.austale.assignbed
├── AssignBedPlugin.java        — Entry point; lifecycle, event registration, inner ECS event system
├── AssignBedConfig.java        — JSON config (Gson); timeout, world whitelist
├── commands/
│   └── BedBindCommand.java     — /bedbind command handler (accept, decline, <player>)
├── model/
│   ├── BedBinding.java         — Persisted binding record (guest ↔ owner ↔ bed location)
│   ├── BedLocation.java        — World-aware integer block position (worldId, x, y, z)
│   └── PendingRequest.java     — In-memory request with expiry tracking
├── service/
│   └── BedBindService.java     — Core business logic; offer/accept/decline flow, respawn manipulation
├── storage/
│   └── BedBindStorage.java     — JSON flat-file persistence for BedBinding records
├── ui/
│   └── AssignBedBlackboxPage.java — Custom Hytale blackbox UI page (codec, event bindings, handlers)
└── util/
    ├── CommandArgs.java         — Reflection-based command argument extraction
    ├── CommandContextUtil.java  — Reflection-based player resolution from CommandContext
    ├── DataPaths.java           — Plugin data directory resolution
    ├── LocationUtil.java        — Generic object → BedLocation conversion via reflection
    ├── MessageUtil.java         — Thin wrapper around Player.sendMessage / CommandContext.sendMessage
    ├── PlayerLookup.java        — Online player lookup by name/UUID across all worlds
    └── ReflectionUtil.java      — Core reflection helper (tryInvoke / tryInvokeVoid with type matching)
```

### Resource Files

- `Common/UI/Custom/Pages/AssignBedBlackbox.ui` — Hytale UI definition for the custom bed page
- `manifest.json` — Plugin manifest (group: AusTale, main class, version 1.0.0)

---

## Core Flow

### 1. Bed Interaction Interception

`AssignBedPlugin` registers a `BedUseEventSystem` (extends `EntityEventSystem<EntityStore, UseBlockEvent.Pre>`) via the entity store registry. This is an ECS-style event handler.

**Filter chain in `handle()`:**
1. Skip if event already cancelled
2. Skip if block is not a bed (`isBed()` checks `blockType.getBeds()`, then falls back to string matching on block ID/group containing "bed")
3. Skip if interaction type is not `Secondary` or `Use`
4. Resolve the `Player` from the ECS store
5. Skip if `BedBindService` says the world is disabled
6. Record the bed interaction location in the service's `lastBedByPlayer` map
7. **Cancel the vanilla event** (`event.setCancelled(true)`)
8. Open the custom blackbox UI

### 2. Custom UI (AssignBedBlackbox)

The `.ui` file defines a centered overlay with:
- Title: "Assign Bed"
- Description label
- Text input field (`#TargetInput`) for player name
- "Send Request" button (`#AssignButton`)
- "Cancel" button (`#CancelButton`)
- "Assign to me" button (`#AssignSelfButton`)
- Error label (`#Error`, hidden by default)

`AssignBedBlackboxPage` extends `InteractiveCustomUIPage` and:
- Registers three event bindings (Assign, AssignSelf, Cancel) via `UIEventBuilder`
- Handles incoming events via two `handleDataEvent` overloads:
  - The `String data` overload uses regex to extract JSON fields (fallback for raw string events)
  - The typed overload dispatches to `BedBindService.offerBinding()` or closes the page
- Can display inline errors via `displayError()` which sends a UI update

### 3. Request/Consent Flow (BedBindService)

**`offerBinding(owner, targetName)`:**
1. Validates world is enabled, target is online and in an enabled world
2. Resolves UUIDs for both players
3. If owner == target → self-bind shortcut (`handleSelfBind`)
4. Checks neither player has a pending request already
5. Resolves bed location (tries `resolveRespawnLocation()` first, then falls back to `lastBedByPlayer` cache)
6. Checks if guest already has a respawn (for overwrite warning)
7. Creates `PendingRequest`, stores in both `pendingByGuest` and `pendingByOwner` maps
8. Schedules expiry via `HytaleServer.SCHEDULED_EXECUTOR`
9. Notifies both players via chat messages

**`accept(guest)`:**
1. Validates world, resolves UUID, checks pending request exists and is not expired
2. Verifies owner is still online
3. Saves guest's current respawn as `previousRespawn`
4. Applies the new respawn via `applyRespawn()`
5. Persists a `BedBinding` record to storage
6. Cleans up the pending request
7. Notifies both players

**`decline(guest)`:**
- Cancels the request, notifies both players

**`handlePlayerDisconnect(player)`:**
- Clears `lastBedByPlayer` entry
- Cancels any pending requests where the player is guest or owner

**`handleBedDestroyed(location)`:**
- Removes all bindings at that location from storage
- For each removed binding: attempts to restore guest's previous respawn, or clears it
- Cancels any pending requests targeting that bed location

### 4. Commands (`/bedbind`)

`BedBindCommand` extends `CommandBase`, registered with `GameMode.Adventure` permission.

- `/bedbind <player>` → `service.offerBinding(owner, targetName)`
- `/bedbind accept` → `service.accept(player)`
- `/bedbind decline` (or `deny`) → `service.decline(player)`

Arguments are joined with spaces to support multi-word names.

---

## Key Design Decisions

### Heavy Reflection Usage

The Hytale API is not finalized. Almost every interaction with the Player, World, CommandContext, and location objects goes through `ReflectionUtil.tryInvoke()`. This is a deliberate strategy to be resilient against API changes — the plugin tries multiple method name candidates (e.g., `getUuid`, `getUniqueId`, `getRespawnPoint`, `getRespawnLocation`, `getSpawnPoint`, `getBedSpawn`, `getRespawnPosition`) and uses the first one that works.

**Affected areas:**
- `PlayerLookup` — player ID, name, world ID resolution
- `CommandArgs` — argument extraction from CommandContext
- `CommandContextUtil` — player resolution from command sender
- `LocationUtil` — coordinate extraction from arbitrary location objects
- `DataPaths` — plugin data directory resolution
- `BedBindService` — respawn get/set, block position creation, config data manipulation

### Respawn Application Strategy (BedBindService)

`applyRespawn()` uses a three-tier fallback:
1. **Config-based** (`tryApplyRespawnConfig`): Tries `player.getPlayerConfigData().getPerWorldData(worldId).setRespawnPoints(...)` using reflectively constructed `PlayerRespawnPointData`, `Vector3i`, and `Vector3d` objects
2. **Direct on Player**: Tries multiple setter names with different argument signatures (blockPos only; world+xyz; xyz only)
3. **Via PlayerRef**: Same setter attempts on the player's reference object

Block position creation (`createBlockPosition`) similarly tries multiple class names: `BlockPosition`, `BlockPos`, `Vector3i`, `IntVector3`, `Vec3i`.

### Dual-Track Interaction

Players can interact via:
1. **UI**: Right-click bed → custom UI → enter name → Send Request / Assign Self / Cancel
2. **Commands**: `/bedbind <player>`, `/bedbind accept`, `/bedbind decline`

Both paths converge on `BedBindService`.

### Concurrency

- `pendingByGuest`, `pendingByOwner`, and `lastBedByPlayer` all use `ConcurrentHashMap`
- `BedBindStorage` methods are `synchronized`
- Expiry scheduling uses `HytaleServer.SCHEDULED_EXECUTOR`
- `pendingByGuest.remove(key, value)` is used for atomic conditional removal (avoids removing a newer request)

### Persistence

- Config: `config.json` in plugin data folder (Gson, pretty-printed)
- Bindings: `bindings.json` in plugin data folder (Gson, `List<BedBinding>`)
- Config auto-creates with defaults if missing
- Storage loads on construction, saves after every mutation

---

## API Placeholder Locations

These are marked with `// API PLACEHOLDER` comments and will need updating when the Hytale API stabilizes:

| Location | What's Placeholder |
|---|---|
| `AssignBedPlugin.registerEvents()` | `PlayerDisconnectEvent` and `BlockDestroyedEvent` registration (commented out) |
| `BedBindService.applyRespawn()` | Reflection-based respawn setter |
| `BedBindService.createBlockPosition()` | Block position class name guessing |
| `DataPaths.ensureDirectory()` | Missing proper error logging |

---

## Observations & Potential Issues

1. **Disconnect/destroy events are not wired up** — `handlePlayerDisconnect()` and `handleBedDestroyed()` exist in the service but the event registrations in `AssignBedPlugin.registerEvents()` are commented out. This means pending requests won't auto-cancel on disconnect, and bed destruction won't clean up bindings at runtime.

2. **`lastBedByPlayer` is volatile** — It's an in-memory cache that is lost on server restart. If a player clicks a bed then the server restarts before they run `/bedbind`, the cached location is gone.

3. **No duplicate binding guard** — A guest can be bound to multiple beds over time. Each `accept()` overwrites the previous binding in storage (keyed by guest UUID), but only the most recent `previousRespawn` is saved. If the guest was bound twice, destroying the second bed restores to the state before the second bind, not the original.

4. **Storage writes on every mutation** — `BedBindStorage.save()` serializes the entire bindings map to disk on every `setBinding` / `removeBinding`. This is fine for small player counts but could become a bottleneck at scale.

5. **Reflection swallows all exceptions** — `ReflectionUtil` catches and ignores all exceptions. If the API changes in a breaking way, failures will be silent. Consider adding debug-level logging to aid troubleshooting.

6. **`isBed()` string fallback** — If `blockType.getBeds()` returns null, the plugin falls back to checking if the block ID or group contains "bed". This could false-positive on blocks like "flowerbed" or similar.

7. **UI codec has two parse paths** — `handleDataEvent(String)` does regex extraction while `handleDataEvent(AssignBedEventData)` uses the typed codec. The string overload exists as a fallback, which is a pragmatic but somewhat fragile approach.

8. **No rate limiting on requests** — A player could spam `/bedbind <player>` to different targets rapidly (after each expires), potentially annoying recipients. The only guard is "you already have a pending request."

9. **`config` null check in `BedBindService.isWorldEnabled()`** — The constructor already guarantees `config` is non-null (falls back to `new AssignBedConfig()`), making the null check on line 43 redundant but harmless.

10. **World-enabled check in `decline()`** — If a player receives a request then moves to a disabled world, they can't decline. The request will have to expire naturally. This may be intentional but could be surprising.
