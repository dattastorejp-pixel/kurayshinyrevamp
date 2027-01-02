# Godot walking test

Pallet Town (Kuray) and Littleroot Town (Hoenn) in Godot 4.3: walk with the
on-screen pad, take the truck to Hoenn, then use FLY to switch regions.
No battles, Pokemon, NPCs or story yet.

Maps are converted at build time by `godot/tools/`, from the two public game
repositories; no game files are committed here. `godot/debug.keystore` is a
throwaway test key.

Build: push to `godot-test` (or run the workflow), then download `kif-godot-apk`.

## Next
1. Doors and house interiors
2. NPCs and signs with their dialogue
3. Neighbouring routes
4. Wild encounters and battles, then fusion
