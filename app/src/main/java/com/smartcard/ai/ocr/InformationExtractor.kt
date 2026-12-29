package com.smartcard.ai.ocr

data class ExtractedInformation(
    val name: String = "",
    val company: String = "",
    val designation: String = "",
    val phone: String = "",
    val whatsapp: String = "",
    val email: String = "",
    val website: String = "",
    val address: String = "",
    val location: String = "",
    val socialLinks: List<String> = emptyList(),
    val productsOrServices: String = "",
    val offerOrDiscount: String = "",
    val eventDetails: String = "",
    val tags: List<String> = emptyList(),
    val confidenceScore: Float = 0f
)

class InformationExtractor {

    private val designationKeywords = listOf(
        "directeur", "directrice", "ingénieur", "ingénieure", "gérant", "gerente", "directora", "ingeniero", "ingeniera",
        "директор", "менеджер", "инженер", "مدير", "مديرة", "مهندس", "مهندسة", "प्रबंधक", "निदेशक", "अभियंता",
        "manager", "director", "ceo", "cto", "cfo", "founder", "co-founder", "president", "vp", "vice president",
        "executive", "consultant", "engineer", "developer", "designer", "architect", "doctor", "dr.", "prof", "professor",
        "advocate", "lawyer", "agent", "broker", "partner", "proprietor", "owner", "sales", "specialist", "chief",
        "lead", "head", "officer", "representative", "trainer", "coach", "physician", "surgeon", "contractor", "prop",
        "analyst", "associate", "intern", "technician", "administrator", "coordinator", "supervisor", "general", "realtor", "dentist", "chairman", "principal", "secretary"
    )

    private val companySuffixes = listOf(
        "sarl", "sas", "société", "groupe", "entreprise", "grupo", "empresa", "s.l.", "s.a.", "soluciones",
        "ооо", "пао", "компания", "группа", "شركة", "مؤسسة", "مجموعة", "कंपनी", "लिमिटेड", "प्राइवेट", "समूह",
        "inc", "ltd", "llc", "corp", "corporation", "co.", "company", "group", "technologies", "tech", "solutions",
        "services", "studio", "labs", "hospital", "clinic", "school", "academy", "university", "realty", "real estate",
        "enterprises", "traders", "agency", "restaurant", "hotel", "cafe", "bistro", "jewellers", "supermarket", "mart",
        "store", "shop", "pvt", "private", "limited", "associates", "consultancy", "exports", "imports", "industries",
        "llp", "bank", "institute", "college", "foundation", "association", "trust", "society", "systems",
        "engineering", "builders", "developers", "pharmacy", "logistics", "motors", "international", "consultants"
    )

    private val socialPrefixes = listOf(
        "linkedin.com", "facebook.com", "instagram.com", "twitter.com", "x.com", "youtube.com", "github.com",
        "wa.me", "api.whatsapp.com", "t.me"
    )

    private val phoneRegex = Regex("""(?<![0-9+])[+]?[0-9][0-9 \t\-().]{5,17}[0-9](?![0-9])""")
    private val dateRegex = Regex("""\d{1,2}[-/]\d{1,2}[-/]\d{2,4}""")
    private val urlRegex = Regex(
        """(?:https?://|www\.)[^\s]+|(?:[A-Za-z0-9](?:[A-Za-z0-9\-]*[A-Za-z0-9])?\.)+(?:com|in|org|net|dev|co|io|edu|gov|ai|biz|uk|au|ae)(?:/[^\s]*)?(?!\w)""",
        RegexOption.IGNORE_CASE
    )

    private val addressKeywords = listOf(
        "rue", "avenue", "boulevard", "calle", "avenida", "улица", "ул.", "проспект", "شارع", "طريق", "मार्ग", "सड़क",
        "street", "road", "st.", "ave", "building", "floor", "pin", "zip", "near", "opposite", "dist",
        "nagar", "kochi", "kerala", "india", "mumbai", "delhi", "bangalore", "hyderabad", "chennai",
        "pune", "kolkata", "ernakulam", "cochin", "tamilnadu", "tamil nadu", "gujarat", "goa", "puducherry"
    )

    private val emailRegex = Regex("""[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}""")

    // Common free-mail providers — a business-domain address is preferred over these.
    private val freeMailDomains = setOf(
        "gmail.com", "yahoo.com", "yahoo.co.in", "yahoo.in", "hotmail.com", "outlook.com",
        "aol.com", "icloud.com", "live.com", "live.in", "rediffmail.com", "msn.com",
        "protonmail.com", "proton.me", "mail.com", "ymail.com"
    )

    fun extract(rawText: String): ExtractedInformation = extract(rawText, emptyList())

    internal fun extract(rawText: String, layout: List<CardLine>): ExtractedInformation {
        if (rawText.isBlank()) {
            return ExtractedInformation()
        }

        // Keep offsets relative to the working copy. Never join contacts across rows.
        val normalized = java.text.Normalizer.normalize(rawText, java.text.Normalizer.Form.NFKC)
            .map { it.digitToIntOrNull()?.digitToChar() ?: it }.joinToString("")
            .replace(Regex("[\u200E\u200F\u202A-\u202E\u2066-\u2069]"), "")
            .lines().joinToString("\n") { line ->
                line.trim().replace(Regex("""\s+"""), " ")
                    .replace(Regex(""" *@ *"""), "@")
                    .replace(Regex("""(?i) *\. *(?=(?:com|org|net|in|co|edu|gov|io|ai)\b)"""), ".")
                    .replace(Regex("""(?i)\bwww *\. *"""), "www.")
            }
        val rawLines = normalized.lines()
        // ---------- Pass 1: pull structured fields directly from the raw text ----------
        var website = ""
        val phones = mutableListOf<String>()
        var whatsapp = ""
        val socials = mutableListOf<String>()
        val consumed = mutableListOf<IntRange>()
        val addressLines = mutableListOf<String>()
        var offerOrDiscount = ""
        var eventDetails = ""

        // Prefer an organization address when the card also lists a personal one.
        val emails = mutableListOf<String>()
        for (mm in emailRegex.findAll(normalized)) {
            emails.add(mm.value)
            consumed.add(mm.range)
        }
        val email = emails.firstOrNull { e -> freeMailDomains.none { d -> e.lowercase().endsWith("@" + d) } }
            ?: emails.firstOrNull()
            ?: ""

        // Phone numbers (7-15 digits)
        for (mm in phoneRegex.findAll(normalized)) {
            if (consumed.any { mm.range.first <= it.last && mm.range.last >= it.first }) continue
            val digits = mm.value.replace(Regex("[^0-9]"), "")
            if (digits.length !in 7..15) continue
            if (dateRegex.matches(mm.value.trim())) continue
            val clean = mm.value.replace(Regex("[^0-9+]"), "")
            if (!phones.contains(clean)) phones.add(clean)
            val prefix = normalized.substring(maxOf(0, mm.range.first - 18), mm.range.first).substringAfterLast('\n')
            if (whatsapp.isEmpty() && Regex("""(?i)\b(?:wa|whats ?app)\b\W*$""").containsMatchIn(prefix)) {
                whatsapp = clean
            }
            consumed.add(mm.range)
        }

        // Websites & social links
        for (mm in urlRegex.findAll(normalized)) {
            if (consumed.any { mm.range.first <= it.last && mm.range.last >= it.first }) continue
            val url = mm.value.trimEnd('.', ',', ';', ')')
            val lowerUrl = url.lowercase()
            if (lowerUrl.contains("@")) continue
            if (socialPrefixes.any { lowerUrl.substringAfter("://").removePrefix("www.").substringBefore("/") == it }) {
                if (!socials.contains(url)) socials.add(url)
            } else if (website.isEmpty()) {
                website = if (lowerUrl.startsWith("http")) url else "https://$url"
            }
            consumed.add(mm.range)
        }

        // WhatsApp fallback: second number is usually WhatsApp
        if (whatsapp.isEmpty() && phones.size >= 2) whatsapp = phones[1]
        else if (whatsapp.isEmpty() && phones.isNotEmpty()) whatsapp = phones[0]

        // Offer and event detection over the original lines
        for (line in rawLines) {
            val lowerLine = line.lowercase()

            if (offerOrDiscount.isEmpty() &&
                (lowerLine.contains("% off") || lowerLine.contains("discount") ||
                 lowerLine.contains("special offer") || lowerLine.contains("buy 1 get 1") ||
                 Regex("""\boffer\b""").containsMatchIn(lowerLine) || lowerLine.contains("free delivery"))) {
                offerOrDiscount = line
            }

            if (lowerLine.contains("date:") || lowerLine.contains("time:") ||
                lowerLine.contains("venue:") || lowerLine.contains("entry free")) {
                eventDetails = if (eventDetails.isEmpty()) line else "$eventDetails | $line"
            }

        }

        val stripped = StringBuilder(normalized)
        for (range in consumed) for (i in range) stripped[i] = ' '
        val identity = parseIdentity(stripped.toString(), email, website, addressLines, layout)
        val (name, company, designation, productsOrServices) = identity
        val fullAddress = addressLines.distinctBy { it }.joinToString(", ")

        // Auto-tags
        val tags = mutableSetOf<String>()
        if (name.isNotEmpty()) tags.add("#Contact")
        if (company.isNotEmpty()) tags.add("#${company.replace(" ", "")}")

        return ExtractedInformation(
            name = name,
            company = company,
            designation = designation,
            phone = phones.firstOrNull() ?: "",
            whatsapp = whatsapp,
            email = email,
            website = website,
            address = fullAddress,
            location = if (addressLines.isNotEmpty()) addressLines.last() else "",
            socialLinks = socials,
            productsOrServices = productsOrServices,
            offerOrDiscount = offerOrDiscount,
            eventDetails = eventDetails,
            tags = tags.toList(),
            confidenceScore = quality(name, company, designation, phones.firstOrNull().orEmpty(), email, website)
        )
    }

    private data class Identity(val name: String, val company: String, val title: String, val other: String)

    private fun keywords(words: List<String>) =
        Regex(words.joinToString("|", """(?<![\p{L}\d])(?:""", """)(?![\p{L}\d])""") { Regex.escape(it) }, RegexOption.IGNORE_CASE)

    private val organization = keywords(companySuffixes + listOf("incorporated", "l.l.c", "council", "department", "ministry", "authority", "federation", "bureau", "charities"))
    private val title = keywords(designationKeywords)
    private val localLabels = mapOf(
        "name" to listOf("nom", "nombre", "имя", "фио", "الاسم", "नाम"),
        "company" to listOf("entreprise", "société", "empresa", "компания", "الشركة", "कंपनी"),
        "designation" to listOf("fonction", "cargo", "должность", "المنصب", "पद"),
        "address" to listOf("adresse", "dirección", "адрес", "العنوان", "पता")
    ).flatMap { (field, values) -> values.map { it to field } }.toMap()
    private val localLabel = Regex("^(" + localLabels.keys.joinToString("|") + """)\s*[:\-]\s*""", RegexOption.IGNORE_CASE)
    private val rolePhrase = Regex("""(?i)(?:\b(?:lead|manager|director|engineer|officer|consultant|specialist|head)$|^(?:head|director|manager|vp) of\b)""")
    private val address = keywords(addressKeywords)
    private val legal = Regex("""(?i)^(?:(?:pvt|private|ltd|limited|llp|llc|inc|corp|co|company)[., ]*){1,4}$""")
    private val person = Regex("""^[\p{L}\p{M}.'’\-]+(?: [\p{L}\p{M}.'’\-]+){0,5}$""")
    private val honorific = Regex("""(?i)^(dr|mr|mrs|ms|prof)\.? """)
    private val label = Regex("""(?i)^(company(?: name)?|organi[sz]ation(?: name)?|firm|employer|name|full name|designation|job title|address)\s*[:\-]\s*""")
    private val junk = Regex("""(?i)^(?:e-?mail|tel(?:ephone)?|phone|mobile|mob|cell|fax|whats ?app|web(?:site)?|www|contact(?: us)?|wa|ph|[mtewpf]|tab|caps|shift|ctrl|esc|del|enter|space|qwerty|edit|share|delete|copy|save|cancel|done|back|next|scan to .*|protect[ •\-]+detect[ •\-]+respond|.*(?:% off|discount|special offer|free delivery|venue:|date:|time:).*)$""")
    private fun compact(value: String) = value.lowercase().filter { it.isLetterOrDigit() }

    private fun parseIdentity(text: String, email: String, website: String, addresses: MutableList<String>, layout: List<CardLine>): Identity {
        val hosts = listOf(email.substringAfter('@', ""), website.substringAfter("://").substringBefore('/'))
            .map { it.lowercase().removePrefix("www.") }.filter { it !in freeMailDomains }
            .map { compact(it.substringBefore('.')) }.filter { it.length >= 3 }
        val local = compact(email.substringBefore('@'))
        fun matchesHost(line: String): Boolean {
            val key = compact(line)
            return hosts.any { it == key || (it.length >= 4 && key.startsWith(it)) }
        }

        var company = ""
        var name = ""
        var designation = ""
        val rows = mutableListOf<String>()
        fun isTitle(row: String) = title.containsMatchIn(row) && !honorific.containsMatchIn(row) &&
            (!organization.containsMatchIn(row) || rolePhrase.containsMatchIn(row))
        var pending = ""
        for (part in text.split(Regex("""[\n|]+| {3,}"""))) {
            val line = part.trim(' ', ',', ':', '-', ';', '•')
            val field = label.find(part.trim()) ?: localLabel.find(part.trim())
            val key = field?.groupValues?.get(1)?.lowercase() ?: pending
            val kind = localLabels[key] ?: key
            if (line.isEmpty()) continue
            pending = ""
            if (kind.isNotEmpty()) {
                val value = if (field == null) line else part.trim().removePrefix(field.value).trim()
                when {
                    value.isEmpty() -> pending = kind
                    kind == "name" || kind == "full name" -> name = value
                    kind == "designation" || kind == "job title" -> designation = value
                    kind == "address" -> addresses.add(value)
                    else -> company = value
                }
                continue
            }
            if (!line.any(Char::isLetter) || junk.matches(line.trimEnd('.')) || '@' in line) continue
            if (line.contains(',') && isTitle(line.substringAfter(',').trim()) &&
                person.matches(line.substringBefore(',')) && !organization.containsMatchIn(line.substringBefore(','))) {
                rows.add(line.substringBefore(','))
                rows.add(line.substringAfter(',').trim())
                continue
            }
            val street = Regex("""\b\d{1,6}\b""").containsMatchIn(line) && (address.containsMatchIn(line) || ',' in line)
            if ((street && !matchesHost(line)) || (!organization.containsMatchIn(line) && !matchesHost(line) && !isTitle(line) &&
                    (address.containsMatchIn(line) || line.count { it == ',' } >= 2))) {
                addresses.add(line)
            } else rows.add(line)
        }

        fun personal(row: String) = compact(row).let { it.length >= 3 && local.contains(it) }
        val boxes = layout.associateBy { compact(it.text) }
        val heights = layout.map { it.height }.filter { it > 0 }.sorted()
        val body = heights.getOrNull((heights.size - 1) / 2) ?: 1
        val roles = layout.filter { isTitle(it.text) }
        // An oversized heading can span several text rows. Only the closest aligned
        // line above each job title is a candidate for the corresponding person's name.
        val titleNeighbors = roles.mapNotNull { role ->
            layout.filter { it.above(role) }.maxByOrNull { it.top + it.height }
        }.toSet()
        fun aboveTitle(row: String) = boxes[compact(row)] in titleNeighbors
        fun modelScore(row: String): Double {
            val line = boxes[compact(row)] ?: return 0.0
            return CompanyModel.predict(CompanyModel.features(line, body, if (line in titleNeighbors) roles else emptyList(),
                matchesHost(row), personal(row), organization.containsMatchIn(row)))
        }
        // Legal endings can wrap to a second row. Never walk back through unrelated rows.
        for (i in rows.lastIndex downTo 1) {
            val previous = rows[i - 1]
            val previousBox = boxes[compact(previous)]
            val endingBox = boxes[compact(rows[i])]
            if (previousBox != null && endingBox != null && !previousBox.above(endingBox)) continue
            if (legal.matches(rows[i]) && !isTitle(previous) && !personal(previous) &&
                (organization.containsMatchIn(previous) || matchesHost(previous) || ' ' !in previous || i == 1)) {
                rows[i - 1] = previous + " " + rows.removeAt(i)
            }
        }
        if (company.isBlank()) {
            // Explicit labels take priority. For unlabelled cards, compare all sections.
            val best = rows.filterNot(::isTitle).mapNotNull { row ->
                val model = modelScore(row)
                val evidence = when {
                    matchesHost(row) -> 3.0
                    organization.containsMatchIn(row) && !legal.matches(row) -> 2.0
                    '&' in row -> 1.0
                    model >= 0.55 && !personal(row) && !honorific.containsMatchIn(row) &&
                        !aboveTitle(row) && heights.size >= 3 -> 0.0
                    else -> return@mapNotNull null
                }
                row to evidence + model
            }.maxByOrNull { it.second }?.first
            if (best != null) {
                company = best
                rows.remove(best)
            }
        }
        val job = rows.indexOfFirst(::isTitle)
        if (designation.isEmpty() && job >= 0) designation = rows[job]
        if (name.isEmpty()) {
            val candidate = rows.indices.filter { i ->
                val row = rows[i]
                person.matches(row) && !isTitle(row) && !organization.containsMatchIn(row) &&
                    (' ' in row || aboveTitle(row) || i + 1 == job || personal(row) || company.isNotBlank())
            }.maxByOrNull { i ->
                val row = rows[i]
                (if (personal(row) || honorific.containsMatchIn(row)) 8 else 0) +
                    (if (aboveTitle(row)) 7 else if (i + 1 == job) 5 else 0) + (if (' ' in row) 3 else 0) +
                    (if (row.first().isUpperCase()) 1 else 0)
            }
            if (candidate != null) name = rows[candidate]
        }
        rows.removeAll { it == name || it == designation || it == company }
        if (company.isBlank()) {
            company = rows.firstOrNull { row ->
                !isTitle(row) && row.length in 2..80 && (row.all { !it.isLowerCase() } ||
                    row.split(' ').all { it.firstOrNull()?.isUpperCase() == true } || ' ' !in row)
            }.orEmpty()
        }
        return Identity(name, company, designation, rows.filterNot { it == company }.joinToString(" ").take(150))
    }

    // Relative evidence for comparing readings, not a calibrated probability.
    private fun quality(name: String, company: String, title: String, phone: String, email: String, site: String): Float =
        listOf(name to 20, company to 25, title to 10, phone to 20, email to 20, site to 5)
            .sumOf { (value, weight) -> if (value.isNotBlank()) weight else 0 } / 100f
}
