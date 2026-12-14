package com.example.data.local

import androidx.annotation.Keep
import com.example.data.model.EntryType
import com.example.data.model.ExpenseCategory
import com.example.data.model.IncomeCategory
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class MonthlyBudgetEntity(
    @DocumentId val id: String = "",
    val userId: String = "",
    val yearMonth: String = "",
    val totalBudget: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CategoryLimitEntity(
    @DocumentId val id: String = "",
    val userId: String = "",
    val yearMonth: String = "",
    val category: String = "",
    val limitAmount: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ExpenseEntity(
    @DocumentId val id: String = "",
    val userId: String = "",
    val yearMonth: String = "",
    val title: String = "",
    val amount: Double = 0.0,
    val category: String = "",
    val entryType: String = EntryType.EXPENSE.name,
    val dateMillis: Long = 0L,
    val notes: String = "",
    val recurring: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val resolvedEntryType: EntryType
        get() = EntryType.fromName(entryType)

    val isIncome: Boolean
        get() = resolvedEntryType == EntryType.INCOME

    fun categoryDisplayName(): String {
        return if (isIncome) {
            IncomeCategory.fromName(category).displayName
        } else {
            ExpenseCategory.fromName(category).displayName
        }
    }
}
