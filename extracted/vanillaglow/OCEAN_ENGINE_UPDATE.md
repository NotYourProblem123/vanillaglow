# VanillaGlow Ocean Engine Update

This update improves the client-only ocean visual effects without changing fluid blocks, world data, collision, or gameplay.

## Changes
- Removed the duplicated storm-spray emitter and gave storm spray its own particle pool and upward drift.
- Added short-lived wave-crest glints on sampled water surfaces.
- Added night-time moonlit water glints at reduced brightness.
- Tightened caustic placement to water-tagged positions above the ocean floor.
- Added a shared ocean particle-density setting (`oceanIntensity`) and a high/low control on the Ocean settings page.
- Added immediate cleanup for individually disabled ocean modules and the master ocean switch.
- Reduced plankton spawn frequency slightly to limit particle churn.
- Centralized water-surface validation to tolerate heightmap positions that resolve just above or inside the top water block.

## Existing limitations
These are still particle-based visual effects. Wave crests are highlights, not animated water geometry; caustics are animated quads, not a screen-space underwater shader; foam does not simulate fluid flow. Runtime behavior and compilation still require an actual Minecraft 26.3 / Fabric test.
