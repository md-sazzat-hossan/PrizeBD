package com.example.data

import com.google.firebase.Timestamp
import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale

object PrizeMatcher {
    const val PAID_VALIDITY_DAYS = 365L
    const val PAID_VALIDITY_MILLIS = PAID_VALIDITY_DAYS * 24L * 60L * 60L * 1000L

    private val bnDigits = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')
    private val enDigits = charArrayOf('0', '1', '2', '3', '4', '5', '6', '7', '8', '9')
    private val bnMonths = arrayOf(
        "জানুয়ারি", "ফেব্রুয়ারি", "মার্চ", "এপ্রিল", "মে", "জুন",
        "জুলাই", "আগস্ট", "সেপ্টেম্বর", "অক্টোবর", "নভেম্বর", "ডিসেম্বর"
    )

    fun toEnglishDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            val idx = bnDigits.indexOf(ch)
            sb.append(if (idx >= 0) enDigits[idx] else ch)
        }
        return sb.toString()
    }

    fun toBengaliDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            val idx = enDigits.indexOf(ch)
            sb.append(if (idx >= 0) bnDigits[idx] else ch)
        }
        return sb.toString()
    }

    fun normalizeSingleBond(raw: String): String? {
        val digits = toEnglishDigits(raw).filter { it.isDigit() }
        if (digits.isEmpty() || digits.length > 7) return null
        return digits.padStart(7, '0')
    }

    /**
     * Parses single bond numbers, comma/space/newline-separated lists,
     * and ranges like "0123400-0123410" (capped to 200 per batch).
     */
    fun parseBondInput(raw: String): List<String> {
        val normalized = toEnglishDigits(raw)
        val tokens = normalized.split(Regex("[,;\\s\\n]+")).map { it.trim() }.filter { it.isNotEmpty() }
        val result = LinkedHashSet<String>()
        for (token in tokens) {
            if (result.size >= 200) break
            if (token.contains("-")) {
                val parts = token.split("-")
                if (parts.size == 2) {
                    val startStr = parts[0].filter { it.isDigit() }
                    val endStr = parts[1].filter { it.isDigit() }
                    val start = startStr.toLongOrNull()
                    val end = endStr.toLongOrNull()
                    if (start != null && end != null && start <= end && end - start <= 200 && end <= 9999999L) {
                        for (num in start..end) {
                            result.add(num.toString().padStart(7, '0'))
                            if (result.size >= 200) break
                        }
                        continue
                    }
                }
            }
            normalizeSingleBond(token)?.let { result.add(it) }
        }
        return result.toList()
    }

    fun checkNumbers(numbers: List<String>, draws: List<PrizeDraw>): List<PrizeMatch> {
        if (numbers.isEmpty() || draws.isEmpty()) return emptyList()
        val targetSet = numbers.toSet()
        val matches = mutableListOf<PrizeMatch>()
        for (draw in draws.sortedByDescending { it.drawNumber }) {
            if (draw.firstPrize in targetSet) {
                matches.add(
                    PrizeMatch(draw.firstPrize, draw.drawNumber, draw.drawDate, "১ম পুরস্কার", 1, draw.firstAmount)
                )
            }
            if (draw.secondPrize in targetSet) {
                matches.add(
                    PrizeMatch(draw.secondPrize, draw.drawNumber, draw.drawDate, "২য় পুরস্কার", 2, draw.secondAmount)
                )
            }
            draw.thirdPrizes.filter { it in targetSet }.forEach { num ->
                matches.add(
                    PrizeMatch(num, draw.drawNumber, draw.drawDate, "৩য় পুরস্কার", 3, draw.thirdAmount)
                )
            }
            draw.fourthPrizes.filter { it in targetSet }.forEach { num ->
                matches.add(
                    PrizeMatch(num, draw.drawNumber, draw.drawDate, "৪র্থ পুরস্কার", 4, draw.fourthAmount)
                )
            }
            draw.fifthPrizes.filter { it in targetSet }.forEach { num ->
                matches.add(
                    PrizeMatch(num, draw.drawNumber, draw.drawDate, "৫ম পুরস্কার", 5, draw.fifthAmount)
                )
            }
        }
        return matches.sortedWith(compareBy<PrizeMatch> { it.tier }.thenByDescending { it.drawNumber })
    }

    fun formatBdt(amount: Long): String {
        val formatter = NumberFormat.getNumberInstance(Locale.US)
        val formatted = formatter.format(amount)
        return "৳ ${toBengaliDigits(formatted)}"
    }

    fun formatExpiryDateBn(timestamp: Timestamp?): String {
        val date = timestamp?.toDate() ?: return ""
        val cal = Calendar.getInstance().apply { time = date }
        val day = toBengaliDigits(cal.get(Calendar.DAY_OF_MONTH).toString())
        val month = bnMonths.getOrElse(cal.get(Calendar.MONTH)) { "" }
        val year = toBengaliDigits(cal.get(Calendar.YEAR).toString())
        return "$day $month $year"
    }

    fun compareVersionNames(a: String, b: String): Int {
        val cleanA = toEnglishDigits(a.trim().removePrefix("v").removePrefix("V"))
        val cleanB = toEnglishDigits(b.trim().removePrefix("v").removePrefix("V"))
        val partsA = cleanA.split(".").map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val partsB = cleanB.split(".").map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val maxLen = maxOf(partsA.size, partsB.size)
        for (i in 0 until maxLen) {
            val valA = partsA.getOrElse(i) { 0 }
            val valB = partsB.getOrElse(i) { 0 }
            if (valA != valB) return valA.compareTo(valB)
        }
        return 0
    }

    fun isNewerAppVersion(
        latestCode: Long,
        latestName: String,
        currentCode: Long,
        currentName: String
    ): Boolean {
        if (latestCode > currentCode) return true
        if (latestCode == currentCode) return compareVersionNames(latestName, currentName) > 0
        return latestCode <= 1L && compareVersionNames(latestName, currentName) > 0
    }

    /**
     * Built-in template sample draw for one-tap Admin publishing so admins can
     * quickly populate initial draw records into Firestore.
     */
    fun sampleDrawTemplates(): List<PrizeDraw> = listOf(
        PrizeDraw(
            drawNumber = 118L,
            drawDate = "৩১ জানুয়ারি ২০২৫",
            seriesNote = "সকল প্রচলিত সিরিজ (কক থেকে হহ পর্যন্ত)",
            firstPrize = "0834125",
            secondPrize = "0519204",
            thirdPrizes = listOf("0241890", "0712438"),
            fourthPrizes = listOf("0156782", "0628914"),
            fifthPrizes = listOf(
                "0023415", "0054821", "0087132", "0119044", "0142390",
                "0178652", "0214598", "0256731", "0298014", "0334519",
                "0367820", "0401293", "0439876", "0475120", "0528349",
                "0561290", "0598431", "0634218", "0679012", "0721345",
                "0756908", "0798123", "0823456", "0865789", "0901234",
                "0934567", "0967890", "0123456", "0234567", "0345678"
            ),
            published = true
        ),
        PrizeDraw(
            drawNumber = 117L,
            drawDate = "৩১ অক্টোবর ২০২৪",
            seriesNote = "সকল প্রচলিত সিরিজ",
            firstPrize = "0671234",
            secondPrize = "0398120",
            thirdPrizes = listOf("0182345", "0845612"),
            fourthPrizes = listOf("0276543", "0543210"),
            fifthPrizes = listOf(
                "0019283", "0048372", "0091827", "0132435", "0165748",
                "0198273", "0223344", "0267891", "0309812", "0349182",
                "0387654", "0412398", "0456789", "0491029", "0534561",
                "0578901", "0601928", "0645678", "0689123", "0734567"
            ),
            published = true
        )
    )
}
