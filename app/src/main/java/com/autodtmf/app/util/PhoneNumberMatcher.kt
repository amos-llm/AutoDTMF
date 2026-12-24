package com.autodtmf.app.util

object PhoneNumberMatcher {

    /**
     * Matches incoming phone numbers against comma/newline/semicolon-separated prefixes.
     * Handles formatting characters (spaces, hyphens, parentheses) and China +86 / 0 prefix variants.
     */
    fun matchesAnyPrefix(rawNumber: String?, rawPrefixes: String): Boolean {
        if (rawNumber.isNullOrBlank() || rawPrefixes.isBlank()) return false

        val numberCandidates = buildCandidates(rawNumber)
        if (numberCandidates.isEmpty()) return false

        val prefixes = rawPrefixes
            .split(',', '，', ';', '\n')
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        for (prefix in prefixes) {
            val cleanPrefix = sanitizeDigits(prefix)
            if (cleanPrefix.isEmpty()) continue
            val prefixVariants = buildCandidates(cleanPrefix)
            if (numberCandidates.any { candidate ->
                    prefixVariants.any { p -> candidate.startsWith(p) }
                }
            ) {
                return true
            }
        }
        return false
    }

    fun sanitizeDigits(input: String): String {
        return input.filter { it.isDigit() }
    }

    private fun buildCandidates(raw: String): Set<String> {
        val digits = sanitizeDigits(raw)
        if (digits.isEmpty()) return emptySet()

        val result = linkedSetOf(digits)
        if (digits.startsWith("86") && digits.length > 2) {
            val without86 = digits.removePrefix("86")
            result.add(without86)
            if (!without86.startsWith("0")) {
                result.add("0$without86")
            }
        }
        if (digits.startsWith("0") && digits.length > 1) {
            result.add(digits.removePrefix("0"))
        }
        return result
    }
}
