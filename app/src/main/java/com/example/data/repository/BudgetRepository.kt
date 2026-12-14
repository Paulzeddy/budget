package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.local.CategoryLimitEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.MonthlyBudgetEntity
import com.example.data.model.EntryType
import com.example.data.model.ExpenseCategory
import com.example.data.model.IncomeCategory
import com.example.data.model.MonthKey
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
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
import java.util.Calendar
import kotlin.math.round

class BudgetRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        if (expectedUserId != null) {
            check(uid == expectedUserId) { "Signed-in user changed; refusing cross-user access." }
        }
        return uid
    }

    fun observeExpensesForMonth(userId: String, monthKey: MonthKey): Flow<List<ExpenseEntity>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/expenses"
        emitAll(
            db.collection("users").document(userId).collection("expenses")
                .whereEqualTo("yearMonth", monthKey.storageKey)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ExpenseEntity::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.dateMillis }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAllExpenses(userId: String): Flow<List<ExpenseEntity>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/expenses"
        emitAll(
            db.collection("users").document(userId).collection("expenses")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ExpenseEntity::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.dateMillis }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMonthlyBudget(userId: String, monthKey: MonthKey): Flow<MonthlyBudgetEntity?> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/monthlyBudgets/${monthKey.storageKey}"
        emitAll(
            db.collection("users").document(userId).collection("monthlyBudgets")
                .document(monthKey.storageKey)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            MonthlyBudgetEntity::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeAllMonthlyBudgets(userId: String): Flow<List<MonthlyBudgetEntity>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/monthlyBudgets"
        emitAll(
            db.collection("users").document(userId).collection("monthlyBudgets")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MonthlyBudgetEntity::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeCategoryLimits(userId: String, monthKey: MonthKey): Flow<List<CategoryLimitEntity>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/categoryLimits"
        emitAll(
            db.collection("users").document(userId).collection("categoryLimits")
                .whereEqualTo("yearMonth", monthKey.storageKey)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CategoryLimitEntity::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveExpense(
        userId: String,
        id: String = "",
        title: String,
        amount: Double,
        entryType: EntryType = EntryType.EXPENSE,
        categoryName: String,
        dateMillis: Long,
        notes: String,
        recurring: Boolean
    ): Result<Unit> {
        var docPath = "users/$userId/expenses"
        val op = if (id.isBlank()) OperationType.CREATE else OperationType.UPDATE
        return try {
            val uid = requireUserId(userId)
            val cleanTitle = title.trim().take(120)
            val cleanNotes = notes.trim().take(500)
            require(cleanTitle.isNotEmpty()) { "Title cannot be empty" }
            require(amount > 0.0 && amount <= 100_000_000.0) { "Amount out of bounds" }
            require(dateMillis > 0L) { "Invalid date" }

            val canonicalCategory = when (entryType) {
                EntryType.EXPENSE -> ExpenseCategory.fromName(categoryName).name
                EntryType.INCOME -> IncomeCategory.fromName(categoryName).name
            }

            val monthKey = MonthKey.fromMillis(dateMillis)
            val collectionRef = db.collection("users").document(uid).collection("expenses")

            if (id.isBlank()) {
                val docRef = collectionRef.document()
                docPath = docRef.path
                val payload = mapOf(
                    "userId" to uid,
                    "yearMonth" to monthKey.storageKey,
                    "title" to cleanTitle,
                    "amount" to amount,
                    "category" to canonicalCategory,
                    "entryType" to entryType.name,
                    "dateMillis" to dateMillis,
                    "notes" to cleanNotes,
                    "recurring" to recurring,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val docRef = collectionRef.document(id)
                docPath = docRef.path
                docRef.update(
                    mapOf(
                        "yearMonth" to monthKey.storageKey,
                        "title" to cleanTitle,
                        "amount" to amount,
                        "category" to canonicalCategory,
                        "entryType" to entryType.name,
                        "dateMillis" to dateMillis,
                        "notes" to cleanNotes,
                        "recurring" to recurring,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, op, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteExpense(userId: String, expenseId: String): Result<Unit> {
        var docPath = "users/$userId/expenses/$expenseId"
        return try {
            val uid = requireUserId(userId)
            require(expenseId.isNotBlank()) { "Expense ID must not be blank" }
            val docRef = db.collection("users").document(uid).collection("expenses").document(expenseId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveMonthlyBudget(
        userId: String,
        monthKey: MonthKey,
        totalBudget: Double
    ): Result<Unit> {
        var docPath = "users/$userId/monthlyBudgets/${monthKey.storageKey}"
        return try {
            val uid = requireUserId(userId)
            require(totalBudget >= 0.0 && totalBudget <= 100_000_000.0) { "Budget out of bounds" }
            val docRef = db.collection("users").document(uid)
                .collection("monthlyBudgets").document(monthKey.storageKey)
            docPath = docRef.path
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "totalBudget" to totalBudget,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "yearMonth" to monthKey.storageKey,
                        "totalBudget" to totalBudget,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveCategoryLimits(
        userId: String,
        monthKey: MonthKey,
        limits: Map<ExpenseCategory, Double>
    ): Result<Unit> {
        var docPath = "users/$userId/categoryLimits"
        return try {
            val uid = requireUserId(userId)
            val collectionRef = db.collection("users").document(uid).collection("categoryLimits")
            val existingDocs = collectionRef
                .whereEqualTo("yearMonth", monthKey.storageKey)
                .get()
                .await()
                .documents
                .associateBy { it.id }

            val batch = db.batch()
            limits.forEach { (cat, rawLimit) ->
                val clamped = rawLimit.coerceIn(0.0, 100_000_000.0)
                val docId = "${monthKey.storageKey}_${cat.name}"
                val docRef = collectionRef.document(docId)
                docPath = docRef.path
                if (existingDocs.containsKey(docId)) {
                    batch.update(
                        docRef,
                        mapOf(
                            "limitAmount" to clamped,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    batch.set(
                        docRef,
                        mapOf(
                            "userId" to uid,
                            "yearMonth" to monthKey.storageKey,
                            "category" to cat.name,
                            "limitAmount" to clamped,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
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

    suspend fun loadSampleMonthData(userId: String, monthKey: MonthKey): Result<Unit> {
        var docPath = "users/$userId/expenses"
        return try {
            val uid = requireUserId(userId)
            val existing = db.collection("users").document(uid).collection("expenses")
                .whereEqualTo("yearMonth", monthKey.storageKey)
                .limit(1)
                .get()
                .await()
            if (!existing.isEmpty) {
                return Result.success(Unit)
            }

            val budgetTotal = 3600.0
            saveMonthlyBudget(uid, monthKey, budgetTotal).getOrThrow()

            val defaultLimits = ExpenseCategory.entries.associateWith { cat ->
                round(budgetTotal * cat.defaultLimitShare)
            }
            saveCategoryLimits(uid, monthKey, defaultLimits).getOrThrow()

            fun dayMillis(day: Int): Long {
                val clamped = day.coerceIn(1, monthKey.daysInMonth())
                return Calendar.getInstance().apply {
                    clear()
                    set(Calendar.YEAR, monthKey.year)
                    set(Calendar.MONTH, monthKey.month - 1)
                    set(Calendar.DAY_OF_MONTH, clamped)
                    set(Calendar.HOUR_OF_DAY, 11)
                }.timeInMillis
            }

            val samples = listOf(
                Triple("Oakwood Apartment Rent", 1180.00, ExpenseCategory.HOUSING.name) to Triple(1, "Monthly lease", true),
                Triple("Fiber Internet & Wi-Fi", 68.50, ExpenseCategory.UTILITIES.name) to Triple(2, "Auto-pay", true),
                Triple("Trader Joe's Market", 124.80, ExpenseCategory.GROCERIES.name) to Triple(3, "Weekly produce & pantry", false),
                Triple("City Electric Utility", 94.20, ExpenseCategory.UTILITIES.name) to Triple(4, "Monthly electric bill", true),
                Triple("Blue Bottle Coffee", 14.50, ExpenseCategory.DINING.name) to Triple(5, "Morning espresso & pastry", false),
                Triple("Metro Transit Pass", 55.00, ExpenseCategory.TRANSPORT.name) to Triple(6, "Commuter reload", true),
                Triple("Whole Foods Organic", 162.40, ExpenseCategory.GROCERIES.name) to Triple(8, "Meal prep ingredients", false),
                Triple("CVS Pharmacy Wellness", 42.90, ExpenseCategory.HEALTH.name) to Triple(9, "Vitamins & prescription", false),
                Triple("Bistro Verde Dinner", 78.00, ExpenseCategory.DINING.name) to Triple(10, "Friday dinner", false),
                Triple("Streaming Bundle", 24.99, ExpenseCategory.ENTERTAINMENT.name) to Triple(11, "Music & movies", true),
                Triple("Amazon Home Essentials", 89.30, ExpenseCategory.SHOPPING.name) to Triple(12, "Desk lamp & organizers", false),
                Triple("Shell Fuel Station", 52.10, ExpenseCategory.TRANSPORT.name) to Triple(13, "Full tank", false),
                Triple("Fresh Farmers Market", 64.25, ExpenseCategory.GROCERIES.name) to Triple(14, "Local produce", false)
            )

            val sampleIncomes = listOf(
                Triple("Freelance Design Milestone", 650.00, IncomeCategory.FREELANCE.name) to Triple(3, "Added to monthly budget", false),
                Triple("Cashback & Utility Refund", 120.00, IncomeCategory.REFUND.name) to Triple(7, "Card statement credit", false)
            )

            val expensesCol = db.collection("users").document(uid).collection("expenses")
            val batch = db.batch()
            samples.forEach { (core, meta) ->
                val (title, amount, category) = core
                val (day, notes, recurring) = meta
                val docRef = expensesCol.document()
                docPath = docRef.path
                batch.set(
                    docRef,
                    mapOf(
                        "userId" to uid,
                        "yearMonth" to monthKey.storageKey,
                        "title" to title,
                        "amount" to amount,
                        "category" to category,
                        "entryType" to EntryType.EXPENSE.name,
                        "dateMillis" to dayMillis(day),
                        "notes" to notes,
                        "recurring" to recurring,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            sampleIncomes.forEach { (core, meta) ->
                val (title, amount, category) = core
                val (day, notes, recurring) = meta
                val docRef = expensesCol.document()
                docPath = docRef.path
                batch.set(
                    docRef,
                    mapOf(
                        "userId" to uid,
                        "yearMonth" to monthKey.storageKey,
                        "title" to title,
                        "amount" to amount,
                        "category" to category,
                        "entryType" to EntryType.INCOME.name,
                        "dateMillis" to dayMillis(day),
                        "notes" to notes,
                        "recurring" to recurring,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    companion object {
        const val DEFAULT_MONTHLY_BUDGET = 3000.0
    }
}
