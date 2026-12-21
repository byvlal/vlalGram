package com.exteragram.messenger.vlalgram

import android.view.View
import com.exteragram.messenger.preferences.BasePreferencesActivity
import org.telegram.messenger.DialogObject
import org.telegram.messenger.LocaleController.getString
import org.telegram.messenger.R
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter
import java.util.ArrayList

/** Выбор чата для экрана «Стиль чата». */
class ChatStylePickerActivity : BasePreferencesActivity() {

    private val ids = ArrayList<Long>()
    private val titles = ArrayList<String>()

    override fun getTitle(): String = getString(R.string.VlalChatStyleTitle)

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        ids.clear()
        titles.clear()
        for (dialog in messagesController.getDialogs(0)) {
            if (dialog == null || DialogObject.isFolderDialogId(dialog.id)) continue
            ids.add(dialog.id)
            titles.add(messagesController.getPeerName(dialog.id) ?: dialog.id.toString())
            if (ids.size >= 100) break
        }
        if (ids.isEmpty()) {
            items.add(UItem.asShadow(getString(R.string.VlalChatStyleNoChats)))
            return
        }
        for ((index, title) in titles.withIndex()) {
            items.add(
                uButton(
                    index + 1,
                    title,
                    R.drawable.msg_theme,
                    showDivider = index == titles.size - 1,
                )
            )
        }
        items.add(UItem.asShadow(getString(R.string.VlalChatStyleInfo)))
    }

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        val index = item.id - 1
        if (index !in ids.indices) return
        presentFragment(ChatStylePreferencesActivity.create(ids[index]))
    }
}
