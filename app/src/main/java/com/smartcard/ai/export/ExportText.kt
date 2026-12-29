package com.smartcard.ai.export

internal fun escapeCsv(text: String): String {
    val value = text.replace("\u0000", "")
    val first = value.dropWhile { it.isWhitespace() || it.isISOControl() || it == '\uFEFF' }.firstOrNull()
    val safe = if (first != null && first in "=+-@＝＋－＠") "'$value" else value
    return "\"" + safe.replace("\"", "\"\"") + "\""
}

internal fun vCardText(text: String): String = text.replace("\\", "\\\\")
    .replace("\r\n", "\n").replace('\r', '\n').replace("\n", "\\n")
    .replace(";", "\\;").replace(",", "\\,").filterNot { it.isISOControl() }
