package com.aarsht7.motamot.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import com.aarsht7.motamot.MainActivity
import com.aarsht7.motamot.data.Repository
import com.aarsht7.motamot.R
import com.aarsht7.motamot.model.*
import java.util.Date

object WidgetViews {
    fun update(context: Context, id: Int, data: LearningData, time: WidgetTime) {
        val session = data.widgetSessions[id] ?: return showError(context, id)
        val views = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Exact launcher sizes give each orientation its own readable text boundaries.
            @Suppress("DEPRECATION")
            val exact = AppWidgetManager.getInstance(context).getAppWidgetOptions(id)
                .getParcelableArrayList<SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES)
            val sizes = exact?.filter { it.width >= 110 && it.height >= 110 }?.distinct()?.take(16)?.takeIf { it.isNotEmpty() }
                ?: listOf(SizeF(110f, 110f), SizeF(160f, 160f), SizeF(220f, 160f),
                    SizeF(340f, 170f), SizeF(220f, 280f), SizeF(340f, 340f))
            RemoteViews(sizes.associateWith { size -> build(context, id, data, session, time,
                compact = size.height < 280 || size.width < 220, widthDp = size.width.toInt(), heightDp = size.height.toInt()) })
        } else build(context, id, data, session, time)
        AppWidgetManager.getInstance(context).updateAppWidget(id, views)
    }

    internal fun compactSize(context: Context, id: Int): Boolean = AppWidgetManager.getInstance(context)
        .getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 160) < 280

    private fun width(context: Context, id: Int) = AppWidgetManager.getInstance(context)
        .getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 220).coerceAtLeast(110)
    private fun height(context: Context, id: Int) = AppWidgetManager.getInstance(context)
        .getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 160).coerceAtLeast(110)

    internal fun build(context: Context, id: Int, data: LearningData, session: WidgetSession, time: WidgetTime,
                       compact: Boolean = compactSize(context, id), widthDp: Int = width(context, id),
                       heightDp: Int = if (compact) height(context, id) else height(context, id).coerceAtLeast(280)): RemoteViews {
        val dark = isDark(context, data.preferences.theme)
        val scale = context.resources.configuration.fontScale.coerceAtLeast(1f)
        val narrow = widthDp < 220 || heightDp < 160 || (compact && scale > 1.3f)
        val tiny = heightDp < 160
        return baseViews(context, dark, compact || narrow, narrow).apply {
            if (!compact && !narrow && scale > 1.3f) setViewVisibility(R.id.widget_hint, View.GONE)
            val number = if (session.complete) session.cards.size else session.position + 1
            val progress = if (narrow) "$number/${session.cards.size}" else context.getString(R.string.widget_progress, number, session.cards.size)
            setTextViewText(R.id.widget_progress, if (session.empty) "" else progress)
            if (tiny) {
                setViewVisibility(R.id.widget_header, View.GONE)
                setViewVisibility(R.id.widget_small_progress, if (scale <= 1.3f) View.VISIBLE else View.GONE)
                setTextViewText(R.id.widget_small_progress, "${session.level?.name?.plus(" · ").orEmpty()}$progress")
            }
            val undo = session.undo
            val canUndo = undo != null && data.reviews[undo.wordId]?.lastEventId == undo.eventId
            setViewVisibility(R.id.widget_undo, if (canUndo && !narrow) View.VISIBLE else View.GONE)
            setOnClickPendingIntent(R.id.widget_undo, action(context, id, WidgetAction.UNDO, session))
            val open = Intent(context, MainActivity::class.java)
                .setData(Uri.parse("motamot://widget/$id/open"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            val openApp = PendingIntent.getActivity(context, id, open,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            if (narrow) {
                setOnClickPendingIntent(R.id.widget_header, if (canUndo) action(context, id, WidgetAction.UNDO, session) else openApp)
                setImageViewResource(R.id.widget_brand, if (canUndo) {
                    if (dark) R.drawable.widget_icon_undo_dark else R.drawable.widget_icon_undo_light
                } else if (dark) R.drawable.brand_wordmark_dark else R.drawable.brand_wordmark_light)
                setContentDescription(R.id.widget_header, context.getString(if (canUndo) R.string.widget_undo_description else R.string.widget_open_app) + ". " + progress)
            } else {
                setOnClickPendingIntent(R.id.widget_brand, openApp)
                setContentDescription(R.id.widget_brand, context.getString(R.string.widget_open_app))
            }

            if (session.empty) {
                val level = session.level?.name ?: context.getString(R.string.widget_all_levels)
                setTextViewText(R.id.widget_prompt, if (narrow) context.getString(R.string.widget_empty_short)
                    else context.getString(R.string.widget_no_filter_words))
                setContentDescription(R.id.widget_prompt, context.getString(R.string.widget_no_filter_words))
                setTextViewText(R.id.widget_type, level)
                if (narrow) setViewVisibility(R.id.widget_progress, View.GONE)
                if (tiny) setTextViewText(R.id.widget_small_progress, level)
                setContentDescription(R.id.widget_type, level)
                setTextViewText(R.id.widget_hint, context.getString(R.string.widget_choose_level_hint))
                setViewVisibility(R.id.widget_ratings, View.GONE)
                setViewVisibility(R.id.widget_reveal, View.VISIBLE)
                setImageViewResource(R.id.widget_reveal, if (dark) R.drawable.widget_icon_open_dark else R.drawable.widget_icon_open_light)
                setContentDescription(R.id.widget_reveal, context.getString(R.string.widget_open_app))
                setOnClickPendingIntent(R.id.widget_reveal, openApp)
                setOnClickPendingIntent(R.id.widget_prompt, openApp)
            } else if (session.complete) {
                setTextViewText(R.id.widget_prompt, context.getString(if (narrow) R.string.widget_done_short else R.string.widget_complete))
                val at = Date(time.wallMs + session.remaining(time))
                val clock = android.text.format.DateFormat.getTimeFormat(context).format(at)
                if (tiny) {
                    setTextViewText(R.id.widget_prompt, context.getString(R.string.widget_done_short))
                    setTextViewText(R.id.widget_small_progress, clock)
                    setContentDescription(R.id.widget_prompt, context.getString(R.string.widget_next_at, clock))
                }
                setTextViewText(R.id.widget_type, if (narrow) clock
                    else context.getString(if (compact) R.string.widget_next_at_compact else R.string.widget_next_at, clock))
                if (narrow) setViewVisibility(R.id.widget_progress, View.GONE)
                setContentDescription(R.id.widget_type, context.getString(R.string.widget_next_at, clock))
                setTextViewText(R.id.widget_hint, context.getString(R.string.widget_complete_hint, session.cards.size))
                setViewVisibility(R.id.widget_ratings, View.GONE)
                setViewVisibility(R.id.widget_reveal, View.VISIBLE)
                setImageViewResource(R.id.widget_reveal, if (dark) R.drawable.widget_icon_refresh_dark else R.drawable.widget_icon_refresh_light)
                setContentDescription(R.id.widget_reveal, context.getString(R.string.widget_new_now))
                setOnClickPendingIntent(R.id.widget_reveal, action(context, id, WidgetAction.REFRESH, session))
                if (!tiny) setContentDescription(R.id.widget_prompt, context.getString(R.string.widget_complete))
                setOnClickPendingIntent(R.id.widget_prompt, action(context, id, WidgetAction.RENDER, session))
            } else {
                val card = requireNotNull(session.current)
                val shown = if (session.revealed) card.answer(session.reverse) else card.prompt(session.reverse)
                val textHeight = when { tiny -> heightDp - 56 - if (scale <= 1.3f) (16 * scale).toInt() else 0
                    narrow -> heightDp - 104; compact -> heightDp - 112
                    else -> heightDp - 154 - (48 * scale).toInt() }
                val part = WidgetText.part(context, shown, session.textOffset,
                    widthDp - if (narrow) 8 else if (compact) 16 else 32, textHeight.coerceAtLeast(24))
                setTextViewText(R.id.widget_prompt, part.text)
                val continueLabel = context.getString(if (session.revealed) R.string.widget_continue_answer else R.string.widget_continue_question)
                val partDescription = if (part.more)
                    context.getString(R.string.widget_next_part_description, part.text, continueLabel) else part.text
                setContentDescription(R.id.widget_prompt, partDescription +
                    if (tiny && card.informal) ". " + context.getString(R.string.informal_tag) else "")
                val french = if (session.revealed) session.reverse else !session.reverse
                val language = context.getString(if (french) R.string.widget_french else R.string.widget_english)
                val kind = when {
                    card.sentence -> context.getString(R.string.widget_sentence)
                    card.kind == "noun" && card.gender == "f" -> context.getString(R.string.widget_noun_feminine)
                    card.kind == "noun" && card.gender == "m" -> context.getString(R.string.widget_noun_masculine)
                    card.kind == "noun" -> context.getString(R.string.widget_noun_both)
                    else -> card.kind.replaceFirstChar(Char::titlecase)
                }
                val levelLabel = card.level?.let { " · ${it.name}" }.orEmpty()
                val informalLabel = if (card.informal) " · " + context.getString(R.string.informal_tag) else ""
                val metadata = context.getString(R.string.widget_card_type, language, kind) + levelLabel + informalLabel
                if (narrow && scale > 1.3f) setViewVisibility(R.id.widget_type, View.GONE)
                val compactKind = if (card.level != null && !card.sentence && card.kind == "noun")
                    when (card.gender) { "m" -> "n. m"; "f" -> "n. f"; else -> "n. m/f" } else kind
                setTextViewText(R.id.widget_type, if (narrow) listOfNotNull(
                    card.gender.takeIf { !card.sentence }, card.level?.name).joinToString("\n").ifBlank { if (french) "FR" else "EN" }
                    else if (compact) compactKind + levelLabel + informalLabel else metadata)
                setContentDescription(R.id.widget_type, metadata)
                if (narrow) setContentDescription(R.id.widget_header,
                    context.getString(if (canUndo) R.string.widget_undo_description else R.string.widget_open_app) + ". " + progress + ". " + metadata)
                setTextViewText(R.id.widget_hint, context.getString(if (session.revealed) R.string.widget_answer_hint else R.string.widget_recall_hint))
                setViewVisibility(R.id.widget_ratings, if (session.revealed && !part.more) View.VISIBLE else View.GONE)
                setViewVisibility(R.id.widget_reveal, if (session.revealed && !part.more) View.GONE else View.VISIBLE)
                val next = action(context, id, if (part.more) WidgetAction.NEXT_PART else WidgetAction.REVEAL,
                    session, nextOffset = if (part.more) part.end else 0)
                setContentDescription(R.id.widget_reveal, if (part.more) continueLabel else context.getString(R.string.widget_reveal))
                if (part.more) setImageViewResource(R.id.widget_reveal, if (dark) R.drawable.widget_icon_open_dark else R.drawable.widget_icon_open_light)
                setOnClickPendingIntent(R.id.widget_prompt, next)
                setOnClickPendingIntent(R.id.widget_reveal, next)
                setOnClickPendingIntent(R.id.widget_again, action(context, id, WidgetAction.AGAIN, session))
                setOnClickPendingIntent(R.id.widget_known, action(context, id, WidgetAction.KNOWN, session))
            }
        }
    }

    private fun isDark(context: Context, theme: ThemeMode): Boolean = when (theme) {
            ThemeMode.DARK -> true
            ThemeMode.LIGHT -> false
            ThemeMode.SYSTEM -> context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        }

    private fun baseViews(context: Context, dark: Boolean, compact: Boolean, narrow: Boolean = false): RemoteViews {
        fun color(light: Int, night: Int) = context.getColor(if (dark) night else light)
        val content = color(R.color.mot_light_text, R.color.mot_dark_text)
        val muted = color(R.color.mot_light_text_secondary, R.color.mot_dark_text_secondary)
        return RemoteViews(context.packageName, if (narrow) R.layout.widget_practice_square else if (compact) R.layout.widget_practice_compact else R.layout.widget_practice).apply {
            setInt(android.R.id.background, "setBackgroundResource", if (dark) R.drawable.widget_background_dark else R.drawable.widget_background_light)
            setInt(R.id.widget_reveal, "setBackgroundResource", if (dark) R.drawable.widget_primary_dark else R.drawable.widget_primary_light)
            setInt(R.id.widget_again, "setBackgroundResource", if (dark) R.drawable.widget_again_dark else R.drawable.widget_again_light)
            setInt(R.id.widget_known, "setBackgroundResource", if (dark) R.drawable.widget_known_dark else R.drawable.widget_known_light)
            listOf(R.id.widget_brand, R.id.widget_undo, R.id.widget_prompt).forEach {
                setInt(it, "setBackgroundResource", if (dark) R.drawable.widget_touch_dark else R.drawable.widget_touch_light)
            }
            if (narrow) setInt(R.id.widget_header, "setBackgroundResource", if (dark) R.drawable.widget_touch_dark else R.drawable.widget_touch_light)
            setImageViewResource(R.id.widget_brand, if (dark) R.drawable.brand_wordmark_dark else R.drawable.brand_wordmark_light)
            setImageViewResource(R.id.widget_undo, if (dark) R.drawable.widget_icon_undo_dark else R.drawable.widget_icon_undo_light)
            setImageViewResource(R.id.widget_reveal, if (dark) R.drawable.widget_icon_reveal_dark else R.drawable.widget_icon_reveal_light)
            setImageViewResource(R.id.widget_again, if (dark) R.drawable.widget_icon_again_dark else R.drawable.widget_icon_again_light)
            setImageViewResource(R.id.widget_known, if (dark) R.drawable.widget_icon_known_dark else R.drawable.widget_icon_known_light)
            setTextColor(R.id.widget_prompt, content)
            listOf(R.id.widget_progress, R.id.widget_type, R.id.widget_hint).forEach { setTextColor(it, muted) }
        }
    }

    internal fun action(context: Context, id: Int, op: WidgetAction, session: WidgetSession?, nextOffset: Int = 0): PendingIntent {
        val intent = Intent(context, PracticeWidgetProvider::class.java).setAction(WidgetUpdates.ACTION)
            .setData(Uri.parse("motamot://widget/$id/${session?.id.orEmpty()}/${session?.position ?: -1}/${session?.revealed ?: false}/${session?.textOffset ?: 0}/$op/$nextOffset"))
            .addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
            .putExtra(WidgetUpdates.ID, id).putExtra(WidgetUpdates.OP, op.name)
            .putExtra(WidgetUpdates.SESSION, session?.id.orEmpty())
            .putExtra(WidgetUpdates.POSITION, session?.position ?: -1)
            .putExtra(WidgetUpdates.REVEALED, session?.revealed ?: false)
            .putExtra(WidgetUpdates.TEXT_OFFSET, session?.textOffset ?: 0)
            .putExtra(WidgetUpdates.NEXT_TEXT_OFFSET, nextOffset)
        return PendingIntent.getBroadcast(context, id, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    fun showError(context: Context, id: Int) {
        if (id !in WidgetUpdates.ids(context)) return
        val compact = compactSize(context, id)
        val narrow = width(context, id) < 220 || height(context, id) < 160
        val dark = isDark(context, Repository(context.applicationContext).changes.value?.preferences?.theme ?: ThemeMode.SYSTEM)
        val views = baseViews(context, dark, compact || narrow, narrow).apply {
            setTextViewText(R.id.widget_prompt, context.getString(if (narrow) R.string.widget_retry else R.string.widget_error))
            setContentDescription(R.id.widget_prompt, context.getString(R.string.widget_error_hint))
            if (narrow) setViewVisibility(R.id.widget_header, View.GONE)
            setTextViewText(R.id.widget_type, context.getString(if (compact) R.string.widget_practice else R.string.widget_label))
            setTextViewText(R.id.widget_hint, context.getString(R.string.widget_error_hint))
            setTextViewText(R.id.widget_progress, "")
            setViewVisibility(R.id.widget_undo, View.GONE)
            setViewVisibility(R.id.widget_ratings, View.GONE)
            setViewVisibility(R.id.widget_reveal, View.VISIBLE)
            setImageViewResource(R.id.widget_reveal, if (dark) R.drawable.widget_icon_refresh_dark else R.drawable.widget_icon_refresh_light)
            setContentDescription(R.id.widget_reveal, context.getString(R.string.widget_retry))
            setOnClickPendingIntent(R.id.widget_reveal, action(context, id, WidgetAction.RENDER, null))
        }
        AppWidgetManager.getInstance(context).updateAppWidget(id, views)
    }
}
