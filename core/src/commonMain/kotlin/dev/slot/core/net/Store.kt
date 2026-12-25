package dev.slot.core.net

/**
 * Everything slot needs to know about one app store. Zapstore is the only one today. A later store
 * gets its own implementation behind [dev.slot.core.publish.Publisher]; apps, seals and listings don't change.
 */
data class StoreConfig(
    val name: String,
    val relay: String,
    val files: String,
    /** The name uploads are authorized for, as the file server knows itself. */
    val filesHost: String,
    val appPage: String,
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
) {
    fun appLink(packageId: String) = "$appPage/$packageId"

    /** The same store on another server, cut off from every public place. For tests and for trying slot out. */
    fun isolated(relay: String, files: String, filesHost: String) = copy(
        relay = relay, files = files, filesHost = filesHost, directories = emptyList(), pictureServers = emptyList(),
        commentRelays = emptyList(), homeRelays = emptyList(), signerRelays = listOf(relay),
    )

    companion object {
        val Zapstore = StoreConfig(
            name = "Zapstore",
            relay = "wss://relay.zapstore.dev",
            files = "https://cdn.zapstore.dev",
            filesHost = "cdn.zapstore.dev",
            appPage = "https://zapstore.dev/apps",
            requestPage = "https://github.com/zapstore/zapstore/issues/new",
            bansPage = "https://zapstore.dev/bans",
            termsPage = "https://zapstore.dev/terms",
            minSdk = 29,
            // The first one feeds the store's own trust check and its publisher names.
            directories = listOf("wss://relay.vertexlab.io", "wss://purplepag.es", "wss://relay.damus.io", "wss://nos.lol"),
            pictureServers = listOf("https://blossom.primal.net", "https://blossom.band"),
            commentRelays = listOf("wss://relay.primal.net", "wss://relay.damus.io", "wss://nos.lol"),
            homeRelays = listOf("wss://relay.damus.io", "wss://nos.lol", "wss://relay.primal.net"),
            signerRelays = listOf("wss://relay.nsec.app", "wss://relay.damus.io"),
        )
    }
}
