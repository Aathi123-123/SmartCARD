package com.smartcard.ai.ocr

import kotlin.random.Random

/** Standalone JVM trainer. Run TrainCompanyModelKt and copy its printed weights into CompanyModel. */
private data class Sample(val features: DoubleArray, val label: Double)

private fun cards(seed: Int, count: Int, companies: List<String>, names: List<String>): List<List<Sample>> {
    val random = Random(seed)
    fun chance(percent: Int) = random.nextInt(100) < percent
    return List(count) { index ->
        val personal = names.random(random)
        val brand = companies.random(random)
        val suffix = chance(35)
        val company = if (suffix) brand + listOf(" Ltd", " Group", " Technologies", " Inc").random(random) else brand
        val x = random.nextInt(20, 150)
        val y = random.nextInt(30, 100)
        val (bx, by) = when (index % 5) {
            0 -> x to y
            1 -> x to y + 260
            2 -> x to y + 160
            3 -> x - 300 to y + 105
            else -> x + 300 to y + 105
        }
        val roleFirst = chance(27)
        val roles = if (chance(78)) listOf(CardLine("Director", x, y + if (roleFirst) 80 else 118, 110, 18)) else emptyList()
        fun example(text: String, xPos: Int, yPos: Int, height: Int, label: Double): Sample {
            val line = CardLine(text, xPos, yPos, 230, height)
            val features = CompanyModel.features(line, 20, roles,
                label == 1.0 && chance(44), label == 0.0 && text.equals(personal, true) && chance(30),
                label == 1.0 && suffix)
            return Sample(features, label)
        }
        listOf(
            example(if (chance(60)) company.uppercase() else company, bx, by, random.nextInt(18, 49), 1.0),
            example(if (chance(24)) personal.uppercase() else personal, x, y + if (roleFirst) 105 else 80,
                if (chance(12)) random.nextInt(34, 46) else random.nextInt(18, 33), 0.0),
            example(listOf("Built for you", "QUALITY FIRST", "Design and print", "Your trusted partner",
                "Marketing", "Customer Support", "خدمة العملاء").random(random), if (chance(20)) x+300 else x,
                y + 210, random.nextInt(12, 24), 0.0)
        )
    }
}

fun main() {
    val train = cards(871, 6000, listOf("Bright Arc", "Orion", "North Wind Media", "Harbor & Finch", "Cobalt",
        "دار النخيل", "الأفق", "شرق الخليج"),
        listOf("Mary King", "Dev Patel", "S Ali", "Jean Paul Lee", "Anita", "سارة عمر", "حسن خالد"))
    val validation = cards(735, 1200, listOf("Red Maple", "Vista", "Pine Tree Digital", "Gold Coast", "نبع الحياة"),
        listOf("Jose Silva", "Aisha Khan", "Lena", "Kai Ming Tan", "نورا سالم"))
    val samples = train.flatten()
    val weights = DoubleArray(samples.first().features.size)
    repeat(400) {
        for (sample in samples) {
            val error = CompanyModel.predict(sample.features, weights) - sample.label
            for (i in weights.indices) {
                weights[i] -= 0.004 * (error * sample.features[i] + 0.001 * weights[i])
            }
        }
    }
    println(weights.joinToString())
    val correct = validation.count { card -> card.maxBy { CompanyModel.predict(it.features, weights) }.label == 1.0 }
    println("Top ranked company on synthetic validation cards: $correct / " + validation.size)
}
