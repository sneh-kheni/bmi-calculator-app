package com.example.bmicalorietracker

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.pow

class MainViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState

    init {
        // Run initial calculation to populate initial BMI/Recommended Calorie state
        calculateBmiAndCalories(_uiState.value.weightKg, _uiState.value.heightCm)
    }

    // --- Input Handling ---

    fun updateWeight(newWeight: Float) {
        // Update state and immediately recalculate BMI and recommended calories
        _uiState.update { it.copy(weightKg = newWeight) }
        calculateBmiAndCalories(newWeight, _uiState.value.heightCm)
    }

    fun updateHeight(newHeight: Float) {
        // Update state and immediately recalculate BMI and recommended calories
        _uiState.update { it.copy(heightCm = newHeight) }
        calculateBmiAndCalories(_uiState.value.weightKg, newHeight)
    }

    fun updateProfile(newProfile: UserProfile) {
        // FIX: Ensure age and gender are validated before updating the state
        val validatedProfile = newProfile.copy(
            age = newProfile.age.coerceIn(1, 120),
            gender = newProfile.gender.uppercase().take(1).let { if (it == "M" || it == "F") it else _uiState.value.profile.gender }
        )
        _uiState.update { it.copy(profile = validatedProfile) }
        recalculateRecommendedCalories(validatedProfile)
    }

    // --- Core Calculation Logic ---

    private fun calculateBmiAndCalories(weight: Float, height: Float) {
        val heightMeters = height / 100f
        val bmiValue = if (heightMeters > 0 && weight > 0) {
            weight / heightMeters.pow(2)
        } else {
            0f
        }

        _uiState.update { currentState ->
            currentState.copy(
                bmi = bmiValue,
                bmiCategory = getBmiCategory(bmiValue)
            )
        }
        recalculateRecommendedCalories(_uiState.value.profile)
    }

    private fun getBmiCategory(bmi: Float): String {
        return when {
            bmi == 0f -> "N/A"
            bmi < 18.5 -> "Underweight"
            bmi < 25.0 -> "Normal weight"
            bmi < 30.0 -> "Overweight"
            else -> "Obese"
        }
    }

    private fun recalculateRecommendedCalories(profile: UserProfile) {
        val weight = _uiState.value.weightKg
        val height = _uiState.value.heightCm

        val bmr = if (weight > 0 && height > 0 && profile.age > 0) {
            if (profile.gender.uppercase() == "M") {
                // Simplified BMR for Men
                (10 * weight) + (6.25 * height) - (5 * profile.age) + 5
            } else {
                // Simplified BMR for Women
                (10 * weight) + (6.25 * height) - (5 * profile.age) - 161
            }
        } else {
            1500.0 // Default BMR
        }

        // Apply Sedentary activity multiplier (1.2) for TDEE
        val tdee = (bmr * 1.2).toInt()

        // FIX: Coerce minimum recommended calories to a safe level
        _uiState.update { it.copy(recommendedCalories = tdee.coerceAtLeast(1200)) }
    }

    // --- Calorie Tracking Logic ---

    fun addFood(name: String, calories: Int) {
        val newEntry = FoodEntry(id = System.currentTimeMillis(), name = name, calories = calories)
        _uiState.update { currentState ->
            val updatedList = currentState.foodEntries + newEntry
            currentState.copy(
                foodEntries = updatedList,
                totalCalories = updatedList.sumOf { it.calories } // Recalculate total
            )
        }
    }

    fun removeFood(entry: FoodEntry) {
        _uiState.update { currentState ->
            val updatedList = currentState.foodEntries.filter { it.id != entry.id }
            currentState.copy(
                foodEntries = updatedList,
                totalCalories = updatedList.sumOf { it.calories } // Recalculate total
            )
        }
    }

    fun addSampleFood() {
        // Diversified sample foods
        val sampleFoods = listOf(
            FoodEntry(name = "Oatmeal (Bowl)", calories = 150),
            FoodEntry(name = "Chicken Breast", calories = 165),
            FoodEntry(name = "Banana", calories = 105),
            FoodEntry(name = "Protein Shake", calories = 250),
            FoodEntry(name = "Salad w/ Dressing", calories = 300)
        )
        val randomEntry = sampleFoods.random()
        addFood(randomEntry.name, randomEntry.calories)
    }
}