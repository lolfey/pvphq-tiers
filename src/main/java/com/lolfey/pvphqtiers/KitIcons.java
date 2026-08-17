package com.lolfey.pvphqtiers;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Vanilla item stand-ins for each PVPHQ kit, so the tier panel reads at a glance.
 * Ids are resolved by name with fallbacks — a kit whose ideal item does not exist
 * in this Minecraft version quietly drops to the next best thing.
 */
public final class KitIcons {

    private static final Map<String, ItemStack> CACHE = new HashMap<>();

    private KitIcons() {}

    public static ItemStack forKit(String gametype) {
        return CACHE.computeIfAbsent(gametype.toLowerCase(Locale.ROOT), KitIcons::build);
    }

    private static ItemStack build(String gametype) {
        return switch (gametype) {
            case "sword"         -> stack("minecraft:netherite_sword");
            case "axe"           -> stack("minecraft:netherite_axe");
            case "mace"          -> stack("minecraft:mace", "minecraft:iron_axe");
            case "spear_mace",
                 "spear"         -> stack("minecraft:spear", "minecraft:trident");
            case "uhc"           -> stack("minecraft:golden_apple");
            case "netherite_pot" -> stack("minecraft:netherite_chestplate");
            case "pot"           -> stack("minecraft:splash_potion");
            case "smp"           -> stack("minecraft:end_crystal", "minecraft:totem_of_undying");
            case "diamond_smp"   -> stack("minecraft:diamond_chestplate");
            case "cart"          -> stack("minecraft:tnt_minecart", "minecraft:minecart");
            case "vanilla"       -> stack("minecraft:iron_sword");
            default              -> stack("minecraft:paper");
        };
    }

    private static ItemStack stack(String... ids) {
        for (String id : ids) {
            Identifier identifier = Identifier.tryParse(id);
            if (identifier == null) continue;
            Item item = Registries.ITEM.get(identifier);
            if (item != Items.AIR) {
                return new ItemStack(item);
            }
        }
        return new ItemStack(Items.PAPER);
    }
}
