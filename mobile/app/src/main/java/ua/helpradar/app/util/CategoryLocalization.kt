package ua.helpradar.app.util

object CategoryLocalization {
    private val byId: Map<Int, String> = mapOf(
        1 to "Їжа та вода",
        2 to "Ліки та медична допомога",
        3 to "Транспорт та евакуація",
        4 to "Тимчасове житло та прихисток",
        5 to "Одяг та речі першої потреби",
        6 to "Психологічна підтримка",
        7 to "Догляд за тваринами",
        8 to "Побутова та ремонтна допомога",
        9 to "Юридична та бюрократична допомога",
        10 to "Догляд за дітьми та освіта",
        11 to "Інша взаємодопомога"
    )

    private val byEnglishName: Map<String, String> = mapOf(
        "food & water" to "Їжа та вода",
        "medicine & healthcare" to "Ліки та медична допомога",
        "transportation & evacuation" to "Транспорт та евакуація",
        "temporary shelter & housing" to "Тимчасове житло та прихисток",
        "clothing & basic needs" to "Одяг та речі першої потреби",
        "psychological support" to "Психологічна підтримка",
        "animal & pet care" to "Догляд за тваринами",
        "household & repair help" to "Побутова та ремонтна допомога",
        "legal & bureaucratic aid" to "Юридична та бюрократична допомога",
        "child care & education" to "Догляд за дітьми та освіта",
        "other mutual aid" to "Інша взаємодопомога"
    )

    fun localize(name: String?, id: Int? = null): String {
        if (id != null && byId.containsKey(id)) {
            return byId.getValue(id)
        }
        val trimmed = name?.trim().orEmpty()
        if (trimmed.isEmpty()) return ""
        return byEnglishName[trimmed.lowercase()] ?: trimmed
    }
}