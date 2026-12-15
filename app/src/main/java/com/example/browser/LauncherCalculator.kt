package com.example.browser

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs

/**
 * Pure-Kotlin safe arithmetic evaluator for ChromeOS Launcher instant calculations.
 * Evaluates expressions containing +, -, *, /, %, parentheses, and decimals (e.g. "25*4", "(12+8)/3").
 * Returns null for single literals, URLs, IP addresses, or non-mathematical queries.
 */
object LauncherCalculator {

    fun evaluate(rawQuery: String): String? {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty() || trimmed.length > 64) return null

        // Normalize common unicode math symbols
        val normalized = trimmed
            .replace('×', '*')
            .replace('÷', '/')
            .replace('−', '-')
            .replace("=", "")
            .trim()

        // Must contain at least one arithmetic operator to trigger calculator mode
        val hasOperator = normalized.anyIndexed { index, c ->
            (c == '+' || c == '*' || c == '/' || c == '%') ||
                (c == '-' && index > 0 && normalized[index - 1] != '(')
        }
        if (!hasOperator) return null

        // Reject anything outside allowed math characters
        if (!normalized.all { it.isDigit() || it in "+-*/%.() " }) return null

        val parser = Parser(normalized)
        val result = runCatching { parser.parseExpression() }.getOrNull() ?: return null
        if (!parser.isAtEnd() || result.isNaN() || result.isInfinite()) return null

        return formatNumber(result)
    }

    private inline fun String.anyIndexed(predicate: (Int, Char) -> Boolean): Boolean {
        for (i in indices) {
            if (predicate(i, this[i])) return true
        }
        return false
    }

    private fun formatNumber(value: Double): String {
        if (abs(value) >= 1e14) {
            return String.format(java.util.Locale.US, "%.4e", value)
        }
        val roundedInt = kotlin.math.round(value)
        if (abs(value - roundedInt) < 1e-9 && abs(roundedInt) <= Long.MAX_VALUE.toDouble()) {
            return roundedInt.toLong().toString()
        }
        return BigDecimal.valueOf(value)
            .setScale(6, RoundingMode.HALF_UP)
            .stripTrailingZeros()
            .toPlainString()
    }

    private class Parser(private val input: String) {
        private var pos = 0

        fun isAtEnd(): Boolean {
            skipWhitespace()
            return pos >= input.length
        }

        fun parseExpression(): Double {
            var value = parseTerm()
            while (true) {
                skipWhitespace()
                when {
                    match('+') -> value += parseTerm()
                    match('-') -> value -= parseTerm()
                    else -> return value
                }
            }
        }

        private fun parseTerm(): Double {
            var value = parseFactor()
            while (true) {
                skipWhitespace()
                when {
                    match('*') -> value *= parseFactor()
                    match('/') -> {
                        val divisor = parseFactor()
                        if (abs(divisor) < 1e-12) throw ArithmeticException("Division by zero")
                        value /= divisor
                    }
                    match('%') -> {
                        val divisor = parseFactor()
                        if (abs(divisor) < 1e-12) throw ArithmeticException("Modulo by zero")
                        value %= divisor
                    }
                    else -> return value
                }
            }
        }

        private fun parseFactor(): Double {
            skipWhitespace()
            if (match('+')) return parseFactor()
            if (match('-')) return -parseFactor()

            if (match('(')) {
                val inner = parseExpression()
                skipWhitespace()
                if (!match(')')) throw IllegalArgumentException("Unclosed parenthesis")
                return inner
            }

            val start = pos
            var dotCount = 0
            while (pos < input.length && (input[pos].isDigit() || input[pos] == '.')) {
                if (input[pos] == '.') {
                    dotCount++
                    if (dotCount > 1) throw IllegalArgumentException("Multiple dots")
                }
                pos++
            }
            if (start == pos) throw IllegalArgumentException("Expected number at $pos")
            return input.substring(start, pos).toDouble()
        }

        private fun skipWhitespace() {
            while (pos < input.length && input[pos].isWhitespace()) {
                pos++
            }
        }

        private fun match(expected: Char): Boolean {
            if (pos < input.length && input[pos] == expected) {
                pos++
                return true
            }
            return false
        }
    }
}
