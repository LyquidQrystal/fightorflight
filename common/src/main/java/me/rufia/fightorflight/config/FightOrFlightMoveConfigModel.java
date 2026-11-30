package me.rufia.fightorflight.config;

import me.shedaniel.autoconfig.ConfigData;
import me.shedaniel.autoconfig.annotation.Config;
import me.shedaniel.autoconfig.annotation.ConfigEntry;
import me.shedaniel.cloth.clothconfig.shadowed.blue.endless.jankson.Comment;

@Config(name = "fightorflight_moves")
public class FightOrFlightMoveConfigModel implements ConfigData {
    @ConfigEntry.Category("Move Multipliers")
    @Comment("The multiplier of the move power in calculating damage(The final damage can't be higher than the value in the config)")
    public float move_power_multiplier = 1.0f;
    @ConfigEntry.Category("Move Multipliers")
    @Comment("The multiplier for the moves that don't make contacts or shoot projectiles when calculating damage(The final damage can't be higher than the value in the config.These moves are hard to avoid in an open area so the damage should be slightly lower than the others)")
    public float indirect_attack_move_power_multiplier = 0.8f;
    @ConfigEntry.Category("Move Multipliers")
    @Comment("If a pokemon doesn't have the correct moves to use,the base power will be used to calculate the damage.")
    public int base_power = 60;
    @ConfigEntry.Category("Move Multipliers")
    @Comment("The minimum radius of the AoE moves")
    public float min_AoE_radius = 1.5f;
    @ConfigEntry.Category("Move Multipliers")
    @Comment("The maximum radius of the AoE moves")
    public float max_AoE_radius = 3.0f;
    @ConfigEntry.Category("Move Multipliers")
    @Comment("The AoE damage will be lower to the target away from the center,this value sets the lowest damage multiplier of the AOE damage")
    public float min_AoE_damage_multiplier = 0.6f;
    @ConfigEntry.Category("Move Multipliers")
    @Comment("The radius of the status moves(unused)")
    public float status_move_radius = 8.0f;
    @Comment("Taunting moves are needed to taunt the aggressive wild pokemon")
    public boolean taunt_moves_needed = true;
    @Comment("Wild pokemon can taunt your pokemon")
    public boolean wild_pokemon_taunt = false;
    @Comment("Special moves that makes contact,these moves will let the Pokemon melee while using the Special Attack stat to calculate the damage.")
    public String[] special_contact_moves = {
            "electrodrift",
            "infestation",
            "drainingkiss",
            "grassknot",
            "wringout",
            "trumpcard",
            "petaldance"
    };
    @Comment("Physical moves that uses arrow,these moves will let the Pokemon shoot arrow while using the Attack stat to calculate the damage.")
    public String[] physical_single_arrow_moves = {
            "iceshard",
            "iciclecrash",
            "gunkshot",
            "thousandarrows"
    };
    @Comment("Moves that shoot multiple arrows.")
    public String[] multiple_arrow_moves = {
            "iciclespear",
            "scaleshot",
            "spikecannon",
            "pinmissile",
            "tachyoncutter",
            "watershuriken"
    };
    @Comment("Moves that shoot exactly 2 arrows.")
    public String[] double_arrow_moves = {
            "dragondarts",
            "tachyoncutter"
    };
    @Comment("Moves that shoots multiple bullet")
    public String[] multiple_bullet_moves = {
            "bulletseed"
    };
    @Comment("Moves that shoots single bullet.Physical moves still shoots the bullet and uses the Attack stat to calculate the damage.")
    public String[] single_bullet_moves = {
            "electroball",
            "focusblast",
            "weatherball",
            "pyroball",
            "acidspray",
            "sludgebomb",
            "mudbomb",
            "pollenpuff",
            "shadowball",
            "searingshot",
            "octazooka",
            "energyball",
            "zapcannon",
            "mistball",
            "syrupbomb",
            "armorcannon",
            "seedbomb",
            "magnetbomb",
            "powergem",
            "rockwrecker",

            "sludge",
            "technoblast",
            "fusionflare"
    };
    @Comment("Moves that shoots multiple tracing bullet")
    public String[] multiple_tracing_bullet_moves = {
            "dracometeor",
            "ancientpower",
            "infernalparade"
    };
    @Comment("Moves that shoots single tracing bullet")
    public String[] single_tracing_bullet_moves = {
            "aurasphere"
    };
    @Comment("Moves that shoots single beam or pulse")
    public String[] single_beam_moves = {
            "signalbeam",
            "chargebeam",
            "icebeam",
            "eternabeam",
            "solarbeam",
            "moongeistbeam",
            "aurorabeam",
            "steelbeam",
            "meteorbeam",

            "waterpulse",
            "darkpulse",
            "dragonpulse",
            "terrainpulse",
            "healpulse",

            "freezingglare",

            "watergun",
            "hydropump",
            "prismaticlaser",
            "lusterpurge",
            "electroshot",
            "photongeyser",
            "flashcannon",
            "fleurcannon",

            "flamethrower",
            "mysticalfire",
            "oblivionwing",
            "snipeshot"
    };
    @Comment("Moves that doesn't require the Pokemon to recharge/charge 1 turn, but you want to extend its recharging time for balancing. Moves that needs to recharge 1 turn have built-in longer recharging time and can't be disabled currently.")
    public String[] extra_recharging_moves = {
            "hydropump",
            "fleurcannon",
            "zapcannon"
    };
    @Comment("Moves that hurt a target without any projectiles or blast.(The AOE moves will be implemented in another way)")
    public String[] magic_attack_moves = {
            "absorb",
            "gigadrain",
            "megadrain",
            "confusion",
            "psychic",
            "freezedry",
            "nightdaze",
            "iceburn",
            "luminacrash",
            "extrasensory",
            "hex",
            "seedflare",
            "psyshock",
            "psystrike",
            "psychoboost"
    };
    @Comment("Moves that hurts the entity(including the allies) around the pokemon")
    public String[] self_centered_aoe_moves = {
            "earthquake",
            "surf",
            "lavaplume",
            "discharge",
            "sludgewave",
            "magnitude",
            "bulldoze",
            "petalblizzard",
            "corrosivegas"
    };
    @Comment("Moves that drains HP(50% of the damage dealt)")
    public String[] hp_draining_moves_50 = {
            "absorb",
            "bitterblade",
            "bouncybubble",
            "drainpunch",
            "gigadrain",
            "hornleech",
            "leechlife",
            "megadrain",
            "matchagotcha",
            "paraboliccharge"
    };
    @Comment("Moves that drains HP(75% of the damage dealt)")
    public String[] hp_draining_moves_75 = {
            "drainingkiss",
            "oblivionwing"
    };
    @Comment("Moves that ignores abilities")
    public String[] mold_breaker_like_moves = {
            "sunsteelstrike",
            "moongeistbeam",
            "photongeyser"
    };
    @Comment("Moves that start an explode")
    public String[] explosive_moves = {
            "selfdestruct",
            "explosion",
            "mindblown",
            "mistyexplosion"
    };
    @Comment("Moves that use sound to attack")
    public String[] sound_based_moves = {
            "snore",
            "uproar",
            "hypervoice",
            "bugbuzz",
            "chatter",
            "round",
            "echoedvoice",
            "relicsong",
            "snarl",
            "disarmingvoice",
            "boomburst",
            "sparklingaria",
            "clangingscales",
            "clangoroussoulblaze",
            "overdrive",
            "eeriespell",
            "torchsong",
            "alluringvoice",
            "psychicnoise",
            "roaroftime"
    };
    @Comment("Moves that can switch your pokemon")
    public String[] switch_moves = {
            "teleport",
            "batonpass",
            "uturn",
            "partingshot",
            "voltswitch",
            "flipturn"
    };
    @Comment("Abilities that forces your Pokemon to switch when it is below 50% HP")
    public String[] emergency_exit_like_abilities = {
            "emergencyexit",
            "wimpout"
    };
    @Comment("Moves that will make the use faint.")
    public String[] recoil_moves_allHP = {
            "selfdestruct",
            "explosion",
            "mindblown",
            "mistyexplosion"
    };
    @Comment("Moves that will make the user receives recoil damage equal to 1/4 of the damage done to the target.")
    public String[] recoil_moves_25damage = {
            "headcharge",
            "submission",
            "takedown",
            "wildcharge"
    };
    @Comment("Moves that will make the user receives recoil damage equal to 1/3 of the damage done to the target.")
    public String[] recoil_moves_33damage = {
            "flareblitz",
            "doubleedge",
            "voidtackle",
            "bravebird",
            "woodhammer",
            "wavecrash"
    };
    @Comment("Moves that will make the user receives recoil damage equal to 1/2 of the damage done to the target.")
    public String[] recoil_moves_50damage = {
            "headsmash",
            "lightofruin"
    };
    @ConfigEntry.Category("Move Multipliers")
    @Comment("Multiplier for the recoil damage. If you set this value to 0.5, using Flare Blitz will only receive recoil damage equal to 1/6 of the damage done to the target. Set this to 0 if you don't want the recoil damage but you want the boost from the Reckless ability.")
    public float recoil_damage_multiplier = 1f;
    @ConfigEntry.Category("Status moves(WIP)")
    @Comment("Enable the Pokemon to use the spikes.")
    public boolean enable_spikes = true;
    @ConfigEntry.Category("Status moves(WIP)")
    @Comment("The base damage of Spikes and Stealth Rock")
    public float spike_basic_damage = 3f;
    @ConfigEntry.Category("Status moves(WIP)")
    @Comment("Moves that taunt other pokemon")
    public String[] taunting_moves = {
            "taunt",
            "followme",
            "ragepowder",
            "torment"
    };
    @Comment("Moves that burns the pokemon(unused)")
    public String[] burn_status_move = {
            "willowisp"
    };
    @ConfigEntry.Category("Status moves(WIP)")
    @Comment("Status moves that are used on the user.")
    public String[] self_targeting_status_move = {
            "bulkup",
            "meditate",
            "coil",
            "calmmind",
            "takeheart",

            "charge",
            "defensecurl",
            "harden",
            "withdraw",

            "slackoff",
            "synthesis",
            "milkdrink",
            "healorder",
            "recover",
            "morningsun",
            "moonlight",
            "softboiled",
            "roost",

            "geomancy",

            "tidyup",
            "dragondance",

            "cosmicpower",
            "defendorder",

            "barrier",
            "irondefense",
            "shelter",
            "acidarmor",
            "amnesia",

            "rockpolish",
            "agility",
            "autotomize",

            "shiftgear",

            "cottonguard",

            "shellsmash",

            "victorydance",
            "quiverdance",

            "honeclaws",
            "sharpen",
            "workup",
            "growth",

            "swordsdance",
            "nastyplot",
            "tailglow"
    };
    @Comment("Moves that is similar to Quick Attack. Approaching target quickly and attack.")
    public String[] quick_attack_like_move = {
            "quickattack",
            "extremespeed",
            "feint",
            "machpunch",
            "bulletpunch",
            "accelerock",
            "jetpunch"
    };
    @Comment("Charge moves: the Pokemon charges forward and damages every target on its path. Both physical and special moves can be charge moves.")
    public String[] charge_moves = {
            "flareblitz",
            "volttackle",
            "bravebird",
            "doubleedge",
            "woodhammer",
            "headsmash",
            "wildcharge",
            "takedown",
            "wavecrash",
            "headlongrush",
            "ragingbull",
            "waterfall",
            "flamecharge",
            "flamewheel",
            "wildcharge",
            "drillrun",
            "aurawheel",
            "meteorassault",
            "spark",
            "glaiverush",
            "rollout",
            "megahorn",
            "supercellslam",
            "trailblaze"
    };
    @Comment("Charge moves with a wider hit area: a larger hit radius and a taller hit box. Every move listed here is also a charge move.")
    public String[] wide_charge_moves = {
            "surf",
            "muddywater"
    };
    @Comment("The distance(blocks) a charge covers.")
    public float charge_distance = 8.0f;
    @Comment("The minimum distance(blocks) of a charge. If the target is closer, the Pokemon still charges this far and may pass it.")
    public float min_charge_distance = 2.0f;
    @Comment("The ticks a charge lasts at full distance. The charge speed is charge_distance / charge_ticks per tick.")
    public int charge_ticks = 20;
    @Comment("The horizontal hit radius multiplier of a charge, relative to the Pokemon's collision box radius(bbWidth / 2).")
    public float charge_hit_radius_multiplier = 1.5f;
    @Comment("The vertical hit height multiplier of a charge, relative to the Pokemon's collision box height(bbHeight).")
    public float charge_hit_height_multiplier = 1.5f;
    @Comment("The horizontal hit radius multiplier of a wide charge(a move in wide_charge_moves), relative to the Pokemon's collision box radius(bbWidth / 2).")
    public float wide_charge_hit_radius_multiplier = 2.0f;
    @Comment("The vertical hit height multiplier of a wide charge(a move in wide_charge_moves), relative to the Pokemon's collision box height(bbHeight).")
    public float wide_charge_hit_height_multiplier = 2.0f;
    @Comment("The damage multiplier for every target hit by a charge.")
    public float charge_damage_multiplier = 1.0f;
    @Comment("Area of Effect that is created at the target's position and deal the damage after a short period of time.")
    public String[] delayed_aoe_at_target_position = {
            "firespin",
            "whirlpool",
            "sandtomb",
            "magmastorm",
            "thundercage",

            "hurricane",
            "heatwave",
            "petalblizzard",
            "gust",
            "blizzard",
            "aeroblast",
            "twister",
            "fairywind",
            "silverwind",
            "leafstorm",
            "springtidestorm",
            "bleakwindstorm",
            "wlidboltstorm",
            "sandsearstorm",

            "thunder",
            "earthpower"
    };
    @Comment("Area of Effect that can be created in the air")
    public String[] delayed_aoe_can_float = {
            "hurricane",
            "heatwave",
            "petalblizzard",
            "gust",
            "blizzard",
            "aeroblast",
            "twister",
            "fairywind",
            "silverwind",
            "leafstorm",
            "springtidestorm",
            "bleakwindstorm",
            "wlidboltstorm",
            "sandsearstorm"
    };
    @Comment("Area of Effect that will rise up from the ground and become a small tornado when activated")
    public String[] delayed_aoe_rise_up_tornado = {
            "magmastorm",

            "hurricane",
            "heatwave",
            "petalblizzard",
            "gust",
            "blizzard",
            "aeroblast",
            "twister",
            "fairywind",
            "silverwind",
            "leafstorm",
            "springtidestorm",
            "bleakwindstorm",
            "wlidboltstorm",
            "sandsearstorm"
    };
    @Comment("Area of Effect that will rise up from the ground and become a small tornado when activated")
    public String[] delayed_aoe_bounding_whirlpool = {
            "firespin",
            "whirlpool",
            "sandtomb",
            "thundercage"
    };
    @Comment("Area of effect listed here will stop being activated after its activation.")
    public String[] delayed_aoe_is_instant = {
            "hurricane",
            "heatwave",
            "petalblizzard",
            "gust",
            "blizzard",
            "aeroblast",
            "twister",
            "fairywind",
            "silverwind",
            "leafstorm",
            "springtidestorm",
            "bleakwindstorm",
            "wlidboltstorm",
            "sandsearstorm",

            "thunder",
            "earthpower"
    };
    @Comment("Moves that will be boosted by 50% if used by a Pokemon with Strong Jaw.")
    public String[] biting_moves = {
            "bite",
            "hyperfang",
            "crunch",
            "poisonfang",
            "thunderfang",
            "icefang",
            "firefang",
            "psychicfangs",
            "jawlock",
            "fishiousrend"
    };
    @Comment("Moves that can be boosted by Iron Fist(Ability) or Punching Glove(Held Item).")
    public String[] punching_moves = {
            "cometpunch",
            "megapunch",
            "firepunch",
            "icepunch",
            "thunderpunch",
            "dizzypunch",
            "machpunch",
            "dynamicpunch",
            "focuspunch",
            "meteormash",
            "shadowpunch",
            "skyuppercut",
            "hammerarm",
            "drainpunch",
            "bulletpunch",
            "poweruppunch",
            "icehammer",
            "plasmafists",
            "doubleironbash",
            "wickedblow",
            "surgingstrikes",
            "headlongrush",
            "jetpunch",
            "ragefist",
            "doubleshock"
    };
    @Comment("This won't influence the way the Pokemon use the move, but move listed here will be boosted by 50% if the move is used by a Pokemon with Mega Launcher.")
    public String[] pulse_moves = {
            "waterpulse",
            "aurasphere",
            "darkpulse",
            "dragonpulse",
            "healpulse",
            "originpulse",
            "terrainpulse"
    };
    @Comment("Moves that will be boosted by 50% if the move is used by a Pokemon with Sharpness")
    public String[] slicing_moves = {
            "cut",
            "razorleaf",
            "slash",
            "furycutter",
            "metalclaw",
            "crushclaw",
            "aircutter",
            "aerialace",
            "dragonclaw",
            "leafblade",
            "nightslash",
            "airslash",
            "xscissor",
            "shadowclaw",
            "psychocut",
            "crosspoison",
            "sacredsword",
            "razorshell",
            "secretsword",
            "solarblade",
            "behemothblade",
            "direclaw",
            "stoneaxe",
            "ceaselessedge",
            "populationbomb",
            "kowtowcleave",
            "psyblade",
            "bitterblade",
            "aquacutter",
            "mightycleave",
            "tachyoncutter"
    };
    @ConfigEntry.Category("Pokemon Griefing")
    @Comment("Do Pokemon grief(only explosions currently)?")
    public boolean pokemon_griefing = false;
    @ConfigEntry.Category("Pokemon Griefing")
    @Comment("Fire type attack(only explosions currently) should burn the ground")
    public boolean should_create_fire = false;
}
