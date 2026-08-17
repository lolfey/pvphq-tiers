package com.lolfey.pvphqtiers;

import java.util.List;
import java.util.UUID;

/**
 * The slice of a pvphq.com player profile this mod actually displays:
 * the name, where they queue, and their ranked kits.
 */
public record PvphqProfile(String name, UUID uuid, List<String> regions, List<Kit> kits) {

    /**
     * One ranked kit. {@code tierColor} / {@code peakColor} are opaque ARGB, already
     * converted from the {@code #RRGGBB} strings the API hands back.
     */
    public record Kit(String gametype, String displayName, String tier, int tierColor,
                      String peakTier, int peakColor, boolean inactive) {

        /** Peak is only worth drawing when the player has since fallen off it. */
        public boolean showsPeak() {
            return peakTier != null && !peakTier.isEmpty() && !peakTier.equals(tier);
        }
    }
}
