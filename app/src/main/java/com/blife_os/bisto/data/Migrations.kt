package com.blife_os.bisto.data

import androidx.room.migration.Migration

/**
 * Schema history. Version 1 is the first release, so there is nothing to migrate yet.
 *
 * When the schema changes: bump the version in BlifeDatabase, add a MIGRATION_1_2 here,
 * and add it to ALL. Destructive fallback is deliberately not enabled anywhere: a bad
 * migration must fail loudly in development, never silently drop the user's data.
 */
object BlifeMigrations {
    val ALL: Array<Migration> = emptyArray()
}
