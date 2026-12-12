# VanillaGlow WeatherGlass – Stage 3 bug-fix update

## Fixes in this source update
- Active particles are tracked by effect type; disabling a module immediately removes its existing particles.
- Turning every WeatherGlass module off clears the active list and skips block scanning entirely.
- Changing dimensions/world clears tracked particles and cooldowns.
- Glass detection walks the block class hierarchy (including common glass subclasses) and has a conservative registry-path fallback for modded glass IDs.
- Surface sample positions now cover all six block faces instead of only four horizontal sides.
- Weather page includes a tap-to-cycle intensity control (0.4x, 0.7x, 1.0x, 1.3x).
- Updated the config comment so it no longer claims renderer integration is absent; the feature is a particle approximation.

## Still limited / not claimed as fixed
- Particles are still camera-facing world-space quads, not decals physically attached to a glass face.
- Rain beads do not merge or simulate continuous surface flow; condensation/frost are short-lived particle approximations.
- Breath is still represented near sampled glass, not a realistic player breath decal.
- Modded glass detection is best-effort by class hierarchy and registry path, not a universal glass tag standard.
- No screen-space refraction, distortion, or shader-based wet-glass effect.

## Build and test status
This is a source update only. It has not been compiled or tested in Minecraft 26.3. The environment currently has Java 21, while this project targets Java 25; Gradle 9.8.0 also needs to be downloaded before a build can run.
