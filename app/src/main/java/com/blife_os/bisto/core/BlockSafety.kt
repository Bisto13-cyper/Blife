package com.blife_os.bisto.core

/**
 * The one rule that protects written words from the machinery.
 *
 * A page's text is a derived copy of its blocks, which means every sync is a chance to write the
 * wrong thing over something real. The dangerous case is a block list that is empty because it was
 * never loaded, or because something went wrong: joined up, that reads as a blank page. A blank page
 * costs a minute to write again; a note that emptied itself costs the note.
 */
object BlockSafety {

    /** True when [joinedFromBlocks] may replace [storedText]. */
    fun mayReplaceText(storedText: String, joinedFromBlocks: String): Boolean =
        !(joinedFromBlocks.isEmpty() && storedText.isNotEmpty())
}
