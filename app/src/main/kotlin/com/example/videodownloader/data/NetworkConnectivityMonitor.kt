package com.example.videodownloader.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import java.io.EOFException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class NetworkTransportStatus {
  UNMETERED_WIFI,
  METERED_OR_MOBILE,
  OFFLINE,
}

interface NetworkConnectivityMonitor {
  val status: StateFlow<NetworkTransportStatus>
}

/** Observes active Android network transport to distinguish unmetered Wi-Fi from cellular/metered links. */
class AndroidNetworkConnectivityMonitor(
  context: Context,
) : NetworkConnectivityMonitor {
  private val connectivityManager =
    context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

  private val _status = MutableStateFlow(readCurrentStatus())
  override val status: StateFlow<NetworkTransportStatus> = _status.asStateFlow()

  private val callback =
    object : ConnectivityManager.NetworkCallback() {
      override fun onAvailable(network: Network) {
        updateStatusFromCapabilities(
          runCatching { connectivityManager?.getNetworkCapabilities(network) }.getOrNull(),
        )
      }

      override fun onCapabilitiesChanged(
        network: Network,
        networkCapabilities: NetworkCapabilities,
      ) {
        updateStatusFromCapabilities(networkCapabilities)
      }

      override fun onLost(network: Network) {
        val active = runCatching { connectivityManager?.activeNetwork }.getOrNull()
        if (active == null || active == network) {
          _status.value = NetworkTransportStatus.OFFLINE
        } else {
          updateStatus()
        }
      }

      override fun onUnavailable() {
        _status.value = NetworkTransportStatus.OFFLINE
      }
    }

  init {
    runCatching {
      connectivityManager?.registerDefaultNetworkCallback(callback)
    }
  }

  fun unregister() {
    runCatching { connectivityManager?.unregisterNetworkCallback(callback) }
  }

  private fun updateStatus() {
    _status.value = readCurrentStatus()
  }

  private fun updateStatusFromCapabilities(caps: NetworkCapabilities?) {
    if (caps == null) {
      updateStatus()
      return
    }
    _status.value = evaluateCapabilities(caps)
  }

  private fun readCurrentStatus(): NetworkTransportStatus {
    val cm = connectivityManager ?: return NetworkTransportStatus.OFFLINE
    val network = cm.activeNetwork ?: return NetworkTransportStatus.OFFLINE
    val caps = cm.getNetworkCapabilities(network) ?: return NetworkTransportStatus.OFFLINE
    return evaluateCapabilities(caps)
  }

  private fun evaluateCapabilities(caps: NetworkCapabilities): NetworkTransportStatus {
    val cm = connectivityManager ?: return NetworkTransportStatus.OFFLINE
    if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
      return NetworkTransportStatus.OFFLINE
    }
    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M &&
      !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    ) {
      return NetworkTransportStatus.OFFLINE
    }
    val isCellular = caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
    val isVpn = caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
    val isWifiOrEthernet =
      caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
        caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    val isUnmetered =
      caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) || !cm.isActiveNetworkMetered

    return if (!isCellular && (isWifiOrEthernet || isVpn) && isUnmetered) {
      NetworkTransportStatus.UNMETERED_WIFI
    } else {
      NetworkTransportStatus.METERED_OR_MOBILE
    }
  }
}

private val PERMANENT_FAILURE_MARKERS =
  listOf(
    "unsupported url",
    "unable to extract",
    "no video formats found",
    "video unavailable",
    "private video",
    "http error 401",
    "http error 403",
    "403: forbidden",
    "http error 404",
    "404: not found",
    "sign in to confirm",
    "not a bot",
    "no space left",
    "enospc",
    "permission denied",
  )

private val TRANSIENT_FAILURE_MARKERS =
  listOf(
    "timed out",
    "timeout",
    "connection reset",
    "connection aborted",
    "connection refused",
    "broken pipe",
    "network is unreachable",
    "failed to resolve",
    "temporary failure",
    "unable to download video data",
    "incomplete read",
    "http error 429",
    "http error 500",
    "http error 502",
    "http error 503",
    "http error 504",
    "internal server error",
    "bad gateway",
    "service unavailable",
    "gateway timeout",
    "no route to host",
    "connection lost",
    "recvfrom failed",
    "eof occurred",
    "urlopen error",
    "remotedisconnected",
    "chunkedencodingerror",
    "connectionerror",
    "connection closed",
    "software caused connection abort",
    "ssl",
  )

/** Returns true when [error] looks like a temporary network drop worth retrying via `--continue` / `Range`. */
fun isTransientDownloadError(error: Throwable): Boolean {
  val chain = generateSequence(error) { it.cause }.take(6).toList()
  if (chain.any { it is DownloadPausedException || it is CancellationException }) {
    return false
  }

  val messages = chain.mapNotNull { it.message?.lowercase() }
  if (messages.any { msg -> PERMANENT_FAILURE_MARKERS.any { marker -> msg.contains(marker) } }) {
    return false
  }

  if (
    chain.any {
      it is SocketTimeoutException ||
        it is UnknownHostException ||
        it is ConnectException ||
        it is SocketException ||
        it is SSLException ||
        it is EOFException ||
        it is InterruptedIOException
    }
  ) {
    return true
  }

  return messages.any { msg -> TRANSIENT_FAILURE_MARKERS.any { marker -> msg.contains(marker) } }
}

/** Exponential backoff delay in milliseconds for transient network retries (1→3s, 2→8s, 3→18s). */
fun defaultRetryBackoffDelayMs(attempt: Int): Long =
  when (attempt.coerceAtLeast(1)) {
    1 -> 3_000L
    2 -> 8_000L
    else -> 18_000L
  }
