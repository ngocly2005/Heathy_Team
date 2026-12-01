package com.app_health.app.feature.integrated

import kotlin.math.abs
import kotlin.math.round

internal fun nutritionGoal(currentKg: Double, targetKg: Double?, fallback: String = "maintain"): String {
    if (targetKg == null) return fallback
    val current = round(currentKg * 100)
    val target = round(targetKg * 100)
    return if (target < current) "lose" else if (target > current) "gain" else "maintain"
}

internal fun nutritionGoalLabel(goal: String?): String = when (goal) {
    "lose" -> "Giảm cân"
    "gain" -> "Tăng cân"
    else -> "Giữ cân"
}

internal fun automaticGoalCalories(profile: ProfileDto?, targetKg: Double?): Double? {
    profile ?: return null
    val adjustment = when (nutritionGoal(profile.weight_kg, targetKg, profile.goal)) {
        "lose" -> -500
        "gain" -> 300
        else -> 0
    }
    return round((profile.tdee_kcal + adjustment).coerceIn(500.0, 10000.0) * 100) / 100
}

/** Apply the accepted server target to every already-visible daily calorie summary. */
internal fun AppState.withNutrition(target: NutritionDto): AppState {
    fun DashboardDto.withTarget() = copy(calorie_target = target.effective_calorie_target,
        calories_remaining = target.effective_calorie_target?.let { round((it - calories_consumed) * 100) / 100 })
    return copy(nutrition = target, profile = profile?.let { it.copy(goal = target.goal ?: it.goal) },
        dashboard = dashboard?.withTarget(), daily = daily?.let { it.copy(dashboard = it.dashboard.withTarget()) })
}

internal fun NutritionDto.matchesGoal(calories: Double?, protein: Int, carbs: Int, fat: Int, weight: Double?): Boolean {
    fun equal(left: Double?, right: Double?) = if (left == null || right == null) left == right else abs(left - right) <= 0.0050001
    return equal(calorie_target, calories) && equal(target_weight_kg, weight) &&
        protein_pct == protein && carb_pct == carbs && fat_pct == fat
}
