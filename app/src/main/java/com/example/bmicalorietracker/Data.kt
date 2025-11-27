package com.example.bmicalorietracker

// Data model for tracking a single food item
data class FoodEntry(
    val id: Long = 0, // Unique ID for list keys and removal
    val name: String,
    val calories: Int
)

// Data model for user demographic information
data class UserProfile(
    val age: Int = 30,
    val gender: String = "M", // M or F
)

// The main immutable state holder for the UI
data class UiState(
    // Profile
    val profile: UserProfile = UserProfile(),

    // Core Metrics
    val weightKg: Float = 70f,
    val heightCm: Float = 175f,

    // BMI Results
    val bmi: Float = 22.86f,
    val bmiCategory: String = "Normal weight",

    // Calorie Tracking
    val foodEntries: List<FoodEntry> = emptyList(),
    val totalCalories: Int = 0,
    val recommendedCalories: Int = 2000,
)