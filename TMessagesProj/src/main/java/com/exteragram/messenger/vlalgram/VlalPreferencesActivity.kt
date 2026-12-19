package com.exteragram.messenger.vlalgram

import android.content.Context
import android.view.View
import com.exteragram.messenger.preferences.BasePreferencesActivity
import org.telegram.messenger.LocaleController.getString
import org.telegram.messenger.R
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter
import java.util.ArrayList

class VlalPreferencesActivity : BasePreferencesActivity() {

    enum class VlalItem {
        BOT,
        SIGNATURE,
        GHOST,
        ROOT
    }

    companion object {
        private const val HEADER_ID = 100
    }

    private lateinit var headerCell: VlalHeaderSettingsCell

    override fun getTitle(): String = getString(R.string.VlalPreferencesTitle)

    override fun createView(context: Context): View {
        headerCell = VlalHeaderSettingsCell(context)
        return super.createView(context)
    }

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        items.add(UItem.asCustomShadow(headerCell, 198).setId(HEADER_ID))

        items.add(UItem.asHeader(getString(R.string.VlalCategoryEcosystem)))
        items.add(
            uButton(
                VlalItem.BOT,
                getString(R.string.VlalBotTitle),
                R.drawable.msg_bot,
                subtext = getString(R.string.VlalBotInfo),
                linkAlias = "vlalbot",
            )
        )
        items.add(UItem.asShadow())

        items.add(UItem.asHeader(getString(R.string.VlalCategoryMessages)))
        items.add(
            uButton(
                VlalItem.SIGNATURE,
                getString(R.string.VlalPreferencesSignature),
                R.drawable.msg_edit,
                subtext = getString(R.string.VlalPreferencesInfo),
                linkAlias = "signature",
            )
        )
        items.add(UItem.asShadow())

        items.add(UItem.asHeader(getString(R.string.VlalCategoryGhost)))
        items.add(
            uButton(
                VlalItem.GHOST,
                getString(R.string.VlalGhostTitle),
                R.drawable.msg_secret,
                subtext = getString(R.string.VlalGhostInfo),
                linkAlias = "ghost",
            )
        )
        items.add(
            uButton(
                VlalItem.ROOT,
                getString(R.string.VlalRootTitle),
                R.drawable.msg_permissions,
                subtext = if (VlalRootKeepAlive.isEnabled())
                    (if (VlalRootKeepAlive.isRootGranted()) getString(R.string.VlalRootActive) else getString(R.string.VlalRootWaiting))
                else getString(R.string.VlalRootInfo),
                linkAlias = "rootkeepalive",
            )
        )
        items.add(UItem.asShadow())
    }

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        when (item.id) {
            VlalItem.BOT.ordinal + 1 -> presentFragment(VlalBotPreferencesActivity())
            VlalItem.SIGNATURE.ordinal + 1 -> presentFragment(SignaturePreferencesActivity())
            VlalItem.GHOST.ordinal + 1 -> presentFragment(GhostPreferencesActivity())
            VlalItem.ROOT.ordinal + 1 -> presentFragment(VlalRootPreferencesActivity())
        }
    }
}
