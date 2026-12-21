# Lumina

A client-side photo mode for Minecraft Java 26.4. Install Fabric Loader and Fabric API, then put the Lumina jar in your mods folder. Flashback 0.50.0 is optional for editing recordings.

## Take a photo

Open a private single-player world and press **K**. Change the binding under Controls → Key Binds → Gameplay → Lumina Photo Mode. Mod Menu can also open Photo Mode from the world.

The game pauses and the camera starts facing your player with Amber Coast applied. Use the Look tab to cycle presets or adjust intensity, lights and exposure. Use Camera for focus distance in blocks, blur in pixels, roll and field of view. The Scene tab includes center-block focus and basic collision with solid blocks.

| Control | Action |
| --- | --- |
| WASD, Q / E | Fly, descend / ascend |
| Right drag or arrow keys | Look around |
| Left Shift | Fine movement and smaller adjustment steps |
| Mouse wheel | Zoom |
| F | Aim and focus on the player |
| G | Toggle thirds grid |
| H | Hide or show controls and guides |
| B | Compare with the unprocessed image |
| Enter | Save the current view at window resolution to screenshots |
| Esc or K | Resume play |

Photo settings reset on exit. Captures exclude the photo controls and grid. Lighting uses the visible scene depth and does not cast shadows. An open LAN world or multiplayer server cannot be paused with this tool.

## Development

Use Java 25 and run ./gradlew build or ./gradlew runClient. The client source includes the optional Flashback editor integration.

## License

CC0
