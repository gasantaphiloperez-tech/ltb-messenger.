package com.example.tools

import kotlin.math.*

object SmartCalculatorEngine {
    fun evaluate(expression: String): Result<Double> {
        return try {
            val tokens = tokenize(expression)
            val parser = Parser(tokens)
            val value = parser.parseExpression()
            if (parser.hasMore()) {
                Result.failure(IllegalArgumentException("Syntaxe inattendue"))
            } else if (value.isNaN() || value.isInfinite()) {
                Result.failure(ArithmeticException("Résultat indéfini"))
            } else {
                Result.success(value)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun formatResult(value: Double): String {
        return if (value % 1.0 == 0.0 && abs(value) < 1e15) {
            value.toLong().toString()
        } else {
            String.format(java.util.Locale.US, "%.10f", value)
                .trimEnd('0')
                .trimEnd('.')
        }
    }

    private sealed interface Token {
        data class Num(val value: Double) : Token
        data class Ident(val name: String) : Token
        data class Op(val ch: Char) : Token
        data object LParen : Token
        data object RParen : Token
    }

    private fun tokenize(raw: String): List<Token> {
        val expr = raw
            .replace("×", "*")
            .replace("÷", "/")
            .replace("−", "-")
            .replace("π", "pi")
            .replace("√", "sqrt")
            .replace(",", ".")
            .trim()
        val tokens = mutableListOf<Token>()
        var i = 0
        while (i < expr.length) {
            val c = expr[i]
            when {
                c.isWhitespace() -> i++
                c.isDigit() || c == '.' -> {
                    val start = i
                    while (i < expr.length && (expr[i].isDigit() || expr[i] == '.')) i++
                    val num = expr.substring(start, i).toDoubleOrNull()
                        ?: throw IllegalArgumentException("Nombre invalide")
                    tokens.add(Token.Num(num))
                }
                c.isLetter() -> {
                    val start = i
                    while (i < expr.length && expr[i].isLetter()) i++
                    val ident = expr.substring(start, i).lowercase()
                    when (ident) {
                        "pi" -> tokens.add(Token.Num(PI))
                        "e" -> tokens.add(Token.Num(E))
                        else -> tokens.add(Token.Ident(ident))
                    }
                }
                c == '(' -> {
                    tokens.add(Token.LParen)
                    i++
                }
                c == ')' -> {
                    tokens.add(Token.RParen)
                    i++
                }
                c in listOf('+', '-', '*', '/', '^', '%', '!') -> {
                    tokens.add(Token.Op(c))
                    i++
                }
                else -> throw IllegalArgumentException("Caractère inconnu: $c")
            }
        }
        return tokens
    }

    private class Parser(private val tokens: List<Token>) {
        private var pos = 0

        fun hasMore(): Boolean = pos < tokens.size
        private fun peek(): Token? = tokens.getOrNull(pos)
        private fun consume(): Token = tokens[pos++]

        fun parseExpression(): Double {
            var left = parseTerm()
            while (true) {
                val t = peek()
                if (t is Token.Op && (t.ch == '+' || t.ch == '-')) {
                    consume()
                    val right = parseTerm()
                    left = if (t.ch == '+') left + right else left - right
                } else break
            }
            return left
        }

        private fun parseTerm(): Double {
            var left = parsePower()
            while (true) {
                val t = peek()
                if (t is Token.Op && (t.ch == '*' || t.ch == '/' || t.ch == '%')) {
                    consume()
                    val right = parsePower()
                    left = when (t.ch) {
                        '*' -> left * right
                        '/' -> {
                            if (right == 0.0) throw ArithmeticException("Division par zéro")
                            left / right
                        }
                        '%' -> left % right
                        else -> left
                    }
                } else break
            }
            return left
        }

        private fun parsePower(): Double {
            val base = parseUnary()
            val t = peek()
            return if (t is Token.Op && t.ch == '^') {
                consume()
                val exp = parsePower()
                base.pow(exp)
            } else base
        }

        private fun parseUnary(): Double {
            val t = peek()
            if (t is Token.Op && t.ch == '-') {
                consume()
                return -parseUnary()
            }
            if (t is Token.Op && t.ch == '+') {
                consume()
                return parseUnary()
            }
            return parsePostfix()
        }

        private fun parsePostfix(): Double {
            var value = parsePrimary()
            while (peek() is Token.Op && (peek() as Token.Op).ch == '!') {
                consume()
                val n = value.toInt()
                if (value < 0 || value != n.toDouble() || n > 20) {
                    throw IllegalArgumentException("Factorielle invalide")
                }
                var fact = 1L
                for (k in 2..n) fact *= k
                value = fact.toDouble()
            }
            return value
        }

        private fun parsePrimary(): Double {
            return when (val t = peek()) {
                is Token.Num -> {
                    consume()
                    t.value
                }
                is Token.LParen -> {
                    consume()
                    val inner = parseExpression()
                    val close = peek()
                    if (close !is Token.RParen) throw IllegalArgumentException("Parenthèse manquante")
                    consume()
                    inner
                }
                is Token.Ident -> {
                    consume()
                    val arg = if (peek() is Token.LParen) {
                        consume()
                        val v = parseExpression()
                        if (peek() !is Token.RParen) throw IllegalArgumentException("Parenthèse manquante")
                        consume()
                        v
                    } else {
                        parseUnary()
                    }
                    when (t.name) {
                        "sin" -> sin(Math.toRadians(arg))
                        "cos" -> cos(Math.toRadians(arg))
                        "tan" -> tan(Math.toRadians(arg))
                        "sqrt" -> {
                            if (arg < 0) throw ArithmeticException("Racine négative")
                            sqrt(arg)
                        }
                        "log" -> log10(arg)
                        "ln" -> ln(arg)
                        "abs" -> abs(arg)
                        else -> throw IllegalArgumentException("Fonction inconnue: ${t.name}")
                    }
                }
                else -> throw IllegalArgumentException("Expression incomplète")
            }
        }
    }
}
