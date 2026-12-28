package com.example.videodownloader.ui.network

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Persists user-configured SMB and WebDAV network media servers in app-private preferences. */
class NetworkServerStore(context: Context) {
  private val prefs =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  fun loadServers(): List<NetworkServerConfig> {
    val raw = prefs.getString(KEY_SERVERS_JSON, null) ?: return emptyList()
    return runCatching {
      val arr = JSONArray(raw)
      buildList {
        for (i in 0 until arr.length()) {
          val obj = arr.optJSONObject(i) ?: continue
          val protocol =
            runCatching { NetworkProtocol.valueOf(obj.optString("protocol")) }
              .getOrDefault(NetworkProtocol.SMB)
          val host = obj.optString("host").trim()
          if (host.isEmpty()) continue
          add(
            NetworkServerConfig(
              id = obj.optString("id").ifBlank { "${protocol.name}_$i" },
              name = obj.optString("name").ifBlank { host },
              protocol = protocol,
              host = host,
              port = obj.optInt("port", protocol.defaultPort),
              shareOrPath = obj.optString("shareOrPath"),
              username = obj.optString("username"),
              password = obj.optString("password"),
              useHttps = obj.optBoolean("useHttps", protocol == NetworkProtocol.WEBDAV),
            ),
          )
        }
      }
    }.getOrDefault(emptyList())
  }

  fun saveServers(servers: List<NetworkServerConfig>) {
    val arr = JSONArray()
    servers.forEach { s ->
      arr.put(
        JSONObject()
          .put("id", s.id)
          .put("name", s.name)
          .put("protocol", s.protocol.name)
          .put("host", s.host)
          .put("port", s.port)
          .put("shareOrPath", s.shareOrPath)
          .put("username", s.username)
          .put("password", s.password)
          .put("useHttps", s.useHttps),
      )
    }
    prefs.edit().putString(KEY_SERVERS_JSON, arr.toString()).apply()
  }

  fun upsertServer(config: NetworkServerConfig): List<NetworkServerConfig> {
    val existing = loadServers().toMutableList()
    val idx = existing.indexOfFirst { it.id == config.id }
    if (idx >= 0) {
      existing[idx] = config
    } else {
      existing += config
    }
    saveServers(existing)
    return existing
  }

  fun deleteServer(serverId: String): List<NetworkServerConfig> {
    val updated = loadServers().filterNot { it.id == serverId }
    saveServers(updated)
    return updated
  }

  companion object {
    private const val PREFS_NAME = "network_media_servers"
    private const val KEY_SERVERS_JSON = "servers_json"
  }
}
