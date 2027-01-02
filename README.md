# Smart NPC for Minecraft Bedrock

This branch builds a single **SmartNPC.mcaddon** with a behavior pack and a resource pack. It targets Bedrock 1.21.90 and later with stable `@minecraft/server` and `@minecraft/server-ui` 2.0.0. It requires no experiments. The Java editions remain on their own branches.

## Try it

1. Use a copy of a world. NPCs can change terrain, take items from ordinary chests, fight, use fire and build on suitable ground.
2. Open `delivery/SmartNPC.mcaddon` in Minecraft. Activate Smart NPC Behavior in the world and confirm Smart NPC Resources is active too.
3. In Creative, open the Smart NPC group at the end of Equipment. It contains the spawn egg and inspector. You can also search for them in the inventory or run `/summon smart_npc:player_npc`. A named NPC can take three to six seconds to start routine work. Natural spawns use an overworld surface rule.
4. Interact for dialogue, gifts and eligible team invitations. Face the inviter and complete two crouch and release cycles within four seconds. A leader can ask for `follow`, `wait`, `give food`, `gather wood` or `mine ore`. Eligibility, proximity and available supplies still apply.
5. Use `/give @s smart_npc:player_npc_inspector` and interact while holding it to inspect job, materials, team and inventory. The optional ten-second observation camera leaves your character in place. Crouch to end observation.

Commands require appropriate command permissions. A supported administrative example is `/scriptevent smart_npc:spawn Skeppy starter_spruce`. Supply an available roster name and optionally a layout key. A named builder can start on the chosen plan. Most placements require flat terrain with open space, materials and reach.

The [parity and test report](PARITY.md) separates actual server checks from unverified client features, approximations and missing behavior. This is a development build.

## World settings

Run `/scriptevent smart_npc:option list` for current settings. Use one setting per command, for example `/scriptevent smart_npc:option noGrief true`. Settings persist in world dynamic properties.

| Setting | Default | Values and effect |
| --- | --- | --- |
| noGrief | false | true disables scripted block changes, opportunistic looting, chest transfers and furnace work. This also stops building and farming. |
| noDrop | false | true suppresses NPC inventory drops on death |
| population | 12 | 0–47 slots for ordinary spawns including eggs. Named operator spawns can exceed this up to roster capacity. |
| workers | 6 | 0–64 routine slots per four-tick update. Set 0 to pause routine work. Combat and social checks continue. |
| tier | -1 | Automatic progression from 0 to 1 after a player changes to a different dimension, then 2 on dragon death. Set 0, 1 or 2 to override for new spawns. |
| departure | true | Count time away from nearby players while loaded |
| minMinutes, maxMinutes | 10, 30 | 1–10080 each, ordered. The duration is rolled at spawn. |
| inviteChance | 0.25 | 0–1 per eligible invitation check |
| chat, prefix | true, false | Event dialogue and optional NPC prefix |
| locale | en_us | Event text also supports ja_jp, ko_kr, vi_vn and zh_cn |
| bridge | false | Opt into server-side model requests as described below |

## Local dialogue

The add-on works without a service. Dialogue uses local intents, state and event templates. There is no background model download. Admins who want generated replies on a Bedrock Dedicated Server can use the optional Python console adapter. Run these in separate terminals, substituting your own local executable and model paths.

```powershell
llama-server.exe --host 127.0.0.1 --port 8080 --alias smartnpc --model "D:\models\your-model.gguf" -c 2048
python tools/bridge.py "D:\BDS\bedrock_server.exe"
```

Install the packs on the server first. The adapter starts BDS itself, so stop any existing instance of that server before using it. Set `/scriptevent smart_npc:option bridge true` with commands enabled. Use the Talk form to send a question. Set the option to false when the adapter is absent.

With this option enabled, a URL-encoded copy of the question, NPC state, inventory and previous NPC reply can appear in server logs. Tell players before enabling it. The adapter sends only to numeric loopback, accepts speech only and returns text via a server script event. It cannot authorize movement, item transfers or arbitrary commands. The server uses local replies after a 400-tick timeout. Single-player and Realms use the offline path.

## Development

Both build methods write `delivery/SmartNPC.mcaddon` in the project folder. The archive contains the behavior and resource `.mcpack` files.

- **IntelliJ IDEA** — Open the repository as a Gradle project or reload it in the Gradle tool window. Use the Gradle wrapper and select a Gradle JVM of JDK 17 or newer. Run **Gradle → Tasks → build → packageAddon**. The task uses Python 3.11 or newer from your PATH. Set `-Ppython_executable=<path>` if IntelliJ needs an explicit Python path.
- **Terminal** — Run `.\gradlew.bat packageAddon` on Windows or `./gradlew packageAddon` on Unix. With Python alone, run `python tools/build.py`. The Gradle `assemble` and `build` tasks also package the add-on.
- **Custom delivery location** — Pass `-Pdelivery_directory=<path>` to Gradle or `--output-directory <path>` to the Python script. In IntelliJ, add the Gradle property to the task's run configuration.
- `BP/scripts/main.js` registers lifecycle hooks, identity reservations, settings and the scheduler. `core.js` provides common world operations. `motion.js` holds navigation and claims. `items.js`, `work.js` and `land.js` implement storage, work and building. `combat.js` and `tactics.js` handle combat and emergencies. `social.js` and `chat.js` own forms, invitations and dialogue.
- Edit `BP/scripts/data/` for the roster, templates, supplies, equipment and structure palettes. A plan cell stores palette index plus 65 as a character, in Y, Z, X traversal order. Keep existing roster indices stable for worlds with live NPCs.
- `RP/entity/npc.entity.json` binds player clips and NPC poses to the custom entity. Keep property ranges in sync with `BP/entities/npc.json`. The pack uses Minecraft's installed player resources.
- See [verification instructions](PARITY.md) to reproduce server and resource checks.

GPLv3. See [notices](NOTICE.md) for credits.
