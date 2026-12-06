package me.rufia.fightorflight.config;

import me.shedaniel.autoconfig.ConfigData;
import me.shedaniel.autoconfig.annotation.Config;
import me.shedaniel.cloth.clothconfig.shadowed.blue.endless.jankson.Comment;

@Config(name = "fightorflight_visual_effect")
public class FightOrFlightVisualEffectConfigModel implements ConfigData {
    @Comment("Moves that spawn angry_villager particle around the pokemon")
    public String[] self_angry_moves = {
            "partingshot",
            "lashout",
            "ragingfury",
            "thrash",
            "outrage",
            "temperflare"
    };
    @Comment("Moves that spawn soul_fire_flame particle around the pokemon's target")
    public String[] target_soul_fire_moves = {
            "willowisp",
            "infernalparade",
            "bitterblade"
    };
    @Comment("Moves that spawn soul particle around the pokemon's target")
    public String[] target_soul_moves = {
            "nightshade",
            "astralbarrage"
    };
    @Comment("Slicing moves")
    public String[] slicing_moves = {
            "cut", "razorleaf", "slash", "furycutter", "aircutter", "aerialace", "leafblade", "nightslash",
            "airslash", "x-scissor", "psychocut", "crosspoison", "sacredsword", "razorshell", "secretsword",
            "solarblade", "behemothblade", "stoneaxe", "ceaselessedge", "populationbomb", "kowtowcleave",
            "psyblade", "bitterblade", "aquacutter", "mightycleave", "tachyoncutter", "spacialrend"
    };
    @Comment("If true, elemental type effects are drawn with vanilla Minecraft particles.")
    public boolean use_vanilla_particle = false;
    @Comment("If true, elemental type effects are drawn with the Cobblemon bedrock particle cobblemon:impact_<type>. Both this and use_vanilla_particle may be enabled at once.")
    public boolean use_cobblemon_particle = true;
    @Comment("Experimental: hold a melee hit until the move's Cobblemon action_effect animation has finished, using a server-side estimate of its length. Only moves with a measurable animation are delayed.")
    public boolean delay_melee_hit_until_animation_end = false;
    @Comment("Experimental: play the move's own Cobblemon action_effect animation on the Pokemon instead of the generic physical/special/status animation. Falls back to the generic one for moves Cobblemon has no timeline for.")
    public boolean play_move_action_effect_animation = false;
    @Comment("If true, the move animation / delayed hit feature applies to wild Pokemon (no player owner, not an alpha). Independent of the alpha entries below.")
    public boolean move_animation_for_wild_pokemon = false;
    @Comment("If true, the feature applies to player-owned Pokemon (party or PC, not an alpha). Independent of the alpha entries below.")
    public boolean move_animation_for_player_pokemon = true;
    @Comment("If true, the feature applies to wild alpha Pokemon. This is checked before the wild entry, so the two never inherit from each other.")
    public boolean move_animation_for_wild_alpha_pokemon = true;
    @Comment("If true, the feature applies to player-owned alpha Pokemon. This is checked before the player-owned entry, so the two never inherit from each other.")
    public boolean move_animation_for_player_alpha_pokemon = false;
    @Comment("Experimental: stand still while a move animation plays. Movement alone does not stop the client from recomputing the pose, so this is cosmetic only; the real guard is client side.")
    public boolean freeze_movement_while_casting = false;
    @Comment("If you want to enable the move indicator?")
    public boolean enable_move_indicator = true;
    @Comment("Set the size of the move indicator")
    public float move_indicator_size = 0.5f;
    @Comment("Set the horizontal position of the move indicator.(0-1,0 is the left side, 1 is the right side)")
    public float move_indicator_x_relative = 0.9f;
    @Comment("Set the horizontal position of the move indicator.(0-1,0 is the top, 1 is the bottom)")
    public float move_indicator_y_relative = 0.9f;
    @Comment("If this is set to true, the server side can send packet to the client side to the player can receive the switch move notification.")
    public boolean show_switch_move_msg_server = true;
    @Comment("If this is set to true, the client side will handle the packet and show them on screen.")
    public boolean show_switch_move_msg_client = true;
    @Comment("Dark mode for the notification bar, if you use the Minecraft's team or something that changes the color of the Pokemon entity name, you might need that.")
    public boolean notification_bar_dark_mode = false;
}
