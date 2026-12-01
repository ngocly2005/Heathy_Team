package com.app_health.app.feature.integrated

import org.junit.Assert.*
import org.junit.Test

class NutritionGoalPresentationTest {
    private fun profile() = ProfileDto("2000-01-15", "female", 165.0, 80.0,
        "moderate", "maintain", 26, 29.38, 1377.42, 2135.0)

    @Test fun requestedWeightDeterminesGoalAndAutomaticCalorieBudget() {
        val profile = profile()
        for ((weight, goal, calories) in listOf(Triple(70.0, "lose", 1635.0),
            Triple(80.0, "maintain", 2135.0), Triple(85.0, "gain", 2435.0),
            Triple(79.99, "lose", 1635.0), Triple(80.01, "gain", 2435.0))) {
            assertEquals(goal, nutritionGoal(profile.weight_kg, weight))
            assertEquals(calories, automaticGoalCalories(profile, weight)!!, 0.001)
        }
        assertNull(automaticGoalCalories(null, 70.0))
        assertEquals(1635.0, automaticGoalCalories(profile.copy(goal = "lose"), null)!!, 0.001)
    }

    @Test fun serverTargetUpdatesHomeAndDiaryWhilePreservingFoodAndExerciseTotals() {
        val day = DashboardDto("2026-12-01", 400.0, 100.0, 2135.0, 1735.0, 300.0,
            800, MacroDto(10.0, 20.0, 5.0, 0.0, 0.0, 0.0), emptyList(), emptyList())
        val state = AppState(profile = profile(), dashboard = day,
            daily = DailyDto(day.date, day, emptyList(), null, null))
        val nutrition = NutritionDto(null, 1635.0, 25, 50, 25, 70.0,
            102.19, 204.38, 45.42, "lose")
        val updated = state.withNutrition(nutrition)
        assertEquals(1635.0, updated.dashboard!!.calorie_target!!, 0.001)
        assertEquals(1235.0, updated.dashboard.calories_remaining!!, 0.001)
        assertEquals(updated.dashboard, updated.daily!!.dashboard)
        assertEquals(400.0, updated.dashboard.calories_consumed, 0.001)
        assertEquals(100.0, updated.dashboard.calories_burned, 0.001)
        assertEquals(800, updated.dashboard.water_ml)
        assertEquals("lose", updated.profile!!.goal)
        assertEquals(2135.0, updated.profile.tdee_kcal, 0.001)
    }

    @Test fun ambiguousNutritionSaveMustMatchEverySubmittedSetting() {
        val target = NutritionDto(1800.0, 1800.0, 30, 40, 30, 70.25, 135.0, 180.0, 60.0)
        assertTrue(target.matchesGoal(1800.0, 30, 40, 30, 70.25))
        assertFalse(target.matchesGoal(null, 30, 40, 30, 70.25))
        assertFalse(target.matchesGoal(1800.0, 25, 50, 25, 70.25))
        assertFalse(target.matchesGoal(1800.0, 30, 40, 30, 70.3))
        assertFalse(target.matchesGoal(1800.0, 30, 40, 30, 70.26))
        assertTrue(target.copy(calorie_target = null).matchesGoal(null, 30, 40, 30, 70.25))
    }
}
