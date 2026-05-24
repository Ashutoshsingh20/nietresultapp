package com.example.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.data.database.SavedAnalysisEntity
import androidx.compose.ui.text.input.PasswordVisualTransformation
import java.util.Locale

@Composable
fun MainApp(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var isGeneratingPdf by remember { mutableStateOf(false) }

    fun findActivity(ctx: Context): android.app.Activity? {
        var c = ctx
        while (c is android.content.ContextWrapper) {
            if (c is android.app.Activity) return c
            c = c.baseContext
        }
        return null
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            AnimatedContent(
                targetState = state.currentScreen,
                label = "ScreenTransition",
                transitionSpec = {
                    fadeIn() togetherWith fadeOut()
                }
            ) { screen ->
                when (screen) {
                    AppScreen.LOGIN -> LoginScreen(
                        state = state,
                        onLogin = { u, p ->
                            viewModel.loginUser(context, u, p) { success, _ ->
                                if (success) {
                                    Toast.makeText(context, "Welcome back!", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        onNavigateToRegister = { viewModel.navigateTo(AppScreen.REGISTER) }
                    )
                    AppScreen.REGISTER -> RegisterScreen(
                        state = state,
                        onRegister = { u, p, n ->
                            viewModel.registerUser(context, u, p, n) { success, _ ->
                                if (success) {
                                    Toast.makeText(context, "Registration successful! Please sign in.", Toast.LENGTH_SHORT).show()
                                    viewModel.navigateTo(AppScreen.LOGIN)
                                }
                            }
                        },
                        onBackToLogin = { viewModel.navigateTo(AppScreen.LOGIN) }
                    )
                    AppScreen.HOME -> HomeScreen(
                        state = state,
                        onStartAnalysis = { viewModel.startNewAnalysis() },
                        onLoadDemo = { viewModel.loadDemoDataset() },
                        onLoadSaved = { analysis -> viewModel.loadAnalysis(analysis) },
                        onDeleteSaved = { id -> viewModel.deleteAnalysis(context, id) },
                        onLogout = { viewModel.logout() }
                    )
                    AppScreen.IMPORT_FILES -> ImportFilesScreen(
                        state = state,
                        onImportStudent = { uri -> viewModel.importStudentMaster(context, uri) },
                        onImportFaculty = { uri -> viewModel.importFacultyMaster(context, uri) },
                        onImportResult = { uri -> viewModel.importResultsMaster(context, uri) },
                        onCancel = { viewModel.navigateTo(AppScreen.HOME) },
                        onProceed = { viewModel.navigateTo(AppScreen.REVIEW_MAPPING) }
                    )
                    AppScreen.REVIEW_MAPPING -> ReviewMappingScreen(
                        state = state,
                        onUpdateStudent = { field, col -> viewModel.updateStudentMapping(field, col) },
                        onUpdateFaculty = { field, col -> viewModel.updateFacultyMapping(field, col) },
                        onUpdateResult = { field, col -> viewModel.updateResultMapping(field, col) },
                        onBack = { viewModel.navigateTo(AppScreen.IMPORT_FILES) },
                        onGenerate = { viewModel.runAnalyticsSummary() }
                    )
                    AppScreen.DASHBOARD -> DashboardScreen(
                        state = state,
                        onFilterChange = { b, s, q -> viewModel.updateFilters(b, s, q) },
                        onStudentClick = { perf -> viewModel.setStudentDetail(perf) },
                        onExportReport = { summary, getFacultyName ->
                            isGeneratingPdf = true
                            coroutineScope.launch(Dispatchers.IO) {
                                val fileUri = try {
                                    PdfExporter.exportReport(context, summary, getFacultyName)
                                } catch (e: Throwable) {
                                    null
                                }
                                withContext(Dispatchers.Main) {
                                    isGeneratingPdf = false
                                    if (fileUri != null) {
                                        val intent = Intent(Intent.ACTION_VIEW).apply {
                                            setDataAndType(fileUri, "application/pdf")
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        try {
                                            val chooser = Intent.createChooser(intent, "Open NIET Academic Report")
                                            val activeActivity = findActivity(context)
                                            if (activeActivity != null) {
                                                activeActivity.startActivity(chooser)
                                            } else {
                                                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                context.startActivity(chooser)
                                            }
                                        } catch (e: Throwable) {
                                            Toast.makeText(context, "No PDF viewer app found", Toast.LENGTH_LONG).show()
                                        }
                                    } else {
                                        Toast.makeText(context, "Failed to generate report PDF", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        },
                        onReset = { viewModel.navigateTo(AppScreen.HOME) },
                        onThresholdsChange = { l, h, ip, ep, dm, cs, mc, ss ->
                            viewModel.updateThresholds(l, h, ip, ep, dm, cs, mc, ss)
                        },
                        onSaveAnalysis = { name ->
                            viewModel.saveCurrentAnalysis(context, name) { success, err ->
                                if (success) {
                                    Toast.makeText(context, "Academic Report Saved Successfully!", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, err ?: "Error saving assessment", Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    )
                }
            }

            // Student scorecard detail modal
            state.activeStudentDetail?.let { activeStudent ->
                StudentDetailDialog(
                    student = activeStudent,
                    onDismiss = { viewModel.setStudentDetail(null) }
                )
            }

            if (isGeneratingPdf) {
                Dialog(onDismissRequest = {}) {
                    Card(
                        modifier = Modifier.padding(16.dp).fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier
                                .padding(24.dp)
                                .fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "Generating Academic PDF...",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Running intensive analysis and compiling layout grids. Please wait...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.Gray,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HomeScreen(
    state: UiState,
    onStartAnalysis: () -> Unit,
    onLoadDemo: () -> Unit,
    onLoadSaved: (SavedAnalysisEntity) -> Unit,
    onDeleteSaved: (Long) -> Unit,
    onLogout: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Top
        ) {
            // Logged-in User Welcome Banner & Logout UI
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Authorized Administrator",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = state.currentUser?.name?.takeIf { it.isNotBlank() } ?: state.currentUser?.username ?: "Staff",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                
                IconButton(
                    onClick = onLogout,
                    modifier = Modifier.testTag("logout_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.2f), RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.ExitToApp,
                            contentDescription = "Sign Out",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            Icon(
                imageVector = Icons.Default.School,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(80.dp)
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Text(
                text = "NIET ANALYTICS",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Black,
                color = MaterialTheme.colorScheme.primary,
                letterSpacing = 1.5.sp
            )
            
            Text(
                text = "Academic Performance Intelligence Platform",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
            )

            Text(
                text = " Noida Institute of Engineering & Technology ",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(6.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )

            Spacer(modifier = Modifier.height(48.dp))

            // Action Cards
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onStartAnalysis() }
                    .testTag("start_analysis_card")
                    .padding(vertical = 8.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                shape = RoundedCornerShape(16.dp),
                border = CardDefaults.outlinedCardBorder()
            ) {
                Row(
                    modifier = Modifier.padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.5f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudUpload,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "New Academic Audit",
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Parse student, faculty & sessional spreadsheets to evaluate report index.",
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onLoadDemo() }
                    .testTag("load_demo_card")
                    .padding(vertical = 8.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                border = CardDefaults.outlinedCardBorder()
            ) {
                Row(
                    modifier = Modifier.padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Analytics,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Load Pre-loaded Demo Report",
                            color = MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Instantly explore student lists, branch charts & faculty analysis with dummy NIET stats.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
            
            // Saved Assessments Section
            Text(
                text = "SAVED ACADEMIC AUDITS (LOCAL DATABASE)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.align(Alignment.Start).padding(bottom = 8.dp),
                letterSpacing = 1.sp
            )
            
            if (state.savedAnalyses.isEmpty()) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.Storage,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "No saved evaluations in local DB",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Save your completed evaluations on the dashboard to access them here offline.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            } else {
                state.savedAnalyses.forEach { analysis ->
                    val dateFormatted = java.text.SimpleDateFormat("MMM dd, yyyy • hh:mm a", java.util.Locale.getDefault())
                        .format(java.util.Date(analysis.timestamp))
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                            .testTag("saved_analysis_item_${analysis.id}"),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(12.dp),
                        border = CardDefaults.outlinedCardBorder()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onLoadSaved(analysis) }
                            ) {
                                Text(
                                    text = analysis.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.CalendarToday,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = dateFormatted,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.FilePresent,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "${analysis.studentFileName} | ${analysis.resultFileName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            
                            IconButton(
                                onClick = { onDeleteSaved(analysis.id) },
                                modifier = Modifier.testTag("delete_saved_${analysis.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteForever,
                                    contentDescription = "Delete Saved analysis",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(40.dp))
            
            Text(
                text = "Secure local database engine deployed on your environment.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 24.dp)
            )
        }
    }
}

@Composable
fun LoginScreen(
    state: UiState,
    onLogin: (String, String) -> Unit,
    onNavigateToRegister: () -> Unit
) {
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isPasswordVisible by remember { mutableStateOf(false) }
    
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Default.School,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(72.dp)
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Text(
                text = "NIET ANALYTICS",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Black,
                color = MaterialTheme.colorScheme.primary,
                letterSpacing = 1.5.sp
            )
            
            Text(
                text = "Academic Performance Intelligence Platform",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(top = 4.dp, bottom = 24.dp)
            )
            
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                border = CardDefaults.outlinedCardBorder()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Sign In",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.align(Alignment.Start)
                    )
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text("Username") },
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                        modifier = Modifier.fillMaxWidth().testTag("username_input"),
                        singleLine = true
                    )
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password") },
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                        trailingIcon = {
                            IconButton(onClick = { isPasswordVisible = !isPasswordVisible }) {
                                Icon(
                                    imageVector = if (isPasswordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = "Toggle password visibility"
                                )
                            }
                        },
                        visualTransformation = if (isPasswordVisible) androidx.compose.ui.text.input.VisualTransformation.None else PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth().testTag("password_input"),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { onLogin(username, password) })
                    )
                    
                    if (state.authError != null) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = state.authError,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(24.dp))
                    
                    Button(
                        onClick = { onLogin(username, password) },
                        enabled = !state.isAuthenticating,
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("login_button")
                    ) {
                        if (state.isAuthenticating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text("Sign In", fontWeight = FontWeight.Bold)
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    TextButton(
                        onClick = onNavigateToRegister,
                        enabled = !state.isAuthenticating
                    ) {
                        Text("Need an account? Register")
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(24.dp))
            
            Text(
                text = "Secured Home Server Deployment Edition",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
            )
        }
    }
}

@Composable
fun RegisterScreen(
    state: UiState,
    onRegister: (String, String, String) -> Unit,
    onBackToLogin: () -> Unit
) {
    var username by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isPasswordVisible by remember { mutableStateOf(false) }
    
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Default.AppRegistration,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(72.dp)
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Text(
                text = "CREATE ACCOUNT",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Black,
                color = MaterialTheme.colorScheme.primary,
                letterSpacing = 1.5.sp
            )
            
            Text(
                text = "Deploy and audit records on your custom home server database.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(top = 4.dp, bottom = 24.dp),
                textAlign = TextAlign.Center
            )
            
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                border = CardDefaults.outlinedCardBorder()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Register",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.align(Alignment.Start)
                    )
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Full Name") },
                        leadingIcon = { Icon(Icons.Default.AccountCircle, contentDescription = null) },
                        modifier = Modifier.fillMaxWidth().testTag("name_input"),
                        singleLine = true
                    )
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text("Username") },
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                        modifier = Modifier.fillMaxWidth().testTag("register_username_input"),
                        singleLine = true
                    )
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password") },
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                        trailingIcon = {
                            IconButton(onClick = { isPasswordVisible = !isPasswordVisible }) {
                                Icon(
                                    imageVector = if (isPasswordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = "Toggle password visibility"
                                )
                            }
                        },
                        visualTransformation = if (isPasswordVisible) androidx.compose.ui.text.input.VisualTransformation.None else PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth().testTag("register_password_input"),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { onRegister(username, password, name) })
                    )
                    
                    if (state.authError != null) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = state.authError,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(24.dp))
                    
                    Button(
                        onClick = { onRegister(username, password, name) },
                        enabled = !state.isAuthenticating,
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("register_button")
                    ) {
                        if (state.isAuthenticating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text("Register Account", fontWeight = FontWeight.Bold)
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    TextButton(
                        onClick = onBackToLogin,
                        enabled = !state.isAuthenticating
                    ) {
                        Text("Already have an account? Sign In")
                    }
                }
            }
        }
    }
}

@Composable
fun ImportFilesScreen(
    state: UiState,
    onImportStudent: (Uri) -> Unit,
    onImportFaculty: (Uri) -> Unit,
    onImportResult: (Uri) -> Unit,
    onCancel: () -> Unit,
    onProceed: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            text = "Import Records",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Upload the 3 digitized spreadsheet files (.xlsx, .xls or .csv) to generate report maps.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
            modifier = Modifier.padding(bottom = 24.dp)
        )

        if (state.parseError != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.Default.Error, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(text = state.parseError, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        // 1. Student Master
        FilePickerCard(
            title = "1. Student Register Master",
            description = "Resolves Roll Numbers, Names, Year, Semester, Section and department branch.",
            parsedSheetName = state.studentSheet?.fileName,
            recordsCount = state.studentSheet?.rows?.size,
            isParsing = state.isParsingStudent,
            onUriPicked = onImportStudent,
            testTag = "picker_student"
        )

        // 2. Faculty Index
        FilePickerCard(
            title = "2. Faculty Instruction Registry",
            description = "Links professors, subject code schedules, branch codes and sections.",
            parsedSheetName = state.facultySheet?.fileName,
            recordsCount = state.facultySheet?.rows?.size,
            isParsing = state.isParsingFaculty,
            onUriPicked = onImportFaculty,
            testTag = "picker_faculty"
        )

        // 3. Semester Results List
        FilePickerCard(
            title = "3. Sessional & End-Sem Exam Marks",
            description = "Register raw marks, subject papers, internal scores, external limits.",
            parsedSheetName = state.resultSheet?.fileName,
            recordsCount = state.resultSheet?.rows?.size,
            isParsing = state.isParsingResult,
            onUriPicked = onImportResult,
            testTag = "picker_results"
        )

        Spacer(modifier = Modifier.weight(1f))
        Spacer(modifier = Modifier.height(24.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Cancel")
            }

            val canProceed = state.studentSheet != null && state.facultySheet != null && state.resultSheet != null
            Button(
                onClick = onProceed,
                enabled = canProceed,
                modifier = Modifier.weight(1f).testTag("proceed_mapping_btn"),
                shape = RoundedCornerShape(10.dp)
            ) {
                if (state.isMappingColumns) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White)
                } else {
                    Text("Verify Columns")
                }
            }
        }
    }
}

@Composable
fun FilePickerCard(
    title: String,
    description: String,
    parsedSheetName: String?,
    recordsCount: Int?,
    isParsing: Boolean,
    onUriPicked: (Uri) -> Unit,
    testTag: String
) {
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            onUriPicked(uri)
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
            .padding(vertical = 8.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (parsedSheetName != null) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.15f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
            }
        ),
        shape = RoundedCornerShape(12.dp),
        border = CardDefaults.outlinedCardBorder()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                
                if (isParsing) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else if (parsedSheetName != null) {
                    Icon(imageVector = Icons.Default.CheckCircle, contentDescription = "Matched", tint = Color(0xFF10B981))
                }
            }
            
            Text(text = description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f), modifier = Modifier.padding(vertical = 6.dp))

            if (parsedSheetName != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = parsedSheetName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(text = "$recordsCount entries decoded successfully", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    }
                    Text(
                        text = "Change",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { launcher.launch("*/*") }
                    )
                }
            } else {
                Button(
                    onClick = { launcher.launch("*/*") },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(imageVector = Icons.Default.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Select Spreadsheet")
                }
            }
        }
    }
}

@Composable
fun ReviewMappingScreen(
    state: UiState,
    onUpdateStudent: (String, String) -> Unit,
    onUpdateFaculty: (String, String) -> Unit,
    onUpdateResult: (String, String) -> Unit,
    onBack: () -> Unit,
    onGenerate: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp)
    ) {
        Text(
            text = "Verify Column Parsing Match",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Confirm columns correctly mapped by AI before reporting.",
            style = MaterialTheme.typography.bodyMedium,
            color = Color.Gray,
            modifier = Modifier.padding(bottom = 16.dp)
        )

        if (state.computationError != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
            ) {
                Text(text = state.computationError, modifier = Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onErrorContainer)
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                MappingGroupCard(
                    title = "Student File Keys Matching",
                    headers = state.studentSheet?.headers ?: emptyList(),
                    currentMapping = state.studentMapping,
                    onUpdate = onUpdateStudent
                )
            }
            item {
                MappingGroupCard(
                    title = "Faculty File Keys Matching",
                    headers = state.facultySheet?.headers ?: emptyList(),
                    currentMapping = state.facultyMapping,
                    onUpdate = onUpdateFaculty
                )
            }
            item {
                MappingGroupCard(
                    title = "Result File Keys Matching",
                    headers = state.resultSheet?.headers ?: emptyList(),
                    currentMapping = state.resultMapping,
                    onUpdate = onUpdateResult
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onBack,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Back")
            }

            Button(
                onClick = onGenerate,
                modifier = Modifier.weight(1f).testTag("generate_analytics_btn"),
                shape = RoundedCornerShape(10.dp)
            ) {
                if (state.isComputingMetrics) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White)
                } else {
                    Text("Generate Report")
                }
            }
        }
    }
}

@Composable
fun MappingGroupCard(
    title: String,
    headers: List<String>,
    currentMapping: Map<String, String>,
    onUpdate: (String, String) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = CardDefaults.outlinedCardBorder()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.height(12.dp))

            currentMapping.forEach { (field, matchedHeader) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = field.replace("_", " ").replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    
                    var expanded by remember { mutableStateOf(false) }
                    Box(modifier = Modifier.weight(1.5f)) {
                        OutlinedCard(
                            onClick = { expanded = true },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (matchedHeader.isEmpty()) "(Not matched)" else matchedHeader,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(imageVector = Icons.Default.ArrowDropDown, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        }

                        DropdownMenu(
                            expanded = expanded,
                            onDismissRequest = { expanded = false },
                            modifier = Modifier.fillMaxWidth(0.6f)
                        ) {
                            DropdownMenuItem(
                                text = { Text("(Unselected)") },
                                onClick = {
                                    onUpdate(field, "")
                                    expanded = false
                                }
                            )
                            headers.forEach { header ->
                                DropdownMenuItem(
                                    text = { Text(header) },
                                    onClick = {
                                        onUpdate(field, header)
                                        expanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DashboardScreen(
    state: UiState,
    onFilterChange: (String, String, String) -> Unit,
    onStudentClick: (StudentPerformance) -> Unit,
    onExportReport: (AnalyticsSummary, (String, String, String) -> String) -> Unit,
    onReset: () -> Unit,
    onThresholdsChange: (Double?, Double?, Double?, Double?, String?, String?, Double?, Map<String, Double>?) -> Unit,
    onSaveAnalysis: (String) -> Unit
) {
    val summary = state.summary ?: return

    val uniqueBranches = remember(summary.allPerformers) {
        listOf("All") + summary.allPerformers.map { it.branch }.distinct().sorted()
    }
    
    val uniqueSections = remember(summary.allPerformers, state.selectedBranch) {
        val list = if (state.selectedBranch == "All") {
            summary.allPerformers
        } else {
            summary.allPerformers.filter { it.branch == state.selectedBranch }
        }
        listOf("All") + list.map { it.section }.distinct().sorted()
    }

    val filteredStudents = remember(summary.allPerformers, state.selectedBranch, state.selectedSection, state.searchQuery) {
        summary.allPerformers.filter { perf ->
            val branchMatches = state.selectedBranch == "All" || perf.branch == state.selectedBranch
            val sectionMatches = state.selectedSection == "All" || perf.section == state.selectedSection
            val searchMatches = state.searchQuery.isEmpty() || 
                    perf.studentId.contains(state.searchQuery, ignoreCase = true) || 
                    perf.name.contains(state.searchQuery, ignoreCase = true)
            
            branchMatches && sectionMatches && searchMatches
        }
    }

    val getFacultyName = { subjectCode: String, branch: String, section: String ->
        val sheet = state.facultySheet
        val codeField = "subject_code"
        val nameField = "faculty_name"
        val branchField = "branch"
        val secField = "section"

        val mappedCodeHeader = state.facultyMapping[codeField] ?: ""
        val mappedNameHeader = state.facultyMapping[nameField] ?: ""
        val mappedBranchHeader = state.facultyMapping[branchField] ?: ""
        val mappedSecHeader = state.facultyMapping[secField] ?: ""

        if (sheet == null || mappedCodeHeader.isEmpty() || mappedNameHeader.isEmpty()) {
            "Not Assigned"
        } else {
            val match = sheet.rows.firstOrNull { row ->
                val cCode = row[mappedCodeHeader]?.trim() ?: ""
                val cBranch = if (mappedBranchHeader.isNotEmpty()) row[mappedBranchHeader]?.trim() ?: "" else ""
                val cSec = if (mappedSecHeader.isNotEmpty()) row[mappedSecHeader]?.trim() ?: "" else ""

                cCode.equals(subjectCode, ignoreCase = true) &&
                        (cBranch.isEmpty() || cBranch.equals(branch, ignoreCase = true)) &&
                        (cSec.isEmpty() || cSec.equals(section, ignoreCase = true))
            }
            match?.get(mappedNameHeader)?.trim() ?: "Assigned (General)"
        }
    }

    var dashboardTabState by remember { mutableIntStateOf(0) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var reportNameInput by remember { mutableStateOf("") }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Save Evaluation Report", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(
                        text = "Store this completed academic sessional performance assessment in your secured local database.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                    OutlinedTextField(
                        value = reportNameInput,
                        onValueChange = { reportNameInput = it },
                        label = { Text("Report Name / Description") },
                        placeholder = { Text("e.g. CSE Sessional Audit 2026") },
                        modifier = Modifier.fillMaxWidth().testTag("save_report_title_input"),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmedName = reportNameInput.trim()
                        val finalName = if (trimmedName.isNotEmpty()) trimmedName else "Academic Report ${System.currentTimeMillis()}"
                        onSaveAnalysis(finalName)
                        showSaveDialog = false
                    },
                    modifier = Modifier.testTag("save_report_confirm_button")
                ) {
                    Text("Save to DB")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            @OptIn(ExperimentalMaterial3Api::class)
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(imageVector = Icons.Default.School, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("NIET Analytics", fontWeight = FontWeight.Bold)
                    }
                },
                actions = {
                    TextButton(
                        onClick = { showSaveDialog = true },
                        modifier = Modifier.testTag("dashboard_save_button")
                    ) {
                        Icon(imageVector = Icons.Default.Save, contentDescription = "Save Report")
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Save")
                    }
                    
                    TextButton(onClick = onReset) {
                        Icon(imageVector = Icons.Default.Refresh, contentDescription = "New Analysis")
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reset")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Top Navigation Tab System
            TabRow(selectedTabIndex = dashboardTabState) {
                Tab(
                    selected = dashboardTabState == 0,
                    onClick = { dashboardTabState = 0 },
                    text = { Text("Analytics", fontWeight = FontWeight.Bold) }
                )
                Tab(
                    selected = dashboardTabState == 1,
                    onClick = { dashboardTabState = 1 },
                    text = { Text("Students", fontWeight = FontWeight.Bold) }
                )
                Tab(
                    selected = dashboardTabState == 2,
                    onClick = { dashboardTabState = 2 },
                    text = { Text("Faculty Focus", fontWeight = FontWeight.Bold) }
                )
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Filters are pinned above if we are on Analytics or Students tab
                if (dashboardTabState == 0 || dashboardTabState == 1) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "Active Cohort Scope Filters",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.height(8.dp))

                                // Search input
                                OutlinedTextField(
                                    value = state.searchQuery,
                                    onValueChange = { onFilterChange(state.selectedBranch, state.selectedSection, it) },
                                    placeholder = { Text("Search by student name or roll...") },
                                    leadingIcon = { Icon(imageVector = Icons.Default.Search, contentDescription = null) },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    shape = RoundedCornerShape(8.dp)
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                // Selectors
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    // Branch filter
                                    Box(modifier = Modifier.weight(1f)) {
                                        var expandedBranch by remember { mutableStateOf(false) }
                                        OutlinedCard(
                                            onClick = { expandedBranch = true },
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "Branch: ${state.selectedBranch}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Icon(imageVector = Icons.Default.ArrowDropDown, contentDescription = null, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                        DropdownMenu(expanded = expandedBranch, onDismissRequest = { expandedBranch = false }) {
                                            uniqueBranches.forEach { branchName ->
                                                DropdownMenuItem(
                                                    text = { Text(branchName) },
                                                    onClick = {
                                                        onFilterChange(branchName, "All", state.searchQuery)
                                                        expandedBranch = false
                                                    }
                                                )
                                            }
                                        }
                                    }

                                    // Section filter
                                    Box(modifier = Modifier.weight(1f)) {
                                        var expandedSection by remember { mutableStateOf(false) }
                                        OutlinedCard(
                                            onClick = { expandedSection = true },
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "Sec: ${state.selectedSection}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Icon(imageVector = Icons.Default.ArrowDropDown, contentDescription = null, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                        DropdownMenu(expanded = expandedSection, onDismissRequest = { expandedSection = false }) {
                                            uniqueSections.forEach { sec ->
                                                DropdownMenuItem(
                                                    text = { Text(sec) },
                                                    onClick = {
                                                        onFilterChange(state.selectedBranch, sec, state.searchQuery)
                                                        expandedSection = false
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Advanced Passing & Evaluation Settings Card
                item {
                    var settingsExpanded by remember { mutableStateOf(false) }
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                    ) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { settingsExpanded = !settingsExpanded }
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Settings,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = "Analysis Audit Settings & Passing Limits",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Configure low/high bounds, sessional passing, grade scales",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.Gray
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = if (settingsExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (settingsExpanded) {
                                Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                                Column(modifier = Modifier.padding(16.dp)) {
                                    // 1. Low Perf Threshold & High Perf Threshold
                                    Text(
                                        text = "Performance Categorisation Bounds (%)",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = state.lowThreshold.toString(),
                                            onValueChange = { val newVal = it.toDoubleOrNull(); if (newVal != null) onThresholdsChange(newVal, null, null, null, null, null, null, null) },
                                            label = { Text("Fail / Low bound (<)") },
                                            modifier = Modifier.weight(1f),
                                            singleLine = true,
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        OutlinedTextField(
                                            value = state.highThreshold.toString(),
                                            onValueChange = { val newVal = it.toDoubleOrNull(); if (newVal != null) onThresholdsChange(null, newVal, null, null, null, null, null, null) },
                                            label = { Text("High Performer (>)") },
                                            modifier = Modifier.weight(1f),
                                            singleLine = true,
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(16.dp))

                                    // 2. Passing Metrics
                                    Text(
                                        text = "Passing Thresholds (%)",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = state.internalPassingPercent.toString(),
                                            onValueChange = { val newVal = it.toDoubleOrNull(); if (newVal != null) onThresholdsChange(null, null, newVal, null, null, null, null, null) },
                                            label = { Text("Sessional / Internal") },
                                            modifier = Modifier.weight(1f),
                                            singleLine = true,
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        OutlinedTextField(
                                            value = state.externalPassingPercent.toString(),
                                            onValueChange = { val newVal = it.toDoubleOrNull(); if (newVal != null) onThresholdsChange(null, null, null, newVal, null, null, null, null) },
                                            label = { Text("End-Sem / External") },
                                            modifier = Modifier.weight(1f),
                                            singleLine = true,
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(16.dp))

                                    // 3. Display mode and Scale selector
                                    Text(
                                        text = "Grade Sheet Evaluation Scale",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // Display Mode choices
                                        Text("Evaluator Mode:", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                        listOf("percentage", "cgpa").forEach { mode ->
                                            val selected = state.displayMode == mode
                                            FilterChip(
                                                selected = selected,
                                                onClick = { onThresholdsChange(null, null, null, null, mode, null, null, null) },
                                                label = { Text(mode.uppercase(Locale.ROOT)) }
                                            )
                                        }
                                    }

                                    if (state.displayMode == "cgpa") {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("Scale:", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                            listOf("10", "4", "custom").forEach { scale ->
                                                val selected = state.cgpaScale == scale
                                                FilterChip(
                                                    selected = selected,
                                                    onClick = { onThresholdsChange(null, null, null, null, null, scale, null, null) },
                                                    label = { Text(if (scale == "custom") "Custom" else "${scale}-pt") }
                                                )
                                            }
                                        }

                                        if (state.cgpaScale == "custom") {
                                            Spacer(modifier = Modifier.height(8.dp))
                                            OutlinedTextField(
                                                value = state.customMaxCgpa.toString(),
                                                onValueChange = { val newVal = it.toDoubleOrNull(); if (newVal != null) onThresholdsChange(null, null, null, null, null, null, newVal, null) },
                                                label = { Text("Custom Maximum CGPA") },
                                                modifier = Modifier.fillMaxWidth(),
                                                singleLine = true,
                                                shape = RoundedCornerShape(8.dp)
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(16.dp))

                                    // 4. Subject Specific Passing Mark (overrides)
                                    Text(
                                        text = "Subject-Specific Sessional Overrides",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    var overrideSubCode by remember { mutableStateOf("") }
                                    var overridePercent by remember { mutableStateOf("") }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedTextField(
                                            value = overrideSubCode,
                                            onValueChange = { overrideSubCode = it },
                                            placeholder = { Text("RAS301") },
                                            modifier = Modifier.weight(1.5f),
                                            singleLine = true,
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        OutlinedTextField(
                                            value = overridePercent,
                                            onValueChange = { overridePercent = it },
                                            placeholder = { Text("% Limit") },
                                            modifier = Modifier.weight(1f),
                                            singleLine = true,
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        IconButton(
                                            onClick = {
                                                val pct = overridePercent.toDoubleOrNull()
                                                val code = overrideSubCode.trim().uppercase(Locale.ROOT)
                                                if (code.isNotEmpty() && pct != null) {
                                                    val updatedMap = state.subjectSpecificPassingPercent.toMutableMap()
                                                    updatedMap[code] = pct
                                                    onThresholdsChange(null, null, null, null, null, null, null, updatedMap)
                                                    overrideSubCode = ""
                                                    overridePercent = ""
                                                }
                                            },
                                            modifier = Modifier.background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(8.dp))
                                        ) {
                                            Icon(imageVector = Icons.Default.Add, contentDescription = "Add Override", tint = MaterialTheme.colorScheme.onPrimaryContainer)
                                        }
                                    }

                                    if (state.subjectSpecificPassingPercent.isNotEmpty()) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Card(
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                        ) {
                                            Column(modifier = Modifier.padding(8.dp)) {
                                                state.subjectSpecificPassingPercent.forEach { (sub, pct) ->
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text("$sub: sessional passed at $pct%", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                                        IconButton(
                                                            onClick = {
                                                                val updatedMap = state.subjectSpecificPassingPercent.toMutableMap()
                                                                updatedMap.remove(sub)
                                                                onThresholdsChange(null, null, null, null, null, null, null, updatedMap)
                                                            },
                                                            modifier = Modifier.size(32.dp)
                                                        ) {
                                                            Icon(imageVector = Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // TAB 0: DETAILED REPORT STATS
                if (dashboardTabState == 0) {
                    item {
                        val totalStudentsCount = filteredStudents.size
                        val totalResultsCount = filteredStudents.sumOf { it.subjects.size }
                        val passPercentVal = if (totalStudentsCount > 0) {
                            (filteredStudents.count { it.pass }.toDouble() / totalStudentsCount) * 100
                        } else 0.0
                        val totalBacklogsCount = filteredStudents.count { !it.pass }
                        val totalInternalBacklogsCount = filteredStudents.sumOf { it.internalBacklogs }
                        val totalExternalBacklogsCount = filteredStudents.sumOf { it.externalBacklogs }
                        val avgSgpaVal = filteredStudents.map { it.sgpa }.average().let { if (it.isNaN()) 0.0 else it }

                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            Text(
                                text = "Dynamic Cohort Metrics Overview",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                KpiMetricCard(
                                    modifier = Modifier.width(135.dp),
                                    title = "Total Students",
                                    value = totalStudentsCount.toString(),
                                    color = Color(0xFF3B82F6),
                                    icon = Icons.Default.Person
                                )
                                KpiMetricCard(
                                    modifier = Modifier.width(135.dp),
                                    title = "Passing Rate",
                                    value = String.format(Locale.ROOT, "%.1f%%", passPercentVal),
                                    color = Color(0xFF10B981),
                                    icon = Icons.Default.CheckCircle
                                )
                                KpiMetricCard(
                                    modifier = Modifier.width(135.dp),
                                    title = "Average SGPA",
                                    value = String.format(Locale.ROOT, "%.2f", avgSgpaVal),
                                    color = Color(0xFF6366F1),
                                    icon = Icons.Default.Star
                                )
                                KpiMetricCard(
                                    modifier = Modifier.width(135.dp),
                                    title = "Sessional Backs",
                                    value = totalInternalBacklogsCount.toString(),
                                    color = Color(0xFFF59E0B),
                                    icon = Icons.Default.Warning
                                )
                                KpiMetricCard(
                                    modifier = Modifier.width(135.dp),
                                    title = "End-Sem Backs",
                                    value = totalExternalBacklogsCount.toString(),
                                    color = Color(0xFFEF4444),
                                    icon = Icons.Default.Warning
                                )
                                KpiMetricCard(
                                    modifier = Modifier.width(135.dp),
                                    title = "Total Papers Tak",
                                    value = totalResultsCount.toString(),
                                    color = Color(0xFF8B5CF6),
                                    icon = Icons.Default.Info
                                )
                            }
                        }
                    }

                    item {
                        var selectedChartTab by remember { mutableIntStateOf(0) }
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            TabRow(selectedTabIndex = selectedChartTab) {
                                Tab(
                                    selected = selectedChartTab == 0,
                                    onClick = { selectedChartTab = 0 },
                                    text = { Text("Grade Breakout") }
                                )
                                Tab(
                                    selected = selectedChartTab == 1,
                                    onClick = { selectedChartTab = 1 },
                                    text = { Text("Dept Average SGPA") }
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            if (selectedChartTab == 0) {
                                GradeDistributionDonutChart(gradeDistribution = summary.gradeDistribution, modifier = Modifier.fillMaxWidth())
                            } else {
                                BranchAvgSgpaBarChart(branchMetrics = summary.branchMetrics, modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }

                    item {
                        Button(
                            onClick = { onExportReport(summary, getFacultyName) },
                            modifier = Modifier.fillMaxWidth().testTag("export_pdf_btn"),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(imageVector = Icons.Default.PictureAsPdf, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Export Report PDF (Offline)", fontWeight = FontWeight.Bold)
                        }
                    }

                    item {
                        Text(
                            text = "Standard Analytics & Audit Tables",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                        )
                    }

                    item {
                        ExpandableTableSection(
                            title = "Section-wise Result Summary Table",
                            subtitle = "Promotions, passes, low/avg/high performance, backlogs per cohort stream.",
                            testTag = "section-summary-table",
                            content = { SectionSummaryTable(filteredStudents = filteredStudents) }
                        )
                    }

                    item {
                        ExpandableTableSection(
                            title = "Subject-wise Result Table",
                            subtitle = "Subject performance metrics mapped to instructional faculty.",
                            testTag = "subject-wise-table",
                            content = { SubjectResultTable(filteredStudents = filteredStudents, state = state, getFacultyName = getFacultyName) }
                        )
                    }

                    item {
                        ExpandableTableSection(
                            title = "Subject Internal/External Breakdown Table",
                            subtitle = "Granular comparison of sessional vs end-semester marks distributions.",
                            testTag = "subject-internal-external-table",
                            content = { SubjectInternalExternalBreakdownTable(filteredStudents = filteredStudents, getFacultyName = getFacultyName) }
                        )
                    }

                    item {
                        ExpandableTableSection(
                            title = "Student Result Table",
                            subtitle = "Primary directory list with percentage ratings & component counts.",
                            testTag = "student-result-table",
                            content = { StudentResultTable(filteredStudents = filteredStudents) }
                        )
                    }

                    item {
                        ExpandableTableSection(
                            title = "Detailed External Marks Table",
                            subtitle = "Every student-subject mark record mapped with pass/fail criteria status.",
                            testTag = "detailed-external-marks-table",
                            content = { DetailedExternalMarksTable(filteredStudents = filteredStudents) }
                        )
                    }
                }

                // TAB 1: LIVE DIRECTORY SEARCH
                if (dashboardTabState == 1) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Students Directory (${filteredStudents.size} Matched)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Interactive details list",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.Gray
                            )
                        }
                    }

                    if (filteredStudents.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier.fillMaxWidth().height(140.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(imageVector = Icons.Default.ContentPasteSearch, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(40.dp))
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text("No students match your active filters", color = Color.Gray, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    } else {
                        items(filteredStudents, key = { it.studentId }) { student ->
                            StudentListRow(
                                student = student,
                                onClick = { onStudentClick(student) }
                            )
                        }
                    }
                }

                // TAB 2: SPECIALIZATIONS & SUPPORT REFERENCE
                if (dashboardTabState == 2) {
                    item {
                        Box(modifier = Modifier.padding(top = 8.dp)) {
                            CustomSupportFocusBox(summary = summary, onStudentClick = onStudentClick)
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
fun KpiMetricCard(
    modifier: Modifier = Modifier,
    title: String,
    value: String,
    color: Color,
    icon: ImageVector
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .background(color.copy(alpha = 0.12f), RoundedCornerShape(6.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = color,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Black,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun StudentListRow(
    student: StudentPerformance,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("student_item_row_${student.studentId}")
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = CardDefaults.outlinedCardBorder(),
        shape = RoundedCornerShape(10.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = student.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text = "Roll: ${student.studentId} | Dept: ${student.branch}-${student.section}" +
                            if (student.totalBacklogs > 0) " | ${student.totalBacklogs} " + (if (student.totalBacklogs == 1) "Backlog" else "Backlogs") else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (student.totalBacklogs > 0) Color(0xFFDC2626) else Color.Gray,
                    fontWeight = if (student.totalBacklogs > 0) FontWeight.SemiBold else FontWeight.Normal
                )
            }
            
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(end = 12.dp)) {
                    Text(text = "SGPA", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                    Text(text = String.format(Locale.ROOT, "%.2f", student.sgpa), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
                }

                Row(
                    modifier = Modifier
                        .background(
                            color = if (student.pass) Color(0xFFD1FAE5) else Color(0xFFFEE2E2),
                            shape = RoundedCornerShape(6.dp)
                        )
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (student.pass) Icons.Default.CheckCircle else Icons.Default.Cancel,
                        contentDescription = null,
                        tint = if (student.pass) Color(0xFF059669) else Color(0xFFDC2626),
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (student.pass) "Pass" else "Fail",
                        color = if (student.pass) Color(0xFF065F46) else Color(0xFF991B1B),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun CustomSupportFocusBox(
    summary: AnalyticsSummary,
    onStudentClick: (StudentPerformance) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Academic Specializations",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(12.dp))

            var subTabState by remember { mutableIntStateOf(0) }
            TabRow(selectedTabIndex = subTabState, modifier = Modifier.background(Color.Transparent)) {
                Tab(selected = subTabState == 0, onClick = { subTabState = 0 }, text = { Text("Top 5 Achievers", style = MaterialTheme.typography.bodyMedium) })
                Tab(selected = subTabState == 1, onClick = { subTabState = 1 }, text = { Text("Remedial Classes Focus", style = MaterialTheme.typography.bodyMedium) })
            }
            
            Spacer(modifier = Modifier.height(12.dp))

            val currentSts = if (subTabState == 0) summary.topPerformers else summary.bottomPerformers

            currentSts.forEach { perf ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onStudentClick(perf) }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = if (subTabState == 0) Icons.Default.EmojiEvents else Icons.Default.Warning,
                            contentDescription = null,
                            tint = if (subTabState == 0) Color(0xFFF59E0B) else Color(0xFFEF4444),
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(text = perf.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                            Text(text = "${perf.branch}-${perf.section} | Backlogs: ${perf.totalBacklogs}", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                        }
                    }
                    Text(
                        text = "SGPA: ${perf.sgpa}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Black,
                        color = if (subTabState == 0) Color(0xFF10B981) else Color(0xFFEF4444)
                    )
                }
                Divider(modifier = Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
            }
        }
    }
}
