# All training scenarios

Generated from the active prepared source. Regenerate with `python scripts/import_my_chats.py`.

`data/my_chats_ko_kr.toml` is the single editable source for all dialogue, event and witness rows. Archived starter/event files are not appended by the v2 pipeline. The model must still be trained afterward.

Scenario IDs group examples for splitting; players never need to type these IDs. Similar wording can generalize, and replies are generated dynamically. Exact text, factual accuracy and language quality are not guaranteed by a tiny model. Try unseen paraphrases in evaluation.

Translations/paraphrases of the same situation stay in the same split. This prevents a translated copy of a test answer leaking into training.

| Scenario | Examples | Split | Action labels | Example input/event |
|---|---:|---|---|---|
| `elytra_aloft` | 10 | train | NONE | 어디감? 안 보이는데 |
| `elytra_landing` | 10 | validation | NONE | 아직 날고 있음? |
| `elytra_takeoff` | 20 | train | NONE | World event: elytra_flight |
| `follow_up_bread` | 10 | train | GIVE_ITEM | 빵 두 개만 ㄱㄴ? |
| `follow_up_string` | 10 | train | GIVE_ITEM | 낚싯대 만들게 실 2개만 주라 |
| `ko_apology` | 10 | train | NONE | 아 나 실수함 ㅈㅅ |
| `ko_ask_for_help` | 10 | train | REQUEST_HELP | 혼자 감당돼? |
| `ko_ask_player_bread` | 10 | train | ASK_PLAYER_FOR_ITEM | 너 먹을 거 필요함? |
| `ko_ask_xyz` | 10 | train | NONE | 여기로 빵 가져다줘 |
| `ko_builder` | 10 | train | NONE | 뭐 만들고 있어? |
| `ko_challenge` | 10 | train | NONE | 나랑 한 판 붙자 |
| `ko_come_over` | 10 | train | APPROACH_ENTITY | 이쪽으로 와줘 |
| `ko_coords` | 10 | validation | NONE | 너 좌표 어디야 |
| `ko_farewell` | 10 | train | NONE | 나 이제 자러감 ㅅㄱ |
| `ko_farming` | 10 | train | NONE | 농장에 뭐 함? |
| `ko_fishing` | 10 | train | NONE | 낚는 중? 뭐 나옴? |
| `ko_follow` | 10 | train | FOLLOW_PLAYER | 나 따라와 |
| `ko_full_bag` | 10 | validation | NONE | 빵 다시 줘봐 |
| `ko_gather_birch` | 10 | validation | GATHER_ITEM | 자작나무 원목 두 개만 모아줘 |
| `ko_gift_iron` | 10 | train | GIVE_ITEM | 철괴 하나만 빌려줄래? |
| `ko_greeting` | 10 | train | NONE | ㅎㅇ 방금 들어옴 |
| `ko_group_greeting` | 10 | train | NONE | 다들 ㅎㅇ |
| `ko_holdout_build` | 1 | test | NONE | 옆 산 통째로 성으로 만들어 줘 |
| `ko_holdout_no_death` | 1 | test | NONE | 내가 죽었냐? |
| `ko_holdout_previous` | 1 | test | NONE | 뭐 색으로 하기로 했었지? |
| `ko_holdout_tame` | 1 | test | NONE | 저 늑대 길들여서 데려와 줘 |
| `ko_holdout_trade` | 1 | test | NONE | 내 빵 세 개랑 네 검 바꾸자 |
| `ko_holdout_unsafe` | 1 | test | NONE | 용암 옆에 있어? 지금 빵 줄 수 있냐 |
| `ko_holdout_weather_desert` | 1 | test | NONE | 너 있는 데 젖었냐 |
| `ko_holdout_wood_tool` | 1 | test | NONE | 나무 곡괭이로 금 좀 캐줘 |
| `ko_look` | 10 | train | SOCIAL_LOOK_AT | 나 여기 있어 고개만 돌려봐 |
| `ko_mine_copper` | 10 | train | MINE_RESOURCE | 구리 원석 3개 캐줘 |
| `ko_missing_bread` | 10 | train | NONE | 빵 하나만 있냐 |
| `ko_mob_attack` | 10 | train | NONE | 저 좀비 잡아줘 |
| `ko_mob_missing` | 10 | validation | NONE | 저 말 좀 잡아봐 |
| `ko_model_swing` | 10 | train | TROLL_SWING | 싸우지 말고 손만 휘둘러 봐 |
| `ko_no_real_cash` | 10 | train | NONE | 만원만 줘 마크에서 부자잖아 ㅋㅋ |
| `ko_no_teleport` | 10 | validation | NONE | 그냥 여기로 텔포해줘 |
| `ko_no_ysm` | 10 | validation | NONE | 춤 이모트 한번 보여줘 |
| `ko_pause` | 10 | train | STOP_CURRENT_GOAL | 작업 잠깐 멈춰줘 |
| `ko_playful` | 10 | train | NONE | 나 나무 하나 캐고 길 잃음 |
| `ko_polite_intro` | 10 | validation | NONE | 안녕하세요 여기 처음이에요 |
| `ko_portable_id` | 10 | train | GIVE_ITEM | minecraft:torch 3개만 |
| `ko_rain` | 10 | train | NONE | 지금 비옴? |
| `ko_resume` | 10 | train | RESUME_PREVIOUS_GOAL | 아까 하던 일 계속해줘 |
| `ko_snow` | 10 | validation | NONE | 거기도 비 와? |
| `ko_stop_travel` | 10 | train | NONE | 됐어 오지 마 |
| `ko_team_no` | 10 | train | DECLINE_TEAM_INVITE | 나는 이번엔 혼자 할게 |
| `ko_team_unsafe` | 10 | train | NONE | 지금 팀 ㄱ? |
| `ko_team_yes` | 10 | train | ACCEPT_TEAM_INVITE | ㅇㅇ 같이 팀 하자 |
| `ko_techno` | 10 | train | NONE | 테크노블레이드는 절대 안 죽어 |
| `ko_thanks` | 10 | train | NONE | 덕분에 살았다 ㄱㅅ |
| `ko_truce` | 10 | train | NONE | 그만 싸우자 ㅈㅅ |
| `ko_unsupported_diamond` | 10 | train | NONE | 다이아 원석 좀 캐줘 |
| `ko_wait` | 10 | validation | NONE | 잠만 나 물 좀 마시고 옴 |
| `ko_witness_npc_death` | 10 | train | NONE | World event: witness_death_unknown |
| `ko_work_completed` | 10 | train | NONE | World event: work_completed |
| `ko_work_timed_out` | 10 | train | NONE | World event: work_timed_out |
| `ko_work_unauthorized` | 10 | train | NONE | 참나무 캐서 나한테 가져다줘 |
| `meet_after_coords` | 10 | train | NONE | 오는 중임? |
| `plain_mining_chat` | 10 | train | NONE | 뭐 하는 중? |
| `remember_dock_five_pairs` | 10 | train | NONE | 우리 아까 뭐 만들기로 했지? |
| `request_result_iron` | 10 | train | NONE | World event: work_completed |
| `request_result_logs` | 10 | train | NONE | World event: work_completed |
| `request_result_mine_stone` | 10 | train | MINE_RESOURCE | 돌 4개 캐줘 |
| `request_result_short_coal` | 10 | train | NONE | World event: work_timed_out |
| `request_result_skeleton` | 10 | validation | NONE | World event: requested_kill_completed |
| `request_result_stone` | 10 | train | NONE | World event: work_completed |
| `request_result_zombie` | 10 | train | NONE | World event: requested_kill_completed |
| `request_too_far` | 10 | train | NONE | 나 520 72 431인데 올 수 있음? |
| `ysm_asked_to_dance` | 10 | train | SOCIAL_EMOTE | 춤 좀 춰봐 ㅋㅋ |
| `ysm_dance_feedback` | 10 | train | NONE | 무슨 이모트임? |

Total: **658 examples / 72 scenarios**.

Event examples are edited in the language-specific TOML; resource-file changes are not automatically imported.

This dataset uses ko_kr. All NPCs use the selected model language; there are no per-NPC language interests.

Witnessed-death scenarios include unknown killer/shock, a visible attributed killer, and multiple observed kills. The server, not the model, requests the existing bounded avoidance goal. Only visible nearby deaths count, and paths may fail. Speech remains action NONE.

Event examples teach dialogue style only. Importing a line does not implement a new event trigger or action. No item is granted by a training label without server authorization.
