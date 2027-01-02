export const supplies = [
  {
    "name": "Elytra flight kit",
    "min_difficulty": "HARD",
    "interest": "EXPLORING",
    "chance": 0.1,
    "entries": [
      {
        "id": "elytra"
      },
      {
        "id": "firework_rocket",
        "min_count": 32,
        "max_count": 128
      }
    ]
  },
  {
    "name": "Mace combat kit",
    "min_difficulty": "HARD",
    "interest": "EXPLORING",
    "chance": 0.05,
    "entries": [
      {
        "id": "mace",
        "wind_burst_chance": 0.02
      },
      {
        "id": "wind_charge",
        "min_count": 32,
        "max_count": 48
      }
    ]
  },
  {
    "id": "totem_of_undying",
    "min_difficulty": "HARD",
    "interest": "EXPLORING",
    "chance": 0.15,
    "min_count": 1,
    "max_count": 3
  },
  {
    "id": "string",
    "interest": "FISHING",
    "min_count": 3,
    "max_count": 7
  },
  {
    "id": "water_bucket",
    "interest": "FARMING"
  },
  {
    "name": "Farm crops",
    "interest": "FARMING",
    "chance": 0.72,
    "fallback": {
      "id": "wheat_seeds",
      "chance": 0.65,
      "min_count": 2,
      "max_count": 5
    },
    "min_picks": 1,
    "max_picks": 1,
    "entries": [
      {
        "id": "carrot",
        "min_count": 2,
        "max_count": 5
      },
      {
        "id": "potato",
        "min_count": 2,
        "max_count": 5
      }
    ]
  },
  {
    "id": "golden_apple",
    "min_difficulty": "MEDIUM",
    "max_difficulty": "MEDIUM",
    "min_count": 1,
    "max_count": 2
  },
  {
    "id": "golden_apple",
    "min_difficulty": "HARD",
    "min_count": 2,
    "max_count": 3
  },
  {
    "id": "enchanted_golden_apple",
    "min_difficulty": "HARD",
    "min_count": 0,
    "max_count": 3
  },
  {
    "name": "Medium food",
    "min_difficulty": "MEDIUM",
    "max_difficulty": "MEDIUM",
    "min_picks": 1,
    "max_picks": 1,
    "entries": [
      {
        "id": "cooked_beef",
        "min_count": 3,
        "max_count": 5
      },
      {
        "id": "bread",
        "min_count": 3,
        "max_count": 5
      },
      {
        "id": "cooked_porkchop",
        "min_count": 3,
        "max_count": 5
      },
      {
        "id": "cooked_chicken",
        "min_count": 3,
        "max_count": 5
      },
      {
        "id": "cooked_mutton",
        "min_count": 3,
        "max_count": 5
      },
      {
        "id": "cooked_cod",
        "min_count": 3,
        "max_count": 5
      },
      {
        "id": "cooked_salmon",
        "min_count": 3,
        "max_count": 5
      },
      {
        "id": "baked_potato",
        "min_count": 3,
        "max_count": 5
      },
      {
        "id": "carrot",
        "min_count": 3,
        "max_count": 5
      },
      {
        "id": "apple",
        "min_count": 3,
        "max_count": 5
      }
    ]
  },
  {
    "name": "Hard food",
    "min_difficulty": "HARD",
    "min_picks": 2,
    "max_picks": 2,
    "entries": [
      {
        "id": "cooked_beef",
        "min_count": 4,
        "max_count": 11
      },
      {
        "id": "bread",
        "min_count": 4,
        "max_count": 11
      },
      {
        "id": "cooked_porkchop",
        "min_count": 4,
        "max_count": 11
      },
      {
        "id": "cooked_chicken",
        "min_count": 4,
        "max_count": 11
      },
      {
        "id": "cooked_mutton",
        "min_count": 4,
        "max_count": 11
      },
      {
        "id": "cooked_cod",
        "min_count": 4,
        "max_count": 11
      },
      {
        "id": "cooked_salmon",
        "min_count": 4,
        "max_count": 11
      },
      {
        "id": "baked_potato",
        "min_count": 4,
        "max_count": 11
      },
      {
        "id": "carrot",
        "min_count": 4,
        "max_count": 11
      },
      {
        "id": "apple",
        "min_count": 4,
        "max_count": 11
      }
    ]
  },
  {
    "id": "bow",
    "min_difficulty": "MEDIUM"
  },
  {
    "id": "arrow",
    "min_difficulty": "MEDIUM",
    "max_difficulty": "MEDIUM",
    "min_count": 4,
    "max_count": 7
  },
  {
    "id": "arrow",
    "min_difficulty": "HARD",
    "min_count": 6,
    "max_count": 11
  },
  {
    "id": "ender_pearl",
    "min_difficulty": "MEDIUM",
    "max_difficulty": "MEDIUM",
    "min_count": 0,
    "max_count": 12
  },
  {
    "id": "ender_pearl",
    "min_difficulty": "HARD",
    "min_count": 16,
    "max_count": 32
  },
  {
    "id": "water_bucket",
    "min_difficulty": "MEDIUM",
    "unique": true
  },
  {
    "id": "flint_and_steel",
    "chance": 0.3,
    "min_difficulty": "MEDIUM",
    "max_difficulty": "MEDIUM"
  },
  {
    "id": "flint_and_steel",
    "chance": 0.5,
    "min_difficulty": "HARD"
  },
  {
    "id": "spyglass",
    "chance": 0.08,
    "min_difficulty": "HARD"
  },
  {
    "name": "Music",
    "chance": 0.04,
    "min_difficulty": "HARD",
    "entries": [
      {
        "id": "jukebox"
      },
      {
        "name": "Music discs",
        "min_picks": 1,
        "max_picks": 1,
        "entries": [
          {
            "id": "music_disc_13"
          },
          {
            "id": "music_disc_cat"
          },
          {
            "id": "music_disc_blocks"
          },
          {
            "id": "music_disc_chirp"
          },
          {
            "id": "music_disc_far"
          },
          {
            "id": "music_disc_mall"
          },
          {
            "id": "music_disc_mellohi"
          },
          {
            "id": "music_disc_stal"
          },
          {
            "id": "music_disc_strad"
          },
          {
            "id": "music_disc_ward"
          },
          {
            "id": "music_disc_11"
          },
          {
            "id": "music_disc_wait"
          },
          {
            "id": "music_disc_otherside"
          },
          {
            "id": "music_disc_relic"
          },
          {
            "id": "music_disc_5"
          },
          {
            "id": "music_disc_pigstep"
          }
        ]
      }
    ]
  },
  {
    "name": "Easy blocks",
    "min_difficulty": "EASY",
    "max_difficulty": "EASY",
    "min_picks": 1,
    "max_picks": 1,
    "entries": [
      {
        "id": "cobblestone",
        "min_count": 0,
        "max_count": 5
      },
      {
        "id": "mossy_cobblestone",
        "min_count": 0,
        "max_count": 5
      },
      {
        "id": "dirt",
        "min_count": 0,
        "max_count": 5
      },
      {
        "id": "oak_log",
        "min_count": 0,
        "max_count": 5
      },
      {
        "id": "birch_log",
        "min_count": 0,
        "max_count": 5
      },
      {
        "id": "spruce_log",
        "min_count": 0,
        "max_count": 5
      },
      {
        "id": "oak_planks",
        "min_count": 0,
        "max_count": 5
      },
      {
        "id": "dark_oak_planks",
        "min_count": 0,
        "max_count": 5
      },
      {
        "id": "stone",
        "min_count": 0,
        "max_count": 5
      },
      {
        "id": "cobbled_deepslate",
        "min_count": 0,
        "max_count": 5
      },
      {
        "id": "deepslate",
        "min_count": 0,
        "max_count": 5
      },
      {
        "id": "gravel",
        "min_count": 0,
        "max_count": 5
      },
      {
        "id": "sand",
        "min_count": 0,
        "max_count": 5
      }
    ]
  },
  {
    "name": "Medium blocks",
    "min_difficulty": "MEDIUM",
    "max_difficulty": "MEDIUM",
    "min_picks": 1,
    "max_picks": 1,
    "entries": [
      {
        "id": "cobblestone",
        "min_count": 4,
        "max_count": 7
      },
      {
        "id": "mossy_cobblestone",
        "min_count": 4,
        "max_count": 7
      },
      {
        "id": "dirt",
        "min_count": 4,
        "max_count": 7
      },
      {
        "id": "oak_log",
        "min_count": 4,
        "max_count": 7
      },
      {
        "id": "birch_log",
        "min_count": 4,
        "max_count": 7
      },
      {
        "id": "spruce_log",
        "min_count": 4,
        "max_count": 7
      },
      {
        "id": "oak_planks",
        "min_count": 4,
        "max_count": 7
      },
      {
        "id": "dark_oak_planks",
        "min_count": 4,
        "max_count": 7
      },
      {
        "id": "stone",
        "min_count": 4,
        "max_count": 7
      },
      {
        "id": "cobbled_deepslate",
        "min_count": 4,
        "max_count": 7
      },
      {
        "id": "deepslate",
        "min_count": 4,
        "max_count": 7
      },
      {
        "id": "gravel",
        "min_count": 4,
        "max_count": 7
      },
      {
        "id": "sand",
        "min_count": 4,
        "max_count": 7
      }
    ]
  },
  {
    "name": "Hard blocks",
    "min_difficulty": "HARD",
    "min_picks": 1,
    "max_picks": 1,
    "entries": [
      {
        "id": "cobblestone",
        "min_count": 8,
        "max_count": 11
      },
      {
        "id": "mossy_cobblestone",
        "min_count": 8,
        "max_count": 11
      },
      {
        "id": "dirt",
        "min_count": 8,
        "max_count": 11
      },
      {
        "id": "oak_log",
        "min_count": 8,
        "max_count": 11
      },
      {
        "id": "birch_log",
        "min_count": 8,
        "max_count": 11
      },
      {
        "id": "spruce_log",
        "min_count": 8,
        "max_count": 11
      },
      {
        "id": "oak_planks",
        "min_count": 8,
        "max_count": 11
      },
      {
        "id": "dark_oak_planks",
        "min_count": 8,
        "max_count": 11
      },
      {
        "id": "stone",
        "min_count": 8,
        "max_count": 11
      },
      {
        "id": "cobbled_deepslate",
        "min_count": 8,
        "max_count": 11
      },
      {
        "id": "deepslate",
        "min_count": 8,
        "max_count": 11
      },
      {
        "id": "gravel",
        "min_count": 8,
        "max_count": 11
      },
      {
        "id": "sand",
        "min_count": 8,
        "max_count": 11
      }
    ]
  },
  {
    "name": "Medium materials",
    "min_difficulty": "MEDIUM",
    "max_difficulty": "MEDIUM",
    "min_picks": 0,
    "max_picks": 2,
    "entries": [
      {
        "id": "coal",
        "chance": 0.5,
        "min_count": 0,
        "max_count": 1
      },
      {
        "id": "iron_ingot",
        "chance": 0.7,
        "min_count": 0,
        "max_count": 1
      },
      {
        "id": "gold_ingot",
        "chance": 0.7,
        "min_count": 0,
        "max_count": 2
      },
      {
        "id": "redstone",
        "chance": 0.5,
        "min_count": 0,
        "max_count": 3
      }
    ]
  },
  {
    "name": "Hard materials",
    "min_difficulty": "HARD",
    "min_picks": 0,
    "max_picks": 2,
    "entries": [
      {
        "id": "coal",
        "chance": 0.5,
        "min_count": 0,
        "max_count": 4
      },
      {
        "id": "iron_ingot",
        "chance": 0.5,
        "min_count": 0,
        "max_count": 2
      },
      {
        "id": "gold_ingot",
        "chance": 0.5,
        "min_count": 0,
        "max_count": 3
      },
      {
        "id": "redstone",
        "chance": 0.5,
        "min_count": 0,
        "max_count": 5
      },
      {
        "id": "lapis_lazuli",
        "chance": 0.5,
        "min_count": 0,
        "max_count": 3
      },
      {
        "id": "diamond",
        "chance": 0.5,
        "min_count": 0,
        "max_count": 0
      },
      {
        "id": "emerald",
        "chance": 0.5,
        "min_count": 0,
        "max_count": 0
      }
    ]
  }
];
