package org.mycarcompanion.app.ui.mechanics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Work
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedCard
import org.mycarcompanion.app.ui.components.EmptyState
import org.mycarcompanion.app.ui.components.ErrorState
import org.mycarcompanion.app.ui.components.StatusChip
import org.mycarcompanion.app.ui.components.StatusTone
import org.mycarcompanion.app.ui.formatDate
import org.mycarcompanion.app.ui.formatUsd
import kotlinx.datetime.Clock
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import org.mycarcompanion.app.data.models.AuthState
import org.mycarcompanion.app.platform.topBarWindowInsets
import org.mycarcompanion.app.data.models.MechanicAssignment
import org.mycarcompanion.app.data.models.MechanicJob
import org.mycarcompanion.app.ui.auth.LoginScreen
import org.mycarcompanion.app.ui.home.HomeScreen
import org.mycarcompanion.app.ui.home.HomeScreenModel
import org.mycarcompanion.app.ui.messaging.MessagesListScreen
import org.mycarcompanion.app.ui.settings.SettingsScreen
import org.mycarcompanion.app.platform.scaffoldContentWindowInsets

@OptIn(ExperimentalMaterial3Api::class)
class MechanicDashboardScreen : Screen {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val model: MechanicDashboardScreenModel = koinScreenModel()
        val homeModel: HomeScreenModel = koinScreenModel()
        val state by model.state.collectAsState()
        val authState by homeModel.authState.collectAsState()
        val currentUser = (authState as? AuthState.Authenticated)?.user

        // Re-runs on return (e.g. after creating a job) so lists stay current
        LaunchedEffect(Unit) { model.refresh() }

        LaunchedEffect(authState) {
            if (authState is AuthState.Unauthenticated) {
                navigator.replaceAll(LoginScreen())
            }
        }

        Scaffold(
            contentWindowInsets = scaffoldContentWindowInsets(),
            topBar = {
                TopAppBar(
                    title = { Text(state.profile?.shopName ?: "My Dashboard") },
                    actions = {
                        IconButton(onClick = { navigator.push(LaborGuideScreen()) }) {
                            Icon(Icons.Default.MenuBook, contentDescription = "Labor Guide")
                        }
                        IconButton(onClick = { navigator.push(JobBoardScreen(asMechanic = true)) }) {
                            Icon(Icons.Default.Work, contentDescription = "Job Board")
                        }
                        IconButton(onClick = { navigator.push(MessagesListScreen()) }) {
                            Icon(Icons.Default.Email, contentDescription = "Messages")
                        }
                        var menuExpanded by remember { mutableStateOf(false) }
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "More options")
                        }
                        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                            DropdownMenuItem(
                                text = { Text("Edit shop profile") },
                                onClick = {
                                    menuExpanded = false
                                    navigator.push(MechanicSetupScreen())
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Inspection packages") },
                                onClick = {
                                    menuExpanded = false
                                    navigator.push(InspectionPackagesScreen())
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Invoices & payments") },
                                onClick = {
                                    menuExpanded = false
                                    navigator.push(InvoiceSettingsScreen())
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Settings") },
                                onClick = {
                                    menuExpanded = false
                                    navigator.push(SettingsScreen())
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Import past jobs") },
                                onClick = {
                                    menuExpanded = false
                                    navigator.push(JobHistoryImportScreen())
                                },
                            )
                            if (currentUser?.isAdmin == true) {
                                DropdownMenuItem(
                                    text = { Text("Individual View") },
                                    onClick = {
                                        menuExpanded = false
                                        navigator.replace(HomeScreen())
                                    },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Sign Out", color = MaterialTheme.colorScheme.error) },
                                onClick = {
                                    menuExpanded = false
                                    homeModel.signOut()
                                },
                            )
                        }
                    },
                    windowInsets = topBarWindowInsets(),
                )
            },
        ) { paddingValues ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
            ) {
                TabRow(selectedTabIndex = state.selectedTab.ordinal) {
                    Tab(
                        selected = state.selectedTab == MechanicDashboardTab.MY_JOBS,
                        onClick = { model.selectTab(MechanicDashboardTab.MY_JOBS) },
                        text = { Text("My Jobs") },
                    )
                    Tab(
                        selected = state.selectedTab == MechanicDashboardTab.PAST_JOBS,
                        onClick = { model.selectTab(MechanicDashboardTab.PAST_JOBS) },
                        text = { Text("Past Jobs") },
                    )
                    Tab(
                        selected = state.selectedTab == MechanicDashboardTab.CLIENT_JOBS,
                        onClick = { model.selectTab(MechanicDashboardTab.CLIENT_JOBS) },
                        text = { Text("Client Jobs") },
                    )
                }

                PullToRefreshBox(
                    isRefreshing = state.isRefreshing,
                    onRefresh = { model.refresh(fromPull = true) },
                    modifier = Modifier.fillMaxSize(),
                ) {
                    when {
                        state.isLoading -> {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        }
                        state.error != null -> ErrorState(state.error) { model.refresh() }
                        state.selectedTab == MechanicDashboardTab.CLIENT_JOBS -> {
                            ClientJobsTab(
                                assignments = state.assignments,
                                completingId = state.completingId,
                                onComplete = model::completeJob,
                                onViewVehicle = { assignment ->
                                    navigator.push(MechanicVehicleViewScreen(assignment.vehicleId, assignment.id))
                                },
                            )
                        }
                        state.selectedTab == MechanicDashboardTab.MY_JOBS -> {
                            Column {
                                Button(
                                    onClick = { navigator.push(CreateMechanicJobScreen()) },
                                    modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp).height(56.dp),
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null)
                                    Spacer(Modifier.size(8.dp))
                                    Text("New job", style = MaterialTheme.typography.titleMedium)
                                }
                                FollowUpsDueCard(
                                    jobs = state.myJobs,
                                    onOpenJob = { id -> navigator.push(MechanicJobDetailScreen(id)) },
                                )
                                MyJobsTab(
                                    jobs = state.myJobs.filter { it.status == "open" },
                                    onJobClick = { job -> navigator.push(MechanicJobDetailScreen(job.id)) },
                                    onCreateJob = { navigator.push(CreateMechanicJobScreen()) },
                                    onImportHistory = { navigator.push(JobHistoryImportScreen()) },
                                )
                            }
                        }
                        state.selectedTab == MechanicDashboardTab.PAST_JOBS -> {
                            PastJobsTab(
                                jobs = filterPastJobs(state.myJobs, state.pastJobsQuery),
                                query = state.pastJobsQuery,
                                onQueryChange = model::setPastJobsQuery,
                                onJobClick = { job -> navigator.push(MechanicJobDetailScreen(job.id)) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClientJobsTab(
    assignments: List<MechanicAssignment>,
    completingId: String?,
    onComplete: (String) -> Unit,
    onViewVehicle: (MechanicAssignment) -> Unit,
) {
    if (assignments.isEmpty()) {
        // verticalScroll keeps the empty state pullable for refresh
        Box(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "No active client jobs right now.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(48.dp),
            )
        }
    } else {
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(16.dp),
        ) {
            items(assignments, key = { it.id }) { assignment ->
                AssignmentCard(
                    assignment = assignment,
                    isCompleting = completingId == assignment.id,
                    onComplete = { onComplete(assignment.id) },
                    onViewVehicle = { onViewVehicle(assignment) },
                )
            }
        }
    }
}

@Composable
private fun MyJobsTab(
    jobs: List<MechanicJob>,
    onJobClick: (MechanicJob) -> Unit,
    onCreateJob: () -> Unit,
    onImportHistory: () -> Unit,
) {
    if (jobs.isEmpty()) {
        EmptyState(
            title = "No open jobs",
            body = "Tap New job to start one for any customer, even if they're not in the app yet.",
            icon = Icons.Default.Build,
        ) {
            TextButton(onClick = onImportHistory, modifier = Modifier.heightIn(min = 48.dp)) { Text("Import your past jobs") }
        }
    } else {
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(16.dp),
        ) {
            items(jobs, key = { it.id }) { job ->
                MyJobCard(job = job, onClick = { onJobClick(job) })
            }
        }
    }
}

@Composable
private fun PastJobsTab(
    jobs: List<MechanicJob>,
    query: String,
    onQueryChange: (String) -> Unit,
    onJobClick: (MechanicJob) -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp),
            placeholder = { Text("Search name, email, VIN or plate") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Default.Clear, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
        )
        if (jobs.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (query.isBlank()) "Completed jobs will show up here." else "No past jobs match \"$query\".",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(48.dp),
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(16.dp),
            ) {
                items(jobs, key = { it.id }) { job ->
                    MyJobCard(job = job, onClick = { onJobClick(job) })
                }
            }
        }
    }
}

/** What the mechanic needs to know at a glance: where the job stands. */
internal fun jobStage(job: MechanicJob): Pair<String, StatusTone> = when {
    job.imported -> "Imported" to StatusTone.NEUTRAL
    job.status == "completed" && job.paymentReceived -> "Paid" to StatusTone.GOOD
    job.status == "completed" -> "Done · payment due" to StatusTone.ALERT
    job.estimateApprovedAt != null -> "Approved · in progress" to StatusTone.INFO
    (job.totalCost ?: 0.0) > 0 -> "Waiting on approval" to StatusTone.WAITING
    else -> "Estimate" to StatusTone.NEUTRAL
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MyJobCard(job: MechanicJob, onClick: () -> Unit) {
    OutlinedCard(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${job.vehicleYear} ${job.vehicleMake} ${job.vehicleModel}",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                job.totalCost?.takeIf { it > 0 }?.let {
                    Text(formatUsd(it), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }
            Text(
                listOfNotNull(job.clientName, job.description?.ifBlank { null }).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val (stage, tone) = jobStage(job)
                StatusChip(stage, tone)
                if (job.timerStartedAt != null && job.status == "open") {
                    val seconds = timerSeconds(job, Clock.System.now())
                    StatusChip("${timerClock(seconds)} running", StatusTone.INFO, icon = Icons.Default.Timer)
                }
            }
            Text(
                "Invoice #${job.invoiceNumber} · ${formatDate(job.createdAt)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AssignmentCard(
    assignment: MechanicAssignment,
    isCompleting: Boolean,
    onComplete: () -> Unit,
    onViewVehicle: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        onClick = onViewVehicle,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = assignment.notes ?: "No notes",
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Assigned ${formatDate(assignment.assignedAt)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(12.dp))
            if (isCompleting) {
                CircularProgressIndicator()
            } else {
                FilledTonalButton(
                    onClick = onComplete,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Complete Job")
                }
            }
        }
    }
}
