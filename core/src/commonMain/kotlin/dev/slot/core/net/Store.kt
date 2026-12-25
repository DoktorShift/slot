package dev.slot.core.net

/**
 * Everything slot needs to know about one app store. Zapstore is the only one today. A later store
 * gets its own implementation behind [dev.slot.core.publish.Publisher]; apps, seals and listings don't change.
 */
/** How slot introduces itself to signer apps, so that people recognise who is asking. */
data class About(val name: String, val url: String, val image: String)

data class StoreConfig(
    val name: String,
    val relay: String,
    val files: String,
    /** The name uploads are authorized for, as the file server knows itself. */
    val filesHost: String,
    val appPage: String,
    /** Where the store shows a person and their apps. */
    val personPage: String,
    val requestPage: String,
    /** Where the store explains publicly why an app or publisher was removed. */
    val bansPage: String,
    val termsPage: String,
    /** The oldest Android version the store's own app runs on. */
    val minSdk: Int,
    /** Public directories where a new profile's name is announced. */
    val directories: List<String>,
    /**
     * Public servers for profile pictures. The store itself serves only files that a listing names
     * (relay `commitListing`), so a profile picture sent there would never appear.
     */
    val pictureServers: List<String>,
    /** Where people comment on apps besides the store's own relay. The same ones the store's app reads. */
    val commentRelays: List<String>,
    /** Where a profile made in slot lives, so other apps find it and answers reach it. */
    val homeRelays: List<String>,
    /** Where slot meets signer apps that connect by code. */
    val signerRelays: List<String>,
    /** Who is asked for the newest Bitcoin block, in this order, and only by people who name their versions after it. */
    val blockPages: List<String> = emptyList(),
    /** How long slot waits at the door for a person's signer. Approvals that come later still count while slot is open. */
    val signerPatienceMs: Long = 10 * 60_000L,
    val about: About = About("slot", "https://github.com/DoktorShift/slot", "https://raw.githubusercontent.com/DoktorShift/slot/main/docs/images/icon.png"),
) {
    fun appLink(packageId: String) = "$appPage/$packageId"

    /** The same store on another server, cut off from every public place. For tests and for trying slot out. */
    fun isolated(relay: String, files: String, filesHost: String) = copy(
        relay = relay, files = files, filesHost = filesHost, directories = emptyList(), pictureServers = emptyList(), blockPages = emptyList(),
        commentRelays = emptyList(), homeRelays = emptyList(), signerRelays = listOf(relay),
    )

    companion object {
        val Zapstore = StoreConfig(
            name = "Zapstore",
            relay = "wss://relay.zapstore.dev",
            files = "https://cdn.zapstore.dev",
            filesHost = "cdn.zapstore.dev",
            appPage = "https://zapstore.dev/apps",
            personPage = "https://zapstore.dev/profile",
            requestPage = "https://github.com/zapstore/zapstore/issues/new",
            bansPage = "https://zapstore.dev/bans",
            termsPage = "https://zapstore.dev/terms",
            minSdk = 29,
            // The first one feeds the store's own trust check and its publisher names.
            directories = listOf("wss://relay.vertexlab.io", "wss://purplepag.es", "wss://relay.damus.io", "wss://nos.lol"),
            pictureServers = listOf("https://blossom.primal.net", "https://blossom.band"),
            commentRelays = listOf("wss://relay.primal.net", "wss://relay.damus.io", "wss://nos.lol"),
            homeRelays = listOf("wss://relay.damus.io", "wss://nos.lol", "wss://relay.primal.net"),
            // Tried before each use, see Relays.delivering. Never one that counts messages per household:
            // relay.damus.io allows about eight a minute, then bans the address for an hour.
            signerRelays = listOf("wss://relay.nsec.app", "wss://relay.primal.net", "wss://bucket.coracle.social", "wss://relay.ditto.pub"),
            blockPages = listOf("https://mempool.space/api/blocks/tip/height", "https://blockstream.info/api/blocks/tip/height"),
        )
    }
}
