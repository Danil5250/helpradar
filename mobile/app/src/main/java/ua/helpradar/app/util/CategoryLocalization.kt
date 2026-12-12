package ua.helpradar.app.util

import android.content.Context
import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import ua.helpradar.app.R
import java.util.Locale

object CategoryLocalization {
    private val byId: Map<Int, Int> = mapOf(
        1 to R.string.category_food_water,
        2 to R.string.category_medicine_healthcare,
        3 to R.string.category_transportation_evacuation,
        4 to R.string.category_temporary_shelter_housing,
        5 to R.string.category_clothing_basic_needs,
        6 to R.string.category_psychological_support,
        7 to R.string.category_animal_pet_care,
        8 to R.string.category_household_repair_help,
        9 to R.string.category_legal_bureaucratic_aid,
        10 to R.string.category_child_care_education,
        11 to R.string.category_other_mutual_aid
    )

    private val byCanonicalName: Map<String, Int> = mapOf(
        "food & water" to R.string.category_food_water,
        "їжа та вода" to R.string.category_food_water,
        "medicine & healthcare" to R.string.category_medicine_healthcare,
        "ліки та медична допомога" to R.string.category_medicine_healthcare,
        "transportation & evacuation" to R.string.category_transportation_evacuation,
        "транспорт та евакуація" to R.string.category_transportation_evacuation,
        "temporary shelter & housing" to R.string.category_temporary_shelter_housing,
        "тимчасове житло та прихисток" to R.string.category_temporary_shelter_housing,
        "clothing & basic needs" to R.string.category_clothing_basic_needs,
        "одяг та речі першої потреби" to R.string.category_clothing_basic_needs,
        "psychological support" to R.string.category_psychological_support,
        "психологічна підтримка" to R.string.category_psychological_support,
        "animal & pet care" to R.string.category_animal_pet_care,
        "догляд за тваринами" to R.string.category_animal_pet_care,
        "household & repair help" to R.string.category_household_repair_help,
        "побутова та ремонтна допомога" to R.string.category_household_repair_help,
        "legal & bureaucratic aid" to R.string.category_legal_bureaucratic_aid,
        "юридична та бюрократична допомога" to R.string.category_legal_bureaucratic_aid,
        "child care & education" to R.string.category_child_care_education,
        "догляд за дітьми та освіта" to R.string.category_child_care_education,
        "other mutual aid" to R.string.category_other_mutual_aid,
        "інша взаємодопомога" to R.string.category_other_mutual_aid
    )

    private val searchAliasesByResId: Map<Int, List<String>> = byCanonicalName.entries
        .groupBy({ it.value }, { it.key })

    @StringRes
    fun resIdFor(name: String?, id: Int? = null): Int? {
        if (id != null && byId.containsKey(id)) {
            return byId.getValue(id)
        }
        val normalized = name?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (normalized.isEmpty()) return null
        return byCanonicalName[normalized]
    }

    @Composable
    fun localize(name: String?, id: Int? = null): String {
        val resId = resIdFor(name, id)
        return if (resId != null) stringResource(resId) else name?.trim().orEmpty()
    }

    fun localize(context: Context, name: String?, id: Int? = null): String {
        val resId = resIdFor(name, id)
        return if (resId != null) context.getString(resId) else name?.trim().orEmpty()
    }

    fun localize(resources: Resources, name: String?, id: Int? = null): String {
        val resId = resIdFor(name, id)
        return if (resId != null) resources.getString(resId) else name?.trim().orEmpty()
    }

    fun matchesQuery(categoryName: String, query: String, id: Int? = null): Boolean {
        val normalizedQuery = query.trim().lowercase(Locale.ROOT)
        if (normalizedQuery.isEmpty()) return true
        if (categoryName.lowercase(Locale.ROOT).contains(normalizedQuery)) return true
        val resId = resIdFor(categoryName, id) ?: return false
        return searchAliasesByResId[resId].orEmpty().any { it.contains(normalizedQuery) }
    }
}
