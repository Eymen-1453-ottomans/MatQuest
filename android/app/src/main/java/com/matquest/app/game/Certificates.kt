/*
 * Certificates.kt — MatQuest
 *
 * Belge doğrulama kodu. Biçim (Mac sürümüyle AYNI, böylece iki uygulama da birbirinin
 * belgesini doğrulayabilir):
 *
 *     MM10-<kıta no>-<yyMMdd>-<puan 3 hane>-<imza>        örn. MM10-3-261203-092-7F3A9C
 *     imza = SHA-256("MM10|<küçük harf isim>|<kıta no>|<yyMMdd>|<puan>") ilk 3 baytın HEX'i
 *
 * Kod ya da isim değiştirilirse imza tutmaz → belge GEÇERSİZ çıkar. Bu, uygulama içi
 * (çevrimdışı) bir kontroldür; resmî bir kurum onayı değildir ve belgede de böyle yazar.
 */
package com.matquest.app.game

import com.matquest.app.data.Continent
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CertificateCodes {
    private val tr = Locale.forLanguageTag("tr-TR")

    private fun stamp(date: Date) = SimpleDateFormat("yyMMdd", Locale.US).format(date)

    fun displayDate(millis: Long): String = SimpleDateFormat("d MMMM yyyy", tr).format(Date(millis))

    fun signature(name: String, continentNo: Int, stamp: String, score: Int): String {
        val norm = name.trim().lowercase(tr)
        val raw = "MM10|$norm|$continentNo|$stamp|$score"
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.take(3).joinToString("") { "%02X".format(it.toInt() and 0xFF) }
    }

    fun code(name: String, continent: Continent, score: Int, issuedAt: Long): String {
        val st = stamp(Date(issuedAt))
        val sig = signature(name, continent.no, st, score)
        return "MM10-${continent.no}-$st-${"%03d".format(score)}-$sig"
    }

    data class Verification(
        val valid: Boolean,
        val message: String,
        val continent: Continent? = null,
        val score: Int? = null,
        val date: Date? = null,
    )

    fun verify(rawCode: String, name: String, continents: List<Continent>): Verification {
        val parts = rawCode.trim().uppercase(Locale.US).split("-")
        val no = parts.getOrNull(1)?.toIntOrNull()
        val score = parts.getOrNull(3)?.toIntOrNull()
        val date = parts.getOrNull(2)?.let {
            runCatching { SimpleDateFormat("yyMMdd", Locale.US).apply { isLenient = false }.parse(it) }.getOrNull()
        }
        if (parts.size != 5 || parts[0] != "MM10" || no == null || score == null || date == null) {
            return Verification(false, "Kod biçimi hatalı. Örnek: MM10-3-261203-092-7F3A9C")
        }
        val c = continents.firstOrNull { it.no == no }
            ?: return Verification(false, "Böyle bir kıta yok.")
        val ok = signature(name, no, parts[2], score) == parts[4]
        return Verification(
            ok,
            if (ok) "Belge GEÇERLİ ✓" else "Belge doğrulanamadı: kod ya da isim eşleşmiyor.",
            c, score, date,
        )
    }
}
