package com.artem.dryline.client;
/** One host-synced switch for native normal/headshot/kill markers. */
public final class HitmarkerPolicy {
    public static boolean suppressed() {
        return LineClient.hasArenaHud();
    }
}
