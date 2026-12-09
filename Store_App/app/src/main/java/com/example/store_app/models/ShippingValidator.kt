package com.example.store_app.models

/** Champs du formulaire de livraison. */
enum class ShippingField { FULL_NAME, ADDRESS, CITY, POSTAL_CODE, PHONE }

/** Règles pures (testables sans émulateur), identiques à celles du serveur. */
object ShippingValidator {
    private val POSTAL_CODE = Regex("^[A-Za-z]\\d[A-Za-z][ -]?\\d[A-Za-z]\\d$")
    private val PHONE = Regex("^[+\\d][\\d\\s().-]{6,19}$")

    /** Retourne les champs en erreur. Ensemble vide = adresse valide. */
    fun errors(address: ShippingAddress): Set<ShippingField> = buildSet {
        if (address.fullName.trim().length < 2) add(ShippingField.FULL_NAME)
        if (address.address.trim().length < 5) add(ShippingField.ADDRESS)
        if (address.city.trim().length < 2) add(ShippingField.CITY)
        if (!POSTAL_CODE.matches(address.postalCode.trim())) add(ShippingField.POSTAL_CODE)
        if (!PHONE.matches(address.phone.trim())) add(ShippingField.PHONE)
    }
}
