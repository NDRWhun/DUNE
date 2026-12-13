package org.jellyfin.androidtv.ui.settings

import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.auth.model.AuthenticationSortBy
import org.jellyfin.androidtv.auth.store.AuthenticationPreferences
import org.jellyfin.androidtv.preference.constant.UserSelectBehavior
import org.jellyfin.sdk.model.serializer.toUUIDOrNull
import java.text.DateFormat
import java.util.Date
import java.util.UUID

/**
 * Signing in on this device: automatic sign-in, asking for the password, the order of the accounts, and the saved
 * servers with their accounts.
 */
internal fun SettingsStores.accountPage(data: SettingsData) = categoryPage(SettingsCategory.ACCOUNT) {
	val alwaysAuthenticate = authentication[AuthenticationPreferences.alwaysAuthenticate]

	section {
		choice(
			binding = autoSignInBinding(),
			title = res(R.string.auto_sign_in),
			options = autoSignInOptions(data.servers),
			enabled = !alwaysAuthenticate,
		)
		// Only a signed-in user can change this, otherwise anyone could turn it off at the sign-in screen
		if (data.signedIn) {
			toggle(
				binding = authentication.bindValue(AuthenticationPreferences.alwaysAuthenticate),
				title = res(R.string.always_authenticate),
				summary = res(R.string.always_authenticate_description),
			)
		}
		choice(
			binding = authentication.bindEnum(AuthenticationPreferences.sortBy),
			title = res(R.string.sort_accounts_by),
			options = enumOptions(AuthenticationSortBy.entries),
		)
	}

	section(title = res(R.string.lbl_manage_servers)) {
		for (server in data.servers) link("server_${server.id}", raw(server.name), SettingsRoute.Server(server.id), raw(server.address))
	}
}

/**
 * A saved server: its accounts, and removing it.
 */
internal fun serverPage(server: SettingsServer) = settingsPage("server_${server.id}", raw(server.name)) {
	section(title = res(R.string.pref_accounts)) {
		for (account in server.accounts) {
			link("account_${account.id}", raw(account.name), SettingsRoute.Account(server.id, account.id), lastUsed(account))
		}
	}

	section {
		action(
			id = "remove_server",
			title = res(R.string.lbl_remove_server),
			command = SettingsCommand.RemoveServer(server.id),
			confirmation = SettingsConfirmation(
				question = res(R.string.look_settings_remove_server_question, server.name),
				message = res(R.string.lbl_remove_users),
				confirm = res(R.string.lbl_remove),
				cancel = res(R.string.lbl_cancel),
			),
		)
	}
}

/**
 * A saved account: signing it out, and removing it from this device.
 */
internal fun storedAccountPage(
	server: SettingsServer,
	account: SettingsAccount,
) = settingsPage("account_${account.id}", raw(account.name)) {
	section {
		info("server", res(R.string.lbl_server), raw(server.name))
		info("last_used", res(R.string.look_settings_last_used_title), raw(formatDate(account.lastUsed)))
		action(
			id = "sign_out_account",
			title = res(R.string.lbl_sign_out),
			command = SettingsCommand.SignOutAccount(server.id, account.id),
			confirmation = SettingsConfirmation(
				question = res(R.string.look_settings_sign_out_account_question, account.name),
				message = res(R.string.look_settings_sign_out_message),
				confirm = res(R.string.lbl_sign_out),
				cancel = res(R.string.lbl_cancel),
			),
			enabled = account.signedIn,
		)
		action(
			id = "remove_account",
			title = res(R.string.lbl_remove_user_content),
			command = SettingsCommand.RemoveAccount(server.id, account.id),
			confirmation = SettingsConfirmation(
				question = res(R.string.look_settings_remove_account_question, account.name),
				message = res(R.string.look_settings_remove_account_message),
				confirm = res(R.string.lbl_remove),
				cancel = res(R.string.lbl_cancel),
			),
		)
	}
}

/**
 * Who is signed in when the app starts: nobody, the last user, or one chosen account.
 */
internal data class AutoSignIn(
	val behavior: UserSelectBehavior,
	val serverId: UUID? = null,
	val userId: UUID? = null,
)

/**
 * Automatic sign-in, kept in three preferences. Only a chosen account has a server and a user.
 */
internal fun SettingsStores.autoSignInBinding() = SettingBinding(
	keys = setOf(
		AuthenticationPreferences.autoLoginUserBehavior.key,
		AuthenticationPreferences.autoLoginServerId.key,
		AuthenticationPreferences.autoLoginUserId.key,
	),
	get = {
		val behavior = authentication[AuthenticationPreferences.autoLoginUserBehavior]
		if (behavior == UserSelectBehavior.SPECIFIC_USER) AutoSignIn(
			behavior = behavior,
			serverId = authentication[AuthenticationPreferences.autoLoginServerId].toUUIDOrNull(),
			userId = authentication[AuthenticationPreferences.autoLoginUserId].toUUIDOrNull(),
		) else AutoSignIn(behavior)
	},
	set = { selection: AutoSignIn ->
		authentication[AuthenticationPreferences.autoLoginUserBehavior] = selection.behavior
		authentication[AuthenticationPreferences.autoLoginServerId] = selection.serverId?.toString().orEmpty()
		authentication[AuthenticationPreferences.autoLoginUserId] = selection.userId?.toString().orEmpty()
	},
)

/**
 * Nobody, the last user, then every saved account with the server it belongs to.
 */
private fun autoSignInOptions(servers: List<SettingsServer>) = buildList {
	add(
		ChoiceOption(
			value = AutoSignIn(UserSelectBehavior.DISABLED),
			label = res(R.string.user_picker_disable_title),
			summary = res(R.string.user_picker_disable_summary),
		),
	)
	add(
		ChoiceOption(
			value = AutoSignIn(UserSelectBehavior.LAST_USER),
			label = res(R.string.last_use),
			summary = res(R.string.user_picker_last_user_summary),
		),
	)
	for (server in servers) {
		for (account in server.accounts) {
			add(ChoiceOption(AutoSignIn(UserSelectBehavior.SPECIFIC_USER, server.id, account.id), raw(account.name), raw(server.name)))
		}
	}
}

private fun lastUsed(account: SettingsAccount) = res(R.string.look_settings_last_used, formatDate(account.lastUsed))

private fun formatDate(millis: Long): String = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(millis))
