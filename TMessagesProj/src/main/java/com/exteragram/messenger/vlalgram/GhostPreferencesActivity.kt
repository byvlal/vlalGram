package com.exteragram.messenger.vlalgram

import android.view.View
import com.exteragram.messenger.preferences.BasePreferencesActivity
import org.telegram.messenger.LocaleController.getString
import org.telegram.messenger.R
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter
import java.util.ArrayList

/**
 * Режим призрака: не светить online/typing/просмотр историй/прочтение,
 * «читать при взаимодействии» и приватность «был в сети».
 */
class GhostPreferencesActivity : BasePreferencesActivity() {

    private enum class GhostItem {
        ONLINE,
        TYPING,
        STORY,
        READ,
        READ_INTERACTION
    }

    override fun getTitle(): String = getString(R.string.VlalGhostTitle)

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        items.add(
            uCheck(
                GhostItem.ONLINE,
                getString(R.string.VlalGhostOnline),
                GhostConfig.isHideOnline(),
                subtext = getString(R.string.VlalGhostOnlineInfo),
            )
        )
        items.add(
            uCheck(
                GhostItem.TYPING,
                getString(R.string.VlalGhostTyping),
                GhostConfig.isHideTyping(),
                subtext = getString(R.string.VlalGhostTypingInfo),
            )
        )
        items.add(
            uCheck(
                GhostItem.STORY,
                getString(R.string.VlalGhostStory),
                GhostConfig.isHideStory(),
                subtext = getString(R.string.VlalGhostStoryInfo),
            )
        )
        items.add(
            uCheck(
                GhostItem.READ,
                getString(R.string.VlalGhostRead),
                GhostConfig.isHideRead(),
                subtext = getString(R.string.VlalGhostReadInfo),
            )
        )
        if (GhostConfig.isHideRead()) {
            items.add(
                uCheck(
                    GhostItem.READ_INTERACTION,
                    getString(R.string.VlalGhostReadInteraction),
                    GhostConfig.isReadOnInteraction(),
                    subtext = getString(R.string.VlalGhostReadInteractionInfo),
                )
            )
        }
        items.add(UItem.asShadow(getString(R.string.VlalGhostInfo)))
    }

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        when (item.id) {
            GhostItem.ONLINE.ordinal + 1 -> toggleBooleanSettingAndRefresh(item) {
                GhostConfig.setHideOnline(it)
                GhostController.onHideOnlineChanged(it)
            }
            GhostItem.TYPING.ordinal + 1 -> toggleBooleanSettingAndRefresh(item) {
                GhostConfig.setHideTyping(it)
            }
            GhostItem.STORY.ordinal + 1 -> toggleBooleanSettingAndRefresh(item) {
                GhostConfig.setHideStory(it)
            }
            GhostItem.READ.ordinal + 1 -> {
                toggleBooleanSettingAndRefresh(item) { GhostConfig.setHideRead(it) }
                listView.adapter?.update(true)
            }
            GhostItem.READ_INTERACTION.ordinal + 1 -> toggleBooleanSettingAndRefresh(item) {
                GhostConfig.setReadOnInteraction(it)
            }
        }
    }
}
