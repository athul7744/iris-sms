package app.clearsms.ui.settings

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.clearsms.R
import app.clearsms.domain.model.EnabledSections
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/**
 * The settings layout contract: [SettingsSection] declaration order is the
 * top-level screen, [SettingsItem] declaration order is each sub-screen, so
 * these tests pin the exact top-level list, which sections open a
 * sub-screen and which are direct entries, the row order within each
 * section, the complete row inventory (nothing lost, nothing duplicated by
 * the split into sub-screens), that every row belongs to exactly one screen,
 * and the two conditional-visibility rules.
 */
@RunWith(RobolectricTestRunner::class)
class SettingsCatalogTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun title(item: SettingsItem) = context.getString(item.titleRes)

    private fun sectionTitle(section: SettingsSection) = context.getString(section.titleRes)

    private val everythingOn = SettingsVisibility(EnabledSections(), delayedSendEnabled = true)

    @Test
    fun `the top-level screen lists exactly these entries, in titled groups`() {
        val topLevel =
            settingsTopLevelEntries().map { entry ->
                context.getString(entry.section.group) to
                    when (entry) {
                        is SettingsTopLevelEntry.SubScreen -> sectionTitle(entry.section)
                        is SettingsTopLevelEntry.Direct -> title(entry.item)
                    }
            }
        assertThat(topLevel)
            .containsExactly(
                "App" to "Appearance",
                "App" to "Notifications",
                "App" to "Privacy",
                "Messages" to "Inbox",
                "Messages" to "Conversations",
                "Messages" to "Codes",
                "Messages" to "Blocked and deleted",
                "Money and due" to "Money",
                "Money and due" to "Due",
                "Your data" to "Sorting rules",
                "Your data" to "Backup",
                "Your data" to "Help and about",
            ).inOrder()
    }

    @Test
    fun `every page says in a few words what is inside`() {
        for (section in SettingsSection.entries) {
            val hint = context.getString(section.hintRes)
            assertWithMessage("$section").that(hint).isNotEmpty()
            assertWithMessage("$section").that(hint.length).isAtMost(30)
        }
    }

    @Test
    fun `every entry opens a sub-screen, no row sits on the main page`() {
        assertThat(settingsTopLevelEntries().filterIsInstance<SettingsTopLevelEntry.Direct>()).isEmpty()
        assertThat(SettingsItem.entries.filterNot { it.nested }).isEmpty()
    }

    @Test
    fun `every row belongs to exactly one screen - no orphans, none on two screens`() {
        // Totality: the per-section row lists partition the catalog. A row
        // that no section claims would be invisible; a row two sections
        // claimed would render twice. Both are impossible while this holds.
        val claimed = SettingsSection.entries.flatMap { it.items }
        assertThat(claimed).containsNoDuplicates()
        assertThat(claimed).containsExactlyElementsIn(SettingsItem.entries)
        for (item in SettingsItem.entries) {
            assertWithMessage("$item must be claimed by exactly one section")
                .that(SettingsSection.entries.count { item in it.items })
                .isEqualTo(1)
        }
        // And every screen a row can be on is one the top-level screen lists.
        val screens = settingsTopLevelEntries().map { it.section }
        assertThat(screens).containsExactlyElementsIn(SettingsSection.entries).inOrder()
    }

    @Test
    fun `each section's rows are contiguous so headers render exactly once`() {
        val sectionSequence = SettingsItem.entries.map { it.section }
        val distinctRuns =
            sectionSequence.fold(mutableListOf<SettingsSection>()) { runs, section ->
                if (runs.lastOrNull() != section) runs += section
                runs
            }
        assertThat(distinctRuns).containsNoDuplicates()
        // ...and in the same order the top-level screen lists them, so search
        // results (grouped by section) read top to bottom like Settings does.
        assertThat(distinctRuns).isEqualTo(SettingsSection.entries.toList())
    }

    @Test
    fun `rows within each section appear in the exact target order`() {
        val bySection = SettingsItem.entries.groupBy({ sectionTitle(it.section) }, ::title)
        assertThat(bySection.values.sumOf { it.size }).isEqualTo(SettingsItem.entries.size)
        assertThat(bySection["Appearance"])
            .containsExactly(
                "Theme",
                "Heading font",
                "Text size",
                "Time format",
                "Logos and photos",
                "Logo background",
                "Wallpaper colors",
            ).inOrder()
        assertThat(bySection["Notifications"])
            .containsExactly("Buttons", "Show amounts", "Sound and vibration")
            .inOrder()
        assertThat(bySection["Privacy"])
            .containsExactly("Lock app", "Lock again", "Hide text in notifications", "Show balances")
            .inOrder()
        assertThat(bySection["Conversations"])
            .containsExactly(
                "Details under bank messages",
                "Sort by",
                "Message actions",
                "Direct call",
                "Show in shortcuts and sharing",
                "Signature",
                "Picture messages",
                "Plain letters",
                "Delivery reports",
                "Delay before sending",
                "Sending delay",
            ).inOrder()
        assertThat(bySection["Codes"])
            .containsExactly("Auto copy", "Auto delete", "Code size", "Delete old codes")
            .inOrder()
        assertThat(bySection["Blocked and deleted"])
            .containsExactly("Blocked", "Muted senders", "Archive", "Recycle bin")
            .inOrder()
        assertThat(bySection["Inbox"])
            .containsExactly(
                "Show Inbox tab",
                "Start screen",
                "Order",
                "Shown",
                "Unread switch",
                "Swipe right",
                "Swipe left",
                "No-swipe area",
            ).inOrder()
        assertThat(bySection["Money"])
            .containsExactly("Show Money tab", "Opens on", "Order", "Shown", "Track cash", "Currency")
            .inOrder()
        assertThat(bySection["Due"])
            .containsExactly("Show Due tab", "Order", "Shown")
            .inOrder()
        assertThat(bySection["Sorting rules"])
            .containsExactly("Rules", "Sort messages again")
            .inOrder()
        assertThat(bySection["Backup"])
            .containsExactly("Back up", "Restore", "Back up settings", "Restore settings", "How often", "Folder")
            .inOrder()
        assertThat(bySection["Help and about"])
            .containsExactly(
                "Version",
                "Source code",
                "Share diagnostic logs",
                "UPI",
                "Paypal",
                "Star on GitHub",
                "Permissions",
                "Privacy policy",
                "Open source licenses",
            ).inOrder()
    }

    @Test
    fun `Permissions, Privacy policy and Licenses live on the About sub-screen`() {
        for (item in listOf(SettingsItem.PERMISSIONS, SettingsItem.PRIVACY_POLICY, SettingsItem.LICENSES)) {
            assertThat(item.section).isEqualTo(SettingsSection.ABOUT)
            assertThat(item.nested).isTrue()
        }
        assertThat(SettingsSection.ABOUT.items.takeLast(3))
            .containsExactly(SettingsItem.PERMISSIONS, SettingsItem.PRIVACY_POLICY, SettingsItem.LICENSES)
            .inOrder()
    }

    @Test
    fun `no title appears twice in one section`() {
        assertThat(SettingsItem.entries.map { it.section to title(it) }).containsNoDuplicates()
    }

    @Test
    fun `a row's hint stays short enough to read at a glance`() {
        val hints =
            R.string::class.java.fields
                .filter { it.name.startsWith("settings_") && "_summary" in it.name && !it.name.endsWith("short_summary") }
                .associate { it.name to context.getString(it.getInt(null)) }
        assertThat(hints).isNotEmpty()
        for ((name, hint) in hints - "settings_selection_action_order_summary") assertWithMessage(name).that(hint.length).isAtMost(60)
    }

    private fun search(query: String) = filterSettingsRows(SettingsItem.entries, query, ::title) { "" }

    @Test
    fun `sound and vibration trails the Notifications section and is searchable`() {
        assertThat(SettingsSection.NOTIFICATIONS.items.last()).isEqualTo(SettingsItem.SYSTEM_NOTIFICATION_SETTINGS)
        assertThat(search("vibration")).containsExactly(SettingsItem.SYSTEM_NOTIFICATION_SETTINGS)
    }

    @Test
    fun `blocked, muted, archived and deleted messages share one screen`() {
        assertThat(SettingsSection.CLEANUP.items)
            .containsExactly(SettingsItem.BLOCK_LIST, SettingsItem.MUTED_SENDERS, SettingsItem.ARCHIVED, SettingsItem.RECYCLE_BIN)
            .inOrder()
        assertThat(search("blocked")).containsExactly(SettingsItem.BLOCK_LIST)
        assertThat(search("muted")).containsExactly(SettingsItem.MUTED_SENDERS)
        assertThat(search("archive")).containsExactly(SettingsItem.ARCHIVED)
        assertThat(search("recycle bin")).containsExactly(SettingsItem.RECYCLE_BIN)
    }

    @Test
    fun `one switch covers the launcher menu and the share sheet, and its title says so`() {
        assertThat(search("shortcuts")).containsExactly(SettingsItem.CONVERSATION_SHORTCUTS)
        assertThat(search("sharing")).containsExactly(SettingsItem.CONVERSATION_SHORTCUTS)
    }

    @Test
    fun `direct call is ONE Conversations row and is searchable`() {
        // The operator asked for the toggle "in the notification action
        // setting and in Messages". The catalog contract above forbids one
        // row on two screens, so the preference is ONE row - in Messages,
        // where the Call button is a conversation control like the action
        // order it follows - and the notification-action picker shows the
        // SAME preference as a nested switch under its Call entry
        // (DirectCallNestedSwitch), not a second row.
        assertThat(SettingsItem.DIRECT_CALL.section).isEqualTo(SettingsSection.MESSAGES)
        assertThat(SettingsItem.entries.count { title(it) == "Direct call" }).isEqualTo(1)
        assertThat(SettingsItem.entries.filter { it.section == SettingsSection.NOTIFICATIONS }.map(::title))
            .doesNotContain("Direct call")
        assertThat(search("direct call")).containsExactly(SettingsItem.DIRECT_CALL)
        assertThat(search("call")).contains(SettingsItem.DIRECT_CALL)

        // The nested switch in the picker writes the same preference, and
        // the summary names the consequence - placed immediately, no
        // confirmation - so nobody opts in by accident.
        val screen =
            File(
                listOf("src/main/kotlin/app/clearsms", "app/src/main/kotlin/app/clearsms").first { File(it).isDirectory },
                "ui/settings/SettingsScreen.kt",
            ).readText()
        assertThat(screen).contains("DirectCallNestedSwitch(checked = directCall, onToggle = onDirectCall)")
        assertThat(screen).contains("onDirectCall = setDirectCall")
        val summary = context.getString(R.string.settings_direct_call_summary)
        assertThat(summary).contains("immediately")
        assertThat(summary).contains("no confirmation")
        assertThat(context.getString(R.string.settings_direct_call_short_summary)).contains("no confirmation")
    }

    @Test
    fun `backup location row sits directly after Backup frequency and is searchable`() {
        val backupRows = SettingsItem.entries.filter { it.section == SettingsSection.BACKUP }
        assertThat(backupRows.indexOf(SettingsItem.BACKUP_LOCATION))
            .isEqualTo(backupRows.indexOf(SettingsItem.BACKUP_FREQUENCY) + 1)
        assertThat(search("folder")).containsExactly(SettingsItem.BACKUP_LOCATION)
    }

    @Test
    fun `search over the catalog finds every Support row`() {
        assertThat(search("paypal")).containsExactly(SettingsItem.PAYPAL)
        assertThat(search("upi")).contains(SettingsItem.UPI)
        assertThat(search("star github")).containsExactly(SettingsItem.STAR_ON_GITHUB)
    }

    // ---- Support card, on Help and about -----------------------------------

    private fun supportRows(paypalEnabled: Boolean = PAYPAL_DONATION_ENABLED) =
        visibleSettingsItems(everythingOn, paypalEnabled).filter { it.cardTitle == R.string.settings_section_support }

    @Test
    fun `the card is labelled Support, and nothing still says Donate`() {
        assertThat(context.getString(R.string.settings_section_support)).isEqualTo("Support")
        assertThat(supportRows().map { it.section }.distinct()).containsExactly(SettingsSection.ABOUT)
        // No user-visible string anywhere still carries the old label.
        val strings = File(listOf("src/main/res/values", "app/src/main/res/values").first { File(it).isDirectory })
        val values = strings.listFiles { f -> f.extension == "xml" }!!.map { it.readText() }
        for (xml in values) {
            assertThat(xml).doesNotContain(">Donate<")
        }
    }

    @Test
    fun `Support shows UPI and Star on GitHub and NOT PayPal while the flag is off`() {
        // The shipped state: the constant is off, so the default argument
        // hides PayPal without any user-visible explanation.
        assertThat(PAYPAL_DONATION_ENABLED).isFalse()
        assertThat(supportRows()).containsExactly(SettingsItem.UPI, SettingsItem.STAR_ON_GITHUB).inOrder()
        assertThat(supportRows(paypalEnabled = false)).doesNotContain(SettingsItem.PAYPAL)
        assertThat(supportRows()).hasSize(2)
    }

    @Test
    fun `flipping the PayPal flag back restores the row between UPI and Star on GitHub`() {
        // Re-enabling is a one-line change of PAYPAL_DONATION_ENABLED; this
        // pins that the disabled path has not rotted (row, string, URL intact).
        assertThat(supportRows(paypalEnabled = true))
            .containsExactly(SettingsItem.UPI, SettingsItem.PAYPAL, SettingsItem.STAR_ON_GITHUB)
            .inOrder()
        assertThat(title(SettingsItem.PAYPAL)).isEqualTo("Paypal")
        assertThat(context.getString(R.string.url_donate_paypal)).startsWith("https://paypal.me/")
    }

    @Test
    fun `the PayPal flag touches nothing but its own row`() {
        val off = visibleSettingsItems(everythingOn, paypalEnabled = false)
        val on = visibleSettingsItems(everythingOn, paypalEnabled = true)
        assertThat(on - off).containsExactly(SettingsItem.PAYPAL)
        assertThat(off).isEqualTo(on - SettingsItem.PAYPAL)
    }

    @Test
    fun `a hidden PayPal row is also absent from search over the rendered rows`() {
        // The screen searches the rows it renders (visibleSettingsItems), so
        // a hidden row cannot be surfaced by typing its name either.
        val rendered = visibleSettingsItems(everythingOn)
        assertThat(filterSettingsRows(rendered, "paypal", ::title) { "" }).isEmpty()
        assertThat(filterSettingsRows(rendered, "star on github", ::title) { "" })
            .containsExactly(SettingsItem.STAR_ON_GITHUB)
        assertThat(filterSettingsRows(visibleSettingsItems(everythingOn, paypalEnabled = true), "paypal", ::title) { "" })
            .containsExactly(SettingsItem.PAYPAL)
    }

    @Test
    fun `Star on GitHub opens the repository through the SAME url_source_code string as Source code`() {
        assertThat(SettingsItem.STAR_ON_GITHUB.section).isEqualTo(SettingsSection.ABOUT)
        assertThat(SettingsItem.STAR_ON_GITHUB.nested).isTrue()
        assertThat(title(SettingsItem.STAR_ON_GITHUB)).isEqualTo("Star on GitHub")
        // The summary says why starring helps rather than just repeating the title.
        val summary = context.getString(R.string.settings_star_on_github_summary)
        assertThat(summary).contains("help")
        assertThat(summary).isNotEqualTo(title(SettingsItem.STAR_ON_GITHUB))
        // One URL, shared with About > Source code, so the two can never drift.
        val screen =
            File(
                listOf("src/main/kotlin/app/clearsms", "app/src/main/kotlin/app/clearsms").first { File(it).isDirectory },
                "ui/settings/SettingsScreen.kt",
            ).readText()
        val starBranch = screen.substringAfter("SettingsItem.STAR_ON_GITHUB ->").substringBefore("SettingsItem.PERMISSIONS ->")
        assertThat(starBranch).contains("R.string.url_source_code")
        assertThat(starBranch).contains("onOpenLink(url)")
        assertThat(starBranch).doesNotContain("https://")
        val sourceBranch = screen.substringAfter("SettingsItem.SOURCE_CODE ->").substringBefore("SettingsItem.SHARE_LOGS ->")
        assertThat(sourceBranch).contains("R.string.url_source_code")
        // The resource is the repository, and it resolves through ExternalLinks
        // like every other link row (snackbar, not crash, when nothing handles it).
        assertThat(context.getString(R.string.url_source_code)).isEqualTo("https://github.com/itsluminous/ClearSMS")
        assertThat(context.resources.getIdentifier("url_star_on_github", "string", context.packageName)).isEqualTo(0)
    }

    @Test
    fun `share diagnostic logs lives on the About sub-screen after Source code and is searchable`() {
        assertThat(SettingsItem.SHARE_LOGS.section).isEqualTo(SettingsSection.ABOUT)
        assertThat(SettingsItem.SHARE_LOGS.nested).isTrue()
        val aboutRows = SettingsSection.ABOUT.items
        assertThat(aboutRows.indexOf(SettingsItem.SHARE_LOGS)).isEqualTo(aboutRows.indexOf(SettingsItem.SOURCE_CODE) + 1)
        assertThat(search("diagnostic logs")).containsExactly(SettingsItem.SHARE_LOGS)
    }

    @Test
    fun `search finds every About row, including the three that moved in`() {
        assertThat(search("source code")).containsExactly(SettingsItem.SOURCE_CODE)
        assertThat(search("diagnostic")).containsExactly(SettingsItem.SHARE_LOGS)
        assertThat(search("permissions")).contains(SettingsItem.PERMISSIONS)
        assertThat(search("privacy")).contains(SettingsItem.PRIVACY_POLICY)
        assertThat(search("licenses")).contains(SettingsItem.LICENSES)
    }

    @Test
    fun `every row is reachable by searching its own title`() {
        SettingsItem.entries.forEach { item ->
            assertThat(search(title(item))).contains(item)
        }
    }

    @Test
    fun `all sections enabled and delayed sending on shows every row - bar the flagged-off PayPal`() {
        assertThat(visibleSettingsItems(everythingOn, paypalEnabled = true)).isEqualTo(SettingsItem.entries.toList())
        assertThat(visibleSettingsItems(everythingOn)).isEqualTo(SettingsItem.entries - SettingsItem.PAYPAL)
    }

    @Test
    fun `the sending-delay row is hidden while delayed sending is off, present when on`() {
        // Meaningless while the toggle is off - same rule as a disabled
        // section's child rows. The toggle itself always stays.
        val off = visibleSettingsItems(everythingOn.copy(delayedSendEnabled = false), paypalEnabled = true)
        assertThat(off).doesNotContain(SettingsItem.DELAYED_SEND_DELAY)
        assertThat(off).contains(SettingsItem.DELAYED_SEND)
        // Nothing else is affected by the toggle.
        assertThat(off).isEqualTo(SettingsItem.entries - SettingsItem.DELAYED_SEND_DELAY)

        val on = visibleSettingsItems(everythingOn.copy(delayedSendEnabled = true), paypalEnabled = true)
        assertThat(on).contains(SettingsItem.DELAYED_SEND_DELAY)
        assertThat(on.indexOf(SettingsItem.DELAYED_SEND_DELAY)).isEqualTo(on.indexOf(SettingsItem.DELAYED_SEND) + 1)
    }

    @Test
    fun `a disabled section keeps only its master switch, other sections untouched`() {
        val visible =
            visibleSettingsItems(
                everythingOn.copy(sections = EnabledSections(inbox = true, finance = false, alerts = true)),
                paypalEnabled = true,
            )
        // Finance collapses to the one row that can bring it back - so its
        // sub-screen stays listed and reachable, showing just that toggle.
        assertThat(visible.filter { it.section == SettingsSection.FINANCE })
            .containsExactly(SettingsItem.SHOW_FINANCE_TAB)
        // ...and nothing outside Finance is affected, except Show balance:
        // it moved to Privacy (#192) but still goes with the Finance tab.
        assertThat(visible.filter { it.section != SettingsSection.FINANCE })
            .isEqualTo(
                SettingsItem.entries.filter { it.section != SettingsSection.FINANCE && it != SettingsItem.SHOW_BALANCE },
            )
        // The section's top-level entry never disappears: the way back must stay a tap away.
        assertThat(settingsTopLevelEntries().map { it.section }).contains(SettingsSection.FINANCE)
    }

    @Test
    fun `each disabled section hides its own child rows and only those`() {
        val onlyAlerts =
            visibleSettingsItems(
                everythingOn.copy(sections = EnabledSections(inbox = false, finance = false, alerts = true)),
                paypalEnabled = true,
            )
        // The start screen is about every tab, so it outlives the Inbox tab.
        assertThat(onlyAlerts.filter { it.section == SettingsSection.INBOX })
            .containsExactly(SettingsItem.SHOW_INBOX_TAB, SettingsItem.DEFAULT_SCREEN)
        assertThat(onlyAlerts.filter { it.section == SettingsSection.FINANCE })
            .containsExactly(SettingsItem.SHOW_FINANCE_TAB)
        assertThat(onlyAlerts.filter { it.section == SettingsSection.ALERTS })
            .isEqualTo(SettingsItem.entries.filter { it.section == SettingsSection.ALERTS })
        // The master switches always survive - they are the way back.
        assertThat(onlyAlerts).containsAtLeast(
            SettingsItem.SHOW_INBOX_TAB,
            SettingsItem.SHOW_FINANCE_TAB,
            SettingsItem.SHOW_ALERTS_TAB,
        )
    }

    // ---- Top-level icons ---------------------------------------------------

    private val sourceRoot =
        File(listOf("src/main/kotlin/app/clearsms", "app/src/main/kotlin/app/clearsms").first { File(it).isDirectory })

    @Test
    fun `every top-level entry leads with its section's icon`() {
        for (entry in settingsTopLevelEntries()) assertThat(entry.icon).isEqualTo(entry.section.icon)
    }

    @Test
    fun `top-level icons are distinct and all from the outlined set`() {
        val icons = SettingsSection.entries.map { it.icon }
        // Two rows sharing a glyph would look like a copy-paste mistake.
        assertThat(icons).containsNoDuplicates()
        assertThat(icons.map { it.name }).containsNoDuplicates()
        // One visual weight across the screen: outlined only (plain or
        // auto-mirrored), never a filled/rounded/sharp variant.
        for (icon in icons) {
            assertWithMessage("${icon.name} must be an outlined Material icon")
                .that(icon.name)
                .matches("^(AutoMirrored\\.)?Outlined\\.[A-Za-z]+$")
        }
    }

    @Test
    fun `every row on a sub-screen has an outlined icon`() {
        for (item in SettingsItem.entries) {
            assertWithMessage("$item").that(item.icon.name).matches("^(AutoMirrored\\.)?Outlined\\.[A-Za-z]+$")
        }
    }

    @Test
    fun `the screen takes every top-level icon from the catalog and renders it decoratively`() {
        val screen = File(sourceRoot, "ui/settings/SettingsScreen.kt").readText()

        // Every surface reads the icon off the catalog.
        assertThat(screen).contains("leadingIcon = { it.section.icon }")
        assertThat(Regex("leadingIcon = \\{ it\\.item\\?\\.icon \\}").findAll(screen).count()).isEqualTo(2)

        // Decorative: every tile passes a null content description, so
        // TalkBack announces the row's label once.
        val tile = File(sourceRoot, "ui/components/Facts.kt").readText().substringAfter("fun IconTile(")
        assertThat(tile).contains("contentDescription = null")
        // ...and every row-level leading slot is a tile, so no row can
        // sneak in a described (double-announcing) icon.
        val leading = Regex("leadingContent = (\\{ )?(\\w+)").findAll(screen).map { it.groupValues[2] }.toSet()
        assertThat(leading).containsExactly("rowTile", "SectionTile")
    }

    @Test
    fun `Money and Due wear their own tab's colours, taken from the theme`() {
        val screen = File(sourceRoot, "ui/settings/SettingsScreen.kt").readText()
        val tile = screen.substringAfter("private fun SectionTile(").substringBefore("private fun rowTile(")
        assertThat(tile).contains("SettingsSection.FINANCE -> AppSection.FINANCE")
        assertThat(tile).contains("SettingsSection.ALERTS -> AppSection.ALERTS")
        // SectionTheme leaves wallpaper colours alone.
        assertThat(tile).contains("SectionTheme(home)")
        assertThat(screen).doesNotContain("Color(0x")
    }

    @Test
    fun `a card keeps its rows when a row before them is hidden`() {
        // Cards only ever grow down the list, so grouping never reorders rows.
        val groups = SettingsSection.entries.map { it.group }
        assertThat(groups).isEqualTo(groups.sortedBy { groups.indexOf(it) })
        assertThat(SettingsItem.entries.map { it.card }).isInOrder()
        // The delay row is hidden while delayed sending is off; its neighbours stay apart.
        assertThat(SettingsItem.DELAYED_SEND_DELAY.card).isEqualTo(SettingsItem.DELAYED_SEND.card)
        assertThat(SettingsItem.OTP_AUTO_COPY.card).isEqualTo(SettingsItem.DELAYED_SEND.card)
        // What used to be pages of their own are cards.
        assertThat(SettingsItem.SIGNATURE.cardTitle).isEqualTo(R.string.settings_section_sending)
        assertThat(SettingsItem.STAR_ON_GITHUB.cardTitle).isEqualTo(R.string.settings_section_support)
        assertThat(SettingsItem.PERMISSIONS.cardTitle).isNull()
        assertThat(SettingsItem.OTP_AUTO_COPY.cardTitle).isNull()
        assertThat(SettingsItem.SWIPE_LEFT.cardTitle).isEqualTo(R.string.settings_group_swipes)
        assertThat(SettingsItem.SHOW_INBOX_TAB.cardTitle).isNull()
    }
}
