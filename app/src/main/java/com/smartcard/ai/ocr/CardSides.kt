package com.smartcard.ai.ocr

/** Keep the primary contact on the front and fill gaps with the reverse side. */
internal fun combineSides(front: ExtractedInformation, back: ExtractedInformation) = front.copy(
    name = front.name.ifBlank { back.name },
    company = front.company.ifBlank { back.company },
    designation = front.designation.ifBlank { back.designation },
    email = front.email.ifBlank { back.email },
    phone = front.phone.ifBlank { back.phone },
    whatsapp = if (front.whatsapp.isBlank() || front.whatsapp == front.phone)
        back.whatsapp.ifBlank { front.whatsapp } else front.whatsapp,
    website = front.website.ifBlank { back.website },
    address = front.address.ifBlank { back.address },
    location = front.location.ifBlank { back.location },
    tags = (front.tags + back.tags).distinct(),
    socialLinks = (front.socialLinks + back.socialLinks).distinct(),
    productsOrServices = front.productsOrServices.ifBlank { back.productsOrServices },
    offerOrDiscount = front.offerOrDiscount.ifBlank { back.offerOrDiscount },
    eventDetails = front.eventDetails.ifBlank { back.eventDetails }
)
