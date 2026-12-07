package org.mycarcompanion.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import org.mycarcompanion.app.ui.components.SectionHeader
import org.mycarcompanion.app.ui.components.friendlyError
import org.mycarcompanion.app.ui.formatDate
import org.mycarcompanion.app.ui.formatOdometer
import org.mycarcompanion.app.ui.formatThousands
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import org.mycarcompanion.app.data.models.AuthResult
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import org.mycarcompanion.app.data.models.AuthState
import org.mycarcompanion.app.data.models.Reminder
import org.mycarcompanion.app.data.models.Vehicle
import org.mycarcompanion.app.data.models.reminderTypeLabels
import org.mycarcompanion.app.ui.admin.AdminScreen
import org.mycarcompanion.app.ui.auth.LoginScreen
import org.mycarcompanion.app.ui.messaging.MessagesListScreen
import org.mycarcompanion.app.ui.settings.SettingsScreen
import org.mycarcompanion.app.ui.mechanics.MechanicDashboardScreen
import org.mycarcompanion.app.ui.mechanics.JobBoardScreen
import org.mycarcompanion.app.ui.mechanics.MechanicDirectoryScreen
import org.mycarcompanion.app.ui.mechanics.MechanicSetupScreen
import org.mycarcompanion.app.ui.mileage.MileageTrackerScreen
import org.mycarcompanion.app.ui.vehicles.AddVehicleScreen
import org.mycarcompanion.app.ui.vehicles.VehicleDetailScreen
import org.mycarcompanion.app.platform.scaffoldContentWindowInsets
import org.mycarcompanion.app.platform.topBarWindowInsets

@OptIn(ExperimentalMaterial3Api::class)
class HomeScreen : Screen {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val model: HomeScreenModel = koinScreenModel()
        val authState by model.authState.collectAsState()
        val vehicleState by model.vehicleState.collectAsState()
        val linkState by model.linkState.collectAsState()
        val unreadCount by model.unreadCount.collectAsState()
        val snackbarHostState = remember { SnackbarHostState() }

        // Voyager only composes the top screen, so this re-runs whenever the user
        // navigates back here — picking up vehicles added on child screens.
        LaunchedEffect(Unit) { model.refresh() }

        LaunchedEffect(authState) {
            when (val s = authState) {
                is AuthState.Unauthenticated -> navigator.replaceAll(LoginScreen())
                is AuthState.Authenticated -> {
                    if (s.user.isMechanic && !s.user.isAdmin) {
                        // Approved mechanic → mechanic dashboard
                        navigator.replace(MechanicDashboardScreen())
                    } else if (!s.user.isMechanic && !s.user.isAdmin && s.user.intendedRole == "mechanic") {
                        // New or pending mechanic → setup/pending screen
                        navigator.replace(MechanicSetupScreen())
                    }
                }
                else -> Unit
            }
        }

        LaunchedEffect(linkState) {
            when (val state = linkState) {
                is AuthResult.Success -> {
                    snackbarHostState.showSnackbar("Google account linked successfully")
                    model.clearLinkState()
                }
                is AuthResult.Error -> {
                    snackbarHostState.showSnackbar(state.message)
                    model.clearLinkState()
                }
                null -> Unit
            }
        }

        val user = (authState as? AuthState.Authenticated)?.user ?: return

        Scaffold(
            contentWindowInsets = scaffoldContentWindowInsets(),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = { Text("Your garage", fontWeight = FontWeight.Bold) },
                    actions = {
                        IconButton(onClick = { navigator.push(AddVehicleScreen()) }) {
                            Icon(Icons.Default.Add, contentDescription = "Add a vehicle")
                        }
                        IconButton(onClick = { navigator.push(SettingsScreen()) }) {
                            Icon(Icons.Default.Settings, contentDescription = "Settings")
                        }
                    },
                    windowInsets = topBarWindowInsets(),
                )
            },
        ) { paddingValues ->
            PullToRefreshBox(
                isRefreshing = vehicleState.isRefreshing,
                onRefresh = { model.refresh(fromPull = true) },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (user.isAdmin) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Button(
                                    onClick = { navigator.push(AdminScreen()) },
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                    ),
                                ) {
                                    Icon(Icons.Default.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Admin Panel")
                                }
                                Button(
                                    onClick = { navigator.push(MechanicDashboardScreen()) },
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    ),
                                ) {
                                    Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Mechanic View")
                                }
                            }
                        }
                    }

                    if (!user.isMechanic && user.intendedRole == "mechanic") {
                        item {
                            OutlinedButton(
                                onClick = { navigator.push(MechanicSetupScreen()) },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("Complete Mechanic Profile Setup")
                            }
                        }
                    }

                    when {
                        vehicleState.isLoading -> {
                            item {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(48.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    CircularProgressIndicator()
                                }
                            }
                        }
                        vehicleState.error != null -> {
                            item {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(text = friendlyError(vehicleState.error), color = MaterialTheme.colorScheme.error)
                                    Spacer(modifier = Modifier.height(8.dp))
                                    OutlinedButton(onClick = model::refresh) { Text("Try again") }
                                }
                            }
                        }
                        vehicleState.vehicles.isEmpty() -> {
                            item {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Icon(
                                        Icons.Default.DirectionsCar,
                                        contentDescription = null,
                                        modifier = Modifier.size(48.dp),
                                        tint = MaterialTheme.colorScheme.outline,
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = "No vehicles yet",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Add your car to track service, reminders and recalls.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(modifier = Modifier.height(16.dp))
                                    Button(onClick = { navigator.push(AddVehicleScreen()) }, modifier = Modifier.height(48.dp)) {
                                        Text("Add a vehicle")
                                    }
                                }
                            }
                        }
                        else -> {
                            items(vehicleState.vehicles, key = { it.id }) { vehicle ->
                                GarageCarCard(
                                    vehicle = vehicle,
                                    dueCount = vehicleState.upcomingReminders.count { it.vehicleId == vehicle.id },
                                    onClick = { navigator.push(VehicleDetailScreen(vehicle.id)) },
                                )
                            }
                        }
                    }

                    if (vehicleState.upcomingReminders.isNotEmpty()) {
                        item { SectionHeader("Needs attention") }
                        item {
                            OutlinedCard(Modifier.fillMaxWidth()) {
                                vehicleState.upcomingReminders.forEachIndexed { index, reminder ->
                                    if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    val vehicle = vehicleState.vehicles.find { it.id == reminder.vehicleId }
                                    UpcomingReminderRow(
                                        reminder = reminder,
                                        vehicleName = vehicle?.let { "${it.year} ${it.make} ${it.model}" } ?: "",
                                        onClick = { navigator.push(VehicleDetailScreen(reminder.vehicleId)) },
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                QuickActionCard(Icons.Default.Build, "Find a mechanic", { navigator.push(MechanicDirectoryScreen()) }, Modifier.weight(1f))
                                QuickActionCard(Icons.Default.Speed, "Track a trip", { navigator.push(MileageTrackerScreen()) }, Modifier.weight(1f))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                QuickActionCard(Icons.Default.Email, "Messages", { navigator.push(MessagesListScreen()) }, Modifier.weight(1f), badgeCount = unreadCount)
                                QuickActionCard(Icons.Default.Campaign, "Post a job", { navigator.push(JobBoardScreen()) }, Modifier.weight(1f))
                            }
                        }
                    }

                    if (!user.hasGoogleLinked) {
                        item {
                            TextButton(
                                onClick = model::linkGoogleAccount,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("Link your Google account for faster sign-in")
                            }
                        }
                    }

                }
            }
        }
    }
}

@Composable
private fun GarageCarCard(vehicle: Vehicle, dueCount: Int, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        ),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            vehicle.licensePlate?.takeIf { it.isNotBlank() }?.let {
                Text(it.uppercase(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.inversePrimary)
            }
            Text("${vehicle.year} ${vehicle.make} ${vehicle.model}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                listOfNotNull(
                    if (vehicle.unit == "km") "${formatThousands(vehicle.odometer.toLong())} km" else formatOdometer(vehicle.odometer),
                    vehicle.color?.ifBlank { null },
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodyLarge,
            )
            if (dueCount > 0) {
                Spacer(Modifier.height(6.dp))
                Surface(color = Color(0xFFFBBF24), contentColor = Color(0xFF0E1A33), shape = RoundedCornerShape(16.dp)) {
                    Text(
                        if (dueCount == 1) "1 thing needs you" else "$dueCount things need you",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun UpcomingReminderRow(
    reminder: Reminder,
    vehicleName: String,
    onClick: () -> Unit,
) {
    val today = remember { Clock.System.todayIn(TimeZone.currentSystemDefault()).toString() }
    val overdue = reminder.nextDueDate != null && reminder.nextDueDate < today
    val dueText = when {
        overdue -> "Overdue since ${formatDate(reminder.nextDueDate)}"
        reminder.nextDueDate != null -> "Due ${formatDate(reminder.nextDueDate)}"
        reminder.nextDueMileage != null -> "Due at ${formatOdometer(reminder.nextDueMileage)}"
        else -> ""
    }
    ListItem(
        headlineContent = {
            Text(reminder.customName ?: reminderTypeLabels[reminder.type] ?: reminder.type, fontWeight = FontWeight.Medium)
        },
        supportingContent = { Text(listOf(dueText, vehicleName).filter { it.isNotBlank() }.joinToString(" · ")) },
        leadingContent = {
            Box(
                Modifier.size(10.dp).clip(CircleShape).background(
                    if (overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                ),
            )
        },
        trailingContent = { Icon(Icons.Default.KeyboardArrowRight, contentDescription = null) },
        modifier = Modifier.clickable(onClick = onClick),
    )
}

@Composable
private fun QuickActionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badgeCount: Int = 0,
) {
    OutlinedCard(
        onClick = onClick,
        modifier = modifier.heightIn(min = 64.dp).semantics {
            if (badgeCount > 0) contentDescription = "$label, $badgeCount unread"
        },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BadgedBox(badge = { if (badgeCount > 0) Badge { Text(badgeCount.toString()) } }) {
                Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Text(text = label, style = MaterialTheme.typography.labelLarge)
        }
    }
}
