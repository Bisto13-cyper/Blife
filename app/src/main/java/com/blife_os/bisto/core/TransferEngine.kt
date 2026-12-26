package com.blife_os.bisto.core

/**
 * One way of moving data between two phones, with no feature writing its own transport (spec 10).
 *
 * A feature registers once with [TransferEngine.register]: what its section is called, what it can
 * build, how to check what arrives, and how to bring it in. The session below knows nothing about
 * notes or roadmaps, so a new feature joins the transfer page without touching the connection.
 */
interface TransferFeature {

    /** The catalog section this feature fills, e.g. [TransferCatalog.NOTES]. */
    val categoryId: String

    /** Bumped when the payload changes shape, so an older phone can refuse it cleanly. */
    val schemaVersion: Int

    /** What this feature would send for the picked children, before anything is built. */
    suspend fun estimate(selected: Set<String>): TransferEstimate

    /** The bytes for the picked children. Only called after both sides approved. */
    suspend fun build(selected: Set<String>): TransferPackage

    /** Checking what arrived: magic, schema version, checksum. */
    suspend fun verify(pkg: TransferPackage): TransferCheck

    /**
     * Bringing it in. Never merges silently and never overwrites without the policy saying so;
     * the policy is what the user chose at the conflict prompt.
     */
    suspend fun import(pkg: TransferPackage, policy: ConflictPolicy): ImportOutcome
}

data class TransferEstimate(val items: Int, val bytes: Long)

/** A built package: the feature's bytes plus what the other side needs to check them. */
data class TransferPackage(
    val categoryId: String,
    val schemaVersion: Int,
    val bytes: ByteArray,
    val checksum: Long,
    val items: Int
) {
    // A package is compared by its contents, so a data class over a ByteArray needs this by hand.
    override fun equals(other: Any?): Boolean =
        other is TransferPackage && other.categoryId == categoryId &&
            other.schemaVersion == schemaVersion && other.bytes.contentEquals(bytes)

    override fun hashCode(): Int = 31 * categoryId.hashCode() + bytes.contentHashCode()
}

sealed class TransferCheck {
    object Ok : TransferCheck()
    data class Refused(val reason: String) : TransferCheck()
}

enum class ConflictPolicy { KEEP_EXISTING, IMPORT_AS_COPY, REPLACE }

sealed class ImportOutcome {
    data class Imported(val items: Int, val skippedDuplicates: Int) : ImportOutcome()
    data class Failed(val reason: String) : ImportOutcome()
}

/** Where one category's transfer got to, kept per category so one failure does not hide the rest. */
data class CategoryOutcome(
    val categoryId: String,
    val status: Status = Status.PENDING,
    val items: Int = 0,
    val message: String? = null,
    val attempts: Int = 0
) {
    enum class Status { PENDING, RUNNING, DONE, FAILED, SKIPPED }
}

enum class SessionStage {
    IDLE, HOSTING, JOINED, IDENTIFIED, AWAITING_APPROVAL, CHOOSING, PREVIEW, TRANSFERRING, RESULTS, ENDED
}

/**
 * One transfer session: temporary, limited to this conversation, and over when he disconnects or
 * when the work finishes (spec 9.3).
 *
 * Nothing moves until both sides have approved. Nothing moves at all unless both sides picked the
 * same category: he chooses what to send and what he accepts, and the overlap is what travels.
 */
class TransferSession(
    val peerName: String,
    val code: String
) {
    var stage: SessionStage = SessionStage.IDENTIFIED
        private set

    private var hostApproved = false
    private var guestApproved = false
    var sendSelection: Set<String> = emptySet()
        private set
    var acceptSelection: Set<String> = emptySet()
        private set
    var outcomes: List<CategoryOutcome> = emptyList()
        private set
    var conflictPolicy: ConflictPolicy = ConflictPolicy.IMPORT_AS_COPY
        private set

    val bothApproved: Boolean get() = hostApproved && guestApproved

    /** What will travel: what he sends, what he accepts, and what both sides support. */
    val agreed: Set<String>
        get() = TransferCatalog.effective(sendSelection) intersect TransferCatalog.effective(acceptSelection)

    fun approve() {
        if (stage == SessionStage.ENDED) return
        hostApproved = true
        guestApproved = true
        if (stage == SessionStage.IDENTIFIED || stage == SessionStage.AWAITING_APPROVAL) {
            stage = SessionStage.CHOOSING
        }
    }

    fun approveOneSide() {
        hostApproved = true
        if (stage == SessionStage.IDENTIFIED) stage = SessionStage.AWAITING_APPROVAL
    }

    fun approveOtherSide() {
        guestApproved = true
        if (stage == SessionStage.AWAITING_APPROVAL) stage = SessionStage.CHOOSING
    }

    fun choose(send: Set<String>, accept: Set<String>) {
        sendSelection = TransferCatalog.effective(send)
        acceptSelection = TransferCatalog.effective(accept)
        if (stage == SessionStage.CHOOSING) stage = SessionStage.PREVIEW
        outcomes = agreed
            .map { TransferCatalog.categoryOf(it)?.id ?: it }
            .distinct()
            .map { CategoryOutcome(it) }
    }

    fun setPolicy(policy: ConflictPolicy) {
        conflictPolicy = policy
    }

    /** Transfer starts only with both approvals and at least one agreed category. */
    fun begin(): Boolean {
        if (!bothApproved || agreed.isEmpty() || stage != SessionStage.PREVIEW) return false
        stage = SessionStage.TRANSFERRING
        return true
    }

    fun update(categoryId: String, status: CategoryOutcome.Status, items: Int = 0, message: String? = null) {
        outcomes = outcomes.map { outcome ->
            if (outcome.categoryId != categoryId) outcome
            else outcome.copy(
                status = status,
                items = if (items > 0) items else outcome.items,
                message = message,
                attempts = if (status == CategoryOutcome.Status.RUNNING) outcome.attempts + 1 else outcome.attempts
            )
        }
        if (outcomes.isNotEmpty() && outcomes.none {
                it.status == CategoryOutcome.Status.PENDING || it.status == CategoryOutcome.Status.RUNNING
            }
        ) {
            stage = SessionStage.RESULTS
        }
    }

    /** A failed category can be tried again without repeating the ones that already arrived. */
    fun retryable(): List<String> =
        outcomes.filter { it.status == CategoryOutcome.Status.FAILED }.map { it.categoryId }

    fun retry(categoryId: String) {
        outcomes = outcomes.map {
            if (it.categoryId == categoryId && it.status == CategoryOutcome.Status.FAILED) {
                it.copy(status = CategoryOutcome.Status.PENDING, message = null)
            } else it
        }
        if (outcomes.any { it.categoryId == categoryId }) stage = SessionStage.TRANSFERRING
    }

    /** Disconnect, or the work being done, ends the session: nothing stays open behind him. */
    fun end() {
        stage = SessionStage.ENDED
        hostApproved = false
        guestApproved = false
    }

    val ended: Boolean get() = stage == SessionStage.ENDED
}

/** The registry the page and the session both read (spec 10). */
object TransferEngine {

    private val features = LinkedHashMap<String, TransferFeature>()

    fun register(feature: TransferFeature) {
        features[feature.categoryId] = feature
    }

    fun feature(categoryId: String): TransferFeature? = features[categoryId]

    fun registered(): Set<String> = features.keys.toSet()

    fun clear() = features.clear()

    /** The total of what the picked children would cost, per category that can send. */
    suspend fun estimate(selected: Set<String>): Map<String, TransferEstimate> {
        val effective = TransferCatalog.effective(selected)
        return features.mapNotNull { (categoryId, feature) ->
            val mine = effective.filter { TransferCatalog.categoryOf(it)?.id == categoryId }.toSet()
            if (mine.isEmpty()) null else categoryId to feature.estimate(mine)
        }.toMap()
    }

    /** Checking a package before it touches the database. */
    suspend fun verify(packageRef: TransferPackage): TransferCheck {
        val feature = features[packageRef.categoryId]
            ?: return TransferCheck.Refused("this app cannot read ${packageRef.categoryId}")
        if (packageRef.schemaVersion > feature.schemaVersion) {
            return TransferCheck.Refused("${packageRef.categoryId} was written by a newer version")
        }
        return feature.verify(packageRef)
    }

    suspend fun import(packageRef: TransferPackage, policy: ConflictPolicy): ImportOutcome {
        val feature = features[packageRef.categoryId]
            ?: return ImportOutcome.Failed("this app cannot read ${packageRef.categoryId}")
        return feature.import(packageRef, policy)
    }
}
