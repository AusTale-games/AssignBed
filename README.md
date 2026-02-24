# AssignBed

Consent-based bed binding for Hytale. A bed owner can request that another player bind their respawn to that bed, **only after explicit acceptance**. No teleportation occurs.

## Features

- Custom Assign Bed UI when interacting with a bed.
- `/bedbind` commands for players who prefer chat.
- Explicit consent with overwrite warnings.
- Request timeouts.
- Automatic cleanup when a bound bed is destroyed.

## How It Works

1. The bed owner sleeps in a bed to set their own respawn.
2. The bed owner **uses** the bed to open the Assign Bed UI (or runs `/bedbind <player>`).
3. The target player chooses `/bedbind accept` or `/bedbind decline`.
4. On accept, the target’s respawn is bound to the owner’s bed (no teleportation).

## UI Flow

- Use a bed to open the Assign Bed UI.
- Enter a player name and click **Assign**, or choose **Assign Self** to set your own respawn.
- **Cancel** closes the UI.

## Commands

- `/bedbind <player>` — send a request to bind to your bed
- `/bedbind accept` — accept the latest request
- `/bedbind decline` — decline the latest request

## Consent & Safety

- No player can be bound without explicitly accepting.
- If the target already has a respawn, they are warned:
  `Warning: accepting will overwrite your current respawn.`
- Requests expire after the configured timeout.

## Bed Destruction Behavior

- If the bound bed is destroyed, the binding is removed automatically.
- The plugin attempts to restore the player’s previous respawn.
- If no previous respawn exists, it falls back to default spawn.

## Configuration

`config.json` (auto-created in the plugin data folder):

```json
{
  "request_timeout_seconds": 30
}
```

## Storage

`bindings.json` (auto-created in the plugin data folder) stores active bindings.

## API Placeholders

Official Hytale bed/respawn hooks are not final. This plugin uses **reflection** and marks hooks with
`API PLACEHOLDER` comments. Replace these with official APIs once available:

- Respawn setters/getters in `BedBindService`
- Bed destroyed event registration in `AssignBedPlugin`
- Player disconnect event registration in `AssignBedPlugin`

## Acceptance Tests (Checklist)

- [ ] A player cannot be bound without accepting.
- [ ] Declining leaves respawn unchanged.
- [ ] Accepting overwrites previous respawn only with warning.
- [ ] Destroying the bed invalidates binding.
- [ ] No action teleports a living player.
