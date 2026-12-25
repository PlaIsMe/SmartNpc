# Smart NPC chat on Forge 1.20.1

[Recorded inputs, outputs and checks](chat-requests-2026-12-23.json)

## Recorded checks

| Run | Passed | Failed |
| --- | ---: | ---: |
| Plain Forge, including challenges, truces and permissions | 22 | 0 |
| Forge work orders under long cooldowns | 6 | 0 |
| Forge with YSM, including all five logged emote requests | 45 | 0 |
| Request parsing and malformed output checks | 34 | 0 |
| Configuration migration and bounds | 10 | 0 |

The plain run predates the last greeting and ore-search changes. Both the focused work run and the combined YSM run used the final Forge jar with three test classes added to separate copies. Every original entry matched the release byte for byte. The YSM checks saw a new sequence and a nonempty emote 30 ticks later for all five requests. The combined mining check observed air at the former ore position, one raw iron in inventory and no outstanding order. Both Forge and Fabric jars passed archive and test-class exclusion checks. Only Forge was run in game.

## What went wrong in the two sessions

In the non-YSM session, Smart NPC logged 49 received messages, 48 queued, 47 submitted, 33 delivered replies and 13 discarded replies. Nine discard records were associated with newer messages and four with visibility or distance. These counters measure different stages. A delivered line could still be a refusal. In the YSM session all five requests to perform an emote got refusals. The old social gesture used a hand swing.

## What to try

* Ask `Femme can you give me 2 breads?` and then `2 bread pls`. Try a one-letter typo or a swapped pair in the leading name. Ambiguous corrections are ignored. The previous partner remains available for follow-ups for about 100 seconds at default settings. Naming someone else switches partners.
* Ask for a specific carried item with a registry ID, or say `give me any item`. The existing gift allowlist and stack limit apply. Only available storage stacks can be shared. An empty slot or compatible stack must fit the entire gift. Equipped items stay equipped.
* From beyond hearing range, address a loaded NPC in the same dimension. Reply with your actual `X Y Z` within 45 seconds. A route requires loaded terrain and the supplied point must be within eight blocks of you. The NPC gets another 45 seconds to approach. Try `never mind` before arrival. Handoffs require sight and a distance of four blocks or less.
* Try `wanna team up?` with a free TEAMUP NPC as a survival player. As team leader or operator, ask `mine 1 iron`, `gather 2 stone` or `collect 3 oak logs`. Mining requires a mining shift, suitable pickaxe and reachable stone, cobblestone, coal, iron, copper or gold. Wood orders use log gathering. Work is a two-minute attempt that ends if the owner moves beyond 32 blocks. Ask separately for the resulting items. Try `pause your work`, `resume your usual work` and `follow me`.
* For [completion checks and sample replies](chat-completion-2026-12-23.json), start with some of the requested item already in the NPC's inventory. Expect an acknowledgment, then a short result when the count increases by the requested amount. Ordinary stone drops cobblestone, so either form counts for `gather stone`. The NPC reports a shortage if the timer runs out.
* Ask `kill that zombie` near a visible zombie. Once the NPC accepts, let it land the killing blow. Repeat with a different zombie and finish the fight yourself. Only the NPC's kill of the requested target should produce the completion reply.
* Try `kill that horse` with one visible horse. Try `kill me now` in survival, then `dont fight`. The encounter still respects team, PvP, creative mode, opt-out and cautious behavior. A passive NPC can retain an accepted challenge for 30 seconds. A successful truce suppresses retargeting for one minute unless attacked.
* Ask a YSM NPC `play an emote` and `dance`. Dance prefers a name containing “dance” or “舞”. If none matches, the server picks another available emote. Combat, airborne movement and other safety states can interrupt it. An ordinary skin has no model emotes.
* Try `Hey Technoblade never die`, `can you give me 1000$?`, `what are you doing?` and `is it raining right now?`. English uses short game-state replies for these cases. The money joke never transfers items. Takeoff lines use an immediate English pool because an NPC can fly out of hearing range while the model generates. Event reactions and speech cooldowns apply.

## Server settings

Edit the existing `config/smart_npc/ai.json` with the game stopped. Keep the rest of your settings. Each probability accepts 0 through 1. Setting a chance to 1 removes the random refusal for an eligible explicit request. Inventory, permission and safety checks still apply.

| Key | Default | Applies to |
| --- | ---: | --- |
| giveItemChance | 0.90 | Eligible gifts |
| teamUpChance | 0.80 | New player requests to team up |
| ysmEmoteChance | 0.90 | Model gestures |
| workRequestChance | 0.90 | Mining or gathering |
| attackMobChance | 0.65 | Visible target requests |
| attackRequesterChance | 0.65 | Player challenges and retaliation to insults |
| truceChance | 0.60 | Requests to stop fighting |
| meetingRadius | 48 | Maximum trip distance in blocks, configurable from 4 to 48 |

## Validation scope

The test harness ran inside packaged Forge 47.4.4 on Java 17, with and without YSM 2.6.5. It used a simulated server player and a test NPC with a fixed mining job, staged supplies and a flat test area. It called the accepted-chat entry point directly. The server used the installed English Qwen2.5 0.5B Q4_K_M model in an isolated directory. Explicit requests use server logic and ordinary conversation can use the model. The harness set probabilities to 1 for acceptance checks and 0 for refusal checks. These runs do not estimate acceptance rates at defaults. No client rendering, real multiplayer latency or full modpack playthrough was measured. Elytra testing triggered the takeoff flag directly.

The request history holds five heard/replied pairs per conversation in memory. A prompt takes as many complete pairs as fit in 800 characters, or 160 for a 1024-token context. English training inputs and splits were rebuilt for both profiles with 120 new examples each, including 40 about Elytra flight. Each profile now has 50 flight examples in total. All 80 examples with a SOCIAL_EMOTE action per profile carry YSM context. Training data uses authored examples. No raw session logs were added. No weights were trained or published. Free-form model replies can still be wrong. In a plain run the model answered ?Yo, weather?? to ?how are you today?? after an earlier weather question. The subsequent run includes a grounded greeting for this question.

## Earlier test failures

The Forge development launcher rejected the YSM native library. The packaged server loaded the actual custom model. A test teleport that set vertical velocity to zero caused a one-tick loss of ground contact and interrupted emotes. The corrected probe uses normal ground contact. Earlier runs also exposed an NPC roaming before spotting nearby iron. A new work request now restarts the scan, clears the relevant supply cooldown and allows four seconds for nearby checks before roaming. A rerun still missed ore two blocks away because the routine scan distributes each batch across near and distant locations. The first pass for a new order now visits the nearest blocks first, with the same budget of 32 blocks per batch.

The plain server run exercises combat and refusal behavior. The focused work run starts with 600 ticks left on both supply cooldowns. The final YSM run combines the player requests, repeated emotes, work, dialogue and Elytra checks. The records are server transcripts. Some non-ASCII emote names were replaced with question marks by the Windows console. The sequence and duration checks read the entity directly. An earlier recorded dance returned the readable key `dance_1_B`. Timing and tests use the server tick clock, with real inference enabled and random ambient chat disabled.
