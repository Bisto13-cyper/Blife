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

enum class IdeaStatus { IDEA, PLANNED, STARTED, DONE, PARKED }

/**
 * One-line ideas are captured in a breath and live as a title; to-do ideas are a
 * checklist of tasks; full ideas open into the shared document page. Promoting one
 * to another changes only this field — the row, its id, group, tags and (from
 * Phase 7) its relationships are the same idea throughout. Stored by name in the
 * existing TEXT column, so TODO needed no schema change; to-do lists made before
 * it existed are FULL rows whose page is only checklist lines (see IdeaInterfaces).
 */
enum class IdeaKind { ONE_LINE, TODO, FULL }

enum class GoalStatus { OPEN, DONE, DROPPED }

/** Which roadmap phase a block belongs to, so the app can be honest about what exists. */
enum class BlockPhase { PHASE_1, PHASE_2, PHASE_3, PHASE_4, PHASE_5, LATER }
