package com.example.data

data class Student(
    val studentId: String,
    val name: String,
    val branch: String,
    val section: String,
    val year: String,
    val semester: String
)

data class Faculty(
    val facultyId: String,
    val name: String,
    val subject: String,
    val branch: String,
    val section: String
)

data class ResultRecord(
    val studentId: String,
    val subject: String,
    val internalMarks: Double,
    val externalMarks: Double,
    val maxInternal: Double,
    val maxExternal: Double,
    val remarks: String = ""
)

data class StudentPerformance(
    val studentId: String,
    val name: String,
    val branch: String,
    val section: String,
    val sgpa: Double,
    val pass: Boolean,
    val internalBacklogs: Int,
    val externalBacklogs: Int,
    val totalBacklogs: Int,
    val subjects: List<SubjectMark>
)

data class SubjectMark(
    val subjectCode: String,
    val internalMarks: Double,
    val externalMarks: Double,
    val maxInternal: Double,
    val maxExternal: Double,
    val isInternalBacklog: Boolean,
    val isExternalBacklog: Boolean,
    val isTotalBacklog: Boolean,
    val gradePoint: Double,
    val gradeLetter: String
)

data class BranchMetrics(
    val branch: String,
    val totalStudents: Int,
    val passPercent: Double,
    val averageSgpa: Double
)

data class SectionMetrics(
    val branchSection: String,
    val totalStudents: Int,
    val passPercent: Double,
    val averageSgpa: Double
)

data class SubjectMetrics(
    val subjectCode: String,
    val facultyName: String,
    val totalStudents: Int,
    val passPercent: Double,
    val averageMarks: Double
)

data class AnalyticsSummary(
    val totalStudents: Int,
    val totalFaculty: Int,
    val totalSubjectsCount: Int,
    val overallPassPercent: Double,
    val overallAverageSgpa: Double,
    val totalInternalBacklogs: Int,
    val totalExternalBacklogs: Int,
    val totalBacklogs: Int,
    val gradeDistribution: Map<String, Int>,
    val branchMetrics: List<BranchMetrics>,
    val sectionMetrics: List<SectionMetrics>,
    val subjectMetrics: List<SubjectMetrics>,
    val topPerformers: List<StudentPerformance>,
    val bottomPerformers: List<StudentPerformance>,
    val allPerformers: List<StudentPerformance>
)
