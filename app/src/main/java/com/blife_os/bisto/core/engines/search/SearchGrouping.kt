package com.blife_os.bisto.core.engines.search

/**
 * Search presentation engine (G3): grouping and kind-filtering of
 * global results, independent of where hits came from. Filter here is
 * result-kind filtering; section Filter (inside a section) stays a
 * different concept, as settled.
 */
data class SearchGroup<K, T>(val kind: K, val items: List<T>)

/** Groups hits by kind, keeping first-appearance order of kinds. */
fun <K, T> groupSearchHits(
    hits: List<T>,
    kindOf: (T) -> K
): List<SearchGroup<K, T>> {
    val groups = LinkedHashMap<K, MutableList<T>>()
    hits.forEach { hit -> groups.getOrPut(kindOf(hit)) { mutableListOf() }.add(hit) }
    return groups.map { (kind, items) -> SearchGroup(kind, items) }
}

/** Empty selection means "all kinds". */
fun <K, T> filterSearchHits(
    hits: List<T>,
    selectedKinds: Set<K>,
    kindOf: (T) -> K
): List<T> =
    if (selectedKinds.isEmpty()) hits
    else hits.filter { kindOf(it) in selectedKinds }

/**
 * Interface hook for Search Highlights Slot (lands with Main in G5):
 * given a result's section, the shell will highlight its Main slot.
 * Defined now so search results carry their section from day one.
 */
fun interface SlotHighlighter {
    fun highlightSection(sectionId: String)
}
