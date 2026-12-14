package com.example.data.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AttachMoney
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LaptopMac
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Work
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.ui.theme.CatDining
import com.example.ui.theme.CatEntertainment
import com.example.ui.theme.CatGroceries
import com.example.ui.theme.CatHealth
import com.example.ui.theme.CatHousing
import com.example.ui.theme.CatOther
import com.example.ui.theme.CatShopping
import com.example.ui.theme.CatTransport
import com.example.ui.theme.CatUtilities
import com.example.ui.theme.ForestEmerald
import com.example.ui.theme.MintAccent

enum class EntryType(val label: String) {
    EXPENSE("Expense"),
    INCOME("Income");

    companion object {
        fun fromName(name: String): EntryType {
            return entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: EXPENSE
        }
    }
}

enum class IncomeCategory(
    val displayName: String,
    val icon: ImageVector,
    val color: Color,
    val keywords: List<String>
) {
    SALARY(
        displayName = "Salary",
        icon = Icons.Rounded.Work,
        color = ForestEmerald,
        keywords = listOf("salary", "payroll", "paycheck", "wages", "stipend", "direct deposit")
    ),
    FREELANCE(
        displayName = "Freelance",
        icon = Icons.Rounded.LaptopMac,
        color = MintAccent,
        keywords = listOf("freelance", "consulting", "client", "invoice", "contract", "gig")
    ),
    BUSINESS(
        displayName = "Business",
        icon = Icons.Rounded.AccountBalanceWallet,
        color = Color(0xFF0D9488),
        keywords = listOf("business", "sales", "payout", "stripe", "shopify", "commission", "bonus")
    ),
    INVESTMENT(
        displayName = "Investments",
        icon = Icons.AutoMirrored.Rounded.TrendingUp,
        color = Color(0xFF0284C7),
        keywords = listOf("dividend", "interest", "stock", "etf", "crypto", "yield", "rental")
    ),
    REFUND(
        displayName = "Refund",
        icon = Icons.Rounded.Replay,
        color = Color(0xFF059669),
        keywords = listOf("refund", "reimbursement", "cashback", "rebate", "return")
    ),
    GIFT(
        displayName = "Gift",
        icon = Icons.Rounded.CardGiftcard,
        color = Color(0xFF16A34A),
        keywords = listOf("gift", "allowance", "venmo", "zelle", "transfer")
    ),
    OTHER_INCOME(
        displayName = "Other Income",
        icon = Icons.Rounded.AttachMoney,
        color = Color(0xFF15803D),
        keywords = emptyList()
    );

    companion object {
        fun fromName(name: String): IncomeCategory {
            return entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: OTHER_INCOME
        }

        fun predictFromTitle(title: String): IncomeCategory? {
            val normalized = title.trim().lowercase()
            if (normalized.length < 3) return null
            return entries.firstOrNull { category ->
                category.keywords.any { keyword -> normalized.contains(keyword) }
            }
        }
    }
}

enum class ExpenseCategory(
    val displayName: String,
    val icon: ImageVector,
    val color: Color,
    val defaultLimitShare: Double,
    val keywords: List<String>
) {
    HOUSING(
        displayName = "Housing",
        icon = Icons.Rounded.Home,
        color = CatHousing,
        defaultLimitShare = 0.32,
        keywords = listOf("rent", "mortgage", "hoa", "apartment", "lease", "repair", "furniture", "home depot", "ikea")
    ),
    GROCERIES(
        displayName = "Groceries",
        icon = Icons.Rounded.ShoppingCart,
        color = CatGroceries,
        defaultLimitShare = 0.16,
        keywords = listOf("grocery", "groceries", "trader joe", "whole foods", "walmart", "target", "aldi", "costco", "kroger", "safeway", "market", "supermarket")
    ),
    DINING(
        displayName = "Dining Out",
        icon = Icons.Rounded.Restaurant,
        color = CatDining,
        defaultLimitShare = 0.10,
        keywords = listOf("coffee", "starbucks", "cafe", "restaurant", "dinner", "lunch", "breakfast", "chipotle", "uber eats", "doordash", "pizza", "sushi", "bakery", "bar")
    ),
    TRANSPORT(
        displayName = "Transport",
        icon = Icons.Rounded.DirectionsCar,
        color = CatTransport,
        defaultLimitShare = 0.10,
        keywords = listOf("uber", "lyft", "gas", "fuel", "shell", "chevron", "metro", "subway", "transit", "parking", "flight", "airline", "train", "car wash", "insurance")
    ),
    UTILITIES(
        displayName = "Utilities",
        icon = Icons.Rounded.Bolt,
        color = CatUtilities,
        defaultLimitShare = 0.08,
        keywords = listOf("electric", "water", "gas bill", "internet", "wifi", "comcast", "verizon", "at&t", "t-mobile", "phone", "utility", "power", "trash")
    ),
    HEALTH(
        displayName = "Health",
        icon = Icons.Rounded.Favorite,
        color = CatHealth,
        defaultLimitShare = 0.07,
        keywords = listOf("pharmacy", "cvs", "walgreens", "doctor", "dentist", "clinic", "hospital", "gym", "fitness", "therapy", "medicine", "vitamin")
    ),
    SHOPPING(
        displayName = "Shopping",
        icon = Icons.Rounded.ShoppingBag,
        color = CatShopping,
        defaultLimitShare = 0.08,
        keywords = listOf("amazon", "apple", "clothing", "shoes", "nike", "zara", "best buy", "electronics", "gift", "order")
    ),
    ENTERTAINMENT(
        displayName = "Leisure",
        icon = Icons.Rounded.Movie,
        color = CatEntertainment,
        defaultLimitShare = 0.05,
        keywords = listOf("netflix", "spotify", "hulu", "disney", "cinema", "movie", "concert", "game", "steam", "playstation", "subscription", "book", "kindle")
    ),
    OTHER(
        displayName = "Other",
        icon = Icons.Rounded.Category,
        color = CatOther,
        defaultLimitShare = 0.04,
        keywords = emptyList()
    );

    val colorInt: Int
        get() = color.toArgb()

    companion object {
        fun fromName(name: String): ExpenseCategory {
            return entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: OTHER
        }

        fun predictFromTitle(title: String): ExpenseCategory? {
            val normalized = title.trim().lowercase()
            if (normalized.length < 3) return null
            return entries.firstOrNull { category ->
                category.keywords.any { keyword -> normalized.contains(keyword) }
            }
        }
    }
}
