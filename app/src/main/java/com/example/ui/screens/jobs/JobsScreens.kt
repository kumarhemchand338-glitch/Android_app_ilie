package com.example.ui.screens.jobs

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.repository.OpportunityRepository
import com.example.model.JobApplication
import com.example.model.JobListing
import com.example.model.UserProfile
import com.example.ui.components.EmptyStateView
import com.example.ui.components.FloatingCard
import com.example.ui.components.ILiePrimaryButton
import com.example.ui.components.ILieSearchBar
import com.example.ui.components.ILieTopAppBar
import com.example.ui.components.JobCard
import com.example.ui.components.SkillTagChip
import com.example.util.InputValidator
import kotlinx.coroutines.launch

@Composable
fun JobsScreen(
    currentUser: UserProfile,
    opportunityRepository: OpportunityRepository,
    snackbarHostState: SnackbarHostState,
    onOpenJobDetails: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val jobs by opportunityRepository.observeOpenJobs().collectAsStateWithLifecycle(initialValue = emptyList())

    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("All Jobs") }
    var selectedCategory by remember { mutableStateOf("All") }
    var minSalaryFilter by remember { mutableStateOf("Any") }
    val savedJobIds = remember { mutableStateListOf<String>() }
    var showCreateJob by remember { mutableStateOf(false) }

    val filters = remember { listOf("All Jobs", "Remote", "Full-time", "Part-time", "Freelance", "Local") }
    val categories = remember { listOf("All", "Trades", "Design", "Tech", "Farming", "Mechanics") }

    val filteredJobs = jobs.filter { job ->
        val matchesQuery = searchQuery.isBlank() ||
            job.title.contains(searchQuery, ignoreCase = true) ||
            job.companyName.contains(searchQuery, ignoreCase = true) ||
            job.location.contains(searchQuery, ignoreCase = true) ||
            job.requiredSkills.any { it.contains(searchQuery, ignoreCase = true) }

        val matchesFilter = when (selectedFilter) {
            "Remote" -> job.remoteWork
            "Full-time" -> job.jobType == "Full-time"
            "Part-time" -> job.jobType == "Part-time"
            "Freelance" -> job.jobType == "Freelance"
            "Local" -> !job.remoteWork
            else -> true
        }

        val matchesCat = selectedCategory == "All" || job.category.equals(selectedCategory, ignoreCase = true)
        val matchesSalary = when (minSalaryFilter) {
            "500+" -> job.salaryMin >= 500
            "1000+" -> job.salaryMin >= 1000
            else -> true
        }
        matchesQuery && matchesFilter && matchesCat && matchesSalary
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        ILieTopAppBar(
            title = "Jobs",
            actions = {
                IconButton(
                    onClick = { showCreateJob = true },
                    modifier = Modifier.testTag("jobs_post_new_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Post a job")
                }
            }
        )

        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            ILieSearchBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = "Search jobs, trades, skills, location..."
            )
            Spacer(Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filters) { f ->
                    SkillTagChip(label = f, selected = selectedFilter == f, onClick = { selectedFilter = f })
                }
            }
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(categories) { c ->
                    SkillTagChip(label = c, selected = selectedCategory == c, onClick = { selectedCategory = c })
                }
                items(listOf("Any" to "Any Salary", "500+" to "500+ Min", "1000+" to "1000+ Min")) { (key, label) ->
                    SkillTagChip(label = label, selected = minSalaryFilter == key, onClick = { minSalaryFilter = key })
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (filteredJobs.isEmpty()) {
                item {
                    EmptyStateView(
                        icon = Icons.Rounded.WorkOutline,
                        title = "No matching jobs yet",
                        subtitle = "Post an opening for skilled professionals or adjust your filters.",
                        actionLabel = "Post a Job",
                        onAction = { showCreateJob = true }
                    )
                }
            } else {
                items(filteredJobs, key = { it.id }) { job ->
                    JobCard(
                        job = job,
                        isSaved = job.id in savedJobIds,
                        onCardClick = { onOpenJobDetails(job.id) },
                        onApplyClick = { onOpenJobDetails(job.id) },
                        onSaveClick = {
                            if (job.id in savedJobIds) savedJobIds.remove(job.id)
                            else savedJobIds.add(job.id)
                        }
                    )
                }
            }
        }
    }

    if (showCreateJob) {
        CreateJobDialog(
            defaultLocation = currentUser.displayLocation,
            onDismiss = { showCreateJob = false },
            onCreate = { company, title, cat, desc, skills, exp, salaryRange, salaryMin, type, remote, loc, deadline ->
                showCreateJob = false
                scope.launch {
                    opportunityRepository.createJob(
                        companyName = company,
                        title = title,
                        category = cat,
                        description = desc,
                        requiredSkills = skills,
                        experienceRequired = exp,
                        salaryRange = salaryRange,
                        salaryMin = salaryMin,
                        jobType = type,
                        isRemote = remote,
                        location = loc,
                        deadline = deadline
                    ).onSuccess { snackbarHostState.showSnackbar("Job posted!") }
                        .onFailure { snackbarHostState.showSnackbar(it.localizedMessage ?: "Failed to post job") }
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JobDetailsScreen(
    jobId: String,
    currentUser: UserProfile,
    opportunityRepository: OpportunityRepository,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val scope = rememberCoroutineScope()
    val jobs by opportunityRepository.observeOpenJobs().collectAsStateWithLifecycle(initialValue = emptyList())
    val job: JobListing? = jobs.firstOrNull { it.id == jobId }
    var myApplication by remember(jobId) { mutableStateOf<JobApplication?>(null) }
    var showApplyDialog by remember { mutableStateOf(false) }

    LaunchedEffect(jobId) {
        myApplication = opportunityRepository.getMyApplicationForJob(jobId)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
    ) {
        ILieTopAppBar(title = "Job Details", onBack = onBack)

        if (job == null) {
            Box(modifier = Modifier.padding(16.dp)) {
                EmptyStateView(
                    icon = Icons.Rounded.WorkOutline,
                    title = "Job not found",
                    subtitle = "This opening may have been closed or removed.",
                    actionLabel = "Go Back",
                    onAction = onBack
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FloatingCard {
                    Text(job.title, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold))
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Business, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(6.dp))
                        Text(job.companyName, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(6.dp))
                        Text(if (job.remoteWork) "${job.location} • Remote" else job.location, style = MaterialTheme.typography.bodyMedium)
                    }
                    if (job.salaryRange.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Payments, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(6.dp))
                            Text(job.salaryRange, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                        }
                    }
                    if (job.deadline.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Event, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(6.dp))
                            Text("Deadline: ${job.deadline}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                FloatingCard {
                    Text("Job Description", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(job.description.ifBlank { "No additional details provided." }, style = MaterialTheme.typography.bodyMedium)

                    if (job.requiredSkills.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        Text("Required Skills", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            job.requiredSkills.forEach { SkillTagChip(label = it) }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Text("Experience: ${job.experienceRequired}", style = MaterialTheme.typography.bodyMedium)
                    Text("Job Type: ${job.jobType} • ${job.applicantsCount} Applicants", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                if (myApplication != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("Application Status: ${myApplication!!.status}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                                Text("Submitted for ${myApplication!!.jobTitle}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }

            Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 6.dp) {
                Row(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    ILiePrimaryButton(
                        text = if (myApplication != null) "Applied (${myApplication!!.status})" else "Apply Now",
                        enabled = myApplication == null && job.createdBy != currentUser.uid,
                        onClick = { showApplyDialog = true },
                        modifier = Modifier.fillMaxWidth().testTag("job_details_apply_button")
                    )
                }
            }

            if (showApplyDialog) {
                var coverNote by remember { mutableStateOf("") }
                AlertDialog(
                    onDismissRequest = { showApplyDialog = false },
                    title = { Text("Apply to ${job.title}") },
                    text = {
                        OutlinedTextField(
                            value = coverNote,
                            onValueChange = { coverNote = it },
                            label = { Text("Short note about your experience") },
                            minLines = 3
                        )
                    },
                    confirmButton = {
                        Button(onClick = {
                            showApplyDialog = false
                            scope.launch {
                                opportunityRepository.applyToJob(job, currentUser, coverNote)
                                    .onSuccess {
                                        myApplication = opportunityRepository.getMyApplicationForJob(job.id)
                                        snackbarHostState.showSnackbar("Application submitted!")
                                    }
                                    .onFailure { snackbarHostState.showSnackbar(it.localizedMessage ?: "Failed to apply") }
                            }
                        }) { Text("Submit Application") }
                    },
                    dismissButton = {
                        TextButton(onClick = { showApplyDialog = false }) { Text("Cancel") }
                    }
                )
            }
        }
    }
}

@Composable
private fun CreateJobDialog(
    defaultLocation: String,
    onDismiss: () -> Unit,
    onCreate: (String, String, String, String, List<String>, String, String, Long, String, Boolean, String, String) -> Unit
) {
    var company by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Trades") }
    var desc by remember { mutableStateOf("") }
    var skills by remember { mutableStateOf("") }
    var exp by remember { mutableStateOf("1-3 years") }
    var salaryRange by remember { mutableStateOf("$600 - $1200 / mo") }
    var salaryMin by remember { mutableStateOf("600") }
    var jobType by remember { mutableStateOf("Full-time") }
    var isRemote by remember { mutableStateOf(false) }
    var location by remember { mutableStateOf(defaultLocation.ifBlank { "New Delhi" }) }
    var deadline by remember { mutableStateOf("2026-12-31") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Post a Job") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Job Title") }, singleLine = true)
                OutlinedTextField(value = company, onValueChange = { company = it }, label = { Text("Company / Client Name") }, singleLine = true)
                OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("Location") }, singleLine = true)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isRemote, onCheckedChange = { isRemote = it })
                    Text("Remote Friendly")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Full-time", "Part-time", "Freelance").forEach { t ->
                        SkillTagChip(label = t, selected = jobType == t, onClick = { jobType = t })
                    }
                }
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category (Trades, Tech, Design, Farming)") }, singleLine = true)
                OutlinedTextField(value = salaryRange, onValueChange = { salaryRange = it }, label = { Text("Salary Range") }, singleLine = true)
                OutlinedTextField(
                    value = salaryMin,
                    onValueChange = { salaryMin = it.filter { c -> c.isDigit() } },
                    label = { Text("Min Salary Number") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                OutlinedTextField(value = exp, onValueChange = { exp = it }, label = { Text("Experience Required") }, singleLine = true)
                OutlinedTextField(value = skills, onValueChange = { skills = it }, label = { Text("Required Skills (comma-separated)") })
                OutlinedTextField(value = deadline, onValueChange = { deadline = it }, label = { Text("Deadline") }, singleLine = true)
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Job Description") }, minLines = 2)
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank() && company.isNotBlank() && location.isNotBlank(),
                onClick = {
                    onCreate(
                        company, title, category, desc,
                        InputValidator.parseCommaList(skills),
                        exp, salaryRange, salaryMin.toLongOrNull() ?: 0L,
                        jobType, isRemote, location, deadline
                    )
                }
            ) { Text("Publish") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
