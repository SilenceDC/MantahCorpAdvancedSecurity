# Sky prototype test, step 1a (fog only)

Phase 1 of the Climate Dome plan is the strict gate. This is **step 1a**: the first two inputs of the localized sky, fog colour and fog distance, driven by a **virtual dome** (no blocks, nothing saved, nothing changed in the world).

**Status: Implemented. Compiled: see the PR build. Tested in-game: no. Confirmed working: no.**

Not implemented yet in this step, and still required for the gate: sky colour, clouds, rain and snow, lightmap, time-of-day. So this step can prove the blend and the "outside stays vanilla" guarantee for fog, but it cannot pass the gate by itself.

## Commands (client only)

```
/domedebug here [radius] [height]   virtual dome around where you stand (default 32 / 24)
/domedebug preset tropical|rainforest|desert
/domedebug input fog_color on|off
/domedebug input fog_range on|off
/domedebug status
/domedebug off
```

A small overlay in the top-left shows `w` (the blend weight), the preset, which inputs are on, and the average microseconds our hooks cost per frame.

## What to check, and what to write down

Use a normal world (a copy is fine). Stand on flat ground, run `/domedebug here 32 24`.

1. **Inside differs from outside.** Standing in the middle, `w` reads about 1.00 and the fog colour and distance look clearly different from vanilla. Try each preset, then turn each input off and on with `/domedebug input ...` and note which one causes which change.
2. **Outside is exactly vanilla.** Walk out past the edge (about 31 blocks from the centre). After one or two seconds `w` is 0.00 and the view is the same as with `/domedebug off`. Fly straight up above the dome: `w` returns to 0.00 and fog looks vanilla. Compare the same spot with `/domedebug off`.
3. **Smooth blend.** Walk in and out slowly in both directions: the change fades over a few blocks and a second or so, with no snapping.
4. **World unchanged.** Run `/time query daytime` and `/weather` before and after; they are the same, and the dome has no effect on other players.
5. **Cost.** Note the `hook cost` figure in the overlay. It should be a few microseconds.
6. **Your renderer.** Record which setup you tested on (VulkanMod NeoForge, vanilla renderer, shaders). Do not assume it works on any other setup.

If fog does not change on your setup, say so and which setup it was. That is a useful result, not a failure of the test.
