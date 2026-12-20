package com.blife_os.bisto.core

/**
 * The four states a project step can be in, in the order a tap walks through them. It is the same
 * idea as a task checkbox, with two more answers than done and not done: a step can be wrong, and
 * a step can be put on hold.
 */
enum class StepState {
    /** Nothing said about it yet. */
    NONE,
    /** Done, and it went right. */
    DONE,
    /** Tried, and it went wrong. */
    WRONG,
    /** Set aside for now. */
    PAUSED;

    fun next(): StepState = when (this) {
        NONE -> DONE
        DONE -> WRONG
        WRONG -> PAUSED
        PAUSED -> NONE
    }

    companion object {
        fun fromName(name: String?): StepState =
            entries.firstOrNull { it.name == name } ?: NONE
    }
}
