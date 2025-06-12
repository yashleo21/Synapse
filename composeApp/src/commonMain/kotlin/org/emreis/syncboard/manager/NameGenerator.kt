package org.emreis.syncboard.manager

// In commonMain/kotlin/your/package/name/common/NameGenerator.kt

object NameGenerator {
    private val adjectives = listOf(
        "Clever", "Silent", "Brave", "Swift", "Sturdy", "Bright", "Eager", "Happy",
        "Crimson", "Blue", "Green", "Golden", "Silver", "Ruby", "Emerald"
    )
    private val nouns = listOf(
        "Fox", "Badger", "Desktop", "Phone", "Oak", "Eagle", "River", "Mountain",
        "Comet", "Puma", "Jaguar", "Lion", "Tiger", "Leopard", "Panther"
    )

    fun generate(): String {
        return "${adjectives.random()} ${nouns.random()}"
    }
}