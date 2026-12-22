package com.example.data.iptv

import java.io.FileNotFoundException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/** Turns a provider-sync failure into one plain Hebrew sentence for the viewer. */
object SyncErrorText {
    fun friendly(error: Throwable?): String {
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
            // The app's own messages are already Hebrew sentences: keep them.
            message.any { it in '\u0590'..'\u05FF' } -> message
            else -> "סנכרון הספק נכשל. נסה שוב בעוד רגע."
        }
    }
}
