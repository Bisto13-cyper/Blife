package com.blife_os.bisto.core.model

/** The blocks of the Life OS plan, in the order they appear on the Blocks screen. */
enum class BlockId {
    SLEEP,
    PLANNER,
    PROJECTS,
    QUICK_NOTES,
    IDEAS,
    EXPENSES,
    TIME_TRACKING,
    ACHIEVEMENTS,
    VAULT
}

enum class ProjectStatus { ACTIVE, PAUSED, DONE }

enum class IdeaStatus { IDEA, PLANNED, STARTED, PARKED }

enum class GoalStatus { OPEN, DONE, DROPPED }

/** Which roadmap phase a block belongs to, so the app can be honest about what exists. */
enum class BlockPhase { PHASE_1, PHASE_2, PHASE_3, PHASE_4, PHASE_5, LATER }
