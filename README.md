# Lumina

A client-side photo mode for Minecraft Java 26.4. Install Fabric Loader and Fabric API, then put the Lumina jar in your mods folder. Flashback 0.50.0 is optional for editing recordings.

## Take a photo

Open a private single-player world and press **K**. Change the binding under Controls → Key Binds → Gameplay → Lumina Photo Mode. Mod Menu can also open Photo Mode from the world.

The game pauses and starts with an Amber Coast portrait. Use Cam for field of view, roll, the grid and basic collision. Look adjusts the grade and overall light intensity.

## Lens

Click a visible subject outside the Lights tab to lock its focus plane, or use C to continuously focus at the center. Use the focus arrows for manual distance. Peaking highlights sharp edges in green and stays out of saved photos.

The lens uses a thin-lens approximation with one block per meter. Start at a 36 mm sensor width and 42 mm focal length. Compare f/1.4 and f/32 without moving the camera. A lower f-number softens out-of-focus areas. Zooming changes focal length. The maximum blur radius is 18 pixels.

## Lights

Pick a rig with the arrows on the Rig row. Portrait, Neon and Firelight aim at the current focus point. Switching rigs replaces all ten slots. Select a numbered marker or use the Light arrows, then drag in the scene to position that light. Scroll while dragging to move it toward or away from the camera. Placing an unused slot turns it on. Set power to zero to disable it.

Use Beam to switch between a point light and a spotlight. Color and depth exposes RGB channels and camera-space depth. Lights stay fixed in the world when the camera moves. The controls and markers disappear during capture.

## Shortcuts

| Control | Action |
| --- | --- |
| WASD, Q / E | Fly, descend / ascend |
| Right drag or arrow keys | Look around |
| Left Shift | Fine movement and smaller adjustment steps |
| Mouse wheel | Zoom |
| F | Aim and focus on the player |
| C | Toggle center autofocus |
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
