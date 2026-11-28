package com.astheral.bikedashboard.ui.edit

import com.astheral.bikedashboard.data.Country
import com.astheral.bikedashboard.data.FillUp

/** One question card in the add/edit flow. [fields] are the form fields it fills in. */
enum class Step(vararg val fields: Field) {
    DATE,
    WHERE,
    RM_PAID(Field.RM_PAID),
    RATE(Field.RATE),
    RM_CHARGED(Field.RM_CHARGED),
    MY_LITRES(Field.MY_LITRES),
    LEGACY_MY_COST(Field.LEGACY_MY_COST),
    UNSPLIT_LITRES(Field.UNSPLIT_LITRES),
    UNSPLIT_COST(Field.UNSPLIT_COST),
    SG_LITRES(Field.SG_LITRES),
    SG_PAID(Field.SG_COST),
    ODOMETER(Field.ODOMETER),
    FUEL_LEFT(Field.BARS_LEFT, Field.RESERVE_KM),
    REVIEW,
}

/**
 * The cards to show for this form, in pump order: when and where, then for Malaysia what you paid,
 * the rate, what the pump charged and the litres, then Singapore's litres and what you paid, then the odometer,
 * fuel left and a final check. (Only old fill-ups can have both countries.)
 */
fun stepsFor(form: FillUpForm): List<Step> = buildList {
    add(Step.DATE)
    add(Step.WHERE)
    if (form.country == Country.MIXED && form.legacyMixed) {
        add(Step.UNSPLIT_LITRES)
        add(Step.UNSPLIT_COST)
    }
    if (form.hasMyPart) {
        if (form.country == Country.MY && form.legacyMy) {
            add(Step.MY_LITRES)
            add(Step.LEGACY_MY_COST)
        } else {
            addAll(listOf(Step.RM_PAID, Step.RATE, Step.RM_CHARGED, Step.MY_LITRES))
        }
    }
    // In Singapore the pump shows litres and price together; litres comes first, then what you paid.
    if (form.hasSgPart) {
        add(Step.SG_LITRES)
        add(Step.SG_PAID)
    }
    addAll(listOf(Step.ODOMETER, Step.FUEL_LEFT, Step.REVIEW))
}

/** The card that asks "Full Tank?": the last one asking for litres. */
fun fullTankStep(form: FillUpForm): Step? =
    stepsFor(form).lastOrNull { it == Step.MY_LITRES || it == Step.SG_LITRES || it == Step.UNSPLIT_LITRES }

/** What's wrong with this card's answer, if anything, so the flow can stop on it. */
fun FillUpForm.errorFor(step: Step, base: FillUp?): String? {
    if (step.fields.isEmpty()) return null
    val errors = (toFillUp(base) as? FormResult.Invalid)?.errors ?: return null
    return step.fields.firstNotNullOfOrNull { errors[it] }
}

/** The first card whose answer is missing or wrong, e.g. to jump back to from the final check. */
fun FillUpForm.firstStepWithError(base: FillUp?): Step? =
    stepsFor(this).firstOrNull { errorFor(it, base) != null }

/** A country's petrol brands: the main ones offered first in the menu, the smaller ones under "Others". */
data class Brands(val main: List<String>, val others: List<String>) {
    val all get() = main + others
}

/** The brands to offer in [country]. Old mixed fill-ups have none. */
fun brandsFor(country: Country): Brands = when (country) {
    Country.SG -> Brands(listOf("Shell", "Esso", "SPC"), listOf("Caltex", "Sinopec"))
    Country.MY -> Brands(listOf("Petronas", "Shell", "Petron"), listOf("Caltex", "BHPetrol"))
    Country.MIXED -> Brands(emptyList(), emptyList())
}

/**
 * The fuel grades to offer, which depend on the country and brand (Shell Singapore sells
 * FuelSave 95 and V-Power, and no 92). With no brand, just the plain RON numbers.
 */
fun gradesFor(country: Country, brand: String): List<String> = when (country) {
    Country.SG -> when (brand) {
        "Shell" -> listOf("FuelSave 95", "V-Power")
        "Esso" -> listOf("Synergy 92", "Synergy 95", "Synergy 98")
        "SPC" -> listOf("RON 92", "RON 95", "RON 98")
        "Caltex" -> listOf("Techron 92", "Techron 95", "Platinum 98")
        "Sinopec" -> listOf("RON 95", "RON 98", "X-Power")
        else -> listOf("RON 92", "RON 95", "RON 98", "Premium")
    }
    Country.MY -> when (brand) {
        "Petronas" -> listOf("Primax 95", "Primax 97")
        "Shell" -> listOf("FuelSave 95", "V-Power 97")
        "Petron" -> listOf("Blaze 95", "Blaze 97", "Blaze 100")
        "Caltex" -> listOf("Techron 95", "Platinum 97")
        "BHPetrol" -> listOf("Infiniti 95", "Infiniti 97")
        else -> listOf("RON 95", "RON 97", "RON 100")
    }
    Country.MIXED -> emptyList()
}

/** RM amounts you pay most often (larger first on a tie), for one-tap buttons on the "How much did you pay?" card. */
fun commonRmPaid(fillUps: List<FillUp>, count: Int = 4): List<Double> =
    fillUps.mapNotNull { it.rmPaid }
        .groupingBy { it }.eachCount()
        .entries.sortedWith(compareByDescending<Map.Entry<Double, Int>> { it.value }.thenByDescending { it.key })
        .take(count)
        .map { it.key }
        .sorted()
