package org.jellyfin.androidtv.util

/**
 * Compares two DUNE version names, such as 0.1.2, v0.1.10 or CI's test-build versions like 0.1.3-dev.4, the way
 * semantic versioning does. The numbers are compared one by one (so 0.1.10 is newer than 0.1.9), and a version with
 * a pre-release part (anything after "-") is older than the same version without one, so 0.1.3-dev.4 comes after
 * the release 0.1.2 and before the release 0.1.3. Pre-release parts are compared part by part, numbers as numbers.
 * A leading "v" and build metadata (anything after "+") are ignored.
 *
 * @return a negative number if [a] is older than [b], 0 if both are the same version, a positive number if [a] is newer
 */
fun compareAppVersions(a: String, b: String): Int {
	val (numbersA, preReleaseA) = splitVersion(a)
	val (numbersB, preReleaseB) = splitVersion(b)

	for (i in 0 until maxOf(numbersA.size, numbersB.size)) {
		val result = numbersA.getOrElse(i) { 0 }.compareTo(numbersB.getOrElse(i) { 0 })
		if (result != 0) return result
	}

	return when {
		preReleaseA == null && preReleaseB == null -> 0
		// A release is newer than its own pre-releases and test builds
		preReleaseA == null -> 1
		preReleaseB == null -> -1
		else -> comparePreReleases(preReleaseA, preReleaseB)
	}
}

private fun splitVersion(version: String): Pair<List<Int>, String?> {
	val name = version.trim().trimStart('v', 'V').substringBefore('+')
	val numbers = name.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
	val preRelease = name.substringAfter('-', missingDelimiterValue = "").takeIf { it.isNotEmpty() }
	return numbers to preRelease
}

private fun comparePreReleases(a: String, b: String): Int {
	val partsA = a.split('.')
	val partsB = b.split('.')

	for (i in 0 until minOf(partsA.size, partsB.size)) {
		val numberA = partsA[i].toIntOrNull()
		val numberB = partsB[i].toIntOrNull()
		val result = when {
			numberA != null && numberB != null -> numberA.compareTo(numberB)
			// Numbers come before words, as in semantic versioning
			numberA != null -> -1
			numberB != null -> 1
			else -> partsA[i].compareTo(partsB[i])
		}
		if (result != 0) return result
	}

	return partsA.size.compareTo(partsB.size)
}
