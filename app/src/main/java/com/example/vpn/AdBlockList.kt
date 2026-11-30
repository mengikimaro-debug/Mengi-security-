package com.example.vpn

/**
 * Curated local DNS blocklist of major mobile ad networks, tracking beacons,
 * telemetry collectors, and known malvertising domains.
 */
object AdBlockList {

    val defaultBlockedDomains: Map<String, String> = mapOf(
        // Mobile Ad Networks
        "doubleclick.net" to "Matangazo",
        "googleadservices.com" to "Matangazo",
        "googlesyndication.com" to "Matangazo",
        "adservice.google.com" to "Matangazo",
        "pagead2.googlesyndication.com" to "Matangazo",
        "admob.com" to "Matangazo",
        "ads.google.com" to "Matangazo",
        "unityads.unity3d.com" to "Matangazo",
        "applovin.com" to "Matangazo",
        "d.applovin.com" to "Matangazo",
        "rt.applovin.com" to "Matangazo",
        "ironsrc.com" to "Matangazo",
        "supersonicads.com" to "Matangazo",
        "vungle.com" to "Matangazo",
        "ads.vungle.com" to "Matangazo",
        "inmobi.com" to "Matangazo",
        "chartboost.com" to "Matangazo",
        "mopub.com" to "Matangazo",
        "startappservice.com" to "Matangazo",
        "startappexchange.com" to "Matangazo",
        "taboola.com" to "Matangazo",
        "outbrain.com" to "Matangazo",
        "adcolony.com" to "Matangazo",
        "tapjoy.com" to "Matangazo",
        "tapjoyads.com" to "Matangazo",
        "fyber.com" to "Matangazo",
        "pubmatic.com" to "Matangazo",
        "rubiconproject.com" to "Matangazo",
        "openx.net" to "Matangazo",
        "criteo.com" to "Matangazo",
        "criteo.net" to "Matangazo",
        "amazon-adsystem.com" to "Matangazo",
        "ads.yahoo.com" to "Matangazo",
        "adnxs.com" to "Matangazo",
        "smaato.net" to "Matangazo",
        "liftoff.io" to "Matangazo",
        "pangle.io" to "Matangazo",
        "pangolin-sdk-toutiao.com" to "Matangazo",
        "ads.tiktok.com" to "Matangazo",
        "analytics.tiktok.com" to "Ufuatiliaji",
        "ads-api.twitter.com" to "Matangazo",
        "ads.linkedin.com" to "Matangazo",
        "ads.pinterest.com" to "Matangazo",
        "adform.net" to "Matangazo",
        "bidswitch.net" to "Matangazo",
        "casalemedia.com" to "Matangazo",
        "contextweb.com" to "Matangazo",
        "smartadserver.com" to "Matangazo",
        "revcontent.com" to "Matangazo",
        "mgid.com" to "Matangazo",
        "propellerads.com" to "Matangazo",
        "popads.net" to "Matangazo",
        "popcash.net" to "Matangazo",
        "exoclick.com" to "Matangazo",
        "adsterra.com" to "Matangazo",
        "adcash.com" to "Matangazo",
        "mintegral.com" to "Matangazo",
        "rayjump.com" to "Matangazo",

        // Trackers & Telemetry
        "adjust.com" to "Ufuatiliaji",
        "app.adjust.com" to "Ufuatiliaji",
        "appsflyer.com" to "Ufuatiliaji",
        "app-measurement.com" to "Ufuatiliaji",
        "branch.io" to "Ufuatiliaji",
        "api2.branch.io" to "Ufuatiliaji",
        "mixpanel.com" to "Ufuatiliaji",
        "amplitude.com" to "Ufuatiliaji",
        "flurry.com" to "Ufuatiliaji",
        "scorecardresearch.com" to "Ufuatiliaji",
        "quantserve.com" to "Ufuatiliaji",
        "hotjar.com" to "Ufuatiliaji",
        "segment.io" to "Ufuatiliaji",
        "kochava.com" to "Ufuatiliaji",
        "singular.net" to "Ufuatiliaji",
        "bugsnag.com" to "Ufuatiliaji",
        "an.facebook.com" to "Ufuatiliaji",
        "pixel.facebook.com" to "Ufuatiliaji",
        "graph.instagram.com" to "Ufuatiliaji",
        "metrics.icloud.com" to "Ufuatiliaji",
        "telemetry.mozilla.org" to "Ufuatiliaji",
        "stats.g.doubleclick.net" to "Ufuatiliaji",
        "google-analytics.com" to "Ufuatiliaji",
        "ssl.google-analytics.com" to "Ufuatiliaji",
        "ad.doubleclick.net" to "Matangazo",
        "cm.g.doubleclick.net" to "Matangazo",
        "tpc.googlesyndication.com" to "Matangazo",
        "imasdk.googleapis.com" to "Matangazo",
        "fundingchoicesmessages.google.com" to "Matangazo",
        "ads.pubmatic.com" to "Matangazo",
        "ib.adnxs.com" to "Matangazo",
        "secure.adnxs.com" to "Matangazo",
        "ads.mopub.com" to "Matangazo",
    )

    fun isDomainBlocked(queryDomain: String, customBlockedSet: Set<String>): Boolean {
        val normalized = queryDomain.lowercase().trimEnd('.')
        if (normalized.isEmpty()) return false

        // Exact match or subdomain suffix match (e.g. a.b.doubleclick.net -> doubleclick.net)
        var candidate = normalized
        while (candidate.isNotEmpty()) {
            if (customBlockedSet.contains(candidate) || defaultBlockedDomains.containsKey(candidate)) {
                return true
            }
            val dotIdx = candidate.indexOf('.')
            if (dotIdx == -1) break
            candidate = candidate.substring(dotIdx + 1)
        }
        return false
    }
}
