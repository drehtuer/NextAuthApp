package de.drehtuer.nextauth.domain.vault

import java.util.UUID
import kotlin.time.Instant

/** Joins the folders of both sides into one tree. The recycle [bin] is always part of it. */
internal class FolderMerge(private val sides: List<MergeSide>, private val bin: UUID?) {
    private class Place(val parent: UUID, val moved: Instant, val previousFolder: UUID?)

    private val topLevel = sides.first().tree.topLevel

    /** Each folder that remains, with its version from every side that has it. */
    private val versions: Map<UUID, List<VaultFolder>> = sides.flatMap { side -> side.vault.folders }
        .groupBy { it.id }
        .filter { (id, folders) -> id == topLevel || id == bin || !isDeleted(id, folders) }

    fun merge(): List<VaultFolder> {
        val places = findPlaces()
        return versions.map { (id, folders) ->
            val place = places[id]
            // Of equal versions, this is the one of the server.
            folders.maxWith(compareBy({ it.modified }, { it.name })).copy(
                parent = place?.parent,
                created = folders.minOf { it.created },
                moved = place?.moved ?: folders.maxOf { it.moved },
                previousFolder = place?.previousFolder,
            )
        }
    }

    private fun isDeleted(id: UUID, folders: List<VaultFolder>): Boolean {
        val lastChange = folders.maxOf { maxOf(it.modified, it.moved) }
        return sides.any { it.hasDeleted(id, lastChange) }
    }

    /** The place of every folder except the top level. The last move decides, unless that leads to a circle. */
    private fun findPlaces(): Map<UUID, Place> {
        val choices = (versions - topLevel).mapValues { (_, folders) ->
            folders.map(::placeOf).sortedWith(PLACE_ORDER.reversed())
        }
        val places = choices.mapValuesTo(mutableMapOf()) { (_, places) -> places.first() }
        val undone = mutableSetOf<UUID>()
        while (true) {
            val circle = findCircle(places) ?: return places
            val moves = circle.filter { it !in undone && choices.getValue(it).map(Place::parent).distinct().size > 1 }
            // A circle always contains a move that only one side has made, because both sides are trees.
            val oldest = moves.ifEmpty { circle }.minWith(compareBy({ places.getValue(it).moved }, { it }))
            val undoneMove = places.getValue(oldest)
            val before = if (moves.isEmpty()) topLevel else choices.getValue(oldest).last().parent
            // It keeps the time of the undone move. An older time would let changes win that have already lost.
            places[oldest] = Place(before, undoneMove.moved, undoneMove.previousFolder)
            undone += oldest
        }
    }

    private fun placeOf(folder: VaultFolder) =
        Place(folder.parent?.takeIf { it in versions } ?: topLevel, folder.moved, folder.previousFolder)

    private fun findCircle(places: Map<UUID, Place>): List<UUID>? = places.keys.sorted().firstNotNullOfOrNull { start ->
        val path = mutableListOf(start)
        var parent = places[start]?.parent
        while (parent != null && parent !in path) {
            path += parent
            parent = places[parent]?.parent
        }
        path.takeIf { parent == start }
    }

    private companion object {
        val PLACE_ORDER: Comparator<Place> = compareBy({ it.moved }, { it.parent }, { it.previousFolder })
    }
}
