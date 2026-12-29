package com.smartcard.ai.ocr

import com.smartcard.ai.data.model.CardCategory
import com.smartcard.ai.data.model.CardType

data class ClassificationResult(
    val cardType: CardType,
    val suggestedCategory: CardCategory,
    val confidence: Float
)

class CardClassifier {

    fun classify(rawText: String, extractedInfo: ExtractedInformation): ClassificationResult {
        val content = rawText.replace(Regex("""(?i)\S*(?:@|https?://|www\.)\S*"""), " ")
        fun hasKeyword(words: List<String>) = Regex(
            words.joinToString("|", """(?i)(?<![\p{L}\d])(?:""", """)(?![\p{L}\d])""") { Regex.escape(it) }
        ).containsMatchIn(content)

        // 1. Restaurant / Cafe / Food
        val restaurantKeywords = listOf(
            "restaurant", "cafe", "bistro", "bakery", "diner", "cuisine", "food", "menu", "takeaway",
            "delivery", "chef", "dining", "bar & grill", "coffee", "breakfast", "lunch", "dinner", "recipes"
        )
        if (hasKeyword(restaurantKeywords)) {
            return ClassificationResult(CardType.RESTAURANT, CardCategory.RESTAURANTS, 0.95f)
        }

        // 2. Real Estate / Property
        val realEstateKeywords = listOf(
            "real estate", "realty", "property", "villas", "apartments", "flats", "builders", "plots",
            "rent", "broker", "realtor", "construction", "property developer", "sq.ft", "housing"
        )
        if (hasKeyword(realEstateKeywords)) {
            return ClassificationResult(CardType.REAL_ESTATE, CardCategory.REAL_ESTATE, 0.92f)
        }

        // 3. Doctor / Clinic / Healthcare
        val healthcareKeywords = listOf(
            "doctor", "dr.", "clinic", "hospital", "physician", "surgeon", "dental", "dentist", "pharmacy",
            "medical", "health", "healthcare", "consultant physician", "md", "mbbs", "bams", "dermatologist", "pediatrician"
        )
        if (hasKeyword(healthcareKeywords)) {
            return ClassificationResult(CardType.HEALTHCARE, CardCategory.HEALTHCARE, 0.94f)
        }

        // 4. Education / Academy / Coaching
        val educationKeywords = listOf(
            "school", "academy", "university", "college", "coaching", "tuition", "institute", "classes",
            "education", "learning", "tutor", "training", "courses", "admission", "diploma", "degree"
        )
        if (hasKeyword(educationKeywords)) {
            return ClassificationResult(CardType.EDUCATION, CardCategory.EDUCATION, 0.90f)
        }

        // 5. Event / Exhibition / Conference
        val eventKeywords = listOf(
            "event", "exhibition", "expo", "conference", "summit", "workshop", "webinar", "concert",
            "festival", "invitation", "venue", "presents", "organizer", "entry free", "ticket"
        )
        if (hasKeyword(eventKeywords) || extractedInfo.eventDetails.isNotEmpty()) {
            return ClassificationResult(CardType.EVENT, CardCategory.EVENTS, 0.91f)
        }

        // 6. Advertisement / Promotion / Offer
        val adKeywords = listOf(
            "special offer", "flat % off", "discount", "sale", "grand opening", "limited time", "buy 1 get 1",
            "clearance", "promo code", "hurry", "coupon"
        )
        if (hasKeyword(adKeywords) || extractedInfo.offerOrDiscount.isNotEmpty()) {
            return ClassificationResult(CardType.ADVERTISEMENT, CardCategory.ADVERTISEMENTS, 0.88f)
        }

        // 7. Service Card (Plumber, Electrician, AC Repair, Cleaning, Printing, IT Service)
        val serviceKeywords = listOf(
            "services", "repair", "maintenance", "installation", "contractor", "plumber", "electrician",
            "mechanic", "pest control", "carpenter", "painter", "cleaning", "courier", "logistics", "consultancy"
        )
        if (hasKeyword(serviceKeywords)) {
            return ClassificationResult(CardType.SERVICE, CardCategory.SERVICES, 0.89f)
        }

        // 8. Product Card (Jewelry, Electronics, Wholesale, Manufacturers)
        val productKeywords = listOf(
            "products", "wholesale", "retail", "manufacturer", "distributor", "dealer", "showroom",
            "store", "electronics", "appliances", "jewellers", "garments", "hardware", "machinery"
        )
        if (hasKeyword(productKeywords)) {
            return ClassificationResult(CardType.PRODUCT, CardCategory.PRODUCTS, 0.87f)
        }

        // 9. Business / Visiting Card (Standard corporate or professional)
        if (extractedInfo.company.isNotEmpty() || (extractedInfo.name.isNotEmpty() &&
                listOf(extractedInfo.designation, extractedInfo.phone, extractedInfo.email).any { it.isNotEmpty() })) {
            return ClassificationResult(CardType.BUSINESS, CardCategory.POTENTIAL_CUSTOMERS, 0.90f)
        }

        // 10. Default / Other
        return ClassificationResult(CardType.OTHER, CardCategory.OTHER, 0.60f)
    }
}
