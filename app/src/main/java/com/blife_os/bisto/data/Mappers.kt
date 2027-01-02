package com.blife_os.bisto.data

import com.blife_os.bisto.core.model.CycleState
import com.blife_os.bisto.core.model.Priority
import com.blife_os.bisto.core.model.RecurrenceCodec
import com.blife_os.bisto.core.model.RecurrenceSpec
import com.blife_os.bisto.core.model.RecurrenceType
import com.blife_os.bisto.core.model.TaskKind
import com.blife_os.bisto.core.model.TaskLike
import com.blife_os.bisto.core.model.defaultMissedPolicy
import com.blife_os.bisto.data.entity.CycleStateEntity
import com.blife_os.bisto.data.entity.RecurrenceRuleEntity
import com.blife_os.bisto.data.entity.TaskEntity

/** A rule with no settings: used for a plain task that never repeats. */
fun defaultSpecFor(kind: TaskKind): RecurrenceSpec =
    RecurrenceSpec(type = RecurrenceType.NONE, missedPolicy = defaultMissedPolicy(kind))

fun RecurrenceRuleEntity.toSpec(): RecurrenceSpec = RecurrenceSpec(
    type = type,
    weekdays = RecurrenceCodec.decodeWeekdays(weekdays),
    steps = RecurrenceCodec.decodeSteps(steps),
    anchorDate = anchorDate,
    missedPolicy = missedPolicy,
    askWhyNotTodayAfter = askWhyNotTodayAfter
)

fun specToRule(
    spec: RecurrenceSpec,
    title: String,
    notes: String = "",
    kind: TaskKind = TaskKind.TASK,
    priority: Priority = Priority.NORMAL,
    projectId: Long? = null,
    active: Boolean = true,
    id: Long = 0L
): RecurrenceRuleEntity = RecurrenceRuleEntity(
    id = id,
    title = title,
    notes = notes,
    kind = kind,
    priority = priority,
    type = spec.type,
    weekdays = RecurrenceCodec.encodeWeekdays(spec.weekdays),
    steps = RecurrenceCodec.encodeSteps(spec.steps),
    anchorDate = spec.anchorDate,
    missedPolicy = spec.missedPolicy,
    askWhyNotTodayAfter = spec.askWhyNotTodayAfter,
    projectId = projectId,
    active = active
)

fun TaskEntity.toTaskLike(spec: RecurrenceSpec): TaskLike = TaskLike(
    id = id,
    title = title,
    date = date,
    status = status,
    kind = kind,
    rolloverCount = rolloverCount,
    pinned = pinned,
    recurrence = spec
)

fun CycleStateEntity.toCycleState(): CycleState =
    CycleState(currentStepIndex = currentStepIndex, startedAt = startedAt)

fun CycleState.toEntity(ruleId: Long, updatedAt: Long = System.currentTimeMillis()): CycleStateEntity =
    CycleStateEntity(
        ruleId = ruleId,
        currentStepIndex = currentStepIndex,
        startedAt = startedAt,
        updatedAt = updatedAt
    )
