package com.velo.spend.data.util

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.velo.spend.R

/**
 * Maps canonical built-in English category names stored in Room to localized display names,
 * while passing custom user-created categories through untouched.
 */
object CategoryLocalization {
    @StringRes
    fun resIdFor(canonicalName: String): Int? = when (canonicalName) {
        "Food & Beverage" -> R.string.cat_food_beverage
        "Bills & Utilities" -> R.string.cat_bills_utilities
        "Shopping" -> R.string.cat_shopping
        "Entertainment" -> R.string.cat_entertainment
        "Outgoing transfer" -> R.string.cat_outgoing_transfer
        "Phone Bill" -> R.string.cat_phone_bill
        "Gifts & Donations" -> R.string.cat_gifts_donations
        "Transportation" -> R.string.cat_transportation
        "Houseware" -> R.string.cat_houseware
        "Other Expense" -> R.string.cat_other_expense
        "Internet Bill" -> R.string.cat_internet_bill
        "Family" -> R.string.cat_family
        "Streaming Service" -> R.string.cat_streaming_service
        "Subscriptions" -> R.string.cat_subscriptions
        "Personal Care" -> R.string.cat_personal_care
        "Withdrawal fee" -> R.string.cat_withdrawal_fee
        "Rentals" -> R.string.cat_rentals
        "Repayment" -> R.string.cat_repayment
        "Vehicle Maintenance" -> R.string.cat_vehicle_maintenance
        "Fun Money" -> R.string.cat_fun_money
        "Makeup" -> R.string.cat_makeup
        "Other Utility Bills" -> R.string.cat_other_utility_bills
        "Personal Items" -> R.string.cat_personal_items
        "Health & Fitness" -> R.string.cat_health_fitness
        "Education" -> R.string.cat_education
        "Travel" -> R.string.cat_travel
        "Salary" -> R.string.cat_salary
        "Incoming transfer" -> R.string.cat_incoming_transfer
        "Other Income" -> R.string.cat_other_income
        "Bonus" -> R.string.cat_bonus
        "Investment" -> R.string.cat_investment
        "Transfer" -> R.string.cat_transfer
        "Other" -> R.string.reports_other
        else -> null
    }

    fun display(context: Context, canonicalName: String): String {
        val id = resIdFor(canonicalName)
        return if (id != null) context.getString(id) else canonicalName
    }
}

@Composable
fun localizedCategoryName(canonicalName: String): String {
    val id = CategoryLocalization.resIdFor(canonicalName)
    return if (id != null) stringResource(id) else canonicalName
}
