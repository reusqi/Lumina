# Lumina

A client-side photo mode for Minecraft Java 26.4. Install Fabric Loader and Fabric API, then put the Lumina jar in your mods folder. Flashback 0.50.0 is optional for editing recordings.

## Take a photo

Open a private single-player world and press **K** (**Y** with Iris on a fresh install). If your old binding overlaps Iris Toggle Shaders, rebind Lumina to Y. Change the binding under Controls → Key Binds → Gameplay → Lumina Photo Mode. Mod Menu can also open Photo Mode from the world.

The game pauses and starts with an Amber Coast portrait. Use Cam for field of view, roll, the grid and basic collision. Look adjusts the grade and overall light intensity.

Drag a gold slider to change a value, or use the arrows for individual steps. Hold Left Shift while clicking a numeric arrow for finer adjustments. The readout in the upper left shows focal length, aperture and focus distance. Press J for shortcuts, H to hide all controls or Enter to save a clean photo.

## Lens

Click a visible subject in Cam, Lens or Look to lock its focus plane, or use C to continuously focus at the center. Use the focus arrows for manual distance. Peaking highlights sharp edges in green and stays out of saved photos.

The lens uses a thin-lens approximation with one block per meter. Start at a 36 mm sensor width and 42 mm focal length. Compare f/1.4 and f/32 without moving the camera. A lower f-number softens out-of-focus areas. Zooming changes focal length. The blur radius is capped at 18 pixels with Cinema bypassed and up to 28 pixels with bokeh.

## Lights

Pick a rig with the arrows on the Rig row. Portrait, Neon and Firelight aim at the current focus point. Switching rigs replaces all ten slots. Select a numbered marker or use the Light arrows, then drag in the scene to position that light. Scroll while dragging to move it toward or away from the camera. Placing an unused slot turns it on. Set power to zero to disable it.

Use Beam to switch between a point light and a spotlight. Color and depth exposes RGB channels and camera-space depth. Lights stay fixed in the world when the camera moves. The controls and markers disappear during capture.

Press **L** for Saved lights. Try **Duet preset** for warm and cool beams with a soft front light. Save lights stores all ten lights, their world offsets, master intensity, shadow settings, volume state and sample count. Click twice within three seconds to replace an occupied slot. To reuse the setup on another subject, lock focus and choose Load at focus. The four slots live in config/lumina/rig-1.json through rig-4.json.

## Volume and shadows

Choose **Stage** in Light for two spotlights aimed at the focus point. Press **M** or open Light → Color and depth → Volume and shadows. Select a light and toggle Shadows to let opaque blocks and nearby living subjects block its light. Raise Fog light to scatter light along the beam. Sun mist adds daylight scattering across the local scene. Adjust Samples from 8 to 64 for a faster preview or smoother still. Press **N** to compare against the same lights with volume and shadows bypassed.

The renderer traces direct light through a 48 × 48 × 48 block region around the rig target. Keep the subject, lamps and blockers inside it. Opaque full blocks cast hard shadows even outside the view. Living subjects use simplified boxes, with up to 16 boxes shared between them. Near the target, a 10-block cube samples opaque shapes at half-block resolution for slabs and stairs. Thin and transparent geometry can leak light. Shadowing affects Lumina lights and atmospheric scattering. Existing Minecraft lighting is preserved. The separate Cinema sun rays effect is screen-space. Turn it down when testing Sun mist alone.

## Scene Director

Open **Scene** and use the arrows on the first row to switch pages. The controls affect the local photo preview and captures. They never send time, weather or entity commands to the world.

- **Sky** lets you stage the Overworld sun, moon and sky lighting. Turn on Custom sky for a 17:45 sunset or move Time to choose another hour. Weather controls precipitation in supported biomes. Storm gives a darker sky and heavy precipitation without lightning. Reset sky restores the natural view.
- **Subjects** lets you click a visible player or entity in the scene to hide it. Undo hide restores the last selection. You can also switch the player, mobs and particles on or off as groups. Show all clears these changes.
- **Frame** offers a centered crop and thirds, golden-ratio and crosshair guides. The PNG dimensions appear under the resolution toggle. The full frame renders at twice the width and height if enabled, then Lumina crops it to the chosen ratio. No bars or guides appear in the file. The 2x option requires a full render of at most 12 megapixels and 8192 pixels per side.

The B and X comparisons bypass the lens, grade and studio lights while retaining the staged scene. Return to Sky or Subjects to reset those independently. Leaving Photo Mode restores normal gameplay.

## Color grading

Open **Look** and hover over a landscape tile to preview that preset on the entire scene. Click to apply it, or move away to keep the previous settings. The six tiles represent Original, Amber Coast, Blue Hour, Evergreen, Soft Film and Silver Screen. Set its intensity and exposure, then open **Color and effects**. Use the arrows beside **Adjust** to switch pages.

- **Color** adjusts temperature, tint, saturation and contrast.
- **Tone** adjusts shadows, highlights, fade and split toning.
- **Effects** adjusts vignette, highlight glow, film grain and color fringing.
- **Cinema** adjusts bokeh, soft light, sun rays and diffusion.
- **Art** offers Gouache, Sketch, Halftone and Noir. Adjust Mix and Scale, or select Off.

Press **R** to open Cinema. Try a sunset with the sun visible through trees and a close subject in focus. Sun rays use the depth visible on screen and fade near the edge of the frame. Widen the aperture for brighter out-of-focus highlights. Soft light adjusts studio lights. Diffusion softens bright areas.

Press **V** to compare the same shot with Cinema and Art bypassed. The lens, base grade, scene and light positions stay in place. Press Enter in each state to save a matched pair. High blur and art filters can reduce frame rate. Existing grade saves load with the new effects at zero.

Press **X** and drag the gold divider to compare the original on the left with your edit on the right. Capturing during split preview saves the full edit. Press **B** for a full original and capture that view to save an unprocessed comparison.

Under **Look → Save / load / reset**, choose one of four slots. Saving to an occupied slot asks for a second click. Saved grades include the color and effects settings, exposure and intensity. Loading leaves camera, focus and lights in place. Reset restores the grade from the last selected built-in preset. Files live in config/lumina/photo-grade-1.json through photo-grade-4.json.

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
| J | Expand or collapse the shortcut list |
| H | Hide or show controls and guides |
| X | Drag the original and edit divider |
| L | Saved lights and Duet preset |
| M | Open Volume and shadows |
| N | Toggle volume and shadows |
| R | Open Cinema |
| V | Toggle Cinema and Art |
| B | Compare with the unprocessed image |
| Enter | Save the current view as a PNG in screenshots |
| Esc or Photo Mode key | Resume play |

Unsaved photo settings reset on exit. Captures exclude the photo controls and grid. An open LAN world or multiplayer server cannot be paused with this tool.

## Development

Use Java 25 and run ./gradlew build or ./gradlew runClient. The client source includes the optional Flashback editor integration.

## License

CC0
