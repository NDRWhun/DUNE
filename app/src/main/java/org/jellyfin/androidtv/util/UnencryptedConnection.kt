package org.jellyfin.androidtv.util

import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.URI
import java.net.URISyntaxException
import java.net.UnknownHostException

object UnencryptedConnection {
	/**
	 * Whether the connection to the server at [address] is unencrypted and goes over the internet: the address uses
	 * http, and its host has an address outside the local network. A host that can't be resolved counts as local.
	 *
	 * Looks up the host with [resolve], so call it off the main thread.
	 */
	fun isOverInternet(
		address: String,
		resolve: (host: String) -> Array<InetAddress> = InetAddress::getAllByName,
	): Boolean {
		val uri = try {
			URI(address.trim())
		} catch (_: URISyntaxException) {
			return false
		}
		if (!uri.scheme.equals("http", ignoreCase = true)) return false

		val host = uri.host?.removeSurrounding("[", "]")?.ifBlank { null } ?: return false
		val addresses = try {
			resolve(host)
		} catch (_: UnknownHostException) {
			return false
		} catch (_: SecurityException) {
			return false
		}

		return addresses.any { !isLocal(it) }
	}

	/**
	 * Whether [address] is on the local network: loopback, link-local, private (10/8, 172.16/12, 192.168/16, fc00::/7)
	 * or in the shared address space (100.64/10).
	 */
	fun isLocal(address: InetAddress): Boolean {
		if (address.isLoopbackAddress || address.isLinkLocalAddress || address.isSiteLocalAddress || address.isAnyLocalAddress) {
			return true
		}

		val bytes = address.address
		return when (address) {
			is Inet4Address -> (bytes[0].toInt() and 0xff) == 100 && (bytes[1].toInt() and 0xc0) == 64
			is Inet6Address -> (bytes[0].toInt() and 0xfe) == 0xfc
			else -> false
		}
	}
}
