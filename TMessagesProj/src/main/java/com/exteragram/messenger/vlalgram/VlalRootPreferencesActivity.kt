package com.exteragram.messenger.vlalgram

import android.view.View
import com.exteragram.messenger.preferences.BasePreferencesActivity
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.LocaleController
import org.telegram.messenger.LocaleController.getString
import org.telegram.messenger.R
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter
import java.util.ArrayList

/**
 * «Держаться в памяти»: рут-проверка su раз в 15 с, пока рут не выдан;
 * после выдачи — поддержание процесса живым и ручная проверка с кд 5 с.
 */
class VlalRootPreferencesActivity : BasePreferencesActivity() {

    private enum class RootItem {
        ENABLE,
        STATUS,
        CHECK
    }

    private var statusText: String? = null

    override fun getTitle(): String = getString(R.string.VlalRootTitle)

    private fun summary(): String {
        if (!VlalRootKeepAlive.isEnabled()) return getString(R.string.VlalRootDisabled)
        return if (VlalRootKeepAlive.isRootGranted()) getString(R.string.VlalRootActive)
        else getString(R.string.VlalRootWaiting)
    }

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        items.add(
            uCheck(
                RootItem.ENABLE,
                getString(R.string.VlalRootEnable),
                VlalRootKeepAlive.isEnabled(),
                subtext = getString(R.string.VlalRootEnableInfo),
            )
        )
        items.add(
            uButton(
                RootItem.STATUS,
                getString(R.string.VlalRootStatus),
                R.drawable.msg_permissions,
                value = statusText ?: summary(),
                subtext = getString(R.string.VlalRootInfo),
            )
        )
        items.add(
            uButton(
                RootItem.CHECK,
                getString(R.string.VlalRootCheck),
                R.drawable.msg_permissions,
                subtext = if (VlalRootKeepAlive.isEnabled()) getString(R.string.VlalRootCheckInfo)
                else getString(R.string.VlalRootDisabled),
                accent = true,
            ).apply {
                setEnabled(VlalRootKeepAlive.isEnabled() && VlalRootKeepAlive.manualCooldownLeft() <= 0)
            }
        )
        items.add(UItem.asShadow(getString(R.string.VlalRootShadow)))
    }

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        when (item.id) {
            RootItem.ENABLE.ordinal + 1 -> {
                toggleBooleanSettingAndRefresh(item) {
                    VlalRootKeepAlive.setEnabled(it)
                    statusText = null
                }
                listView.adapter?.update(true)
            }
            RootItem.STATUS.ordinal + 1 -> {
                statusText = null
                listView.adapter?.update(true)
            }
            RootItem.CHECK.ordinal + 1 -> runCheck()
        }
    }

    private fun runCheck() {
        if (!VlalRootKeepAlive.isEnabled()) {
            statusText = getString(R.string.VlalRootDisabled)
            listView.adapter?.update(true)
            return
        }
        statusText = getString(R.string.VlalRootChecking)
        listView.adapter?.update(true)
        VlalRootKeepAlive.manualCheck { granted, detail, cooldownLeft ->
            statusText = when {
                detail == "disabled" -> getString(R.string.VlalRootDisabled)
                detail == "cooldown" ->
                    LocaleController.formatString(R.string.VlalRootCooldown, ((cooldownLeft + 999) / 1000).toInt())
                granted -> getString(R.string.VlalRootCheckOk)
                else -> getString(R.string.VlalRootCheckFail)
            }
            listView.adapter?.update(true)
            val left = VlalRootKeepAlive.manualCooldownLeft()
            if (left > 0) {
                AndroidUtilities.runOnUIThread({ listView.adapter?.update(true) }, left + 50)
            }
        }
        val nowLeft = VlalRootKeepAlive.manualCooldownLeft()
        if (nowLeft > 0) {
            AndroidUtilities.runOnUIThread({ listView.adapter?.update(true) }, nowLeft + 50)
        }
    }
}
