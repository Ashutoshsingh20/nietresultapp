package com.example.ui

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.example.data.database.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.security.MessageDigest

enum class AppScreen {
    LOGIN,
    REGISTER,
    HOME,
    IMPORT_FILES,
    REVIEW_MAPPING,
    DASHBOARD
}

data class UiState(
    val currentScreen: AppScreen = AppScreen.LOGIN,
    
    // Auth State
    val isAuthenticating: Boolean = false,
    val authError: String? = null,
    val currentUser: UserEntity? = null,
    
    // Database Saved Analyses History
    val savedAnalyses: List<SavedAnalysisEntity> = emptyList(),
    val isSavingAnalysis: Boolean = false,
    val saveSuccessMessage: String? = null,
    
    // Uploaded Sheets
    val studentSheet: ParsedSheet? = null,
    val facultySheet: ParsedSheet? = null,
    val resultSheet: ParsedSheet? = null,
    
    val isParsingStudent: Boolean = false,
    val isParsingFaculty: Boolean = false,
    val isParsingResult: Boolean = false,
    val parseError: String? = null,

    // Column Mappings (standard field to sheet column)
    val studentMapping: Map<String, String> = emptyMap(),
    val facultyMapping: Map<String, String> = emptyMap(),
    val resultMapping: Map<String, String> = emptyMap(),
    
    val isMappingColumns: Boolean = false,
    
    // Summary report
    val summary: AnalyticsSummary? = null,
    val isComputingMetrics: Boolean = false,
    val computationError: String? = null,
    
    // Filters
    val selectedBranch: String = "All",
    val selectedSection: String = "All",
    val searchQuery: String = "",
    
    // Dialog details
    val activeStudentDetail: StudentPerformance? = null,

    // Performance Thresholds & Configurations
    val lowThreshold: Double = 40.0,
    val highThreshold: Double = 75.0,
    val internalPassingPercent: Double = 40.0,
    val externalPassingPercent: Double = 40.0,
    val displayMode: String = "percentage", // "percentage" or "cgpa"
    val cgpaScale: String = "10",            // "10", "4", or "custom"
    val customMaxCgpa: Double = 10.0,
    val subjectSpecificPassingPercent: Map<String, Double> = emptyMap()
)

class MainViewModel : ViewModel() {
    private val TAG = "MainViewModel"

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    fun navigateTo(screen: AppScreen) {
        _uiState.update { it.copy(currentScreen = screen) }
    }

    fun startNewAnalysis() {
        _uiState.update {
            UiState(currentScreen = AppScreen.IMPORT_FILES)
        }
    }

    fun loadDemoDataset() {
        _uiState.update { it.copy(isComputingMetrics = true, parseError = null) }
        viewModelScope.launch(Dispatchers.Default) {
            val summary = AnalyticsEngine.process(
                studentRows = DemoData.studentRows,
                facultyRows = DemoData.facultyRows,
                resultRows = DemoData.resultRows,
                studentMap = DemoData.studentMapping,
                facultyMap = DemoData.facultyMapping,
                resultMap = DemoData.resultMap
            )
            _uiState.update {
                it.copy(
                    studentSheet = ParsedSheet("Sample_Student_Master.xlsx", DemoData.studentHeaders, DemoData.studentRows),
                    facultySheet = ParsedSheet("Sample_Faculty_Index.xlsx", DemoData.facultyHeaders, DemoData.facultyRows),
                    resultSheet = ParsedSheet("Sample_Result_Rolls.xlsx", DemoData.resultHeaders, DemoData.resultRows),
                    studentMapping = DemoData.studentMapping,
                    facultyMapping = DemoData.facultyMapping,
                    resultMapping = DemoData.resultMap,
                    summary = summary,
                    isComputingMetrics = false,
                    currentScreen = AppScreen.DASHBOARD
                )
            }
        }
    }

    fun importStudentMaster(context: Context, uri: Uri) {
        _uiState.update { it.copy(isParsingStudent = true, parseError = null) }
        viewModelScope.launch {
            try {
                val parsed = withContext(Dispatchers.IO) {
                    SpreadsheetParser.parse(context, uri)
                }
                _uiState.update { it.copy(studentSheet = parsed, isParsingStudent = false) }
                triggerGeminiMappingForType(parsed.headers, "student")
            } catch (e: Exception) {
                Log.e(TAG, "Error importing student sheet", e)
                _uiState.update { it.copy(isParsingStudent = false, parseError = e.message) }
            }
        }
    }

    fun importFacultyMaster(context: Context, uri: Uri) {
        _uiState.update { it.copy(isParsingFaculty = true, parseError = null) }
        viewModelScope.launch {
            try {
                val parsed = withContext(Dispatchers.IO) {
                    SpreadsheetParser.parse(context, uri)
                }
                _uiState.update { it.copy(facultySheet = parsed, isParsingFaculty = false) }
                triggerGeminiMappingForType(parsed.headers, "faculty")
            } catch (e: Exception) {
                Log.e(TAG, "Error importing faculty sheet", e)
                _uiState.update { it.copy(isParsingFaculty = false, parseError = e.message) }
            }
        }
    }

    fun importResultsMaster(context: Context, uri: Uri) {
        _uiState.update { it.copy(isParsingResult = true, parseError = null) }
        viewModelScope.launch {
            try {
                val parsed = withContext(Dispatchers.IO) {
                    SpreadsheetParser.parse(context, uri, isResults = true)
                }
                _uiState.update { it.copy(resultSheet = parsed, isParsingResult = false) }
                triggerGeminiMappingForType(parsed.headers, "result")
            } catch (e: Exception) {
                Log.e(TAG, "Error importing result sheet", e)
                _uiState.update { it.copy(isParsingResult = false, parseError = e.message) }
            }
        }
    }

    private fun triggerGeminiMappingForType(headers: List<String>, type: String) {
        _uiState.update { it.copy(isMappingColumns = true) }
        viewModelScope.launch {
            try {
                val mapping = GeminiRepository.mapColumns(headers, type)
                _uiState.update { state ->
                    when (type) {
                        "student" -> state.copy(studentMapping = mapping)
                        "faculty" -> state.copy(facultyMapping = mapping)
                        else -> state.copy(resultMapping = mapping)
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Gemini mapping error for $type", e)
            } finally {
                _uiState.update { it.copy(isMappingColumns = false) }
            }
        }
    }

    fun updateStudentMapping(field: String, column: String) {
        _uiState.update { state ->
            val updated = state.studentMapping.toMutableMap()
            updated[field] = column
            state.copy(studentMapping = updated)
        }
    }

    fun updateFacultyMapping(field: String, column: String) {
        _uiState.update { state ->
            val updated = state.facultyMapping.toMutableMap()
            updated[field] = column
            state.copy(facultyMapping = updated)
        }
    }

    fun updateResultMapping(field: String, column: String) {
        _uiState.update { state ->
            val updated = state.resultMapping.toMutableMap()
            updated[field] = column
            state.copy(resultMapping = updated)
        }
    }

    fun updateThresholds(
        low: Double? = null,
        high: Double? = null,
        internal: Double? = null,
        external: Double? = null,
        dispMode: String? = null,
        scale: String? = null,
        maxCgpa: Double? = null,
        subjectSpecific: Map<String, Double>? = null
    ) {
        _uiState.update { state ->
            state.copy(
                lowThreshold = low ?: state.lowThreshold,
                highThreshold = high ?: state.highThreshold,
                internalPassingPercent = internal ?: state.internalPassingPercent,
                externalPassingPercent = external ?: state.externalPassingPercent,
                displayMode = dispMode ?: state.displayMode,
                cgpaScale = scale ?: state.cgpaScale,
                customMaxCgpa = maxCgpa ?: state.customMaxCgpa,
                subjectSpecificPassingPercent = subjectSpecific ?: state.subjectSpecificPassingPercent
            )
        }
        // If data is already loaded and summarized, re-run analytics to refresh metrics in real-time
        if (_uiState.value.studentSheet != null && _uiState.value.resultSheet != null) {
            runAnalyticsSummary()
        }
    }

    fun runAnalyticsSummary() {
        val state = _uiState.value
        val studs = state.studentSheet ?: return
        val facs = state.facultySheet ?: return
        val ress = state.resultSheet ?: return

        _uiState.update { it.copy(isComputingMetrics = true, computationError = null) }
        viewModelScope.launch(Dispatchers.Default) {
            try {
                val summaryResult = AnalyticsEngine.process(
                    studentRows = studs.rows,
                    facultyRows = facs.rows,
                    resultRows = ress.rows,
                    studentMap = state.studentMapping,
                    facultyMap = state.facultyMapping,
                    resultMap = state.resultMapping,
                    lowThreshold = state.lowThreshold,
                    highThreshold = state.highThreshold,
                    internalPassingPercent = state.internalPassingPercent,
                    externalPassingPercent = state.externalPassingPercent,
                    displayMode = state.displayMode,
                    cgpaScale = state.cgpaScale,
                    customMaxCgpa = state.customMaxCgpa,
                    subjectSpecificPassingPercent = state.subjectSpecificPassingPercent
                )
                _uiState.update {
                    it.copy(
                        summary = summaryResult,
                        isComputingMetrics = false,
                        currentScreen = AppScreen.DASHBOARD
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Analytics evaluation failed", e)
                _uiState.update {
                    it.copy(
                        isComputingMetrics = false,
                        computationError = "Metrics evaluation failed: ${e.message}"
                    )
                }
            }
        }
    }

    fun updateFilters(branch: String, section: String, query: String) {
        _uiState.update {
            it.copy(
                selectedBranch = branch,
                selectedSection = section,
                searchQuery = query
            )
        }
    }

    fun setStudentDetail(perf: StudentPerformance?) {
        _uiState.update { it.copy(activeStudentDetail = perf) }
    }

    // Database connection lazily initialized on demand
    private var databaseInstance: AppDatabase? = null
    private fun getDb(context: Context): AppDatabase {
        return databaseInstance ?: AppDatabase.getDatabase(context).also { databaseInstance = it }
    }

    private var analysesJob: Job? = null

    private fun observeAnalyses(context: Context, username: String) {
        analysesJob?.cancel()
        analysesJob = viewModelScope.launch(Dispatchers.IO) {
            getDb(context).analysisDao().getSavedAnalysesFlow(username).collectLatest { list ->
                _uiState.update { it.copy(savedAnalyses = list) }
            }
        }
    }

    private fun hashPassword(password: String): String {
        return try {
            val bytes = password.toByteArray()
            val md = MessageDigest.getInstance("SHA-256")
            val digest = md.digest(bytes)
            digest.fold("") { str, it -> str + "%02x".format(it) }
        } catch (e: Exception) {
            password // Fallback if SHA-256 is unavailable
        }
    }

    fun registerUser(
        context: Context, 
        usernameRaw: String, 
        passwordRaw: String, 
        name: String, 
        onResult: (Boolean, String?) -> Unit
    ) {
        val username = usernameRaw.trim()
        val password = passwordRaw.trim()
        
        if (username.isEmpty() || password.isEmpty()) {
            onResult(false, "Username and password cannot be empty")
            return
        }
        
        _uiState.update { it.copy(isAuthenticating = true, authError = null) }
        
        viewModelScope.launch(Dispatchers.IO) {
            val userDao = getDb(context).userDao()
            val existing = userDao.getUserByUsername(username)
            if (existing != null) {
                withContext(Dispatchers.Main) {
                    _uiState.update { it.copy(isAuthenticating = false, authError = "User already exists") }
                    onResult(false, "User already exists")
                }
                return@launch
            }
            
            val passwordHash = hashPassword(password)
            val newUser = UserEntity(username = username, passwordHash = passwordHash, name = name)
            
            try {
                userDao.registerUser(newUser)
                withContext(Dispatchers.Main) {
                    _uiState.update { it.copy(isAuthenticating = false, authError = null) }
                    onResult(true, null)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    _uiState.update { it.copy(isAuthenticating = false, authError = "Registration error: ${e.message}") }
                    onResult(false, e.message)
                }
            }
        }
    }

    fun loginUser(
        context: Context, 
        usernameRaw: String, 
        passwordRaw: String, 
        onResult: (Boolean, String?) -> Unit
    ) {
        val username = usernameRaw.trim()
        val password = passwordRaw.trim()
        
        if (username.isEmpty() || password.isEmpty()) {
            onResult(false, "Username and password cannot be empty")
            return
        }
        
        _uiState.update { it.copy(isAuthenticating = true, authError = null) }
        
        viewModelScope.launch(Dispatchers.IO) {
            val userDao = getDb(context).userDao()
            val user = userDao.getUserByUsername(username)
            val hashOfEntered = hashPassword(password)
            
            withContext(Dispatchers.Main) {
                if (user != null && user.passwordHash == hashOfEntered) {
                    _uiState.update { it.copy(
                        isAuthenticating = false, 
                        currentUser = user, 
                        currentScreen = AppScreen.HOME,
                        authError = null
                    ) }
                    observeAnalyses(context, username)
                    onResult(true, null)
                } else {
                    val errMsg = if (user == null) "User does not exist" else "Incorrect password"
                    _uiState.update { it.copy(isAuthenticating = false, authError = errMsg) }
                    onResult(false, errMsg)
                }
            }
        }
    }

    fun logout() {
        analysesJob?.cancel()
        analysesJob = null
        _uiState.update {
            UiState(currentScreen = AppScreen.LOGIN)
        }
    }

    fun saveCurrentAnalysis(
        context: Context, 
        name: String, 
        onResult: (Boolean, String?) -> Unit
    ) {
        val currentUser = _uiState.value.currentUser
        if (currentUser == null) {
            onResult(false, "User not logged in")
            return
        }
        val state = _uiState.value
        val studentSheet = state.studentSheet
        val resultSheet = state.resultSheet
        
        if (studentSheet == null || resultSheet == null) {
            onResult(false, "No active analysis results or sheets to save")
            return
        }
        
        _uiState.update { it.copy(isSavingAnalysis = true) }
        
        viewModelScope.launch(Dispatchers.IO) {
            val entity = SavedAnalysisEntity(
                userId = currentUser.username,
                name = name.takeIf { it.isNotBlank() } ?: "Report ${System.currentTimeMillis()}",
                studentFileName = studentSheet.fileName,
                facultyFileName = state.facultySheet?.fileName,
                resultFileName = resultSheet.fileName,
                studentHeaders = studentSheet.headers,
                facultyHeaders = state.facultySheet?.headers,
                resultHeaders = resultSheet.headers,
                studentRows = studentSheet.rows,
                facultyRows = state.facultySheet?.rows,
                resultRows = resultSheet.rows,
                studentMapping = state.studentMapping,
                facultyMapping = state.facultyMapping,
                resultMapping = state.resultMapping,
                lowThreshold = state.lowThreshold,
                highThreshold = state.highThreshold,
                internalPassingPercent = state.internalPassingPercent,
                externalPassingPercent = state.externalPassingPercent,
                displayMode = state.displayMode,
                cgpaScale = state.cgpaScale,
                customMaxCgpa = state.customMaxCgpa,
                subjectSpecificPassingPercent = state.subjectSpecificPassingPercent,
                timestamp = System.currentTimeMillis()
            )
            
            try {
                getDb(context).analysisDao().saveAnalysis(entity)
                withContext(Dispatchers.Main) {
                    _uiState.update { it.copy(isSavingAnalysis = false, saveSuccessMessage = "Performance metrics successfully saved to database") }
                    onResult(true, null)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    _uiState.update { it.copy(isSavingAnalysis = false) }
                    onResult(false, e.message)
                }
            }
        }
    }

    fun loadAnalysis(entity: SavedAnalysisEntity) {
        _uiState.update { it.copy(isComputingMetrics = true, computationError = null) }
        viewModelScope.launch(Dispatchers.Default) {
            try {
                val studentHeaders = entity.studentHeaders ?: emptyList()
                val studentRows = entity.studentRows ?: emptyList()
                val facultyHeaders = entity.facultyHeaders ?: emptyList()
                val facultyRows = entity.facultyRows ?: emptyList()
                val resultHeaders = entity.resultHeaders ?: emptyList()
                val resultRows = entity.resultRows ?: emptyList()
                
                val studParsed = ParsedSheet(entity.studentFileName ?: "student.xlsx", studentHeaders, studentRows)
                val facParsed = ParsedSheet(entity.facultyFileName ?: "faculty.xlsx", facultyHeaders, facultyRows)
                val resParsed = ParsedSheet(entity.resultFileName ?: "result.xlsx", resultHeaders, resultRows)
                
                val summaryResult = AnalyticsEngine.process(
                    studentRows = studentRows,
                    facultyRows = facultyRows,
                    resultRows = resultRows,
                    studentMap = entity.studentMapping ?: emptyMap(),
                    facultyMap = entity.facultyMapping ?: emptyMap(),
                    resultMap = entity.resultMapping ?: emptyMap(),
                    lowThreshold = entity.lowThreshold,
                    highThreshold = entity.highThreshold,
                    internalPassingPercent = entity.internalPassingPercent,
                    externalPassingPercent = entity.externalPassingPercent,
                    displayMode = entity.displayMode,
                    cgpaScale = entity.cgpaScale,
                    customMaxCgpa = entity.customMaxCgpa,
                    subjectSpecificPassingPercent = entity.subjectSpecificPassingPercent ?: emptyMap()
                )
                _uiState.update {
                    it.copy(
                        studentSheet = studParsed,
                        facultySheet = facParsed,
                        resultSheet = resParsed,
                        studentMapping = entity.studentMapping ?: emptyMap(),
                        facultyMapping = entity.facultyMapping ?: emptyMap(),
                        resultMapping = entity.resultMapping ?: emptyMap(),
                        lowThreshold = entity.lowThreshold,
                        highThreshold = entity.highThreshold,
                        internalPassingPercent = entity.internalPassingPercent,
                        externalPassingPercent = entity.externalPassingPercent,
                        displayMode = entity.displayMode,
                        cgpaScale = entity.cgpaScale,
                        customMaxCgpa = entity.customMaxCgpa,
                        subjectSpecificPassingPercent = entity.subjectSpecificPassingPercent ?: emptyMap(),
                        summary = summaryResult,
                        isComputingMetrics = false,
                        currentScreen = AppScreen.DASHBOARD
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Load analysis failed", e)
                _uiState.update {
                    it.copy(
                        isComputingMetrics = false,
                        computationError = "Failed to load saved report: ${e.message}"
                    )
                }
            }
        }
    }

    fun deleteAnalysis(context: Context, id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                getDb(context).analysisDao().deleteAnalysis(id)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to delete saved report", e)
            }
        }
    }

    fun clearSaveMessage() {
        _uiState.update { it.copy(saveSuccessMessage = null) }
    }
}
