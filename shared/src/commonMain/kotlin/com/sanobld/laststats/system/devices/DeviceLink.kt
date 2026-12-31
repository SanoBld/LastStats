package com.sanobld.laststats.system.devices

import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.AppVisibility
import com.sanobld.laststats.core.PlatformCaps
import com.sanobld.laststats.data.local.BoolPref
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.StringPref
import com.sanobld.laststats.system.BackupOptions
import com.sanobld.laststats.system.BackupService
import com.sanobld.laststats.system.sync.SyncCrypto
import com.sanobld.laststats.system.sync.SyncCryptoPlatform
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import io.ktor.utils.io.core.use
import io.ktor.network.selector.SelectorManager
import io.ktor.network.sockets.BoundDatagramSocket
import io.ktor.network.sockets.Datagram
import io.ktor.network.sockets.InetSocketAddress
import io.ktor.network.sockets.ServerSocket
import io.ktor.network.sockets.aSocket
import io.ktor.network.sockets.openReadChannel
import io.ktor.network.sockets.openWriteChannel
import io.ktor.utils.io.core.buildPacket
import io.ktor.utils.io.core.readText
import io.ktor.utils.io.core.writeText
import io.ktor.utils.io.readUTF8Line
import io.ktor.utils.io.writeStringUtf8
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.Clock
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.random.Random

/*
 * Device link: the person's own devices (phone, tablet, computer) find each other on the same Wi-Fi,
 * pair once with a code (or a QR code), then send each other the theme, the settings, the account
 * (first sign-in on a new device in one tap), the listening history, or a page to open.
 *
 * Everything stays on the local network: devices announce themselves with a small UDP broadcast and
 * talk over a direct TCP connection (one JSON line asked, one JSON line answered). Nothing goes through
 * a server. Only paired devices (they share a random secret) may push or pull data; a pairing always
 * needs a yes on the other device, or its QR code (scanning it proves you hold that device).
 *
 * Protection: a pairing made with the QR code (128-bit key) or the 8-character code never puts that key or
 * the shared secret on the network in the clear, and everything sent afterwards is encrypted (AES-256 with a
 * MAC, see [SyncCrypto]). Accounts and keys only travel between devices paired that way; a pairing made by
 * tapping a nearby device and comparing digits is not encrypted.
 *
 * "Meet" mode is the public side: while it is on, the device also announces the Last.fm name of its
 * owner, so people around (same Wi-Fi, or Bluetooth on Android) can open each other's profile and add it.
 *
 * Battery: nothing runs while the app is hidden. With paired devices and automatic theme sync on, a
 * beacon goes out every 15 s while the app is open. Only "add a device", the code entry and meet mode
 * beacon every 3 s, and only while they are open: nothing searches on its own.
 */

/** A device paired with this one. [secret] proves every later request. */
@Serializable
data class PairedDevice(
    val id: String,
    val name: String,
    val platform: String,
    val secret: String,
    val host: String = "",
    val port: Int = 0,
    val lastSeen: Long = 0,
    /** Paired by QR code or link code: its messages are encrypted. */
    val secure: Boolean = false,
    /** Not a pairing: a scanned device no local network reaches, [secret] being the key of its QR code. */
    @kotlinx.serialization.Transient val relay: Boolean = false,
)

/** Where a scanned QR code stands, for the person to see. */
sealed class Linking {
    abstract val target: DeviceLink.QrTarget

    class Trying(override val target: DeviceLink.QrTarget) : Linking()
    /** [sameNetwork]: both seem to be on one network, so something blocks the way. */
    class Failed(override val target: DeviceLink.QrTarget, val refused: Boolean, val sameNetwork: Boolean) : Linking()
}

/** A LastStats seen on the network right now. [user] is set only when its owner turned meet mode on. */
data class NearbyDevice(
    val id: String,
    val name: String,
    val platform: String,
    val host: String,
    val port: Int,
    val user: String,
    val meet: Boolean,
    val seenAt: Long,
    /** Its owner opened "add a device": it takes a link code. */
    val adding: Boolean = false,
    /** Protocol of the other app: from 2 on it takes an encrypted pairing. */
    val v: Int = 1,
)

/** A device that was paired, then forgotten: listed like a known Wi-Fi network, and recognised if it comes back. */
@Serializable
data class ForgottenDevice(
    val id: String,
    val name: String,
    val platform: String,
    val at: Long = 0,
)

/** What can be sent between paired devices. */
enum class LinkKind(val id: String) {
    Theme("theme"),
    Settings("settings"),
    Account("account"),
    History("history"),
    Open("open"),
    /** Makes the other device ring and vibrate, to find it. */
    Ring("ring"),
    /** A link or a piece of text, for the other device's clipboard. */
    Text("text"),
    /** What the person ticked for a new device: account, keys, look, history... in one go. */
    Setup("setup"),
    ;

    companion object {
        fun of(id: String): LinkKind? = entries.firstOrNull { it.id == id }
    }
}

/** Something the person must answer on this device: a pairing, or data sent / asked by a paired device. */
sealed class LinkAsk {
    abstract val from: String
    internal abstract val answer: CompletableDeferred<Boolean>

    fun reply(yes: Boolean) {
        answer.complete(yes)
    }

    class Pair(override val from: String, val platform: String, val code: String, override val answer: CompletableDeferred<Boolean>) : LinkAsk()
    class Receive(override val from: String, val kind: LinkKind, override val answer: CompletableDeferred<Boolean>) : LinkAsk()
    class Give(override val from: String, val kind: LinkKind, override val answer: CompletableDeferred<Boolean>) : LinkAsk()
}

@Serializable
internal data class Beacon(
    val app: String = APP,
    val v: Int = 1,
    val id: String,
    val name: String,
    val platform: String,
    val port: Int,
    val user: String = "",
    val meet: Boolean = false,
    val adding: Boolean = false,
)

@Serializable
internal data class LinkMsg(
    val t: String,
    val id: String = "",
    val name: String = "",
    val platform: String = "",
    val secret: String = "",
    val code: String = "",
    val token: String = "",
    val kind: String = "",
    val data: String = "",
    val port: Int = 0,
    val ok: Boolean = false,
    val error: String = "",
    /** A push the person did not press for. */
    val auto: Boolean = false,
    /** Account of the history sent. */
    val user: String = "",
    /** [secret] (pairing) or [data] is encrypted. */
    val enc: Boolean = false,
    /** Pairing answer: this device has no account yet. */
    val fresh: Boolean = false,
)

private const val APP = "laststats"
private const val PORT = 47621
/** The port messages come in on, the same each time so a firewall rule and a shown QR code stay right. */
private const val TCP_PORT = 47622
private const val CONNECT_MS = 6_000L
private const val MAX_LINE = 64 * 1024 * 1024
private const val PEER_TTL_MS = 40_000L
/** After pairing by QR or code, the new device may fetch the account and settings without a second question. */
private const val TRUST_MS = 180_000L
/** A new device waits longer: the person picks what to send on the other one. */
private const val TRUST_NEW_MS = 600_000L
private const val PROTOCOL = 2
/** No 0, 1, I or O: they are read wrong. */
private const val CODE_LETTERS = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ"
const val LINK_CODE_LENGTH = 8

object DeviceLink {
    private val deviceIdPref = StringPref("dl_device_id")
    private val deviceNamePref = StringPref("dl_device_name")
    private val pairedPref = StringPref("dl_paired")
    private val forgottenPref = StringPref("dl_forgotten")
    /** Sends the theme to the paired devices as soon as it changes, and applies theirs. */
    val autoThemePref = BoolPref("dl_auto_theme", true)

    /** The whole feature: off, nothing listens, nothing is sent and the device is not visible. */
    val enabledPref = BoolPref("dl_enabled", true)
    /** Meet mode: the owner's Last.fm name is announced to people around. Never kept on between launches. */
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }
    // An error in the link (a socket closed under a loop, a device that answers nonsense) must never close the app:
    // it is written to the crash log and the link carries on
    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO +
            kotlinx.coroutines.CoroutineExceptionHandler { _, e -> com.sanobld.laststats.data.local.CrashLogStore.logErrorBlocking(e, "devices") },
    )
    private val settings get() = AppContainer.instance.settings

    private val _paired = MutableStateFlow<List<PairedDevice>>(emptyList())
    val paired: StateFlow<List<PairedDevice>> = _paired.asStateFlow()

    private val _nearby = MutableStateFlow<List<NearbyDevice>>(emptyList())
    /** LastStats on the same network (paired or not), freshest first. */
    val nearby: StateFlow<List<NearbyDevice>> = _nearby.asStateFlow()

    private val _people = MutableStateFlow<List<String>>(emptyList())
    /** Last.fm names of people around in meet mode (Wi-Fi and Bluetooth). */
    val people: StateFlow<List<String>> = _people.asStateFlow()

    private val _ask = MutableStateFlow<LinkAsk?>(null)
    /** The question waiting for the person, shown by [com.sanobld.laststats.ui.screens.settings.DeviceLinkHost]. */
    val ask: StateFlow<LinkAsk?> = _ask.asStateFlow()

    private val _running = MutableStateFlow(false)
    val running: StateFlow<Boolean> = _running.asStateFlow()

    private val _meet = MutableStateFlow(false)
    val meet: StateFlow<Boolean> = _meet.asStateFlow()

    /** Short messages for the person ("Theme received from Pixel"), shown as toasts by the host. */
    val notices = MutableStateFlow<String?>(null)

    /** Token of the QR code shown on this device: scanning it pairs without a question. Changes every time. */
    private val _forgotten = MutableStateFlow<List<ForgottenDevice>>(emptyList())
    val forgotten: StateFlow<List<ForgottenDevice>> = _forgotten.asStateFlow()

    // The code shown by "add a device": typing it on the other device pairs both. Never sent: it is the key
    // that encrypts the pairing.
    private val _linkCode = MutableStateFlow("")
    val linkCode: StateFlow<String> = _linkCode.asStateFlow()
    private var wrongCodes = 0
    private val trustedUntil = mutableMapOf<String, Long>()

    /** A device without an account was just paired: ask what to send it. */
    val offer = MutableStateFlow<PairedDevice?>(null)

    /** What is being sent to a new device, or how the last try ended. Lives here: leaving the screen stops nothing. */
    class Transfer(val device: PairedDevice, val result: Result? = null) {
        val sending: Boolean get() = result == null
    }

    val transfer = MutableStateFlow<Transfer?>(null)

    /** Name of the device whose account or history is being put away here. */
    val receiving = MutableStateFlow<String?>(null)

    /** This new device scanned the QR code of another one: that one's name, while its answer is awaited. */
    val joined = MutableStateFlow<String?>(null)
    private var joinKey = ""

    fun startSetup(dev: PairedDevice, options: BackupOptions) {
        if (transfer.value?.sending == true) return
        transfer.value = Transfer(dev)
        hold("transfer")
        scope.launch {
            val result = try {
                sendSetup(dev, options)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                Result.Unreachable
            } finally {
                release("transfer")
            }
            // A direct transfer says so by itself
            if (result == Result.Ok && dev.relay) notices.value = com.sanobld.laststats.core.tx("dev_sent", mapOf("name" to dev.name))
            transfer.value = Transfer(dev, result)
        }
    }

    /**
     * On a device without an account: scanned the QR code of one that has it. That device is then asked what to
     * send, over the local network when it answers, else through the relay.
     */
    fun join(target: QrTarget) {
        if (joined.value != null) return
        joined.value = target.name
        scope.launch {
            var result = Result.Unreachable
            for (host in target.hosts) {
                result = pair(host, target.port, token = target.token, joining = true)
                if (result != Result.Unreachable) break
            }
            if (result == Result.Ok || joined.value == null) return@launch
            if (result == Result.Unreachable && target.relay && DeviceRelay.enabled) {
                val ask = LinkMsg("ask", id = deviceId, name = deviceName, platform = PlatformCaps.name)
                if (DeviceRelay.ask(target.token, json.encodeToString(LinkMsg.serializer(), ask))) {
                    joinKey = target.token
                    return@launch
                }
            }
            joined.value = null
            notices.value = com.sanobld.laststats.core.tx(if (result == Result.Refused) "dev_refused" else "dev_unreachable")
        }
    }

    fun cancelJoin() {
        joined.value = null
        joinKey = ""
    }

    /** A paired device made this one ring: its name, while the alert shows. */
    val ringing = MutableStateFlow<String?>(null)

    /** Text or a link sent by a paired device: (from, text). */
    val received = MutableStateFlow<Pair<String, String>?>(null)

    private val _qrToken = MutableStateFlow("")
    val qrToken: StateFlow<String> = _qrToken.asStateFlow()

    private var selector: SelectorManager? = null
    private var server: ServerSocket? = null
    private var udp: BoundDatagramSocket? = null
    private var serverPort = 0
    private var engine: Job? = null
    private val holders = MutableStateFlow<Set<String>>(emptySet())
    private var lastThemeSig = ""
    private var installed = false

    val deviceId: String
        get() = settings.get(deviceIdPref).ifEmpty {
            randomHex(16).also { settings.put(deviceIdPref, it) }
        }

    val deviceName: String
        get() = settings.get(deviceNamePref).ifEmpty { DeviceLinkPlatform.defaultName() }

    fun rename(name: String) = settings.put(deviceNamePref, name.trim().take(40))

    /** Called once at start-up: keeps the light link running while the app is open and devices are paired. */
    fun install() {
        if (installed) return
        installed = true
        _paired.value = readPaired()
        _forgotten.value = readForgotten()
        lastThemeSig = BackupService.themeSignature()
        scope.launch {
            combine(AppVisibility.visible, holders, _paired, settings.flow(autoThemePref), settings.flow(enabledPref)) { visible, h, p, _, enabled ->
                // Paired devices stay reachable while the app is open (slow beacons), so actions work from either side
                // A transfer under way goes on when the app is left
                enabled && (visible && (h.isNotEmpty() || p.isNotEmpty()) || "transfer" in h)
            }.distinctUntilChanged().collectLatest { on -> if (on) startEngine() else stopEngine() }
        }
        // Turned off: the meet radio stops too
        scope.launch {
            settings.flow(enabledPref).distinctUntilChanged().collect { if (!it && _meet.value) setMeet(false) }
        }
        // Theme changed here: send it to the paired devices that are around
        scope.launch {
            // Only while the app is open, with a paired device and the option on: nothing runs in the background
            combine(AppVisibility.visible, _paired, settings.flow(autoThemePref), settings.flow(enabledPref)) { visible, p, auto, enabled ->
                enabled && visible && auto && p.isNotEmpty()
            }.distinctUntilChanged().collectLatest { on ->
                if (!on) return@collectLatest
                while (isActive) {
                    delay(3_000)
                    val sig = BackupService.themeSignature()
                    // With cloud sync, the theme already travels that way: two paths would fight
                    if (sig != lastThemeSig && !com.sanobld.laststats.system.sync.CloudSync.connected()) {
                        lastThemeSig = sig
                        // A new device that has not signed in yet has no look of its own to share:
                        // its default theme would replace the one of the device that sets it up
                        if (settings.get(Prefs.username).isNotEmpty()) pushThemeToAll()
                    }
                }
            }
        }
    }

    /** Keeps the link on (fast beacons) while [reason] holds it: the Devices page, the setup "link" screen. */
    fun hold(reason: String) = holders.update { it + reason }

    fun release(reason: String) = holders.update { it - reason }

    /** "Add a device" opens: a fresh link code, and fast beacons so the other device finds this one. */
    fun openAdding(): String {
        wrongCodes = 0
        _linkCode.value = newLinkCode()
        hold("add")
        return _linkCode.value
    }

    fun closeAdding() {
        cancelJoin()
        _linkCode.value = ""
        release("add")
    }

    fun setMeet(on: Boolean) {
        _meet.value = on
        if (on) hold("meet") else release("meet")
        if (on) {
            val user = settings.get(Prefs.username)
            if (user.isNotEmpty()) {
                DeviceLinkPlatform.radio?.start(user) { found -> addPerson(found) }
            }
        } else {
            DeviceLinkPlatform.radio?.stop()
            _people.value = emptyList()
        }
    }

    // ── Engine ───────────────────────────────────────────────────────────────

    private suspend fun startEngine() {
        if (engine?.isActive == true) return
        val sel = SelectorManager(Dispatchers.IO)
        selector = sel
        try {
            val srv = try {
                aSocket(sel).tcp().bind(InetSocketAddress("0.0.0.0", TCP_PORT)) { reuseAddress = true }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                aSocket(sel).tcp().bind(InetSocketAddress("0.0.0.0", 0))
            }
            server = srv
            serverPort = (srv.localAddress as? InetSocketAddress)?.port ?: 0
            val sock = try {
                aSocket(sel).udp().bind(InetSocketAddress("0.0.0.0", PORT)) {
                    broadcast = true
                    reuseAddress = true
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                null // Another app holds the port, or broadcasts are not allowed: QR codes still work
            }
            udp = sock
            _running.value = true
            val release = DeviceLinkPlatform.acquireMulticast()
            engine = scope.launch {
                try {
                    launch { acceptLoop(srv) }
                    if (sock != null) {
                        launch { receiveLoop(sock) }
                        launch { beaconLoop(sock) }
                    }
                    launch { expireLoop() }
                    if (DeviceRelay.enabled) launch { relayLoop() }
                    kotlinx.coroutines.awaitCancellation()
                } finally {
                    release()
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            stopEngine()
        }
    }

    private fun stopEngine() {
        engine?.cancel()
        engine = null
        runCatching { server?.close() }
        runCatching { udp?.close() }
        runCatching { selector?.close() }
        server = null
        udp = null
        selector = null
        serverPort = 0
        _running.value = false
        _nearby.value = emptyList()
    }

    private suspend fun beaconLoop(sock: BoundDatagramSocket) {
        while (currentCoroutineContextActive()) {
            // Fast only while something is being looked for: adding a device, a code, meet mode, first setup.
            // The Devices page alone just keeps the paired list up to date.
            val fast = holders.value.any { it != "page" }
            val b = Beacon(
                v = PROTOCOL, id = deviceId, name = deviceName, platform = PlatformCaps.name, port = serverPort,
                user = if (_meet.value) settings.get(Prefs.username) else "", meet = _meet.value,
                adding = _linkCode.value.isNotEmpty(),
            )
            val text = json.encodeToString(Beacon.serializer(), b)
            // Some routers and phones drop the global broadcast: each network's own one is tried too
            val targets = listOf("255.255.255.255") + DeviceLinkPlatform.lanAddresses().map { it.substringBeforeLast('.') + ".255" }
            for (target in targets.distinct()) {
                try {
                    sock.send(Datagram(buildPacket { writeText(text) }, InetSocketAddress(target, PORT)))
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Throwable) {
                    // No network right now: try again on the next beat.
                }
            }
            delay(if (fast) 3_000 else 15_000)
        }
    }

    private suspend fun receiveLoop(sock: BoundDatagramSocket) {
        while (currentCoroutineContextActive()) {
            val d = try {
                sock.receive()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                delay(500); continue
            }
            val text = runCatching { d.packet.readText() }.getOrNull() ?: continue
            val b = runCatching { json.decodeFromString(Beacon.serializer(), text) }.getOrNull() ?: continue
            if (b.app != APP || b.id == deviceId || b.port <= 0) continue
            val host = (d.address as? InetSocketAddress)?.hostname ?: continue
            val now = Clock.System.now().toEpochMilliseconds()
            val dev = NearbyDevice(b.id, b.name.take(40), b.platform, host, b.port, b.user.take(30), b.meet, now, b.adding, b.v)
            _nearby.update { list -> (listOf(dev) + list.filterNot { it.id == b.id }) }
            if (b.meet && b.user.isNotEmpty()) addPerson(b.user)
            // A paired device came back: remember where it is, and give it our theme if it changed meanwhile
            val known = _paired.value.firstOrNull { it.id == b.id }
            if (known != null) {
                val moved = known.host != host || known.port != b.port
                updatePaired(known.copy(host = host, port = b.port, name = b.name.take(40), lastSeen = now))
                if (moved && settings.get(autoThemePref) && settings.get(Prefs.username).isNotEmpty() && !com.sanobld.laststats.system.sync.CloudSync.connected()) scope.launch { push(known.copy(host = host, port = b.port), LinkKind.Theme, quiet = true) }
            }
        }
    }

    private suspend fun expireLoop() {
        while (currentCoroutineContextActive()) {
            delay(3_000)
            val now = Clock.System.now().toEpochMilliseconds()
            _nearby.update { list -> list.filter { now - it.seenAt < PEER_TTL_MS } }
        }
    }

    private fun addPerson(user: String) {
        val me = settings.get(Prefs.username)
        if (user.isBlank() || user.equals(me, ignoreCase = true)) return
        _people.update { list -> if (list.any { it.equals(user, true) }) list else list + user }
    }

    // ── Server side ──────────────────────────────────────────────────────────

    private suspend fun acceptLoop(srv: ServerSocket) {
        while (currentCoroutineContextActive()) {
            val socket = try {
                srv.accept()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                break
            }
            scope.launch {
                socket.use { s ->
                    val input = s.openReadChannel()
                    val output = s.openWriteChannel(autoFlush = true)
                    val line = withTimeoutOrNull(300_000) { input.readUTF8Line(MAX_LINE) } ?: return@use
                    val msg = runCatching { json.decodeFromString(LinkMsg.serializer(), line) }.getOrNull()
                    val from = (s.remoteAddress as? InetSocketAddress)?.hostname.orEmpty()
                    val reply = if (msg == null) LinkMsg("err", error = "bad") else handle(msg, from)
                    output.writeStringUtf8(json.encodeToString(LinkMsg.serializer(), reply) + "\n")
                    output.flushAndClose()
                }
            }
        }
    }

    private suspend fun handle(m: LinkMsg, from: String): LinkMsg {
        val me = LinkMsg("ok", id = deviceId, name = deviceName, platform = PlatformCaps.name, ok = true)
        when (m.t) {
            "hello" -> return me
            "pair" -> {
                if (m.id.isEmpty() || m.secret.length < 16) return LinkMsg("err", error = "bad")
                // Encrypted with the QR key or the code of "add a device": opening it proves the other device
                // saw this screen, no question. Otherwise the person checks the digits shown on both screens.
                var secret = m.secret
                var byQr = false
                var byCode = false
                if (m.enc) {
                    val withQr = open(m.secret, _qrToken.value)
                    val withCode = if (withQr == null) open(m.secret, _linkCode.value) else null
                    byQr = withQr != null
                    byCode = withCode != null
                    secret = withQr ?: withCode ?: run {
                        // A wrong code: after 5 tries it changes, so it can't be guessed
                        if (_linkCode.value.isNotEmpty() && ++wrongCodes >= 5) {
                            wrongCodes = 0
                            _linkCode.value = newLinkCode()
                        }
                        return LinkMsg("err", error = "refused")
                    }
                } else if (m.token.isNotEmpty()) {
                    return LinkMsg("err", error = "refused") // an old version: its code travels in the clear
                }
                val yes = byQr || byCode || askPerson(LinkAsk.Pair(m.name.ifEmpty { "?" }, m.platform, m.code, CompletableDeferred()))
                if (!yes) return LinkMsg("err", error = "refused")
                if (byQr) _qrToken.value = secureHex(16)
                if (byCode) _linkCode.value = newLinkCode()
                val fresh = settings.get(Prefs.username).isEmpty()
                trustedUntil[m.id] = now() + if (fresh && m.enc) TRUST_NEW_MS else TRUST_MS
                // A new device that scanned our code says where to reach it: what to send is asked here
                val joining = byQr && m.fresh && m.port > 0 && !fresh
                val dev = PairedDevice(m.id, m.name.take(40), m.platform, secret, if (joining) from else "", m.port, now(), m.enc)
                updatePaired(dev)
                unforget(m.id)
                if (joining) offer.value = dev
                notices.value = com.sanobld.laststats.core.tx("dev_paired_with", mapOf("name" to m.name))
                return me.copy(fresh = fresh)
            }
        }
        val dev = _paired.value.firstOrNull { it.id == m.id && wireSecret(it) == m.secret }
            ?: return LinkMsg("err", error = "unknown")
        val kind = LinkKind.of(m.kind) ?: return LinkMsg("err", error = "bad")
        // Accounts and keys never travel on a pairing that is not encrypted
        if (!dev.secure && (kind == LinkKind.Account || kind == LinkKind.Setup)) return LinkMsg("err", error = "unprotected")
        return when (m.t) {
            "push" -> {
                val data = if (!dev.secure) m.data else (if (m.enc) open(m.data, dev.secret) else null) ?: return LinkMsg("err", error = "bad")
                // An automatic theme from another device is ignored when this one uses the cloud
                if (kind == LinkKind.Theme && m.auto && com.sanobld.laststats.system.sync.CloudSync.connected()) return me
                // The history of another account would be mixed into this one
                if (kind == LinkKind.History && m.user.isNotEmpty() && settings.get(Prefs.username).isNotEmpty() &&
                    !m.user.equals(settings.get(Prefs.username), ignoreCase = true)
                ) {
                    return LinkMsg("err", error = "refused")
                }
                // The look, and a page to open, come in freely from a paired device. The rest is asked.
                val quiet = kind == LinkKind.Theme || kind == LinkKind.Open || kind == LinkKind.Ring || kind == LinkKind.Text || trusted(dev.id)
                if (!quiet && !askPerson(LinkAsk.Receive(dev.name, kind, CompletableDeferred()))) return LinkMsg("err", error = "refused")
                if (!receive(dev, kind, data)) return LinkMsg("err", error = "bad")
                me
            }
            "pull" -> {
                val quiet = kind == LinkKind.Theme || trusted(dev.id)
                if (!quiet && !askPerson(LinkAsk.Give(dev.name, kind, CompletableDeferred()))) return LinkMsg("err", error = "refused")
                val out = build(kind)
                me.copy(kind = kind.id, data = if (dev.secure) seal(out, dev.secret) else out, enc = dev.secure, user = settings.get(Prefs.username))
            }
            "forget" -> {
                removePaired(dev.id)
                addForgotten(dev)
                me
            }
            else -> LinkMsg("err", error = "bad")
        }
    }

    private suspend fun askPerson(q: LinkAsk): Boolean {
        // One question at a time; a second request waits for the first answer
        while (_ask.value != null) delay(300)
        _ask.value = q
        return try {
            withTimeoutOrNull(90_000) { q.answer.await() } ?: false
        } finally {
            if (_ask.value === q) _ask.value = null
        }
    }

    private suspend fun build(kind: LinkKind): String = when (kind) {
        LinkKind.Theme -> BackupService.buildThemeJson()
        LinkKind.Settings -> BackupService.buildBackupJson(BackupOptions(includeApiKey = false, includeSecretKey = false))
        LinkKind.Account -> BackupService.buildBackupJson(BackupOptions())
        LinkKind.History -> withHistory(
            BackupOptions(
                includeApiKey = false, includeSecretKey = false, includeFolders = false, includeThemes = false,
                includeLibrary = false, includeDashboard = false, includeNotifications = false, includeProfiles = false,
                includeScrobbles = true,
            ),
            LAN_ROOM,
        ).orEmpty()
        // Setup is built from the person's choices, see [sendSetup]
        LinkKind.Open, LinkKind.Ring, LinkKind.Text, LinkKind.Setup -> ""
    }

    private suspend fun receive(dev: PairedDevice, kind: LinkKind, data: String): Boolean {
        if (kind != LinkKind.Setup && kind != LinkKind.History) return put(dev, kind, data)
        receiving.value = dev.name
        hold("transfer")
        return try {
            put(dev, kind, data)
        } finally {
            receiving.value = null
            // Left a moment on: the answer to the sender still has to leave
            scope.launch {
                delay(5_000)
                release("transfer")
            }
        }
    }

    private suspend fun put(dev: PairedDevice, kind: LinkKind, data: String): Boolean {
        when (kind) {
            LinkKind.Theme -> {
                BackupService.applyBackupJson(data, restoreApiKey = false, restoreSecretKey = false)
                lastThemeSig = BackupService.themeSignature()
                notices.value = com.sanobld.laststats.core.tx("dev_got_theme", mapOf("name" to dev.name))
            }
            LinkKind.Settings -> {
                BackupService.applyBackupJson(data, restoreApiKey = false, restoreSecretKey = false)
                lastThemeSig = BackupService.themeSignature()
                notices.value = com.sanobld.laststats.core.tx("dev_got_settings", mapOf("name" to dev.name))
            }
            LinkKind.Account -> {
                BackupService.applyBackupJson(data, restoreApiKey = true, restoreSecretKey = true)
                lastThemeSig = BackupService.themeSignature()
                notices.value = com.sanobld.laststats.core.tx("dev_got_account", mapOf("name" to dev.name))
            }
            LinkKind.History -> {
                if (!applyWithHistory(data, account = false)) return false
                notices.value = com.sanobld.laststats.core.tx("dev_got_history", mapOf("name" to dev.name))
            }
            LinkKind.Open -> {
                val parts = data.split('\u001F')
                if (parts.size == 3) {
                    kotlinx.coroutines.withContext(Dispatchers.Main) {
                        com.sanobld.laststats.ui.navigation.DetailLauncher.open(parts[0], parts[1], parts[2])
                    }
                }
            }
            LinkKind.Ring -> ringing.value = dev.name
            LinkKind.Text -> if (data.isNotBlank()) received.value = dev.name to data.take(4000)
            LinkKind.Setup -> {
                if (!applyWithHistory(data, account = true)) return false
                lastThemeSig = BackupService.themeSignature()
                val imported = com.sanobld.laststats.data.local.ImportedPlaysStore.count()
                notices.value = if (imported > 0) com.sanobld.laststats.core.tx("dev_got_account_n", mapOf("name" to dev.name, "n" to imported.toString()))
                else com.sanobld.laststats.core.tx("dev_got_account", mapOf("name" to dev.name))
            }
        }
        return true
    }

    // ── Client side ──────────────────────────────────────────────────────────

    private suspend fun call(host: String, port: Int, msg: LinkMsg, timeoutMs: Long = 120_000): LinkMsg? {
        val sel = selector ?: SelectorManager(Dispatchers.IO)
        val own = sel !== selector
        return try {
            withTimeout(timeoutMs) {
                // An address no route leads to would otherwise hang for minutes
                withTimeout(CONNECT_MS) { aSocket(sel).tcp().connect(InetSocketAddress(host, port)) }.use { s ->
                    val output = s.openWriteChannel(autoFlush = true)
                    val input = s.openReadChannel()
                    output.writeStringUtf8(json.encodeToString(LinkMsg.serializer(), msg) + "\n")
                    val line = input.readUTF8Line(MAX_LINE) ?: return@use null
                    json.decodeFromString(LinkMsg.serializer(), line)
                }
            }
        } catch (e: CancellationException) {
            if (e is kotlinx.coroutines.TimeoutCancellationException) null else throw e
        } catch (_: Throwable) {
            null
        } finally {
            if (own) runCatching { sel.close() }
        }
    }

    /** Result of an action on another device, for the page to show. */
    enum class Result { Ok, Refused, Unreachable, Unprotected, NoRoom }

    /**
     * Pairs with [host]:[port]. [token] is the key of a scanned QR code or a typed link code (no question on
     * the other side, everything encrypted); otherwise [code] is shown here and the other device asks its
     * owner to check it.
     */
    suspend fun pair(host: String, port: Int, token: String = "", code: String = "", joining: Boolean = false): Result {
        val secret = secureHex(24)
        val secure = token.isNotEmpty()
        val r = call(
            host, port,
            LinkMsg(
                "pair", id = deviceId, name = deviceName, platform = PlatformCaps.name, code = code,
                secret = if (secure) seal(secret, token) else secret, enc = secure,
                port = if (joining) serverPort else 0, fresh = joining,
            ),
        ) ?: return Result.Unreachable
        if (!r.ok || r.id.isEmpty()) return Result.Refused
        val dev = PairedDevice(r.id, r.name.take(40), r.platform, secret, host, port, now(), secure)
        updatePaired(dev)
        unforget(r.id)
        // Having scanned its code, what it sends back is expected: no second question here
        if (joining) trustedUntil[r.id] = now() + TRUST_NEW_MS
        // The newest goes last, so [connectQr] finds it
        writePaired(_paired.value.filterNot { it.id == dev.id } + dev)
        if (secure && r.fresh && settings.get(Prefs.username).isNotEmpty()) offer.value = dev
        return Result.Ok
    }

    /**
     * Pairs with the device that shows [code] in "add a device", on the same Wi-Fi. Waits a few seconds for
     * its beacon. Returns the new device, or null with the reason.
     */
    suspend fun pairWithCode(code: String): Pair<Result, PairedDevice?> {
        val clean = cleanCode(code)
        if (clean.length != LINK_CODE_LENGTH) return Result.Refused to null
        hold("code")
        try {
            val tried = mutableSetOf<String>()
            var any = false
            repeat(24) {
                val candidates = _nearby.value.filter { it.adding && it.v >= PROTOCOL && it.id !in tried }
                for (n in candidates) {
                    any = true
                    tried += n.id
                    if (pair(n.host, n.port, token = clean) == Result.Ok) {
                        return Result.Ok to _paired.value.firstOrNull { it.id == n.id }
                    }
                }
                delay(500)
            }
            return (if (any) Result.Refused else Result.Unreachable) to null
        } finally {
            release("code")
        }
    }

    private fun trusted(id: String): Boolean = (trustedUntil[id] ?: 0L) > now()

    /** Where a paired device was last seen: its live beacon first, then the saved address. */
    private fun addressOf(dev: PairedDevice): Pair<String, Int>? {
        val live = _nearby.value.firstOrNull { it.id == dev.id }
        if (live != null) return live.host to live.port
        return if (dev.host.isNotEmpty() && dev.port > 0) dev.host to dev.port else null
    }

    /** Where the last scanned QR code stands; null when nothing is going on. */
    val linking = MutableStateFlow<Linking?>(null)

    /**
     * Connects to the device whose QR code was scanned, trying each of its addresses, then asks what to send
     * it ([offer]). Runs on the link's own scope: leaving the scanner does not stop it.
     */
    fun connectQr(target: QrTarget) {
        if (linking.value is Linking.Trying) return
        linking.value = Linking.Trying(target)
        scope.launch {
            hold("scan")
            try {
                var result = Result.Unreachable
                for (host in target.hosts) {
                    result = pair(host, target.port, token = target.token)
                    if (result != Result.Unreachable) break
                }
                val signedIn = settings.get(Prefs.username).isNotEmpty()
                when {
                    linking.value == null -> return@launch // cancelled by the person
                    result == Result.Ok -> {
                        // Scanning a device's code means wanting to send it something
                        if (signedIn) offer.value = _paired.value.lastOrNull { it.secure && it.host in target.hosts }
                        linking.value = null
                    }
                    result == Result.Unreachable && signedIn && target.relay && DeviceRelay.enabled -> {
                        offer.value = PairedDevice("relay", target.name, "", target.token, secure = true, relay = true)
                        linking.value = null
                    }
                    else -> {
                        val mine = DeviceLinkPlatform.lanAddresses().map { it.substringBeforeLast('.') }.toSet()
                        linking.value = Linking.Failed(target, result == Result.Refused, target.hosts.any { it.substringBeforeLast('.') in mine })
                    }
                }
            } finally {
                release("scan")
            }
        }
    }

    fun isOnline(dev: PairedDevice): Boolean = _nearby.value.any { it.id == dev.id }

    suspend fun push(dev: PairedDevice, kind: LinkKind, quiet: Boolean = false, data: String? = null): Result {
        if (!dev.secure && (kind == LinkKind.Account || kind == LinkKind.Setup)) return Result.Unprotected
        val (host, port) = addressOf(dev) ?: return Result.Unreachable
        val payload = data ?: build(kind)
        val r = call(
            host, port,
            LinkMsg(
                "push", id = deviceId, secret = wireSecret(dev), kind = kind.id, auto = quiet, user = settings.get(Prefs.username),
                data = if (dev.secure) seal(payload, dev.secret) else payload, enc = dev.secure,
            ),
            // A whole history takes a while to send and to put away
            if (kind == LinkKind.Setup || kind == LinkKind.History) 600_000 else 120_000,
        ) ?: return Result.Unreachable
        if (!quiet && r.ok) notices.value = com.sanobld.laststats.core.tx("dev_sent", mapOf("name" to dev.name))
        return if (r.ok) Result.Ok else Result.Refused
    }

    /** The history travels packed in its own field of the backup, see [HistoryPack]. */
    private const val PACKED = "link_history"

    /** The longest packed history a direct transfer takes: one line of [MAX_LINE] bytes, sealed and escaped. */
    private const val LAN_ROOM = 40 * 1024 * 1024

    /** The backup of [options], with the history when ticked. Null when the history cannot fit in [room]. */
    private suspend fun withHistory(options: BackupOptions, room: Int): String? {
        val base = BackupService.buildBackupJson(options.copy(includeScrobbles = false))
        if (!options.includeScrobbles) return base
        val packed = HistoryPack.build(room - base.encodeToByteArray().size * 2) ?: return null
        return JsonObject(json.parseToJsonElement(base).jsonObject + (PACKED to JsonPrimitive(packed))).toString()
    }

    /** Applies a received backup, its packed history and imported files included. */
    private suspend fun applyWithHistory(data: String, account: Boolean): Boolean {
        val root = runCatching { json.parseToJsonElement(data).jsonObject }.getOrNull() ?: return false
        val packed = root[PACKED]?.jsonPrimitive?.content
        val history = packed?.let { HistoryPack.decode(it) ?: return false }
        val backup = if (history == null) data
        else JsonObject(root - PACKED + ("scrobbles" to JsonObject(history.raw.mapValues { JsonPrimitive(it.value) }))).toString()
        val done = BackupService.applyBackupJson(backup, restoreApiKey = account, restoreSecretKey = account, restoreScrobbles = true)
        if (!done.success) return false
        history?.let { HistoryPack.addFiles(it.files) }
        return true
    }

    /** Sends a new device what the person ticked. */
    suspend fun sendSetup(dev: PairedDevice, options: BackupOptions): Result {
        if (!dev.relay) {
            val data = withHistory(options, LAN_ROOM) ?: return Result.NoRoom
            return push(dev, LinkKind.Setup, data = data)
        }
        val data = withHistory(options, DeviceRelay.ROOM) ?: return Result.NoRoom
        val msg = LinkMsg("push", id = deviceId, name = deviceName, platform = PlatformCaps.name, kind = LinkKind.Setup.id, data = data)
        return when (DeviceRelay.send(dev.secret, json.encodeToString(LinkMsg.serializer(), msg))) {
            DeviceRelay.Sent.Ok -> Result.Ok
            DeviceRelay.Sent.Refused -> Result.Refused
            DeviceRelay.Sent.NoRoom -> Result.NoRoom
            DeviceRelay.Sent.NoAnswer -> Result.Unreachable
        }
    }

    /**
     * The relay side of a QR code, for devices that no local network joins. A new device takes what is left for
     * it, under the key of the code it shows or of the one it scanned. A device with an account, while it shows
     * its code, waits for a new device to ask.
     */
    private suspend fun relayLoop() {
        while (currentCoroutineContextActive()) {
            val showing = _linkCode.value.isNotEmpty()
            val key = joinKey.ifEmpty { if (showing) _qrToken.value else "" }
            if (key.isNotEmpty()) {
                if (joinKey.isEmpty() && settings.get(Prefs.username).isNotEmpty()) takeAsk(key) else takeSetup(key)
            }
            delay(DeviceRelay.POLL_MS)
        }
    }

    private suspend fun takeAsk(key: String) {
        val msg = DeviceRelay.takeAsk(key)?.let { runCatching { json.decodeFromString(LinkMsg.serializer(), it.text) }.getOrNull() } ?: return
        if (msg.t == "ask") offer.value = PairedDevice("relay", msg.name.take(40), msg.platform, key, secure = true, relay = true)
    }

    private suspend fun takeSetup(key: String) {
        val left = DeviceRelay.receive(key) ?: return
        val msg = runCatching { json.decodeFromString(LinkMsg.serializer(), left.text) }.getOrNull() ?: return
        if (msg.kind != LinkKind.Setup.id) return
        val from = PairedDevice(msg.id, msg.name.take(40), msg.platform, key, secure = true, relay = true)
        // On the link's own scope: stopping the engine does not leave the account half written
        scope.launch {
            val ok = receive(from, LinkKind.Setup, msg.data)
            DeviceRelay.answer(key, left.id, ok)
            if (ok) _qrToken.value = secureHex(16)
        }.join()
    }

    suspend fun pull(dev: PairedDevice, kind: LinkKind): Result {
        if (!dev.secure && kind == LinkKind.Account) return Result.Unprotected
        val (host, port) = addressOf(dev) ?: return Result.Unreachable
        val r = call(host, port, LinkMsg("pull", id = deviceId, secret = wireSecret(dev), kind = kind.id))
            ?: return Result.Unreachable
        if (!r.ok) return Result.Refused
        // The history of another account would be mixed into this one
        val mine = settings.get(Prefs.username)
        if (kind == LinkKind.History && r.user.isNotEmpty() && mine.isNotEmpty() && !r.user.equals(mine, ignoreCase = true)) {
            return Result.Refused
        }
        val data = if (!dev.secure) r.data else (if (r.enc) open(r.data, dev.secret) else null) ?: return Result.Refused
        return if (receive(dev, kind, data)) Result.Ok else Result.Refused
    }

    /** Opens an artist, album or track page on [dev]. */
    suspend fun openOn(dev: PairedDevice, type: String, name: String, artist: String): Result =
        push(dev, LinkKind.Open, data = listOf(type, name, artist).joinToString("\u001F"))

    /** Makes [dev] ring, to find it. */
    suspend fun ring(dev: PairedDevice): Result = push(dev, LinkKind.Ring, quiet = true, data = "1")

    /** Sends a link or text to [dev]'s clipboard. */
    suspend fun sendText(dev: PairedDevice, text: String): Result = push(dev, LinkKind.Text, data = text.take(4000))

    suspend fun forget(dev: PairedDevice) {
        addressOf(dev)?.let { (h, p) -> call(h, p, LinkMsg("forget", id = deviceId, secret = wireSecret(dev), kind = "theme"), 5_000) }
        removePaired(dev.id)
        addForgotten(dev)
    }

    /** Removes a forgotten device from the list for good. */
    fun clearForgotten(id: String) = writeForgotten(_forgotten.value.filterNot { it.id == id })

    private suspend fun pushThemeToAll() {
        for (dev in _paired.value) if (isOnline(dev)) push(dev, LinkKind.Theme, quiet = true)
    }

    // ── QR code ──────────────────────────────────────────────────────────────

    /** Text of the QR code that lets another device pair with this one, or null when there is no network. */
    suspend fun qrPayload(): String? {
        val hosts = localIps()
        if (hosts.isEmpty() && !DeviceRelay.enabled) return null
        if (serverPort <= 0) return null
        if (_qrToken.value.isEmpty()) _qrToken.value = secureHex(16)
        val more = hosts.drop(1).take(3).joinToString(",")
        return "laststats://link?v=$PROTOCOL&h=${hosts.firstOrNull() ?: "0.0.0.0"}&p=$serverPort&k=${_qrToken.value}&n=${encode(deviceName)}" +
            (if (more.isNotEmpty()) "&a=$more" else "") + (if (DeviceRelay.enabled) "&r=1" else "")
    }

    /** [relay]: the device also watches the relay, for when no local network leads to it. */
    class QrTarget(val hosts: List<String>, val port: Int, val token: String, val name: String, val relay: Boolean = false)

    fun parseQr(raw: String): QrTarget? {
        if (!raw.startsWith("laststats://link?")) return null
        val q = raw.substringAfter('?').split('&').associate { it.substringBefore('=') to it.substringAfter('=', "") }
        val h = q["h"].orEmpty()
        val p = q["p"]?.toIntOrNull() ?: return null
        val k = q["k"].orEmpty()
        if ((q["v"]?.toIntOrNull() ?: 1) < PROTOCOL) return null
        if (h.isEmpty() || k.isEmpty()) return null
        val hosts = (listOf(h) + q["a"].orEmpty().split(',')).filter { it.isNotEmpty() }.distinct()
        return QrTarget(hosts, p, k, decode(q["n"].orEmpty()), q["r"] == "1")
    }

    /**
     * The addresses of this device on local networks. First the one a datagram would leave from (nothing is
     * sent), which is the real network card, unless a VPN takes that route.
     */
    suspend fun localIps(): List<String> {
        val cards = DeviceLinkPlatform.lanAddresses()
        val sel = selector
        val route = if (sel == null) null else try {
            aSocket(sel).udp().connect(InetSocketAddress("8.8.8.8", 53)).use { s ->
                (s.localAddress as? InetSocketAddress)?.hostname?.takeIf { it != "0.0.0.0" && !it.startsWith("127.") }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            null
        }
        // Some phones have no route (no mobile data, IPv6 only) while their Wi-Fi works: the cards still answer
        return if (route != null && (cards.isEmpty() || route in cards)) (listOf(route) + cards).distinct() else cards
    }

    // ── Storage ──────────────────────────────────────────────────────────────

    private fun readPaired(): List<PairedDevice> = runCatching {
        json.decodeFromString(ListSerializer(PairedDevice.serializer()), settings.get(pairedPref).ifEmpty { "[]" })
    }.getOrDefault(emptyList())

    private fun writePaired(list: List<PairedDevice>) {
        _paired.value = list
        settings.put(pairedPref, json.encodeToString(ListSerializer(PairedDevice.serializer()), list))
    }

    private fun updatePaired(dev: PairedDevice) {
        val list = _paired.value
        val i = list.indexOfFirst { it.id == dev.id }
        writePaired(if (i < 0) list + dev else list.toMutableList().also { it[i] = dev })
    }

    private fun removePaired(id: String) = writePaired(_paired.value.filterNot { it.id == id })

    private fun readForgotten(): List<ForgottenDevice> = runCatching {
        json.decodeFromString(ListSerializer(ForgottenDevice.serializer()), settings.get(forgottenPref).ifEmpty { "[]" })
    }.getOrDefault(emptyList())

    private fun writeForgotten(list: List<ForgottenDevice>) {
        _forgotten.value = list
        settings.put(forgottenPref, json.encodeToString(ListSerializer(ForgottenDevice.serializer()), list))
    }

    private fun addForgotten(dev: PairedDevice) =
        writeForgotten((listOf(ForgottenDevice(dev.id, dev.name, dev.platform, now())) + _forgotten.value.filterNot { it.id == dev.id }).take(20))

    private fun unforget(id: String) {
        if (_forgotten.value.any { it.id == id }) writeForgotten(_forgotten.value.filterNot { it.id == id })
    }

    /** Digits compared by eye when pairing a nearby device. */
    fun newCode(): String = Random.nextInt(0, 1_000_000).toString().padStart(6, '0')

    private fun newLinkCode(): String =
        SyncCryptoPlatform.random(LINK_CODE_LENGTH).map { CODE_LETTERS[(it.toInt() and 0xFF) % CODE_LETTERS.length] }.joinToString("")

    /** What was typed, as a link code: capitals, without spaces or the characters codes never hold. */
    fun cleanCode(text: String): String = text.uppercase().filter { it in CODE_LETTERS }.take(LINK_CODE_LENGTH)

    private fun secureHex(bytes: Int): String = hex(SyncCryptoPlatform.random(bytes))

    private fun hex(bytes: ByteArray): String = bytes.joinToString("") { (it.toInt() and 0xFF).toString(16).padStart(2, '0') }

    /** What proves who sends: on an encrypted pairing a value derived from the secret, never the secret. */
    private fun wireSecret(dev: PairedDevice): String =
        if (!dev.secure) dev.secret
        else hex(SyncCryptoPlatform.hmacSha256(dev.secret.encodeToByteArray(), "laststats-auth".encodeToByteArray()))

    @OptIn(ExperimentalEncodingApi::class)
    private fun seal(text: String, key: String): String = Base64.encode(SyncCrypto.encrypt(text.encodeToByteArray(), key))

    /** Null when [key] is not the one it was sealed with, or the text was changed on the way. */
    @OptIn(ExperimentalEncodingApi::class)
    private fun open(sealed: String, key: String): String? =
        runCatching { SyncCrypto.decrypt(Base64.decode(sealed), key)?.decodeToString() }.getOrNull()

    private fun now() = Clock.System.now().toEpochMilliseconds()

    private fun randomHex(bytes: Int): String = hex(Random.nextBytes(bytes))

    private fun encode(s: String): String = buildString {
        for (b in s.encodeToByteArray()) {
            val c = b.toInt() and 0xFF
            if (c.toChar().isLetterOrDigit() && c < 128) append(c.toChar()) else append('%').append(c.toString(16).padStart(2, '0').uppercase())
        }
    }

    private fun decode(s: String): String {
        val out = ArrayList<Byte>()
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '%' && i + 2 < s.length) {
                out.add(s.substring(i + 1, i + 3).toInt(16).toByte()); i += 3
            } else {
                out.addAll(c.toString().encodeToByteArray().toList()); i++
            }
        }
        return out.toByteArray().decodeToString()
    }

    private suspend fun currentCoroutineContextActive(): Boolean = kotlinx.coroutines.currentCoroutineContext().isActive
}

/** Platform parts of the device link. */
expect object DeviceLinkPlatform {
    /** A readable name for this device ("Pixel 8", "MacBook"...). */
    fun defaultName(): String

    /** Lets broadcasts in (Android drops them otherwise). Returns the release. */
    fun acquireMulticast(): () -> Unit

    /** Bluetooth "meet" radio, or null when this platform has none. */
    val radio: NearbyRadio?

    /** This device's IPv4 addresses on local networks, the likeliest first. Empty when it can't tell. */
    fun lanAddresses(): List<String>
}

/** Finds people around over Bluetooth Low Energy while meet mode is on. */
interface NearbyRadio {
    /** Announces [username] and reports every name heard. */
    fun start(username: String, onFound: (String) -> Unit)

    fun stop()
}

/** Asks for the Bluetooth permissions of meet mode (Android). The callback gets true when the radio can run. */
@androidx.compose.runtime.Composable
expect fun rememberRadioPermission(): ((Boolean) -> Unit) -> Unit
