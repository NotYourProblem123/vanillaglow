# WeatherGlass Stage 4 — Surface Detail Pass

This stage improves the existing client-side world-space particle approximation:

- Rain beads and larger drips travel downward while retaining a fixed outward-face coordinate, so their movement follows a vertical glass plane instead of drifting freely in 3D.
- Condensation is emitted as a broader patch of many small, low-opacity beads with varied sizes and lifetimes.
- Frost uses irregular six-arm crystal clusters with short side twigs instead of isolated frost sprites.
- Surface placement uses the four vertical faces. Horizontal glass faces are intentionally skipped for rain/condensation/frost.
- Existing module toggles, intensity control, per-module cleanup, and performance cap remain in place.

## Important limits

This is still a particle-based visual approximation. Drops are not persistent block-attached entities, they do not merge, and they do not perform fluid simulation. The particles are not rendered as a true surface-aligned refractive material. The actual screen-space/glass shader is a separate next stage and requires render-pipeline integration and compatibility testing (including Sodium where applicable).

## Validation

ZIP structure and source text were checked. A Minecraft 26.3 Gradle build and in-game test were not performed in this environment; compile/runtime compatibility must be verified with the project's Java 25 toolchain.
