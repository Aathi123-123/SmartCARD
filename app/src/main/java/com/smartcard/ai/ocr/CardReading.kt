package com.smartcard.ai.ocr

/** Keep the source text and its fields together so verification always shows the winning scan. */
internal data class CardReading(val text: String, val fields: ExtractedInformation,
                                val rotation: Int = 0, val confidence: Float = 0f,
                                val alternateCompany: String = "") {
    private val hasContact = fields.phone.isNotBlank() || fields.email.isNotBlank() || fields.website.isNotBlank()
    private val hasIdentity = fields.name.isNotBlank() || fields.company.isNotBlank()
    val usable = hasContact || (text.count(Char::isLetter) >= 2 &&
        (hasIdentity || fields.designation.isNotBlank() || fields.address.isNotBlank() ||
            fields.productsOrServices.isNotBlank() || fields.offerOrDiscount.isNotBlank() ||
            fields.eventDetails.isNotBlank() || fields.socialLinks.isNotEmpty()))
    val needsRetry = !hasContact || fields.company.isBlank() || confidence in 0.001f..0.59f
    val orientationClear = confidence >= .82f && fields.name.isNotBlank() &&
        fields.designation.isNotBlank() && hasContact

    private val score = fields.confidenceScore +
        (if (confidence > 0f) (confidence - 0.7f) * 0.4f else 0f) +
        (if (hasIdentity && hasContact) 0.25f else 0f) +
        (if (fields.address.isNotBlank()) 0.05f else 0f)

    fun betterOf(other: CardReading): CardReading =
        if (other.usable && (!usable || other.score > score)) other else this
}

// Offer a competing reading for review instead of overwriting a different company.
internal fun reconcileCompany(primary: CardReading, second: CardReading): CardReading {
    if (second.confidence < .65f || primary.rotation != second.rotation) return primary
    val candidate = second.fields.company.trim()
    fun key(value: String) = value.filter(Char::isLetterOrDigit).lowercase()
    val fields = primary.fields
    if (candidate.count(Char::isLetter) < 2 || candidate.length > 100 ||
        listOf(fields.name, fields.designation, fields.company, second.fields.name).any { key(it) == key(candidate) }) return primary
    val sameContact = fields.email.isNotBlank() && fields.email.equals(second.fields.email,true) ||
        fields.phone.isNotBlank() && fields.phone == second.fields.phone
    if (fields.company.isBlank() && sameContact && second.fields.name.isNotBlank() &&
        key(fields.name) == key(second.fields.name)) {
        val tags = (fields.tags + ("#" + candidate.replace(" ",""))).distinct()
        return primary.copy(fields = fields.copy(company = candidate, tags = tags))
    }
    if (primary.text.contains(candidate,ignoreCase=true) || sameContact && second.confidence >= .8f)
        return primary.copy(alternateCompany = candidate)
    return primary
}

// InputImage accepts clockwise quarter turns. EXIF has already been applied to the bitmap.
internal suspend fun readOrientations(portrait: Boolean, read: suspend (Int) -> CardReading): CardReading {
    var best = read(0)
    for (angle in if (portrait) listOf(90, 270, 180) else listOf(180, 90, 270)) {
        if (!best.needsRetry || best.orientationClear) break
        best = best.betterOf(read(angle))
    }
    return best
}
