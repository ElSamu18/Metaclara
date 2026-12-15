package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface MetaClaraDao {

    @Query("SELECT * FROM user_settings WHERE userId = :userId LIMIT 1")
    fun observeSettings(userId: String): Flow<UserSettingsEntity?>

    @Query("SELECT * FROM user_settings WHERE userId = :userId LIMIT 1")
    suspend fun getSettingsOnce(userId: String): UserSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(settings: UserSettingsEntity)

    @Query("SELECT * FROM daily_rates WHERE userId = :userId ORDER BY dateIso DESC")
    fun observeDailyRates(userId: String): Flow<List<DailyRateEntity>>

    @Query("SELECT * FROM daily_rates WHERE userId = :userId AND dateIso <= :dateIso ORDER BY dateIso DESC LIMIT 1")
    suspend fun getEffectiveRateForDate(userId: String, dateIso: String): DailyRateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDailyRate(rate: DailyRateEntity)

    @Query("SELECT * FROM pockets WHERE userId = :userId ORDER BY createdAtMillis ASC")
    fun observePockets(userId: String): Flow<List<PocketEntity>>

    @Query("SELECT * FROM pockets WHERE id = :pocketId LIMIT 1")
    suspend fun getPocketById(pocketId: String): PocketEntity?

    @Query("SELECT COUNT(*) FROM pockets WHERE userId = :userId")
    suspend fun countPockets(userId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPocket(pocket: PocketEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPockets(pockets: List<PocketEntity>)

    @Query("SELECT * FROM transactions WHERE userId = :userId ORDER BY createdAtMillis DESC LIMIT 250")
    fun observeTransactions(userId: String): Flow<List<TransactionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(tx: TransactionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransactions(txs: List<TransactionEntity>)

    @Query("DELETE FROM transactions WHERE id = :txId")
    suspend fun deleteTransactionById(txId: String)

    @Query("SELECT * FROM goals WHERE userId = :userId ORDER BY primaryGoal DESC, createdAtMillis ASC")
    fun observeGoals(userId: String): Flow<List<GoalEntity>>

    @Query("SELECT * FROM goals WHERE id = :goalId LIMIT 1")
    suspend fun getGoalById(goalId: String): GoalEntity?

    @Query("SELECT * FROM goals WHERE userId = :userId ORDER BY primaryGoal DESC, createdAtMillis ASC")
    suspend fun getGoalsOnce(userId: String): List<GoalEntity>

    @Query("SELECT COUNT(*) FROM goals WHERE userId = :userId")
    suspend fun countGoals(userId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGoal(goal: GoalEntity)

    @Query("DELETE FROM goals WHERE id = :goalId")
    suspend fun deleteGoalById(goalId: String)

    @Transaction
    suspend fun deleteGoalAndPromoteNext(userId: String, goalId: String) {
        deleteGoalById(goalId)
        val remaining = getGoalsOnce(userId)
        if (remaining.isNotEmpty() && remaining.none { it.primaryGoal }) {
            upsertGoal(
                remaining.first().copy(
                    primaryGoal = true,
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
        }
    }

    @Query("SELECT * FROM challenges WHERE userId = :userId ORDER BY createdAtMillis DESC")
    fun observeChallenges(userId: String): Flow<List<ChallengeEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChallenge(challenge: ChallengeEntity)

    @Query("UPDATE challenges SET status = :status, updatedAtMillis = :updatedAt WHERE id = :challengeId")
    suspend fun updateChallengeStatus(challengeId: String, status: String, updatedAt: Long)

    @Transaction
    suspend fun addTransactionAndUpdatePocket(
        tx: TransactionEntity,
        pocketId: String,
        balanceDelta: Double
    ) {
        insertTransaction(tx)
        val existing = getPocketById(pocketId)
        if (existing != null) {
            upsertPocket(
                existing.copy(
                    balancePrimary = existing.balancePrimary + balanceDelta,
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
        }
    }

    @Transaction
    suspend fun distributeIncomeAtomically(
        txs: List<TransactionEntity>,
        pocketIncrements: List<Pair<String, Double>>
    ) {
        insertTransactions(txs)
        val now = System.currentTimeMillis()
        pocketIncrements.forEach { (pocketId, delta) ->
            val existing = getPocketById(pocketId)
            if (existing != null) {
                upsertPocket(
                    existing.copy(
                        balancePrimary = existing.balancePrimary + delta,
                        updatedAtMillis = now
                    )
                )
            }
        }
    }

    @Transaction
    suspend fun settleReceivableAtomically(
        receivableId: String,
        targetPocketId: String?,
        settledAmount: Double,
        repaymentTx: TransactionEntity?
    ) {
        val now = System.currentTimeMillis()
        getPocketById(receivableId)?.let { rec ->
            upsertPocket(rec.copy(balancePrimary = 0.0, settled = true, updatedAtMillis = now))
        }
        if (targetPocketId != null && settledAmount > 0.0) {
            getPocketById(targetPocketId)?.let { target ->
                upsertPocket(
                    target.copy(
                        balancePrimary = target.balancePrimary + settledAmount,
                        updatedAtMillis = now
                    )
                )
            }
        }
        if (repaymentTx != null) {
            insertTransaction(repaymentTx)
        }
    }

    @Transaction
    suspend fun deleteTransactionAndRevertPocket(
        txId: String,
        pocketId: String?,
        revertDelta: Double
    ) {
        deleteTransactionById(txId)
        if (pocketId != null && revertDelta != 0.0) {
            getPocketById(pocketId)?.let { p ->
                upsertPocket(
                    p.copy(
                        balancePrimary = p.balancePrimary + revertDelta,
                        updatedAtMillis = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    @Transaction
    suspend fun editTransactionAndAdjustPockets(
        updatedTx: TransactionEntity,
        oldPocketId: String?,
        revertOldDelta: Double,
        newPocketId: String,
        applyNewDelta: Double
    ) {
        val now = System.currentTimeMillis()
        insertTransaction(updatedTx)
        if (oldPocketId != null && oldPocketId == newPocketId) {
            val netDelta = revertOldDelta + applyNewDelta
            if (netDelta != 0.0) {
                getPocketById(newPocketId)?.let { p ->
                    upsertPocket(
                        p.copy(
                            balancePrimary = p.balancePrimary + netDelta,
                            updatedAtMillis = now
                        )
                    )
                }
            }
        } else {
            if (oldPocketId != null && revertOldDelta != 0.0) {
                getPocketById(oldPocketId)?.let { p ->
                    upsertPocket(
                        p.copy(
                            balancePrimary = p.balancePrimary + revertOldDelta,
                            updatedAtMillis = now
                        )
                    )
                }
            }
            if (applyNewDelta != 0.0) {
                getPocketById(newPocketId)?.let { p ->
                    upsertPocket(
                        p.copy(
                            balancePrimary = p.balancePrimary + applyNewDelta,
                            updatedAtMillis = now
                        )
                    )
                }
            }
        }
    }

    @Transaction
    suspend fun resolveChallengeAndContributeGoal(
        challengeId: String,
        newStatus: String,
        goalId: String?,
        contributionAmount: Double
    ) {
        val now = System.currentTimeMillis()
        updateChallengeStatus(challengeId, newStatus, now)
        if (goalId != null && contributionAmount > 0.0) {
            getGoalById(goalId)?.let { goal ->
                val newSaved = goal.savedPrimary + contributionAmount
                upsertGoal(
                    goal.copy(
                        savedPrimary = newSaved,
                        completed = newSaved >= goal.targetPrimary,
                        updatedAtMillis = now
                    )
                )
            }
        }
    }

    @Transaction
    suspend fun contributeFromAvailableAtomically(
        goalId: String,
        amountUsd: Double,
        tx: TransactionEntity,
        walletPocketId: String
    ) {
        val now = System.currentTimeMillis()
        val wallet = getPocketById(walletPocketId)
            ?: throw IllegalStateException("No se encontró tu saldo disponible.")
        val roundedAvailable = kotlin.math.round(wallet.balancePrimary * 100.0) / 100.0
        require(roundedAvailable > 0.0 && amountUsd <= roundedAvailable + 0.001) {
            "Saldo disponible insuficiente. Registra primero un ingreso o selecciona 'Es un ingreso nuevo directo a la meta'."
        }
        val nextWalletBalance = ((roundedAvailable - amountUsd).coerceAtLeast(0.0)).let {
            kotlin.math.round(it * 100.0) / 100.0
        }
        upsertPocket(
            wallet.copy(
                balancePrimary = nextWalletBalance,
                updatedAtMillis = now
            )
        )
        getGoalById(goalId)?.let { goal ->
            val newSaved = kotlin.math.round((goal.savedPrimary + amountUsd) * 100.0) / 100.0
            upsertGoal(
                goal.copy(
                    savedPrimary = newSaved,
                    completed = newSaved >= goal.targetPrimary,
                    updatedAtMillis = now
                )
            )
        }
        insertTransaction(tx)
    }

    @Transaction
    suspend fun contributeDirectIncomeToGoalAtomically(
        goalId: String,
        amountUsd: Double,
        tx: TransactionEntity
    ) {
        val now = System.currentTimeMillis()
        getGoalById(goalId)?.let { goal ->
            val newSaved = kotlin.math.round((goal.savedPrimary + amountUsd) * 100.0) / 100.0
            upsertGoal(
                goal.copy(
                    savedPrimary = newSaved,
                    completed = newSaved >= goal.targetPrimary,
                    updatedAtMillis = now
                )
            )
        }
        insertTransaction(tx)
    }

    @Transaction
    suspend fun deleteTransactionAndAdjustWalletAndGoal(
        txId: String,
        walletPocketId: String?,
        walletDelta: Double,
        goalId: String?,
        goalDelta: Double
    ) {
        val now = System.currentTimeMillis()
        deleteTransactionById(txId)
        if (walletPocketId != null && walletDelta != 0.0) {
            getPocketById(walletPocketId)?.let { wallet ->
                val updated = kotlin.math.round((wallet.balancePrimary + walletDelta) * 100.0) / 100.0
                upsertPocket(
                    wallet.copy(
                        balancePrimary = updated,
                        updatedAtMillis = now
                    )
                )
            }
        }
        if (goalId != null && goalDelta != 0.0) {
            getGoalById(goalId)?.let { goal ->
                val newSaved = ((goal.savedPrimary + goalDelta).coerceAtLeast(0.0)).let {
                    kotlin.math.round(it * 100.0) / 100.0
                }
                upsertGoal(
                    goal.copy(
                        savedPrimary = newSaved,
                        completed = newSaved >= goal.targetPrimary,
                        updatedAtMillis = now
                    )
                )
            }
        }
    }

    @Transaction
    suspend fun editTransactionAndAdjustWalletAndGoal(
        updatedTx: TransactionEntity,
        walletPocketId: String?,
        walletNetDelta: Double,
        goalId: String?,
        goalNetDelta: Double
    ) {
        val now = System.currentTimeMillis()
        insertTransaction(updatedTx)
        if (walletPocketId != null && walletNetDelta != 0.0) {
            getPocketById(walletPocketId)?.let { wallet ->
                val updated = kotlin.math.round((wallet.balancePrimary + walletNetDelta) * 100.0) / 100.0
                upsertPocket(
                    wallet.copy(
                        balancePrimary = updated,
                        updatedAtMillis = now
                    )
                )
            }
        }
        if (goalId != null && goalNetDelta != 0.0) {
            getGoalById(goalId)?.let { goal ->
                val newSaved = ((goal.savedPrimary + goalNetDelta).coerceAtLeast(0.0)).let {
                    kotlin.math.round(it * 100.0) / 100.0
                }
                upsertGoal(
                    goal.copy(
                        savedPrimary = newSaved,
                        completed = newSaved >= goal.targetPrimary,
                        updatedAtMillis = now
                    )
                )
            }
        }
    }

    @Transaction
    suspend fun withdrawFromGoalAtomically(
        goalId: String,
        withdrawUsd: Double,
        tx: TransactionEntity,
        walletPocketId: String?,
        walletDelta: Double
    ) {
        val now = System.currentTimeMillis()
        getGoalById(goalId)?.let { goal ->
            val newSaved = ((goal.savedPrimary - withdrawUsd).coerceAtLeast(0.0)).let {
                kotlin.math.round(it * 100.0) / 100.0
            }
            upsertGoal(
                goal.copy(
                    savedPrimary = newSaved,
                    completed = newSaved >= goal.targetPrimary,
                    updatedAtMillis = now
                )
            )
        }
        insertTransaction(tx)
        if (walletPocketId != null && walletDelta != 0.0) {
            getPocketById(walletPocketId)?.let { wallet ->
                val updated = kotlin.math.round((wallet.balancePrimary + walletDelta) * 100.0) / 100.0
                upsertPocket(
                    wallet.copy(
                        balancePrimary = updated,
                        updatedAtMillis = now
                    )
                )
            }
        }
    }

    @Query("DELETE FROM user_settings WHERE userId = :userId")
    suspend fun clearSettings(userId: String)

    @Query("DELETE FROM pockets WHERE userId = :userId")
    suspend fun clearPockets(userId: String)

    @Query("DELETE FROM transactions WHERE userId = :userId")
    suspend fun clearTransactions(userId: String)

    @Query("DELETE FROM goals WHERE userId = :userId")
    suspend fun clearGoals(userId: String)

    @Query("DELETE FROM challenges WHERE userId = :userId")
    suspend fun clearChallenges(userId: String)

    @Query("DELETE FROM daily_rates WHERE userId = :userId")
    suspend fun clearDailyRates(userId: String)

    @Transaction
    suspend fun clearAllUserData(userId: String) {
        clearSettings(userId)
        clearPockets(userId)
        clearTransactions(userId)
        clearGoals(userId)
        clearChallenges(userId)
        clearDailyRates(userId)
    }
}
