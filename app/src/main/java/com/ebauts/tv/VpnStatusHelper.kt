package com.ebauts.tv

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

/**
 * Detects whether the device currently has an active VPN connection, and
 * can hand off to Android's own VPN settings screen so the user can
 * connect their own VPN provider.
 *
 * This does NOT implement a VPN tunnel itself and cannot take control of
 * the device or other apps — it only reads the system's current network
 * state, which is all a regular app is able to do.
 */
object VpnStatusHelper {

    fun isVpnActive(context: Context): Boolean {
        val connectivityManager =
            context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return false

        val network = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false

        return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
    }

    /** Opens the system's VPN settings screen so the user can connect a VPN of their choice. */
    fun openSystemVpnSettings(context: Context) {
        val intent = Intent("android.net.vpn.SETTINGS")
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}
