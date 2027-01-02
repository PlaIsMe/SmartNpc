# Bedrock implementation and verification

## Reference

The reference is Smart NPC 3.0.11, revision `9b6b82f0c78d6ecb0470d1ab29ba1fadcecea3ca` on `26.4.1`. It has 325 Java sources across the shared and loader trees. This comparison uses source behavior and data. There was no recorded, paired run of the same worlds on Java and Bedrock. Passing the cases below does not establish full equivalence.

The Gradle loaders, native build, registrations, event buses, mixins, resource loaders, packet handlers, persistent data codecs, renderer and screens have no binary role in the add-on. The behavior pack owns server scripting, spawn rules, entity definitions, components and items. Dynamic properties hold entity state and world reservations. Synced entity properties drive rendering. The resource pack provides the client definitions, hand and armor attachment support, animations, language entries and icons. Server UI forms replace the custom client screens.

## Creative inventory update in 1.0.1

Smart NPC has an expandable group under Equipment. The catalog lists the inspector and an item using the native entity placer. The spawn egg keeps its item identifier. Pack UUIDs are unchanged to support updating existing worlds.

The gameplay suite passed 93 assertions each on Windows BDS 1.21.90.3 and 1.26.71.1, including a new item registration check for both items. The run identifiers are `smart_test_5e32f7102c` and `smart_test_b4ec470760` respectively. The packaged SHA-256 is `e3e3f7cfc7906e0dfd62922e81c2a263b594eaa4f6e06310f99141c8944bba89`. The Creative group's visual placement and use of the egg by a client still need verification.

## Verification for 1.0.0

The [per-check output](tests/results.txt) records the archive digest and the individual assertions. All tests used official Windows dedicated servers, commands enabled and no experimental toggles.

| Server | Gameplay suite | Separate packaged restart |
| --- | --- | --- |
| 1.21.90.3 | 92 passed, 0 failed | Same name before and after restart |
| 1.21.93.1 | 92 passed, 0 failed | Unchecked |
| 1.26.71.1 | 93 passed, 0 failed, including local AI | Same name before and after restart |

The 92 shared cases are repeated across versions. The extra case used llama.cpp build 12228 and the project's English Qwen2.5 0.5B Q4_K_M GGUF. It sent a scripted question through the BDS console relay and got a wood-related response for a builder needing wood. This exercised the model and the relay without a connected player's form. No player joined the test worlds. Every file in both installed restart packs matched the archive byte for byte. For the gameplay tests the only change to shipped files was an appended import of the test driver.

Regression fixes included the Bedrock bed item ID, equipment mirroring for mobs without an equippable component, temporary hand selection, startup synchronization of pose tests, camp chest placement and reaching a high roof with a recoverable work column. The Java data check independently decoded each palette index and compared roster entries, 90 chat files, vanilla inventory and equipment data and three images. The resource check resolves identifiers and bone names only.

## Scope by subsystem

“Checked” means the particular assertion was exercised in an official dedicated server. Other behavior in that row may only have code coverage by inspection. The tests use a constructed platform, direct calls to the shipped gameplay functions, controlled inventories, some shortened deadlines and a separate live scheduling case.

| Source systems | Bedrock behavior and checked cases | Limits and tests still needed |
| --- | --- | --- |
| FakePlayer, names, entity lifecycle, natural cap, departure | All 47 configured identities and interests. Checked unique spawned identities, daily choice among five jobs, dynamic state rehydration, restart name persistence and remote departure. | Two installed humanoid textures on the standard rig. No username skin lookup, cape, profile service, player-list spoofing or persistent identity migration from Java. Natural daytime frequency, spawn egg and roster exhaustion need a player. The surface rule uses grass, brightness and overworld biome tags. The ordinary cap includes eggs and summons. Removal outside the normal death or departure flow can strand a name reservation. |
| Goal priorities, job locks, navigation and scheduling | A four-tick loop prioritizes danger, combat, following and routine work with rolling admission. Checked physical movement and autonomous logging under the live scheduler. | Local best-first search with impulses differs from vanilla Java navigation, door handling, difficult drops and per-goal retries. No Java chunk tickets, adaptive MSPT policy, dedicated offscreen simulation, boat/minecart mixins or guarantee of activity outside ticking chunks. Departure counts loaded time. |
| Progression, equipment, crafting, pickup, discards | Checked three supply tiers, a crafting chain, wear, equipped hand, item metadata pickup, partial stack transfers, atomic withdrawals and death drops both ways. Uses a real private 27-slot inventory. Commands mirror visible equipment with zero equipment drop chances. | No advancement history, exact enchant rolls, armor set matching or arbitrary recipes. Some recipes accept a carried table. Fancy item components and wear are not mirrored in the display slots. Modded Java equipment namespaces are excluded. Trash, full storage, equipment swaps on clients and rare kit distribution need wider playtesting. |
| Tree, stone, cave and missing-material goals | Checked tree selection and log removal, gold tool gating, coal, copper, gold and iron selection and diamond exclusion. Includes deepslate variants, shallow prospecting, torches and a shearing path. | Simplified harvesting, yields and duration. No deep cave route planner or Java foliage-clearing workflow. Deepslate, shearing, torch placement, sapling recovery and unattended long-term supply balance need more testing. |
| BuildHouse, TerraformBuildSite, layouts, conversion and repair | 67 source palettes and 32,721 indices retained. Checked 125 distinct translated permutations, a provisioned starter_spruce build and single-block repair. Checked high placement using a temporary support, recovery and site ownership. | Builders select mostly flat open sites. There is no full grading and fill planner. Solid substitutions and some decorations are omitted. Other blocks use available equivalents such as stone masonry to cobblestone, alternate wood and glass panes. No Java tile entity NBT. The test checks plan progress and utility markers, not every placed coordinate after neighbor updates. High builds can still stall. |
| Farming and food | Checked water, gate, tilling, planting and mature wheat, potato, carrot and beetroot harvests. Checked healing of 4, 8 and 12 HP and cooldown. | One 5×5 plot, simplified seed yields and layout repair. No hunger meter. Bone meal, full natural crop cycles and effects over time require observation. |
| Fishing | Checked spawning the custom float, cast, reel, XP and cooldown transition. Uses the installed gameplay/fishing loot table, separate item pickup and rod damage. | A marker bobber and timed bite replace projectile simulation. No line renderer, enchant luck calculation or accurate cast arc. Loot distribution, pickup and visual water alignment require further checks. |
| Chests, camp, home and furnace | Checked looting an ordinary chest, depositing, restocking food, camp chest placement and actual furnace input and fuel. Code handles owner reaction and night return. | Lid sound and sleep poses approximate player actions. No simulated player sleep vote. Furnace completion and long-term fuel use, weather transitions, chest protection against real players and damaged home infrastructure need testing. |
| Combat and anti-trap | Checked damage and cooldown, cautious and coward behavior, arrow launch and ammo, combat rod, explosion avoidance, water placement and reclaim, wall escape, pursuit clearing and a rocket launch. | No exact vanilla attack-speed modifiers, mace chain or wind-burst combos. Shield uses a damage sensor. Pearl repositioning uses a checked teleport. Flight uses impulses. Full landing, critical descent, shield, hostile retargeting, projectile cover, lava, fire, boat trap, golem tactics and confined shafts lack full coverage. No dedicated three-block golem trick. The golem family tag invites vanilla hostility where supported. |
| Relationships and social goals | Checked NPC invitations, acceptance, ally rejection, following and waiting. Team leader IDs persist. Crouch cycles, alerts, greetings, dancing and team chat commands run in scripts. | No arbitrary team merges or general cancellation of damage from real allied players. Player gestures, recruitment, team defense, PvP exclusions and multiplayer disconnects need clients. |
| Chat, model runtime and actions | Event templates from five locales, guarded form requests, one previous NPC reply and optional loopback text generation. Checked dedicated server request, local inference and server reply. | No native loading, installation wizard, model downloads, training, free-form world chat interception, full multi-NPC memory, model-driven action executor or Java dialogue overlay. Form intents execute separately from model text. Script logging can expose opted-in messages. |
| Inspector, animations and integrations | Server checks cover all 16 pose property values. Static validation resolves 23 clip bindings and their bone names against Mojang's humanoid and animation samples. | Dedicated servers do not render. No client verification of `.mcaddon` import, icons, forms, camera, equipment, skins, blending or third-party packs. No custom performance HUD, keybinds or editable inventory. No certification of player animation packs. |

The Java source has active Better Combat and Punchy Moves hooks, plus Player Animation Library sampling. YSM is disabled in the referenced build. The Bedrock NPC binds the installed player walk, arm, attack, bow, holding, idle, crouch and swim clips directly through its own client entity. Twelve pack-local clips cover work and social poses. A resource pack that replaces an invoked identifier on a compatible skeleton can affect the NPC. Player-only controllers, custom bones, materials or new identifiers do not propagate automatically. There is no Java animation library, direct named-pack adapter or copied third-party content.

The [Actions & Stuff guide](https://guides.orevillestudios.com/Actions-Stuff-Content-Guide-23fd70150598804aab49f4d6f3f9974a), [Better Moves](https://www.curseforge.com/minecraft-bedrock/addons/better-moves), [Byte Anima](https://www.curseforge.com/minecraft-bedrock/addons/byte-anima) and [Fresh Character Animations](https://www.curseforge.com/minecraft-bedrock/texture-packs/fresh-bedrock-extension) describe animation changes. These descriptions do not establish a custom NPC interface. Pack-specific testing was skipped by request.

## Reproduction

Use disposable installations from the [official Bedrock server distribution](https://www.minecraft.net/en-us/download/server/bedrock). Stop any existing server in the target directory. The harness writes temporary server settings, enables commands, uses an empty allowlist on a clean installation and creates a separate world with a ticking area. It restores the prior properties on normal exit and retains each world and runtime log. Do not point it at a production server.

```powershell
python tools/build.py
python tools/runtime.py D:\test\BDS
python tools/runtime.py D:\test\BDS --restart
python tools/runtime.py D:\test\BDS --ai
python tests/resources.py D:\samples\bedrock-samples\resource_pack
python -m pip install nbtlib
python tests/parity.py
```

The default suite adds a test import to a disposable copy after unpacking the two inner archives. The restart test uses unmodified packaged scripts, summons an NPC, stops BDS, reloads the same world and checks the reported name. The AI test expects a loopback llama-server with alias `smartnpc` on port 37862. It checks nonempty speech via the adapter. Resource validation checks references against a local Mojang samples checkout. The parity check requires the local Git object for the baseline and compares data and artwork, independent of the runtime tests.

## Design sources

- [Mojang bedrock-samples](https://github.com/Mojang/bedrock-samples/tree/main/resource_pack) provided the reference player client entity, humanoid bone names and clip identifiers.
- [Microsoft's robot sample](https://github.com/microsoft/minecraft-samples/tree/main/add_entity_robot/full) demonstrates separate behavior, client and rendering declarations. The [Build Challenge example](https://github.com/microsoft/minecraft-scripting-samples/tree/main/build-challenge) shows server startup and module dependencies.
- [Bedrock Wiki animation controllers](https://wiki.bedrock.dev/animation-controllers/animation-controllers-intro), [Microsoft client entity documentation](https://learn.microsoft.com/en-us/minecraft/creator/reference/content/entityreference/examples/cliententitydocumentation/cliententitydocumentationintroduction) and [Molang reference](https://mojang.github.io/bedrock-samples/Molang.html) describe entity-bound animations and queries.
- [Script versioning](https://learn.microsoft.com/en-us/minecraft/creator/documents/scripting/versioning?view=minecraft-bedrock-stable) and [file extensions](https://learn.microsoft.com/en-us/minecraft/creator/documents/minecraftfileextensions) informed the stable module and packaging choices. [Server networking](https://learn.microsoft.com/en-us/minecraft/creator/scriptapi/minecraft/server-net/minecraft-server-net?view=minecraft-bedrock-stable) is pre-release and dedicated-server only, which rules it out for the standalone pack.
