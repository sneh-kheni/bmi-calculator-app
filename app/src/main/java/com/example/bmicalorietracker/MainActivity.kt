package com.example.bmicalorietracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Summarize
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.bmicalorietracker.ui.theme.BmiCalorieTrackerTheme
import kotlin.math.roundToInt

// Extension function (kept as before)
fun Float.toTwoDecimalString(): String = "%.2f".format(this)

// Sealed class for Navigation Routes
sealed class Screen(val route: String, val title: String, val icon: ImageVector) {
    data object BmiProfile : Screen("bmi_profile", "BMI & Profile", Icons.Default.Person)
    data object CalorieTracker : Screen("calorie_tracker", "Calorie Tracker", Icons.Default.Restaurant)
    data object Summary : Screen("summary", "Summary", Icons.Default.Summarize)
}

val items = listOf(Screen.BmiProfile, Screen.CalorieTracker, Screen.Summary)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            BmiCalorieTrackerTheme {
                // The ViewModel is hoisted to the MainActivity scope and shared across all composables.
                val vm: MainViewModel = viewModel()
                HealthTrackerApp(vm)
            }
        }
    }
}

// -----------------------------------------------------------------------------------
// Main Application Structure with Navigation
// -----------------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HealthTrackerApp(vm: MainViewModel) {
    val navController = rememberNavController()
    val uiState by vm.uiState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Health Tracker Pro", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        },
        bottomBar = {
            NavigationBar {
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentDestination = navBackStackEntry?.destination

                items.forEach { screen ->
                    val selected = currentDestination?.hierarchy?.any { it.route == screen.route } == true
                    NavigationBarItem(
                        icon = { Icon(screen.icon, contentDescription = screen.title) },
                        label = { Text(screen.title) },
                        selected = selected,
                        onClick = {
                            navController.navigate(screen.route) {
                                // Configure navigation to prevent duplicate destinations and manage back stack
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    )
                }
            }
        },
        floatingActionButton = {
            // FAB is only visible on the Calorie Tracker page
            val navBackStackEntry by navController.currentBackStackEntryAsState()
            if (navBackStackEntry?.destination?.route == Screen.CalorieTracker.route) {
                FloatingActionButton(
                    onClick = { vm.addSampleFood() },
                    containerColor = MaterialTheme.colorScheme.tertiary
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add sample food")
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Screen.BmiProfile.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Screen.BmiProfile.route) {
                BmiProfileScreen(
                    uiState = uiState,
                    onWeightChange = { vm.updateWeight(it) },
                    onHeightChange = { vm.updateHeight(it) },
                    onProfileChange = { vm.updateProfile(it) }
                )
            }
            composable(Screen.CalorieTracker.route) {
                CalorieTrackingScreen(
                    uiState = uiState,
                    onAddFood = { name, calories -> vm.addFood(name, calories) },
                    onRemove = { vm.removeFood(it) }
                )
            }
            composable(Screen.Summary.route) {
                SummaryScreen(uiState)
            }
        }
    }
}

// -----------------------------------------------------------------------------------
// Screen 1: BMI & Profile
// -----------------------------------------------------------------------------------

@Composable
fun BmiProfileScreen(
    uiState: UiState,
    onWeightChange: (Float) -> Unit,
    onHeightChange: (Float) -> Unit,
    onProfileChange: (UserProfile) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ProfileSection(uiState, onProfileChange)
        Spacer(Modifier.height(16.dp))
        BmiCalculatorSection(uiState, onWeightChange, onHeightChange)
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
fun ProfileSection(state: UiState, onProfileChange: (UserProfile) -> Unit) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Person, contentDescription = "Profile", tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(text = "Personal Profile", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            }
            HorizontalDivider(Modifier.padding(vertical = 12.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                // Age Input
                OutlinedTextField(
                    value = if (state.profile.age > 0) state.profile.age.toString() else "",
                    onValueChange = {
                        val age = it.toIntOrNull()?.coerceIn(1, 120) ?: state.profile.age.coerceAtLeast(1)
                        onProfileChange(state.profile.copy(age = age))
                    },
                    label = { Text("Age") },
                    placeholder = { Text("e.g. 30") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                Spacer(Modifier.width(8.dp))
                // Gender Input
                OutlinedTextField(
                    value = state.profile.gender,
                    onValueChange = {
                        // FIX: Better validation to ensure only 'M' or 'F' is saved
                        val newGender = it.uppercase().take(1)
                        val gender = if (newGender == "M" || newGender == "F") newGender else state.profile.gender
                        onProfileChange(state.profile.copy(gender = gender))
                    },
                    label = { Text("Gender") },
                    placeholder = { Text("M or F") },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
            }
        }
    }
}

@Composable
fun BmiCalculatorSection(
    uiState: UiState,
    onWeightChange: (Float) -> Unit,
    onHeightChange: (Float) -> Unit
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.FitnessCenter, contentDescription = "BMI", tint = MaterialTheme.colorScheme.secondary)
                Spacer(Modifier.width(8.dp))
                Text(text = "BMI Score", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            }

            Spacer(Modifier.height(16.dp))

            // BMI Result Card
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = getStatusColor(uiState.bmiCategory).copy(alpha = 0.15f)
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Text(
                        text = "BMI: ${uiState.bmi.toTwoDecimalString()}",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = getStatusColor(uiState.bmiCategory)
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Category: ${uiState.bmiCategory}",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = getStatusColor(uiState.bmiCategory)
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            // Weight Input (Using Slider)
            Text(
                "Weight: ${uiState.weightKg.roundToInt()} kg",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium
            )
            Slider(
                value = uiState.weightKg,
                onValueChange = { onWeightChange(it) },
                valueRange = 30f..150f,
                steps = 120,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(16.dp))

            // Height Input (Using Slider)
            Text(
                "Height: ${uiState.heightCm.roundToInt()} cm",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium
            )
            Slider(
                value = uiState.heightCm,
                onValueChange = { onHeightChange(it) },
                valueRange = 100f..220f,
                steps = 120,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}


// -----------------------------------------------------------------------------------
// Screen 2: Calorie Tracker
// -----------------------------------------------------------------------------------

@Composable
fun CalorieTrackingScreen(
    uiState: UiState,
    onAddFood: (String, Int) -> Unit,
    onRemove: (FoodEntry) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CalorieTrackerSection(uiState, onAddFood, onRemove)
        Spacer(Modifier.height(16.dp))
        // Show recommended calories here for quick context
        TotalSummaryCard(uiState)
    }
}


@Composable
fun CalorieTrackerSection(
    uiState: UiState,
    onAddFood: (String, Int) -> Unit,
    onRemove: (FoodEntry) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var calories by remember { mutableStateOf("") }

    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = "Track Meals",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
            HorizontalDivider(Modifier.padding(vertical = 12.dp))

            // Input Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Meal/Food") },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                Spacer(Modifier.width(8.dp))
                OutlinedTextField(
                    value = calories,
                    onValueChange = { if (it.length <= 4) calories = it }, // Max 4 digits for kcal
                    label = { Text("kcal") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.width(90.dp),
                    singleLine = true
                )
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        val cal = calories.toIntOrNull() ?: 0
                        if (name.isNotBlank() && cal > 0) {
                            onAddFood(name.trim(), cal)
                            name = ""
                            calories = ""
                        }
                    },
                    enabled = name.isNotBlank() && (calories.toIntOrNull() ?: 0) > 0,
                    modifier = Modifier.height(56.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                }
            }
            Spacer(Modifier.height(16.dp))

            // Total Consumed Today
            Text(
                "Consumed: ${uiState.totalCalories} kcal",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.tertiary
            )
            Spacer(Modifier.height(8.dp))

            // Food Entry List
            if (uiState.foodEntries.isEmpty()) {
                Text(
                    "No food logged yet. Use the '+' button to add a sample.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    "Recent Entries:",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(4.dp))
                LazyColumn(
                    modifier = Modifier
                        .heightIn(max = 250.dp)
                        .fillMaxWidth()
                ) {
                    // FIX: Reversing the list to show newest items on top
                    items(uiState.foodEntries.reversed(), key = { it.id }) { entry ->
                        FoodEntryRow(entry = entry, onRemove = onRemove)
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}
@Composable
fun FoodEntryRow(entry: FoodEntry, onRemove: (FoodEntry) -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(entry.name, fontWeight = FontWeight.Medium)
                Text("${entry.calories} kcal", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = { onRemove(entry) }) {
                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}

// -----------------------------------------------------------------------------------
// Screen 3: Summary
// -----------------------------------------------------------------------------------

@Composable
fun SummaryScreen(uiState: UiState) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Text(
            "Health Summary",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        TotalSummaryCard(uiState)
        BmiResultCard(uiState)
        RecommendationSection(uiState)
    }
}

@Composable
fun TotalSummaryCard(uiState: UiState) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Restaurant, contentDescription = "Calories", tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("Calorie Intake", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            }
            HorizontalDivider(Modifier.padding(vertical = 12.dp))

            val diff = uiState.totalCalories - uiState.recommendedCalories
            val diffColor = if (diff > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary

            Text("Recommended Daily: ${uiState.recommendedCalories} kcal", style = MaterialTheme.typography.bodyLarge)
            Text("Total Consumed: ${uiState.totalCalories} kcal", style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(8.dp))
            Text(
                text = when {
                    diff > 0 -> "Surplus of $diff kcal"
                    diff < 0 -> "Deficit of ${-diff} kcal"
                    else -> "Intake matches recommendation"
                },
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = diffColor
            )
        }
    }
}

@Composable
fun BmiResultCard(uiState: UiState) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.FitnessCenter, contentDescription = "BMI", tint = MaterialTheme.colorScheme.secondary)
                Spacer(Modifier.width(8.dp))
                Text("Current BMI Status", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            }
            HorizontalDivider(Modifier.padding(vertical = 12.dp))

            Text("BMI Score: ${uiState.bmi.toTwoDecimalString()}", style = MaterialTheme.typography.bodyLarge)
            Text(
                "Category: ${uiState.bmiCategory}",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = getStatusColor(uiState.bmiCategory)
            )
        }
    }
}

@Composable
fun RecommendationSection(state: UiState) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Summarize, contentDescription = "Recommendations", tint = Color(0xFF6A1B9A))
                Spacer(Modifier.width(8.dp))
                Text("Actionable Insights", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            }
            HorizontalDivider(Modifier.padding(vertical = 12.dp))

            val diff = state.totalCalories - state.recommendedCalories
            val recommendationText = when {
                diff > 500 -> "High surplus: Consider reducing high-calorie snacks or increasing workout intensity."
                diff > 0 -> "Slight surplus: A short walk or reducing portion sizes could help balance your intake."
                diff < -500 -> "High deficit: Ensure you're eating enough nutrient-dense food to fuel your body."
                diff < 0 -> "Slight deficit: A healthy snack could help you reach your daily energy goal."
                else -> "Perfect balance! You're meeting your body's energy needs. Keep up the great work!"
            }
            Text(recommendationText, style = MaterialTheme.typography.bodyLarge)
        }
    }
}
// Helper to determine color based on BMI category
@Composable
fun getStatusColor(category: String): Color {
    return when (category) {
        "Underweight" -> Color(0xFF3AA2E8) // A calm blue
        "Normal" -> Color(0xFF2E7D32)      // A healthy green
        "Overweight" -> Color(0xFFFFA000)   // A cautionary amber
        "Obese" -> Color(0xFFD32F2F)        // A warning red
        else -> MaterialTheme.colorScheme.onSurface
    }
}