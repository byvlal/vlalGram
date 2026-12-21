package com.exteragram.messenger.vlalgram

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.view.View
import com.exteragram.messenger.preferences.BasePreferencesActivity
import com.exteragram.messenger.vlalgram.pill.PillOverlayService
import org.telegram.messenger.LocaleController
import org.telegram.messenger.LocaleController.getString
import org.telegram.messenger.R
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter
import java.util.ArrayList

/** Настройки оверлей-пилюли уведомлений. */
class PillPreferencesActivity : BasePreferencesActivity() {

    private enum class PillItem {
        ENABLE,
        PERMISSION,
        DURATION,
        SHOW_TEXT,
        QUICK_REPLY,
        PREVIEW
    }

    override fun getTitle(): String = getString(R.string.VlalPillTitle)

    private fun hasOverlayPermission(): Boolean = Settings.canDrawOverlays(context)

    private fun durationLabel(): String = LocaleController.formatString(R.string.VlalPillSeconds, PillConfig.getDuration())

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        val allowed = hasOverlayPermission()
        items.add(
            uCheck(
                PillItem.ENABLE,
                getString(R.string.VlalPillEnable),
                PillConfig.isEnabled(),
                subtext = getString(R.string.VlalPillEnableInfo),
            )
        )
        items.add(
            uButton(
                PillItem.PERMISSION,
                getString(R.string.VlalPillPermission),
                R.drawable.msg_permissions,
                value = if (allowed) getString(R.string.VlalPillPermissionGranted)
                else getString(R.string.VlalPillPermissionMissing),
                subtext = getString(R.string.VlalPillPermissionInfo),
                accent = !allowed,
            )
        )
        items.add(
            uButton(
                PillItem.DURATION,
                getString(R.string.VlalPillDuration),
                value = durationLabel(),
                subtext = getString(R.string.VlalPillDurationInfo),
            )
        )
        items.add(
            uCheck(
                PillItem.SHOW_TEXT,
                getString(R.string.VlalPillShowText),
                PillConfig.isShowText(),
                subtext = getString(R.string.VlalPillShowTextInfo),
            )
        )
        items.add(
            uCheck(
                PillItem.QUICK_REPLY,
                getString(R.string.VlalPillQuickReply),
                PillConfig.isQuickReply(),
                subtext = getString(R.string.VlalPillQuickReplyInfo),
            )
        )
        items.add(
            uButton(
                PillItem.PREVIEW,
                getString(R.string.VlalPillPreview),
                R.drawable.msg_send,
                subtext = getString(R.string.VlalPillPreviewInfo),
                showDivider = false,
            )
        )
        items.add(UItem.asShadow(getString(R.string.VlalPillInfo)))
    }

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        when (item.id) {
            PillItem.ENABLE.ordinal + 1 -> toggleBooleanSettingAndRefresh(item) { PillConfig.setEnabled(it) }
            PillItem.PERMISSION.ordinal + 1 -> openOverlaySettings()
            PillItem.DURATION.ordinal + 1 -> {
                val options = (2..10).map { LocaleController.formatString(R.string.VlalPillSeconds, it) }.toTypedArray()
                showListDialog(
                    item,
                    options,
                    getString(R.string.VlalPillDuration),
                    PillConfig.getDuration() - 2,
                ) { index ->
                    PillConfig.setDuration(index + 2)
                }
            }
            PillItem.SHOW_TEXT.ordinal + 1 -> toggleBooleanSettingAndRefresh(item) { PillConfig.setShowText(it) }
            PillItem.QUICK_REPLY.ordinal + 1 -> toggleBooleanSettingAndRefresh(item) { PillConfig.setQuickReply(it) }
            PillItem.PREVIEW.ordinal + 1 -> showPreview()
        }
    }

    override fun onResume() {
        super.onResume()
        listView.adapter?.update(true)
    }

    private fun openOverlaySettings() {
        val activityContext = context ?: return
        val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + activityContext.packageName))
        try {
            activityContext.startActivity(intent)
        } catch (ignore: Exception) {
            activityContext.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION))
        }
    }

    private fun showPreview() {
        val activityContext = context ?: return
        if (!Settings.canDrawOverlays(activityContext)) {
            showDialog(
                org.telegram.ui.ActionBar.AlertDialog.Builder(activityContext, resourceProvider)
                    .setTitle(getString(R.string.VlalPillTitle))
                    .setMessage(getString(R.string.VlalPillNeedPermission))
                    .setPositiveButton(getString(R.string.OK), null)
                    .create()
            )
            return
        }
        PillOverlayService.showPreview(activityContext)
    }
}
