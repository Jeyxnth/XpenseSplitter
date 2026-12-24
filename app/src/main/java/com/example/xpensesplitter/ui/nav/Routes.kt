package com.example.xpensesplitter.ui.nav

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** Every place the signed-in app can go. Sign-in sits outside this back stack. */
@Serializable data object HomeKey : NavKey
@Serializable data object ProfileKey : NavKey
@Serializable data object PrivacyKey : NavKey
@Serializable data object LicencesKey : NavKey
@Serializable data class JoinKey(val code: String? = null) : NavKey
@Serializable data class GroupKey(val groupId: String, val balances: Boolean = false) : NavKey
@Serializable data class SettleKey(val groupId: String, val otherUid: String) : NavKey
@Serializable data class AddExpenseKey(val groupId: String, val expenseId: String? = null) : NavKey
@Serializable data class ExpenseKey(val groupId: String, val expenseId: String) : NavKey
@Serializable data class InviteKey(val groupId: String) : NavKey
@Serializable data class GroupSettingsKey(val groupId: String) : NavKey
