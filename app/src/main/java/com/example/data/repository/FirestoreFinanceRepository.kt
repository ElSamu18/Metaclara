package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.example.data.model.Challenge
import com.example.data.model.ChallengeStatus
import com.example.data.model.Goal
import com.example.data.model.Pocket
import com.example.data.model.PocketKind
import com.example.data.model.TransactionItem
import com.example.data.model.TxKind
import com.example.data.model.TxSource
import com.example.data.model.UserSettings
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirestoreFinanceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : FinanceDataSource {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    override val isDemoMode: Boolean = false

    override val ownerDisplayName: String
        get() = auth.currentUser?.displayName?.split(" ")?.firstOrNull()?.takeIf { it.isNotBlank() }
            ?: "MetaClara"

    private fun requireUserId(expectedUid: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Debes iniciar sesión con Google para guardar en la nube.")
        check(uid == expectedUid) { "La sesión cambió; operación cancelada." }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    override fun observeSettings(userId: String): Flow<UserSettings> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/settings/preferences"
        emitAll(
            userDoc(uid).collection("settings").document("preferences")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        UserSettings::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: UserSettings(id = "preferences", userId = uid)
                }
                .catch { error ->
                    handleFlowError(error, uid, OperationType.GET, path)
                    throw error
                }
        )
    }

    override fun observePockets(userId: String): Flow<List<Pocket>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/pockets"
        emitAll(
            userDoc(uid).collection("pockets")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Pocket::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleFlowError(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    override fun observeTransactions(userId: String): Flow<List<TransactionItem>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/transactions"
        emitAll(
            userDoc(uid).collection("transactions")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TransactionItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    handleFlowError(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    override fun observeGoals(userId: String): Flow<List<Goal>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/goals"
        emitAll(
            userDoc(uid).collection("goals")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Goal::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleFlowError(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    override fun observeChallenges(userId: String): Flow<List<Challenge>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/challenges"
        emitAll(
            userDoc(uid).collection("challenges")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Challenge::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    handleFlowError(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    private fun handleFlowError(
        error: Throwable,
        uid: String,
        operationType: OperationType,
        path: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }

    override suspend fun ensureSeeded(userId: String): Result<Unit> {
        var docPath = "users/$userId/settings/preferences"
        return try {
            val uid = requireUserId(userId)
            val settingsRef = userDoc(uid).collection("settings").document("preferences")
            val existingSettings = settingsRef.get().await()
            if (!existingSettings.exists()) {
                val batch = db.batch()
                batch.set(settingsRef, UserSettings(userId = uid).toCreateMap(uid))

                val starterPockets = listOf(
                    "pocket_savings" to Pocket(
                        userId = uid,
                        name = "Ahorro Intocable",
                        kind = PocketKind.SAVINGS.name,
                        allocationPercent = 30L,
                        balancePrimary = 0.0,
                        iconName = "shield",
                        colorHex = "emerald"
                    ),
                    "pocket_fixed" to Pocket(
                        userId = uid,
                        name = "Gastos Fijos",
                        kind = PocketKind.FIXED.name,
                        allocationPercent = 45L,
                        balancePrimary = 0.0,
                        iconName = "home",
                        colorHex = "blue"
                    ),
                    "pocket_free" to Pocket(
                        userId = uid,
                        name = "Fondo Libre",
                        kind = PocketKind.FREE.name,
                        allocationPercent = 25L,
                        balancePrimary = 200.0,
                        iconName = "sparkles",
                        colorHex = "amber"
                    )
                )
                starterPockets.forEach { (id, pocket) ->
                    batch.set(userDoc(uid).collection("pockets").document(id), pocket.toCreateMap(uid))
                }

                val goalRef = userDoc(uid).collection("goals").document("goal_emergency")
                batch.set(
                    goalRef,
                    Goal(
                        userId = uid,
                        title = "Fondo de Emergencia",
                        targetPrimary = 2000.0,
                        savedPrimary = 0.0,
                        targetDateIso = "2027-06-01",
                        primaryGoal = true,
                        completed = false
                    ).toCreateMap(uid)
                )

                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun updateSettings(
        userId: String,
        primaryCurrency: String,
        secondaryCurrency: String,
        exchangeRate: Double,
        dailyLimitPrimary: Double,
        darkTheme: Boolean,
        streakDays: Long,
        lastStreakDate: String
    ): Result<Unit> {
        val docPath = "users/$userId/settings/preferences"
        return try {
            val uid = requireUserId(userId)
            val ref = userDoc(uid).collection("settings").document("preferences")
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        "primaryCurrency" to primaryCurrency.trim().take(6).ifBlank { "USD" },
                        "secondaryCurrency" to secondaryCurrency.trim().take(6).ifBlank { "MXN" },
                        "exchangeRate" to exchangeRate.coerceIn(0.0001, 100000000.0),
                        "dailyLimitPrimary" to dailyLimitPrimary.coerceIn(0.0, 10000000.0),
                        "darkTheme" to darkTheme,
                        "streakDays" to streakDays.coerceIn(0L, 36500L),
                        "lastStreakDate" to lastStreakDate.take(20).ifBlank { "2026-12-13" },
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    UserSettings(
                        userId = uid,
                        primaryCurrency = primaryCurrency,
                        secondaryCurrency = secondaryCurrency,
                        exchangeRate = exchangeRate,
                        dailyLimitPrimary = dailyLimitPrimary,
                        darkTheme = darkTheme,
                        streakDays = streakDays,
                        lastStreakDate = lastStreakDate
                    ).toCreateMap(uid)
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun addTransactionAndAdjustPocket(
        userId: String,
        tx: TransactionItem,
        pocket: Pocket
    ): Result<Unit> {
        val docPath = "users/$userId/transactions"
        return try {
            val uid = requireUserId(userId)
            val batch = db.batch()
            val txRef = userDoc(uid).collection("transactions").document()
            batch.set(
                txRef,
                tx.copy(
                    userId = uid,
                    pocketId = pocket.id,
                    pocketName = pocket.name
                ).toCreateMap(uid)
            )
            val delta = when (tx.kindEnum) {
                TxKind.EXPENSE -> if (pocket.kindEnum == PocketKind.RECEIVABLE) tx.amountPrimary else -tx.amountPrimary
                TxKind.INCOME, TxKind.REPAYMENT -> tx.amountPrimary
            }
            val newBalance = (pocket.balancePrimary + delta).coerceIn(-100000000.0, 100000000.0)
            val pocketRef = userDoc(uid).collection("pockets").document(pocket.id)
            batch.update(
                pocketRef,
                mapOf(
                    "balancePrimary" to newBalance,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun distributeIncome(
        userId: String,
        totalPrimary: Double,
        originalAmount: Double,
        originalCurrency: String,
        exchangeRateUsed: Double,
        title: String,
        dateIso: String,
        hourOfDay: Long,
        allocations: List<Pair<Pocket, Double>>
    ): Result<Unit> {
        val docPath = "users/$userId/transactions"
        return try {
            val uid = requireUserId(userId)
            val batch = db.batch()
            allocations.filter { it.second > 0.0 }.forEach { (pocket, sharePrimary) ->
                val txRef = userDoc(uid).collection("transactions").document()
                val shareOrig = if (totalPrimary > 0.0) originalAmount * (sharePrimary / totalPrimary) else sharePrimary
                val tx = TransactionItem(
                    userId = uid,
                    title = "$title → ${pocket.name}",
                    kind = TxKind.INCOME.name,
                    amountPrimary = sharePrimary,
                    originalAmount = shareOrig.coerceAtLeast(0.01),
                    originalCurrency = originalCurrency,
                    exchangeRateUsed = exchangeRateUsed,
                    category = "Ingreso",
                    pocketId = pocket.id,
                    pocketName = pocket.name,
                    antExpense = false,
                    source = TxSource.INCOME_SPLIT.name,
                    dateIso = dateIso,
                    hourOfDay = hourOfDay
                )
                batch.set(txRef, tx.toCreateMap(uid))

                val pocketRef = userDoc(uid).collection("pockets").document(pocket.id)
                batch.update(
                    pocketRef,
                    mapOf(
                        "balancePrimary" to (pocket.balancePrimary + sharePrimary).coerceIn(-100000000.0, 100000000.0),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun addPocket(userId: String, pocket: Pocket): Result<Unit> {
        val docPath = "users/$userId/pockets"
        return try {
            val uid = requireUserId(userId)
            val ref = userDoc(uid).collection("pockets").document()
            ref.set(pocket.toCreateMap(uid)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun settleReceivablePocket(
        userId: String,
        pocket: Pocket,
        targetPocket: Pocket?,
        exchangeRateUsed: Double,
        primaryCurrency: String,
        dateIso: String,
        hourOfDay: Long
    ): Result<Unit> {
        val docPath = "users/$userId/pockets/${pocket.id}"
        return try {
            val uid = requireUserId(userId)
            val batch = db.batch()
            val amount = pocket.balancePrimary.coerceAtLeast(0.0)
            val receivableRef = userDoc(uid).collection("pockets").document(pocket.id)
            batch.update(
                receivableRef,
                mapOf(
                    "balancePrimary" to 0.0,
                    "settled" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (amount > 0.0 && targetPocket != null) {
                val targetRef = userDoc(uid).collection("pockets").document(targetPocket.id)
                batch.update(
                    targetRef,
                    mapOf(
                        "balancePrimary" to (targetPocket.balancePrimary + amount),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                val txRef = userDoc(uid).collection("transactions").document()
                batch.set(
                    txRef,
                    TransactionItem(
                        userId = uid,
                        title = "Cobro: ${pocket.debtorName ?: pocket.name}",
                        kind = TxKind.REPAYMENT.name,
                        amountPrimary = amount,
                        originalAmount = amount,
                        originalCurrency = primaryCurrency,
                        exchangeRateUsed = exchangeRateUsed,
                        category = "Por Cobrar",
                        pocketId = targetPocket.id,
                        pocketName = targetPocket.name,
                        antExpense = false,
                        source = TxSource.MANUAL.name,
                        dateIso = dateIso,
                        hourOfDay = hourOfDay
                    ).toCreateMap(uid)
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun addGoal(userId: String, goal: Goal): Result<Unit> {
        val docPath = "users/$userId/goals"
        return try {
            val uid = requireUserId(userId)
            val ref = userDoc(uid).collection("goals").document()
            ref.set(goal.toCreateMap(uid)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun contributeToGoal(
        userId: String,
        goal: Goal,
        amountPrimary: Double
    ): Result<Unit> {
        val docPath = "users/$userId/goals/${goal.id}"
        return try {
            val uid = requireUserId(userId)
            val newSaved = (goal.savedPrimary + amountPrimary).coerceIn(0.0, 1000000000.0)
            val isCompleted = newSaved >= goal.targetPrimary
            userDoc(uid).collection("goals").document(goal.id).update(
                mapOf(
                    "savedPrimary" to newSaved,
                    "completed" to isCompleted,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun addChallenge(userId: String, challenge: Challenge): Result<Unit> {
        val docPath = "users/$userId/challenges"
        return try {
            val uid = requireUserId(userId)
            val ref = userDoc(uid).collection("challenges").document()
            ref.set(challenge.toCreateMap(uid)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun resolveCoolingChallenge(
        userId: String,
        challenge: Challenge,
        newStatus: ChallengeStatus,
        primaryGoal: Goal?
    ): Result<Unit> {
        val docPath = "users/$userId/challenges/${challenge.id}"
        return try {
            val uid = requireUserId(userId)
            val batch = db.batch()
            val challengeRef = userDoc(uid).collection("challenges").document(challenge.id)
            batch.update(
                challengeRef,
                mapOf(
                    "status" to newStatus.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (newStatus == ChallengeStatus.SKIPPED_SAVED && primaryGoal != null && challenge.amountPrimary > 0.0) {
                val newSaved = (primaryGoal.savedPrimary + challenge.amountPrimary)
                    .coerceIn(0.0, 1000000000.0)
                val goalRef = userDoc(uid).collection("goals").document(primaryGoal.id)
                batch.update(
                    goalRef,
                    mapOf(
                        "savedPrimary" to newSaved,
                        "completed" to (newSaved >= primaryGoal.targetPrimary),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteTransaction(
        userId: String,
        tx: TransactionItem,
        pocket: Pocket?
    ): Result<Unit> {
        val docPath = "users/$userId/transactions/${tx.id}"
        return try {
            val uid = requireUserId(userId)
            val batch = db.batch()
            batch.delete(userDoc(uid).collection("transactions").document(tx.id))
            if (pocket != null) {
                val revertDelta = when (tx.kindEnum) {
                    TxKind.EXPENSE -> if (pocket.kindEnum == PocketKind.RECEIVABLE) -tx.amountPrimary else tx.amountPrimary
                    TxKind.INCOME, TxKind.REPAYMENT -> -tx.amountPrimary
                }
                batch.update(
                    userDoc(uid).collection("pockets").document(pocket.id),
                    mapOf(
                        "balancePrimary" to (pocket.balancePrimary + revertDelta),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
