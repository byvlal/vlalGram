package com.exteragram.messenger.vlalgram

import android.view.View
import com.exteragram.messenger.preferences.BasePreferencesActivity
import org.telegram.messenger.LocaleController.getString
import org.telegram.messenger.R
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter
import java.util.ArrayList

/** Настройки папок архива. */
class ArchivePreferencesActivity : BasePreferencesActivity() {

    private enum class ArchiveItem {
        ENABLE,
        MANAGE
    }

    override fun getTitle(): String = getString(R.string.VlalArchiveTitle)

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        items.add(
            uCheck(
                ArchiveItem.ENABLE,
                getString(R.string.VlalArchiveEnable),
                ArchiveFolderStore.isEnabled(),
                subtext = getString(R.string.VlalArchiveEnableInfo),
            )
        )
        items.add(
            uButton(
                ArchiveItem.MANAGE,
                getString(R.string.VlalArchiveManage),
                R.drawable.msg_archive,
                accent = true,
            )
        )
        items.add(UItem.asShadow(getString(R.string.VlalArchiveInfo)))
    }

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        when (item.id) {
            ArchiveItem.ENABLE.ordinal + 1 -> toggleBooleanSettingAndRefresh(item) {
                ArchiveFolderStore.setEnabled(it)
            }
            ArchiveItem.MANAGE.ordinal + 1 -> presentFragment(ArchiveFoldersActivity())
        }
    }
}
