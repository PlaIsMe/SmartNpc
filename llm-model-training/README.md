# SmartNpc Model Training

The 1.20.1 branch uses the two Qwen families in `configs/model_registry.json`.

| Tier | Base model | Training backend |
| --- | --- | --- |
| Lightweight | Qwen2.5 0.5B Instruct | Unsloth text LoRA |
| Standard | Qwen3.5 0.8B | Unsloth language-only LoRA |

The runner trains standard English, English Unfiltered, Simplified Chinese, Vietnamese, Korean, Japanese, and Spanish.

## One retraining command

Run from the SmartNpc repository root in WSL. Choose one or more source datasets:

```bash
# Both Qwen models for all seven datasets (14 exports)
python3 llm-model-training/scripts/retrain.py --all

# Standard English (2 exports)
python3 llm-model-training/scripts/retrain.py --en_us

# Both English styles (4 exports)
python3 llm-model-training/scripts/retrain.py --en_us --en_us_unfiltered

# Chinese, Vietnamese, Korean, Japanese or Spanish (2 exports per language)
python3 llm-model-training/scripts/retrain.py --zh_cn
python3 llm-model-training/scripts/retrain.py --vi_vn
python3 llm-model-training/scripts/retrain.py --ko_kr
python3 llm-model-training/scripts/retrain.py --ja_jp
python3 llm-model-training/scripts/retrain.py --es_es

# Preview without changing files
python3 llm-model-training/scripts/retrain.py --all --dry-run

# Resume the SAME selection after stopping
python3 llm-model-training/scripts/retrain.py --en_us --en_us_unfiltered --resume
```

The flags map directly to `data/my_chats_<flag>.toml`. No flags prints an error instead of starting an expensive batch. `--models qwen2.5-0.5b` can limit any selection to one tier. The old `retrain_all.py`, `retrain_en_us.py` and `retrain_unfiltered.py` entry points are replaced by this command.

Each selected dataset is prepared/validated, then its models train and export sequentially. Final versionless Q4_K_M files go directly into `llm-model/`. Successful verification/promotion removes only that job's staged f16. A failed export preserves the previous final file. Logs/checkpoints live under `llm-model/work/retrain-qwen/<model>-<locale>[-unfiltered]/`. Receipts live under `llm-model/release-qwen/<dataset>.json`; historical workspaces and receipts are untouched.

`--resume` skips completed stages with matching source/config/tool fingerprints. It does **not** resume a partially trained model from an optimizer checkpoint. After editing chats, use a fresh run without `--resume`. A single lock prevents two new batches from modifying the same workspace.

## Prepare original models and environments

```bash
python3 -m pip install huggingface_hub
python3 llm-model-training/scripts/download_base_models.py --list
python3 llm-model-training/scripts/download_base_models.py --all
```

The runner calls `llm-model/.venv-train/bin/python` for CUDA training and uses the export Python from the newest prepared llama.cpp tool folder. It checks base-model receipts, package versions and converter support before preparing data or replacing a training run. Run `--dry-run` to see the exact interpreter and tool paths. In this workspace the WSL tool folder is b12228. Activating an export environment is optional because the runner calls both Python binaries directly.

For example, to select Korean Qwen3.5 and both Japanese families, run these from the repository root in WSL:

```bash
python3 llm-model-training/scripts/retrain.py --resume --ko_kr --models qwen3.5-0.8b &&
python3 llm-model-training/scripts/retrain.py --resume --ja_jp
```

The runner resolves the WSL training and export interpreters. `--resume` reuses completed training and verified exports; unfinished training is restarted.

For a Korean-only batch use `retrain.py --ko_kr`. To train just the lightweight Korean model, add `--models qwen2.5-0.5b`. `train_lora.py` is the per-model training engine. Its `--max-steps 5` option supports a short training check in a new output directory.

## Spanish dialogue

The Spanish profile uses `es_es` as its locale ID and conversational Spanish for a broad audience. The editable source is [my_chats_es_es.toml](data/my_chats_es_es.toml). It adapts the English scenarios using OPUS-MT and editorial edits. The original game facts, action IDs, and scenario splits carry over. Public examples informed the style, including direct requests, short callouts, and occasional terms like `server`, `spawn`, and `gg`. The dataset contains synthetic examples from the repository. [KobiCraft](https://kobicraft.net/en/blog/learn-spanish-playing-minecraft-server), [Spanish Minecraft discussion](https://www.reddit.com/r/minecraftespanol/comments/1h1jj1i/), [6b6t chat archive](https://archive.argus.tools/chat/2022-07-03/), [OPUS-MT model](https://huggingface.co/Helsinki-NLP/opus-mt-en-es/tree/5bc4493d463cf000c1f0b50f8d56886a392ed4ab)

Run from the repository root in WSL with the existing CUDA training and export environments.

```bash
python3 llm-model-training/scripts/retrain.py --es_es --dry-run
python3 llm-model-training/scripts/retrain.py --es_es
```

Add `--models qwen2.5-0.5b` to train and export only the lightweight tier. The runner writes `es_es_smartnpc-*-Q4_K_M.gguf` to `llm-model/`. See the [prepared split counts](DATA_USAGE_es_es.md) and try unseen Spanish chat prompts after export.

## Export tools

Reuse an installed Windows llama.cpp runtime with `prepare_export_tools.py` from WSL. This copies its quantizer and downloads matching converter sources; it does not build CMake:

```bash
python3 llm-model-training/scripts/prepare_export_tools.py
```

It defaults to the runtime configured in `fabric/run/config/smart_npc/ai.json`; use `--runtime /mnt/c/.../runtimes/llama-bBUILD-cpu-windows-x64-HASH` for a different instance. The runner automatically selects the newest prepared tool folder for the current OS and its matching export environment. Override with `retrain.py --llama-root PATH --export-python PATH` if needed. `--train-python PATH` overrides the CUDA environment. The batch checks Qwen3.5 converter support before starting training.

For a single smoke export:

```bash
python3 llm-model-training/scripts/export_gguf.py /path/to/current/llama-tools llm-model/work/smoke/qwen3.5-0.8b/merged --language ko_kr
```

Run with the prepared export Python. Keep the current publisher chat template. Confirm non-thinking JSON replies with the actual runtime before publishing or claiming a candidate is supported.

## Upload and checksum synchronization

Manually upload the final files to the language releases (`llm-en-us-v1.1`, `llm-zh-cn-v1.1`, `llm-vi-vn-v1.1`, `llm-ko-kr-v1.1`, `llm-ja-jp-v1.1`, and `llm-es-es-v1.1`). Standard English and English Unfiltered share the English release. Use the same dataset flags for synchronization. [English release](https://github.com/PlaIsMe/SmartNpc/releases/tag/llm-en-us-v1.1) · [Spanish release](https://github.com/PlaIsMe/SmartNpc/releases/tag/llm-es-es-v1.1)

```bash
python3 llm-model-training/scripts/sync_model_releases.py --en_us --en_us_unfiltered
python3 llm-model-training/scripts/sync_model_releases.py --zh_cn
python3 llm-model-training/scripts/sync_model_releases.py --es_es
python3 llm-model-training/scripts/sync_model_releases.py --all
```

`--check` previews without writing. `--models` limits families. Use `--release-version` only to override the defaults for every selected language. The sync verifies each local receipt and file against the uploaded size and SHA-256 before atomically changing the catalog. New entries inherit their model family's license and runtime requirements. New or replaced weights show RAM as unmeasured until actually benchmarked. Other catalog entries remain intact. No script uploads or deletes GitHub assets.

Rebuild the mod after syncing. New tiers are visible before publication, but unavailable language rows stay disabled until verified release entries exist. The bundled catalog retains older model metadata for installed-model compatibility. `sync_model_registry.py --check` validates that the mod's generated tier resource matches the training registry.

When publishing a new version, sync against the previous bundled catalog before changing its model entries. For example, after uploading both English variants to a future v1.2 release, run `python3 llm-model-training/scripts/sync_model_releases.py --en_us --en_us_unfiltered --release-version 1.2`. Also update the English default in `RELEASE_VERSIONS` for subsequent syncs. The script records the prior filename, byte count and SHA-256 under `superseded` in the bundled `downloads.json`. Keep that history so installations can skip versions. An instance's editable `models.json` cannot add deletion permissions.

## Installing models and sharing modpacks

Put runtime GGUF files in `smart_npc_models/` at the root of the Minecraft instance or dedicated server, alongside `mods/` and `config/`. Exclude `smart_npc_models/` from modpack exports. You can share `config/smart_npc/ai.json` and `config/smart_npc/models.json` without the model weights. When the selected model is missing, NPCs use legacy dialogue and keep the saved selection. Install the model through AI settings, or add the file manually and reload the world or server. The mod never downloads a model just because a pack selected it.

On upgrade, start the world or server once before exporting. Smart NPC moves regular GGUF files from the former `config/smart_npc/models/` folder. Conflicting copies and outdated built-in models go into `smart_npc_models/previous/` when space is available. The old models directory is removed once empty. Check for leftovers before sharing.

Select the model's language in AI settings to install an update. Smart NPC verifies the new GGUF before replacing a recognized older download. Canceling or failing verification keeps the old file. After a successful installation and again at startup, Smart NPC removes matching obsolete copies of that specific model from the old config directory and `previous/`. It keeps other languages, model tiers, styles and unrecognized files. The settings in `config/smart_npc/` stay in place.

Example Korean outputs are `llm-model/ko_kr_smartnpc-qwen2.5-0.5b-instruct-Q4_K_M.gguf` and `llm-model/ko_kr_smartnpc-qwen3.5-0.8b-Q4_K_M.gguf`. For a local trial, generate a catalog entry with `make_release_manifest.py --language ko_kr`, append it to the instance's `config/smart_npc/models.json` and place the GGUF in `smart_npc_models/`. Supply your intended GitHub release asset URL when generating the entry. An installed file with matching size and hash can run locally before publication.

## Japanese dialogue

Japanese adapts the standard English synthetic chats. It preserves action labels, inventories, world facts and train/validation memberships. The eight held-out scenarios are manually translated and frozen. The machine translation pass uses [M2M100 418M](https://huggingface.co/facebook/m2m100_418M/tree/55c2e61bbf05dfb8d7abccdc3fae6fc8512fd636), with Minecraft terminology, casual rewrites and original examples for explicit requests and events. The Japanese version uses short, context-dependent replies, with occasional slang. Style references included [LINE's high-school language survey](https://prtimes.jp/main/html/rd/p/000003764.000001594.html) and [a Japanese Minecraft server's chat guide](https://w.atwiki.jp/clubutakata/pages/163.html). These references were consulted for style only.

The Minecraft UI follows the client's selected language. The server's legacy event dialogue follows `npcChatLocale` in `config/smart_npc/common.toml`. The AI response language comes from the selected model. The v1.1 catalog offers both Qwen families for Korean and Japanese. [Korean release](https://github.com/PlaIsMe/SmartNpc/releases/tag/llm-ko-kr-v1.1) ? [Japanese release](https://github.com/PlaIsMe/SmartNpc/releases/tag/llm-ja-jp-v1.1)

## Korean dialogue sources

The Korean dataset uses original Minecraft scenarios with short greetings, casual replies, occasional initial-consonant shorthand and some polite replies for players who address the NPC politely. The Korean National Institute of Korean Language documents forms such as `??`, `??` and `??`. Good Job Korean's usage guide covers acknowledgements, laughter and gaming sign-offs. These references informed style. All player lines and NPC replies were written for this dataset. [National Institute of Korean Language](https://www.korean.go.kr/front/onlineQna/onlineQnaView.do?mn_id=216&pageIndex=1&qna_seq=328964) ? [Korean text and game-chat abbreviations](https://www.goodjobkorean.com/blog/korean-text-slang-mastering-acronyms-in-texting)

The Chinese and Vietnamese updates cover the same new situations as English, with localized player messages, replies and five-pair histories. Korean is an initial dataset of 65 scenarios, including eight held-out checks, so live playtests should cover phrasing beyond those examples.

## Authoring conversations

```toml
[[chat]]
scenario = "item_gift"
split = "train"
action = "GIVE_ITEM"
item = "apple"
count = "random"
inventory = { "minecraft:apple" = 3, "minecraft:golden_apple" = 2 }
player = "Have you got an apple I can have?"
npc = ["Sure bro, take some.", "Fine, don't waste them.", "Alright, delivery time lol"]
```

`npc` accepts a string or a list. Each answer is one example with shared context, action and emotion. Every editable train/validation block now contains at least ten replies; frozen test mirrors are unchanged. Keep replies short (usually 3–12 words, at most 100 characters), distinct, and separated by commas. Names, health, inventory, weather and history must agree with the answer. `recent_turns` contains at most five complete alternating `heard:`/`said:` pairs. Most replies are friendly or dry/funny; profanity is occasional, mostly in insult banter.

Vary the conversational response as well as its wording: a plain answer, a joke, a question, a boundary or a dry remark can fit the same decision. Keep every alternative consistent with the block's action and `interaction_result`: an accepted truce cannot threaten another hit, and a refused truce cannot promise to stop. Do not copy the same reply list into multiple blocks or create apparent variety only by reordering it or adding punctuation. Occasional text emotes such as `:))))`, `:O`, `><` and `T_T` fit the casual server-chat style; use them for the situation rather than on every line. Current authored sources have no identical lists after ignoring order and trailing emotes, with emotes in about 11% of replies.

Whole-server dialogue uses `audience = "group"` for player messages such as "anyone…", "who wants to…", "any takers?", "有人要…" and "谁想…". These examples are speech-only (`NONE`): public chat can express interest or refusal, but does not itself transfer items, start work, join a team or target a distant player. NPC starts use the event types `server_invitation`, `server_offer`, `server_request`, `server_observation`, `server_banter` and rare `server_insult`; responses use `server_chat_reply` with the other NPC's actual message in the event facts. Cover friendly and reluctant replies, and calm or hostile verbal responses to a roast. Do not invent seeing the remote speaker or receiving offered items.

Bare gift words such as `apple` search carried item registry paths; namespaced IDs match exactly. Random gift quantities compile to count zero, then the server chooses 1..min(stock,maxGiftCount). Numeric counts remain exact. Refusals use a separate `NONE` block without item/count. Nearby players can request stored-item gifts without leader/operator status; equipped gear is excluded. New configurations enable gifts; existing explicit `giftsEnabled: false` is preserved until an administrator enables it. Item policy, range, safe state and capacity checks still apply.

Current world context includes `weather` (`clear`, `rain`, `snow`), `exposed`, `thunder`, `visible_entities`, speaker `creative`, and NPC `cautious`. `interaction_result` records a real server decision such as `attack_accepted`, `attack_refused`, `insult_retaliation`, `insult_no_attack`, `peace_accepted`, `peace_refused`, or a confirmed observation. The model reacts with `NONE`; it does not choose arbitrary targets or grant itself combat permissions. Direct insults may cause controller retaliation, excluding cautious NPCs, allies and creative/spectator players and respecting disabled PvP. Fight invitations are optional; truces can be accepted/refused with or without a reply. Accepted NPC truces clear both combat targets for 60 seconds unless a new hit breaks the agreement.

New examples cover mob damage/deaths, sudden nearby arrivals, creative-mode requests, weather/time/shelter, spare bows and other gifts, visible/missing mobs, fight invitations, NPC/player/observer truces, chest loot/empty chests/owned-chest damage, bow aiming, witnessed fights and greeting exchanges. The original three locale files contain extensive event coverage. Korean starts with a smaller set of events and conversations. Events use the production `AiEventPrompts.java` prompt through `scripts/event_prompt.py`, with source hashes recorded in preparation receipts. Re-import after changing prompts, then retrain; changing the data does not update an already-exported model.

Scenario IDs organize related situations and keep their paraphrases in one split. Frozen test mirrors cannot be edited into training. No finite file covers every conversation, and training cannot add gameplay absent from the controller. See [schema/context_schema.md](schema/context_schema.md) and [licenses-and-provenance.md](licenses-and-provenance.md).
