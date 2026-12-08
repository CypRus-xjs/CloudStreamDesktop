package android.net

/**
 * JVM stand-in for Android's `android.net.ConnectivityManager`.
 *
 * Extensions often gate network calls on connectivity, and the class reference
 * alone is resolved at load time (`NoClassDefFoundError:
 * android/net/ConnectivityManager` was observed for Ultima). A desktop install
 * always has a network, so this reports "connected" without pretending to know
 * the transport.
 */
class ConnectivityManager {

    companion object {
        const val TYPE_MOBILE = 0
        const val TYPE_WIFI = 1
        const val TYPE_WIMAX = 6
        const val TYPE_ETHERNET = 9
    }

    fun getActiveNetworkInfo(): NetworkInfo = NetworkInfo()

    fun getNetworkInfo(networkType: Int): NetworkInfo = NetworkInfo()

    fun isActiveNetworkMetered(): Boolean = false

    fun isDefaultNetworkActive(): Boolean = true

    fun getActiveNetwork(): Network? = null

    fun getAllNetworks(): Array<Network> = emptyArray()
}

/** Minimal counterpart of Android's NetworkInfo; always reports a connection. */
class NetworkInfo {
    fun isAvailable(): Boolean = true
    fun isConnected(): Boolean = true
    fun isConnectedOrConnecting(): Boolean = true
    fun isRoaming(): Boolean = false
    fun getType(): Int = ConnectivityManager.TYPE_WIFI
    fun getTypeName(): String = "WIFI"
    fun getState(): State = State.CONNECTED
    fun getDetailedState(): DetailedState = DetailedState.CONNECTED

    enum class State { CONNECTED, CONNECTING, DISCONNECTED, DISCONNECTING, SUSPENDED, UNKNOWN }

    enum class DetailedState { CONNECTED, CONNECTING, DISCONNECTED, DISCONNECTING, IDLE, SCANNING, SUSPENDED, UNKNOWN }
}

/** Placeholder for android.net.Network; instances are never handed out. */
class Network
