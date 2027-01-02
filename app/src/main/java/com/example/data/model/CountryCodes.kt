package com.example.data.model

data class CountryCode(
    val flag: String,
    val name: String,
    val iso: String,
    val dialCode: String,
)

val CountryCodeList: List<CountryCode> = listOf(
    CountryCode("🇹🇿", "Tanzania", "TZ", "+255"),
    CountryCode("🇰🇪", "Kenya", "KE", "+254"),
    CountryCode("🇺🇬", "Uganda", "UG", "+256"),
    CountryCode("🇷🇼", "Rwanda", "RW", "+250"),
    CountryCode("🇧🇮", "Burundi", "BI", "+257"),
    CountryCode("🇨🇩", "DR Congo", "CD", "+243"),
    CountryCode("🇲🇼", "Malawi", "MW", "+265"),
    CountryCode("🇿🇲", "Zambia", "ZM", "+260"),
    CountryCode("🇲🇿", "Mozambique", "MZ", "+258"),
    CountryCode("🇿🇼", "Zimbabwe", "ZW", "+263"),
    CountryCode("🇿🇦", "South Africa", "ZA", "+27"),
    CountryCode("🇪🇹", "Ethiopia", "ET", "+251"),
    CountryCode("🇸🇴", "Somalia", "SO", "+252"),
    CountryCode("🇸🇸", "South Sudan", "SS", "+211"),
    CountryCode("🇸🇩", "Sudan", "SD", "+249"),
    CountryCode("🇳🇬", "Nigeria", "NG", "+234"),
    CountryCode("🇬🇭", "Ghana", "GH", "+233"),
    CountryCode("🇨🇲", "Cameroon", "CM", "+237"),
    CountryCode("🇸🇳", "Senegal", "SN", "+221"),
    CountryCode("🇨🇮", "Ivory Coast", "CI", "+225"),
    CountryCode("🇪🇬", "Egypt", "EG", "+20"),
    CountryCode("🇲🇦", "Morocco", "MA", "+212"),
    CountryCode("🇩🇿", "Algeria", "DZ", "+213"),
    CountryCode("🇹🇳", "Tunisia", "TN", "+216"),
    CountryCode("🇧🇼", "Botswana", "BW", "+267"),
    CountryCode("🇳🇦", "Namibia", "NA", "+264"),
    CountryCode("🇦🇴", "Angola", "AO", "+244"),
    CountryCode("🇬🇧", "United Kingdom", "GB", "+44"),
    CountryCode("🇺🇸", "United States", "US", "+1"),
    CountryCode("🇨🇦", "Canada", "CA", "+1"),
    CountryCode("🇦🇪", "United Arab Emirates", "AE", "+971"),
    CountryCode("🇸🇦", "Saudi Arabia", "SA", "+966"),
    CountryCode("🇶🇦", "Qatar", "QA", "+974"),
    CountryCode("🇴🇲", "Oman", "OM", "+968"),
    CountryCode("🇮🇳", "India", "IN", "+91"),
    CountryCode("🇵🇰", "Pakistan", "PK", "+92"),
    CountryCode("🇨🇳", "China", "CN", "+86"),
    CountryCode("🇯🇵", "Japan", "JP", "+81"),
    CountryCode("🇰🇷", "South Korea", "KR", "+82"),
    CountryCode("🇩🇪", "Germany", "DE", "+49"),
    CountryCode("🇫🇷", "France", "FR", "+33"),
    CountryCode("🇮🇹", "Italy", "IT", "+39"),
    CountryCode("🇪🇸", "Spain", "ES", "+34"),
    CountryCode("🇳🇱", "Netherlands", "NL", "+31"),
    CountryCode("🇧🇪", "Belgium", "BE", "+32"),
    CountryCode("🇸🇪", "Sweden", "SE", "+46"),
    CountryCode("🇳🇴", "Norway", "NO", "+47"),
    CountryCode("🇹🇷", "Turkey", "TR", "+90"),
    CountryCode("🇧🇷", "Brazil", "BR", "+55"),
    CountryCode("🇦🇺", "Australia", "AU", "+61"),
)

/**
 * Strips spaces, hyphens, parentheses, plus sign, and leading zeros from local input
 * so searching "+255 712 345 678", "255712345678", or "0712345678" matches reliably.
 */
fun normalizeLocalDigits(localInput: String): String =
    localInput.filter { it.isDigit() }.trimStart('0')

fun buildE164(countryCode: String, localInput: String): Pair<String, String> {
    val ccDigits = countryCode.filter { it.isDigit() }
    val localDigits = normalizeLocalDigits(localInput)
    val fullDigits = if (localDigits.startsWith(ccDigits) && localDigits.length >= ccDigits.length + 7) {
        localDigits
    } else {
        "$ccDigits$localDigits"
    }
    return "+$fullDigits" to fullDigits
}

fun phoneMatchesQuery(phoneNumber: String, phoneDigits: String, query: String): Boolean {
    val qDigits = query.filter { it.isDigit() }
    if (qDigits.length < 3) return false
    val qTrimmedZero = qDigits.trimStart('0')
    val storedDigits = phoneDigits.ifBlank { phoneNumber.filter { it.isDigit() } }
    return storedDigits.contains(qDigits) || (qTrimmedZero.length >= 3 && storedDigits.contains(qTrimmedZero))
}

fun findMatchingProfileByPhone(
    profiles: List<PublicProfile>,
    rawPhone: String,
    excludeUid: String,
): PublicProfile? {
    val targetDigits = rawPhone.filter { it.isDigit() }
    if (targetDigits.length < 7) return null
    val targetTrimmed = targetDigits.trimStart('0')
    val targetTail = if (targetTrimmed.length >= 9) targetTrimmed.takeLast(9) else targetTrimmed
    return profiles.firstOrNull { profile ->
        if (profile.uid == excludeUid) return@firstOrNull false
        val pDigits = profile.phoneDigits.ifBlank { profile.phoneNumber.filter { it.isDigit() } }
        if (pDigits.length < 7) return@firstOrNull false
        val pTrimmed = pDigits.trimStart('0')
        pDigits == targetDigits ||
            pTrimmed == targetTrimmed ||
            pDigits.endsWith(targetTail) ||
            targetDigits.endsWith(if (pTrimmed.length >= 9) pTrimmed.takeLast(9) else pTrimmed)
    }
}
