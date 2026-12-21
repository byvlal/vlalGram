package com.exteragram.messenger.vlalgram

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import org.telegram.messenger.AndroidUtilities
import org.telegram.ui.ActionBar.Theme

/** Живой предпросмотр стиля чата: входящий/исходящий пузырь и акцентная точка. */
class ChatStylePreviewCell(context: Context) : View(context) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private var accentIndex = 0
    private var bubbleIndex = 0
    private var maskHeader = false

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(AndroidUtilities.dp(140f), MeasureSpec.EXACTLY))
    }

    fun setStyle(style: ChatStyleConfig.Style) {
        accentIndex = style.accent
        bubbleIndex = style.bubble
        maskHeader = style.maskHeader
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val padding = AndroidUtilities.dp(16f).toFloat()
        val bubbleHeight = AndroidUtilities.dp(38f).toFloat()
        val inWidth = width * 0.58f
        val outWidth = width * 0.48f
        val radius = AndroidUtilities.dp(14f).toFloat()

        if (maskHeader) {
            val base = Theme.getColor(Theme.key_windowBackgroundWhiteGrayText, null)
            paint.color = Color.argb(34, Color.red(base), Color.green(base), Color.blue(base))
            rect.set(padding, padding, width - padding, padding + AndroidUtilities.dp(22f))
            canvas.drawRoundRect(rect, radius, radius, paint)
        }

        paint.color = Theme.getColor(Theme.key_chat_inBubble)
        rect.set(padding, AndroidUtilities.dp(46f).toFloat(), padding + inWidth, AndroidUtilities.dp(46f).toFloat() + bubbleHeight)
        canvas.drawRoundRect(rect, radius, radius, paint)

        val customBubble = ChatStyleConfig.getBubbleColor(bubbleIndex)
        paint.color = if (customBubble == 0) Theme.getColor(Theme.key_chat_outBubble) else customBubble
        rect.set(width - padding - outWidth, AndroidUtilities.dp(92f).toFloat(), width - padding, AndroidUtilities.dp(92f).toFloat() + bubbleHeight)
        canvas.drawRoundRect(rect, radius, radius, paint)

        val customAccent = ChatStyleConfig.getAccentColor(accentIndex)
        paint.color = if (customAccent == 0) Theme.getColor(Theme.key_featuredStickers_addButton) else customAccent
        canvas.drawCircle(padding + outWidth - AndroidUtilities.dp(10f), AndroidUtilities.dp(92f).toFloat() + bubbleHeight / 2f, AndroidUtilities.dp(5f).toFloat(), paint)
    }
}
