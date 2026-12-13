package org.jellyfin.androidtv.ui.playback.overlay

/**
 * Where the trickplay thumbnail of a moment of a video is: the server puts the thumbnails side by side in tile
 * images, [index] is the tile image and [x] and [y] the top left corner of the thumbnail in it, in pixels.
 */
data class TrickplayTile(
	val index: Int,
	val x: Int,
	val y: Int,
)

/**
 * Finds the thumbnail that shows [positionMs].
 *
 * @param interval the time between two thumbnails, in milliseconds
 * @param columns how many thumbnails a tile image has side by side
 * @param rows how many rows of thumbnails a tile image has
 * @param width the width of a thumbnail, in pixels
 * @param height the height of a thumbnail, in pixels
 */
fun trickplayTile(
	positionMs: Long,
	interval: Int,
	columns: Int,
	rows: Int,
	width: Int,
	height: Int,
): TrickplayTile {
	val thumbnail = positionMs.coerceAtLeast(0).floorDiv(interval.coerceAtLeast(1)).toInt()
	val perImage = (columns * rows).coerceAtLeast(1)
	val offset = thumbnail % perImage
	val safeColumns = columns.coerceAtLeast(1)

	return TrickplayTile(
		index = thumbnail / perImage,
		x = (offset % safeColumns) * width,
		y = (offset / safeColumns) * height,
	)
}
