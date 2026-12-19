package com.exteragram.messenger.vlalgram

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.text.InputType
import android.text.TextUtils
import android.util.TypedValue
import android.view.View
import android.widget.LinearLayout
import com.exteragram.messenger.preferences.BasePreferencesActivity
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.LocaleController
import org.telegram.messenger.LocaleController.getString
import org.telegram.messenger.R
import org.telegram.messenger.Utilities
import org.telegram.ui.ActionBar.AlertDialog
import org.telegram.ui.ActionBar.Theme
import org.telegram.ui.Components.EditTextBoldCursor
import org.telegram.ui.Components.LayoutHelper
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter
import java.net.InetSocketAddress
import java.net.Socket
import java.util.ArrayList
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket

/**
 * Подключение к серверу vlalBot по адресу/порту (напрямую, без Telegram).
 * Этап 1: настройки адреса и реальная проверка доступности сервера.
 */
class VlalBotPreferencesActivity : BasePreferencesActivity() {

    private enum class Item {
        HOST,
        PORT,
        TLS,
        LINK_STATUS,
        CONNECT,
        DISCONNECT,
        CHECK,
        RESET
    }

    private var statusText: CharSequence? = null

    override fun getTitle(): String = getString(R.string.VlalBotTitle)

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        items.add(
            uButton(
                Item.HOST,
                getString(R.string.VlalBotServer),
                R.drawable.msg_bot,
                value = if (VlalBotConfig.isConfigured()) VlalBotConfig.getHost() else getString(R.string.VlalBotNotSet),
            )
        )
        items.add(
            uButton(
                Item.PORT,
                getString(R.string.VlalBotPort),
                value = VlalBotConfig.getPort().toString(),
            )
        )
        items.add(
            uCheck(
                Item.TLS,
                getString(R.string.VlalBotTls),
                VlalBotConfig.isTls(),
            )
        )
        items.add(
            uButton(
                Item.LINK_STATUS,
                getString(R.string.VlalBotLink),
                value = if (VlalBotConfig.isLinked()) {
                    LocaleController.formatString(R.string.VlalBotLinkedUser, VlalBotConfig.getLinkedUserId().toString())
                } else {
                    getString(R.string.VlalBotNotLinked)
                },
                showDivider = false,
            )
        )
        items.add(UItem.asShadow())
        if (VlalBotConfig.isLinked()) {
            items.add(
                uButton(
                    Item.DISCONNECT,
                    getString(R.string.VlalBotDisconnect),
                    subtext = getString(R.string.VlalBotDisconnectInfo),
                    red = true,
                )
            )
        } else {
            items.add(
                uButton(
                    Item.CONNECT,
                    getString(R.string.VlalBotConnect),
                    subtext = getString(R.string.VlalBotConnectInfo),
                    accent = true,
                )
            )
        }
        items.add(UItem.asShadow())
        items.add(
            uButton(
                Item.CHECK,
                getString(R.string.VlalBotCheck),
                subtext = statusText ?: getString(R.string.VlalBotCheckInfo),
                accent = true,
            )
        )
        items.add(
            uButton(
                Item.RESET,
                getString(R.string.VlalBotReset),
                subtext = getString(R.string.VlalBotResetInfo),
                red = true,
                showDivider = false,
            )
        )
        items.add(UItem.asShadow())
    }

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        when (item.id) {
            Item.HOST.ordinal + 1 -> showHostDialog()
            Item.PORT.ordinal + 1 -> showPortDialog()
            Item.TLS.ordinal + 1 -> {
                toggleBooleanSettingAndRefresh(item) { VlalBotConfig.setTls(it) }
                statusText = null
            }
            Item.CONNECT.ordinal + 1 -> startLink()
            Item.DISCONNECT.ordinal + 1 -> disconnect()
            Item.CHECK.ordinal + 1 -> checkConnection()
            Item.RESET.ordinal + 1 -> showResetDialog()
        }
    }

    private fun refresh() {
        listView?.adapter?.update(true)
    }

    private fun createInput(context: Context, hint: CharSequence, value: String, numeric: Boolean): EditTextBoldCursor {
        return EditTextBoldCursor(context).apply {
            lineYFix = true
            setTextSize(TypedValue.COMPLEX_UNIT_DIP, 18f)
            setText(value)
            setHintText(hint)
            setTextColor(Theme.getColor(Theme.key_dialogTextBlack, resourceProvider))
            setHintColor(Theme.getColor(Theme.key_groupcreate_hintText, resourceProvider))
            isFocusable = true
            isSingleLine = true
            inputType = if (numeric) InputType.TYPE_CLASS_NUMBER else InputType.TYPE_CLASS_TEXT
            background = null
            setLineColors(
                Theme.getColor(Theme.key_windowBackgroundWhiteInputField, resourceProvider),
                Theme.getColor(Theme.key_windowBackgroundWhiteInputFieldActivated, resourceProvider),
                Theme.getColor(Theme.key_text_RedRegular, resourceProvider)
            )
            setCursorColor(Theme.getColor(Theme.key_windowBackgroundWhiteInputFieldActivated, resourceProvider))
            setPadding(0, AndroidUtilities.dp(6f), 0, AndroidUtilities.dp(6f))
        }
    }

    private fun showHostDialog() {
        val activityContext = context ?: return
        val editText = createInput(
            activityContext,
            getString(R.string.VlalBotHostHint),
            VlalBotConfig.getHost(),
            false
        )
        val container = LinearLayout(activityContext).apply {
            orientation = LinearLayout.VERTICAL
            addView(
                editText,
                LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 24f, 0f, 24f, 10f)
            )
        }
        AlertDialog.Builder(activityContext, resourceProvider)
            .setTitle(getString(R.string.VlalBotServer))
            .makeCustomMaxHeight()
            .setView(container)
            .setWidth(AndroidUtilities.dp(292f))
            .setPositiveButton(getString(R.string.Done)) { dialogInterface, _ ->
                val value = editText.text?.toString()?.trim()?.lowercase() ?: ""
                VlalBotConfig.setHost(value)
                statusText = null
                refresh()
                dialogInterface.dismiss()
            }
            .setNegativeButton(getString(R.string.Cancel), null)
            .show()
    }

    private fun showPortDialog() {
        val activityContext = context ?: return
        val editText = createInput(
            activityContext,
            getString(R.string.VlalBotPortHint),
            VlalBotConfig.getPort().toString(),
            true
        )
        val container = LinearLayout(activityContext).apply {
            orientation = LinearLayout.VERTICAL
            addView(
                editText,
                LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 24f, 0f, 24f, 10f)
            )
        }
        AlertDialog.Builder(activityContext, resourceProvider)
            .setTitle(getString(R.string.VlalBotPort))
            .makeCustomMaxHeight()
            .setView(container)
            .setWidth(AndroidUtilities.dp(292f))
            .setPositiveButton(getString(R.string.Done)) { dialogInterface, _ ->
                val port = editText.text?.toString()?.trim()?.toIntOrNull()
                if (port == null || port < 1 || port > 65535) {
                    AndroidUtilities.shakeView(editText)
                    return@setPositiveButton
                }
                VlalBotConfig.setPort(port)
                statusText = null
                refresh()
                dialogInterface.dismiss()
            }
            .setNegativeButton(getString(R.string.Cancel), null)
            .show()
    }

    private fun showResetDialog() {
        val activityContext = context ?: return
        AlertDialog.Builder(activityContext, resourceProvider)
            .setTitle(getString(R.string.VlalBotReset))
            .setMessage(getString(R.string.VlalBotResetInfo))
            .setPositiveButton(getString(R.string.Reset)) { dialogInterface, _ ->
                VlalBotConfig.reset()
                statusText = null
                refresh()
                dialogInterface.dismiss()
            }
            .setNegativeButton(getString(R.string.Cancel), null)
            .show()
    }

    /** Реальная проверка: TCP-подключение (и TLS-хендшейк, если включён). */
    private fun checkConnection() {
        val host = VlalBotConfig.getHost()
        if (TextUtils.isEmpty(host)) {
            statusText = getString(R.string.VlalBotNeedHost)
            refresh()
            return
        }
        val port = VlalBotConfig.getPort()
        val tls = VlalBotConfig.isTls()
        statusText = getString(R.string.VlalBotChecking)
        refresh()
        Utilities.globalQueue.postRunnable {
            var ok = false
            var error: String? = null
            var socket: Socket? = null
            val started = System.currentTimeMillis()
            try {
                val raw = Socket()
                raw.connect(InetSocketAddress(host, port), TIMEOUT_MS)
                if (tls) {
                    val ssl = SSLContext.getDefault().socketFactory.createSocket(raw, host, port, true) as SSLSocket
                    ssl.soTimeout = TIMEOUT_MS
                    ssl.startHandshake()
                    socket = ssl
                } else {
                    socket = raw
                }
                ok = true
            } catch (t: Throwable) {
                error = t.message ?: t.javaClass.simpleName
            } finally {
                try {
                    socket?.close()
                } catch (ignore: Throwable) {
                }
            }
            val elapsed = System.currentTimeMillis() - started
            AndroidUtilities.runOnUIThread {
                statusText = if (ok) {
                    LocaleController.formatString(R.string.VlalBotCheckOk, elapsed)
                } else {
                    LocaleController.formatString(R.string.VlalBotCheckFail, error ?: "")
                }
                refresh()
            }
        }
    }

    private val botListener = object : VlalBotClient.Listener {
        override fun onStateChanged(connected: Boolean, linked: Boolean) {
            refresh()
        }

        override fun onLinkKey(key: String, bot: String, expiresIn: Int) {
            val linkCommand = "/link " + key
            val activityContext = context ?: return
            try {
                val cm = activityContext.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("vlalBot", linkCommand))
            } catch (ignore: Throwable) {
            }
            AlertDialog.Builder(activityContext, resourceProvider)
                .setTitle(getString(R.string.VlalBotLinkKeyTitle))
                .setMessage(LocaleController.formatString(R.string.VlalBotLinkKeyText, key, "@" + bot, linkCommand))
                .setPositiveButton(getString(R.string.OK)) { dialogInterface, _ ->
                    messagesController.openByUserName(bot, this@VlalBotPreferencesActivity, 1)
                    dialogInterface.dismiss()
                }
                .setNegativeButton(getString(R.string.Cancel), null)
                .show()
        }

        override fun onCommands(items: MutableList<VlalBotClient.VlalBotCommand>?) {
        }

        override fun onExecResult(req: String?, ok: Boolean, detail: String?, active: Boolean) {
        }
    }

    private fun startLink() {
        if (!VlalBotConfig.isConfigured()) {
            statusText = getString(R.string.VlalBotNeedHost)
            refresh()
            return
        }
        VlalBotClient.getInstance().setListener(botListener)
        VlalBotClient.getInstance().start()
        VlalBotClient.getInstance().requestLink()
        statusText = getString(R.string.VlalBotConnecting)
        refresh()
    }

    private fun disconnect() {
        VlalBotClient.getInstance().stop()
        VlalBotConfig.reset()
        refresh()
    }

    override fun onResume() {
        super.onResume()
        VlalBotClient.getInstance().setListener(botListener)
        refresh()
    }

    override fun onPause() {
        super.onPause()
        VlalBotClient.getInstance().setListener(null)
    }

    companion object {
        private const val TIMEOUT_MS = 7000
    }
}
