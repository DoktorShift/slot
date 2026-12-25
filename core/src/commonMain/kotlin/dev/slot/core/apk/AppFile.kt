package dev.slot.core.apk

import dev.slot.core.io.ByteSource

enum class FileKind { Apk, Bundle }

/** Why a file can't be published. Each has its own plain-language explanation in the interface. */
enum class FileProblem { NotAnApp, Damaged, IphoneApp, SourceCode, AppSet, SplitPart, NoArm64, NeedsComputer, TooLarge, NoPackage }

/** Features that depend on the old signing key or on Google Play, and may stop working after sealing. */
enum class SealHint { GoogleSignIn, GoogleMaps, FacebookLogin, AppLinks, PlayLicense, PlayPurchases }

/** Pieces of a launcher icon. A classic icon has only [foreground]. */
class IconParts(val foreground: ByteArray, val background: ByteArray? = null, val backgroundColor: Int? = null, val adaptive: Boolean = false)

class AppFacts(
    val kind: FileKind,
    val packageId: String,
    val name: String,
    val versionName: String,
    val versionCode: Long,
    val minSdk: Int,
    val targetSdk: Int,
    val permissions: List<String>,
    val abis: List<String>,
    val debuggable: Boolean,
    val signature: ApkSignature?,
    val icon: IconParts?,
    val hints: Set<SealHint>,
    val problems: Set<FileProblem>,
    val size: Long,
) {
    val hasTestSeal: Boolean get() = signature != null && (signature.sha256 in KnownKeys.public || isDebugCertificate(signature.certificate))
    val usable: Boolean get() = problems.isEmpty()
}

sealed interface Inspection {
    class App(val facts: AppFacts) : Inspection
    class Unusable(val problem: FileProblem) : Inspection
}

private fun isDebugCertificate(der: ByteArray) = der.decodeToString().contains("Android Debug")

object AppFile {
    const val MAX_APK_BYTES = 500_000_000L

    suspend fun inspect(source: ByteSource): Inspection {
        if (source.size > 4L * MAX_APK_BYTES) return Inspection.Unusable(FileProblem.TooLarge)
        val zip = try {
            Zip.open(source)
        } catch (e: RuntimeException) {
            if (e is kotlin.coroutines.cancellation.CancellationException) throw e
            val head = source.read(0, 4)
            val zipLike = head.size == 4 && head[0] == 'P'.code.toByte() && head[1] == 'K'.code.toByte()
            return Inspection.Unusable(if (zipLike) FileProblem.Damaged else FileProblem.NotAnApp)
        }
        val names = zip.entries.keys
        return when {
            "AndroidManifest.xml" in zip -> guarded { apk(source, zip) }
            "base/manifest/AndroidManifest.xml" in zip -> guarded { bundle(source, zip) }
            names.any { it.startsWith("Payload/") && ".app/" in it } -> Inspection.Unusable(FileProblem.IphoneApp)
            names.any { it.endsWith(".apk") } -> Inspection.Unusable(FileProblem.AppSet)
            names.any { it.endsWith("package.json") || it.endsWith("build.gradle") || it.endsWith("build.gradle.kts") || it.endsWith("index.html") } ->
                Inspection.Unusable(FileProblem.SourceCode)
            else -> Inspection.Unusable(FileProblem.NotAnApp)
        }
    }

    private suspend fun guarded(block: suspend () -> Inspection): Inspection = try {
        block()
    } catch (e: kotlin.coroutines.cancellation.CancellationException) {
        throw e
    } catch (_: RuntimeException) {
        // Whatever a damaged or hostile file trips over, the person gets one clear answer.
        Inspection.Unusable(FileProblem.Damaged)
    }

    private suspend fun apk(source: ByteSource, zip: Zip): Inspection {
        val manifest = BinaryXml.parse(zip.read("AndroidManifest.xml")!!)
        val table = zip.read("resources.arsc")?.let { runCatching { ResourceTable.parse(it) }.getOrNull() }
        return facts(FileKind.Apk, source, zip, manifest, table, SignatureReader.read(source, zip), "")
    }

    private suspend fun bundle(source: ByteSource, zip: Zip): Inspection {
        val manifest = ProtoXml.parse(zip.read("base/manifest/AndroidManifest.xml")!!)
        val table = zip.read("base/resources.pb")?.let { runCatching { ProtoResources.parse(it) }.getOrNull() }
        return facts(FileKind.Bundle, source, zip, manifest, table, null, "base/")
    }

    private suspend fun facts(
        kind: FileKind, source: ByteSource, zip: Zip, manifest: XmlElement, table: Resources?, signature: ApkSignature?, prefix: String,
    ): Inspection {
        val packageId = manifest.attributes.firstOrNull { it.name == "package" }?.string.orEmpty()
        if (packageId.isBlank()) return Inspection.Unusable(FileProblem.NoPackage)
        val app = manifest.child("application")
        val sdk = manifest.child("uses-sdk")
        val low = manifest.attr(0x0101021b, "versionCode")?.int ?: 0
        val high = manifest.attr(0x01010576, "versionCodeMajor")?.int ?: 0
        val versionCode = (high.toLong() shl 32) or (low.toLong() and 0xffffffffL)
        val versionName = manifest.attr(0x0101021c, "versionName")?.let { a -> a.string ?: a.reference?.let { table?.text(it) } ?: a.int?.toString() }
        val label = app?.attr(0x01010001, "label")?.let { a -> a.string ?: a.reference?.let { table?.text(it) } }
        val permissions = manifest.children.filter { it.name.startsWith("uses-permission") }
            .mapNotNull { it.attr(0x01010003, "name")?.string }.distinct()
        val abis = zip.entries.keys.filter { it.startsWith("${prefix}lib/") && it.endsWith(".so") }
            .map { it.removePrefix("${prefix}lib/").substringBefore('/') }.distinct().sorted()
        val debuggable = app?.attr(0x0101000f, "debuggable")?.bool == true

        val problems = buildSet {
            if (manifest.attributes.any { it.name == "split" }) add(FileProblem.SplitPart)
            if (kind == FileKind.Apk && manifest.attr(0x01010591, "isSplitRequired")?.bool == true) add(FileProblem.SplitPart)
            if (abis.isNotEmpty() && "arm64-v8a" !in abis) add(FileProblem.NoArm64)
            val reactNative = zip.entries.keys.any { it.endsWith("/libreactnative.so") || it.endsWith("/libreactnativejni.so") }
            if (debuggable && reactNative && "${prefix}assets/index.android.bundle" !in zip) add(FileProblem.NeedsComputer)
            if (kind == FileKind.Apk && source.size > MAX_APK_BYTES) add(FileProblem.TooLarge)
        }
        val metaData = app?.children.orEmpty().filter { it.name == "meta-data" }.mapNotNull { it.attr(0x01010003, "name")?.string }.toSet()
        val hints = buildSet {
            if (zip.entries.keys.any { it.contains("play-services-auth") || it.contains("google_sign_in") } ||
                manifest.descendants("activity").any { it.attr(0x01010003, "name")?.string?.startsWith("com.google.android.gms.auth.api.signin") == true }
            ) add(SealHint.GoogleSignIn)
            if ("com.google.android.geo.API_KEY" in metaData || "com.google.android.maps.v2.API_KEY" in metaData) add(SealHint.GoogleMaps)
            if ("com.facebook.sdk.ApplicationId" in metaData) add(SealHint.FacebookLogin)
            if (manifest.descendants("intent-filter").any { it.attr(0x010104ee, "autoVerify")?.bool == true }) add(SealHint.AppLinks)
            if ("com.android.vending.CHECK_LICENSE" in permissions) add(SealHint.PlayLicense)
            if ("com.android.vending.BILLING" in permissions) add(SealHint.PlayPurchases)
        }
        val iconId = app?.attr(0x01010002, "icon")
        val icon = runCatching { iconId?.reference?.let { id -> table?.let { icon(zip, it, id, prefix, kind) } } }.getOrNull()
        return Inspection.App(
            AppFacts(
                kind, packageId, label?.trim()?.takeIf { it.isNotEmpty() } ?: packageId.substringAfterLast('.').replaceFirstChar { it.uppercase() },
                versionName?.takeIf { it.isNotBlank() } ?: versionCode.toString(), versionCode,
                sdk?.attr(0x0101020c, "minSdkVersion")?.int ?: 1, sdk?.attr(0x01010270, "targetSdkVersion")?.int ?: 1,
                permissions, abis, debuggable, signature, icon, hints, problems, source.size,
            ),
        )
    }

    private val bitmap = setOf("png", "webp", "jpg", "jpeg")

    private suspend fun icon(zip: Zip, table: Resources, id: Int, prefix: String, kind: FileKind): IconParts? {
        val files = table.files(id)
        files.firstOrNull { it.first.endsWith(".xml") }?.let { (path, _) ->
            adaptive(zip, table, path, prefix, kind)?.let { return it }
        }
        val best = files.firstOrNull { it.first.substringAfterLast('.').lowercase() in bitmap } ?: return null
        return zip.read(prefix + best.first)?.let { IconParts(it) }
    }

    private suspend fun adaptive(zip: Zip, table: Resources, path: String, prefix: String, kind: FileKind): IconParts? {
        val bytes = zip.read(prefix + path) ?: return null
        val xml = if (kind == FileKind.Bundle) ProtoXml.parse(bytes) else BinaryXml.parse(bytes)
        if (xml.name != "adaptive-icon") return null
        suspend fun layer(name: String): Pair<ByteArray?, Int?> {
            val el = xml.child(name) ?: return null to null
            val attr = el.attr(0x01010199, "drawable") ?: el.descendants("bitmap").firstOrNull()?.attr(0x01010119, "src")
            val ref = attr?.reference ?: return null to attr?.data?.takeIf { attr.type in 0x1c..0x1f }
            table.color(ref)?.let { return null to it }
            val file = table.files(ref).firstOrNull { it.first.substringAfterLast('.').lowercase() in bitmap } ?: return null to null
            return zip.read(prefix + file.first) to null
        }
        val (foreground, _) = layer("foreground")
        val (background, color) = layer("background")
        return IconParts(foreground ?: return null, background, color, adaptive = true)
    }
}
