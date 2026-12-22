package com.example.data.iptv

import java.io.FileNotFoundException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/** Turns a failed request to the provider into one plain Hebrew sentence for the viewer, never with a link or a login. */
object SyncErrorText {
    /** The series page did not load. */
    fun seriesDetails(error: Throwable?): String = friendly(error, "הספק לא שלח את פרטי הסדרה. נסה שוב בעוד רגע.")

    /** [fallback]: for an error this can't explain. */
    fun friendly(error: Throwable?, fallback: String = "סנכרון הספק נכשל. נסה שוב בעוד רגע."): String {
        val chain = generateSequence(error) { it.cause }.toList()
        val message = error?.message.orEmpty()
        return when {
            chain.any { it is UnknownHostException || it is ConnectException } ->
                "אין חיבור לשרת של הספק. בדוק את האינטרנט ונסה שוב."
            // Includes SocketTimeoutException.
            chain.any { it is InterruptedIOException } ->
                "הספק לא עונה כרגע (תם הזמן). נסה שוב בעוד רגע."
            chain.any { it is SSLException } ->
                "החיבור המאובטח לספק נכשל. נסה שוב, ואם זה חוזר בדוק את כתובת השרת."
            chain.any { it is FileNotFoundException } ->
                "כתובת הרשימה לא נמצאה אצל הספק. בדוק את הכתובת בהגדרות הספק."
            Regex("""\b(401|403)\b""").containsMatchIn(message) ->
                "הספק דחה את פרטי הכניסה. ייתכן שהמנוי הסתיים או שהסיסמה השתנתה."
            Regex("""\b5\d\d\b""").containsMatchIn(message) ->
                "לשרת של הספק יש תקלה כרגע. נסה שוב מאוחר יותר."
            // The app's own messages are already Hebrew sentences: keep them. A parser's message is
            // English around a piece of the reply, and may hold Hebrew names or a link.
            message.firstOrNull()?.let { it in '\u0590'..'\u05FF' } == true && "://" !in message -> message
            else -> fallback
        }
    }
}
