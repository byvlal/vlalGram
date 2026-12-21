package com.exteragram.messenger.vlalgram

import android.view.View
import com.exteragram.messenger.preferences.BasePreferencesActivity
import org.telegram.messenger.LocaleController.getString
import org.telegram.messenger.R
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter
import java.util.ArrayList

/** Конструктор списка чатов: раскладка, бейджи, акцент, разделители, секции, превью. */
class ChatListStylePreferencesActivity : BasePreferencesActivity() {

    private enum class ListItem {
        MODE,
        BADGE,
        ACCENT,
        HIDE_DIVIDERS,
        SECTIONS,
        SHOW_PREVIEW
    }

    override fun getTitle(): String = getString(R.string.VlalChatListTitle)

    private fun modeLabel(mode: Int): String = when (mode) {
        ChatListStyleConfig.MODE_COMPACT -> getString(R.string.VlalChatListModeCompact)
        ChatListStyleConfig.MODE_CARDS -> getString(R.string.VlalChatListModeCards)
        ChatListStyleConfig.MODE_GRID -> getString(R.string.VlalChatListModeGrid)
        ChatListStyleConfig.MODE_AVATARS -> getString(R.string.VlalChatListModeAvatars)
        else -> getString(R.string.VlalChatListModeDefault)
    }

    private fun badgeLabel(badge: Int): String = when (badge) {
        ChatListStyleConfig.BADGE_DOT -> getString(R.string.VlalChatListBadgeDot)
        ChatListStyleConfig.BADGE_OUTLINE -> getString(R.string.VlalChatListBadgeOutline)
        else -> getString(R.string.VlalChatListBadgeDefault)
    }

    private fun accentLabels(): Array<String> = arrayOf(
        getString(R.string.VlalChatStyleDefault),
        getString(R.string.VlalChatStyleBlue),
        getString(R.string.VlalChatStyleGreen),
        getString(R.string.VlalChatStylePurple),
        getString(R.string.VlalChatStyleOrange),
        getString(R.string.VlalChatStyleRed),
        getString(R.string.VlalChatStylePink),
        getString(R.string.VlalChatStyleTeal),
    )

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        items.add(
            uButton(
                ListItem.MODE,
                getString(R.string.VlalChatListMode),
                R.drawable.msg_list,
                value = modeLabel(ChatListStyleConfig.getMode()),
            )
        )
        items.add(
            uButton(
                ListItem.BADGE,
                getString(R.string.VlalChatListBadges),
                value = badgeLabel(ChatListStyleConfig.getBadgeStyle()),
            )
        )
        items.add(
            uButton(
                ListItem.ACCENT,
                getString(R.string.VlalChatListAccent),
                value = accentLabels()[ChatListStyleConfig.getAccentIndex().coerceIn(0, 7)],
            )
        )
        items.add(
            uCheck(
                ListItem.HIDE_DIVIDERS,
                getString(R.string.VlalChatListDividers),
                ChatListStyleConfig.isHideDividers(),
                subtext = getString(R.string.VlalChatListDividersInfo),
            )
        )
        items.add(
            uCheck(
                ListItem.SECTIONS,
                getString(R.string.VlalChatListSections),
                ChatListStyleConfig.isSectionHeaders(),
                subtext = getString(R.string.VlalChatListSectionsInfo),
            )
        )
        items.add(
            uCheck(
                ListItem.SHOW_PREVIEW,
                getString(R.string.VlalChatListShowPreview),
                ChatListStyleConfig.isShowPreview(),
                subtext = getString(R.string.VlalChatListShowPreviewInfo),
                showDivider = false,
            )
        )
        items.add(UItem.asShadow(getString(R.string.VlalChatListInfo)))
    }

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        when (item.id) {
            ListItem.MODE.ordinal + 1 -> {
                val options = Array(5) { modeLabel(it) }
                showListDialog(
                    item, options, getString(R.string.VlalChatListMode), ChatListStyleConfig.getMode()
                ) { ChatListStyleConfig.setMode(it) }
            }
            ListItem.BADGE.ordinal + 1 -> {
                val options = Array(3) { badgeLabel(it) }
                showListDialog(
                    item, options, getString(R.string.VlalChatListBadges), ChatListStyleConfig.getBadgeStyle()
                ) { ChatListStyleConfig.setBadgeStyle(it) }
            }
            ListItem.ACCENT.ordinal + 1 -> showListDialog(
                item, accentLabels(), getString(R.string.VlalChatListAccent), ChatListStyleConfig.getAccentIndex()
            ) { ChatListStyleConfig.setAccentIndex(it) }
            ListItem.HIDE_DIVIDERS.ordinal + 1 -> toggleBooleanSettingAndRefresh(item) {
                ChatListStyleConfig.setHideDividers(it)
            }
            ListItem.SECTIONS.ordinal + 1 -> toggleBooleanSettingAndRefresh(item) {
                ChatListStyleConfig.setSectionHeaders(it)
            }
            ListItem.SHOW_PREVIEW.ordinal + 1 -> toggleBooleanSettingAndRefresh(item) {
                ChatListStyleConfig.setShowPreview(it)
            }
        }
    }
}
