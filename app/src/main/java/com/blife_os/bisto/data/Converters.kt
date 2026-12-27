package com.blife_os.bisto.data

import androidx.room.TypeConverter
import com.blife_os.bisto.core.model.GoalStatus
import com.blife_os.bisto.core.model.IdeaKind
import com.blife_os.bisto.core.model.IdeaStatus
import com.blife_os.bisto.core.model.MissedPolicy
import com.blife_os.bisto.core.model.Priority
import com.blife_os.bisto.core.model.ProjectStatus
import com.blife_os.bisto.core.model.RecurrenceType
import com.blife_os.bisto.core.model.TaskKind
import com.blife_os.bisto.core.model.TaskStatus
import java.time.LocalDate

/**
 * Dates are stored as ISO text and enums by name, so the database stays readable
 * with any SQLite browser and a migration never has to guess what an integer meant.
 */
class Converters {

    @TypeConverter
    fun dateToString(value: LocalDate?): String? = value?.toString()

    @TypeConverter
    fun stringToDate(value: String?): LocalDate? = value?.let { LocalDate.parse(it) }

    @TypeConverter
    fun priorityToString(value: Priority): String = value.name

    @TypeConverter
    fun stringToPriority(value: String): Priority = runCatching { Priority.valueOf(value) }.getOrDefault(Priority.NORMAL)

    @TypeConverter
    fun statusToString(value: TaskStatus): String = value.name

    @TypeConverter
    fun stringToStatus(value: String): TaskStatus = runCatching { TaskStatus.valueOf(value) }.getOrDefault(TaskStatus.TODO)

    @TypeConverter
    fun kindToString(value: TaskKind): String = value.name

    @TypeConverter
    fun stringToKind(value: String): TaskKind = runCatching { TaskKind.valueOf(value) }.getOrDefault(TaskKind.TASK)

    @TypeConverter
    fun recurrenceTypeToString(value: RecurrenceType): String = value.name

    @TypeConverter
    fun stringToRecurrenceType(value: String): RecurrenceType =
        runCatching { RecurrenceType.valueOf(value) }.getOrDefault(RecurrenceType.NONE)

    @TypeConverter
    fun missedPolicyToString(value: MissedPolicy): String = value.name

    @TypeConverter
    fun stringToMissedPolicy(value: String): MissedPolicy =
        runCatching { MissedPolicy.valueOf(value) }.getOrDefault(MissedPolicy.ROLLOVER)

    @TypeConverter
    fun projectStatusToString(value: ProjectStatus): String = value.name

    @TypeConverter
    fun stringToProjectStatus(value: String): ProjectStatus =
        runCatching { ProjectStatus.valueOf(value) }.getOrDefault(ProjectStatus.ACTIVE)

    @TypeConverter
    fun ideaStatusToString(value: IdeaStatus): String = value.name

    @TypeConverter
    fun stringToIdeaStatus(value: String): IdeaStatus =
        runCatching { IdeaStatus.valueOf(value) }.getOrDefault(IdeaStatus.IDEA)

    @TypeConverter
    fun ideaKindToString(value: IdeaKind): String = value.name

    @TypeConverter
    fun stringToIdeaKind(value: String): IdeaKind =
        runCatching { IdeaKind.valueOf(value) }.getOrDefault(IdeaKind.FULL)

    @TypeConverter
    fun goalStatusToString(value: GoalStatus): String = value.name

    @TypeConverter
    fun stringToGoalStatus(value: String): GoalStatus =
        runCatching { GoalStatus.valueOf(value) }.getOrDefault(GoalStatus.OPEN)
}
