package uz.itcode.ogoh.core.audio

import android.annotation.SuppressLint
import android.content.Context

/**
 * Text of a phrase in the app language (`voice_{key}` strings): the TTS fallback (09 §1.1) and
 * the notification ("Oldinda: Tezlik kamerasi · 420 m") use the same words as the voice.
 */
// Strings are named after phrase keys, so the id is looked up by name.
@SuppressLint("DiscouragedApi")
fun Phrase.text(context: Context): String? {
    val id = context.resources.getIdentifier("voice_$key", "string", context.packageName)
    return if (id == 0) null else context.getString(id)
}
