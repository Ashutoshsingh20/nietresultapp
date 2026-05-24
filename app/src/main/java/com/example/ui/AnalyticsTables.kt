package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.StudentPerformance
import com.example.data.SubjectMark
import java.util.Locale

@Composable
fun ExpandableTableSection(
    title: String,
    subtitle: String,
    testTag: String,
    content: @Composable () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
            .padding(vertical = 4.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = CardDefaults.outlinedCardBorder(),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.TableChart,
                        contentDescription = "Table Icon",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandMore else Icons.Default.ChevronRight,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.15f))
                        .padding(12.dp)
                ) {
                    content()
                }
            }
        }
    }
}

@Composable
fun CompactTableView(
    headers: List<String>,
    rows: List<List<String>>
) {
    val scrollState = rememberScrollState()

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState)
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), RoundedCornerShape(4.dp))
        ) {
            Column {
                // Header row
                Row(
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f))
                        .padding(vertical = 10.dp)
                ) {
                    headers.forEachIndexed { idx, header ->
                        val cellWidth = getCellWidth(idx, header)
                        Text(
                            text = header,
                            modifier = Modifier
                                .width(cellWidth)
                                .padding(horizontal = 8.dp),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            textAlign = if (idx == 0) TextAlign.Start else TextAlign.Center
                        )
                    }
                }

                // Data Rows
                if (rows.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("No matching data available", style = MaterialTheme.typography.bodyMedium, color = Color.Gray)
                    }
                } else {
                    rows.forEachIndexed { rIdx, rowCells ->
                        Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
                        Row(
                            modifier = Modifier
                                .background(
                                    if (rIdx % 2 == 0) Color.Transparent 
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.12f)
                                )
                                .padding(vertical = 10.dp)
                        ) {
                            rowCells.forEachIndexed { cIdx, cellValue ->
                                val cellWidth = getCellWidth(cIdx, headers.getOrNull(cIdx) ?: "")
                                Text(
                                    text = cellValue,
                                    modifier = Modifier
                                        .width(cellWidth)
                                        .padding(horizontal = 8.dp),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = if (cIdx == 0) TextAlign.Start else TextAlign.Center,
                                    fontWeight = if (cIdx == 0) FontWeight.SemiBold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
    }
}

private fun getCellWidth(index: Int, label: String): androidx.compose.ui.unit.Dp {
    // Dynamic column widths based on typical content
    if (index == 0) return 140.dp // Usually ID / Key Column
    val len = label.length
    return when {
        len > 15 -> 130.dp
        len > 10 -> 110.dp
        else -> 90.dp
    }
}

// ----------------------------------------------------
// Calculations & Renderings For Specific Standard Tables
// ----------------------------------------------------

@Composable
fun SectionSummaryTable(filteredStudents: List<StudentPerformance>) {
    val headers = listOf(
        "Section", "Total", "Promoted", "Pass %", "Low (<4.0)", 
        "Avg (4.0-7.5)", "High (>7.5)", "1 Backlog", "2 Back", ">2 Back", "Int Backs"
    )

    val grouped = filteredStudents.groupBy { "${it.branch}-${it.section}" }
    val rows = grouped.map { (sect, list) ->
        val total = list.size
        val promoted = list.count { it.pass }
        val passPercent = String.format(Locale.ROOT, "%.1f%%", if (total > 0) (promoted.toDouble() / total) * 100 else 0.0)
        val lowCount = list.count { it.sgpa < 4.0 }
        val avgCount = list.count { it.sgpa in 4.0..7.5 }
        val highCount = list.count { it.sgpa > 7.5 }
        val oneB = list.count { it.totalBacklogs == 1 }
        val twoB = list.count { it.totalBacklogs == 2 }
        val moreB = list.count { it.totalBacklogs > 2 }
        val intBacks = list.sumOf { it.internalBacklogs }

        listOf(
            sect,
            total.toString(),
            promoted.toString(),
            passPercent,
            lowCount.toString(),
            avgCount.toString(),
            highCount.toString(),
            oneB.toString(),
            twoB.toString(),
            moreB.toString(),
            intBacks.toString()
        )
    }.sortedBy { it[0] }

    CompactTableView(headers = headers, rows = rows)
}

@Composable
fun SubjectResultTable(
    filteredStudents: List<StudentPerformance>,
    state: UiState,
    getFacultyName: (String, String, String) -> String
) {
    val headers = listOf(
        "Subject-Sec", "Faculty", "Total Stud", "Appeared", "Pass Stud", 
        "% Result", "Low (<40%)", "Avg (40-75%)", "High (>75%)", "Highest", "Avg Mark", "Internal Backs", "External Backs"
    )

    // Grouping by Subject Code AND BranchSection combo
    val mapCombos = mutableMapOf<String, MutableList<SubjectMark>>()
    val detailsLookup = mutableMapOf<String, Pair<String, String>>() // Key -> SubjectCode & BranchSec

    filteredStudents.forEach { student ->
        val brSec = "${student.branch}-${student.section}"
        student.subjects.forEach { sm ->
            val key = "${sm.subjectCode} ($brSec)"
            mapCombos.getOrPut(key) { mutableListOf() }.add(sm)
            detailsLookup[key] = Pair(sm.subjectCode, brSec)
        }
    }

    val rows = mapCombos.map { (key, marks) ->
        val total = marks.size
        val appeared = marks.count { it.internalMarks > 0 || it.externalMarks > 0 || it.isInternalBacklog || it.isExternalBacklog }
        val passed = marks.count { !it.isInternalBacklog && !it.isExternalBacklog && !it.isTotalBacklog }
        val passPercent = String.format(Locale.ROOT, "%.1f%%", if (total > 0) (passed.toDouble() / total) * 100 else 0.0)

        // Low performer threshold < 40%, Average 40-75%, High > 75%
        val lowPerf = marks.count { (it.internalMarks + it.externalMarks) < (it.maxInternal + it.maxExternal) * 0.40 }
        val avgPerf = marks.count { (it.internalMarks + it.externalMarks) in ((it.maxInternal + it.maxExternal) * 0.40)..((it.maxInternal + it.maxExternal) * 0.75) }
        val highPerf = marks.count { (it.internalMarks + it.externalMarks) > (it.maxInternal + it.maxExternal) * 0.75 }

        val highest = marks.maxOfOrNull { it.internalMarks + it.externalMarks } ?: 0.0
        val avgTotalMark = marks.map { it.internalMarks + it.externalMarks }.average().let { if (it.isNaN()) 0.0 else it }
        val intBacks = marks.count { it.isInternalBacklog }
        val extBacks = marks.count { it.isExternalBacklog }

        val pair = detailsLookup[key]
        val facultyName = if (pair != null) {
            val parts = pair.second.split("-")
            val b = parts.getOrNull(0) ?: ""
            val s = parts.getOrNull(1) ?: ""
            getFacultyName(pair.first, b, s)
        } else "Unknown"

        listOf(
            key,
            facultyName,
            total.toString(),
            appeared.toString(),
            passed.toString(),
            passPercent,
            lowPerf.toString(),
            avgPerf.toString(),
            highPerf.toString(),
            String.format(Locale.ROOT, "%.1f", highest),
            String.format(Locale.ROOT, "%.1f", avgTotalMark),
            intBacks.toString(),
            extBacks.toString()
        )
    }.sortedBy { it[0] }

    CompactTableView(headers = headers, rows = rows)
}

@Composable
fun SubjectInternalExternalBreakdownTable(
    filteredStudents: List<StudentPerformance>,
    getFacultyName: (String, String, String) -> String
) {
    val headers = listOf(
        "Subject-Sec", "Faculty", "Total Stud", "Max Int", "Max Ext", "Max Tot", 
        "Avg Int", "Avg Ext", "High Int", "High Ext", "Low Int", "Low Ext", "Int Pass %", "Ext Pass %"
    )

    val mapCombos = mutableMapOf<String, MutableList<SubjectMark>>()
    val detailsLookup = mutableMapOf<String, Pair<String, String>>()

    filteredStudents.forEach { student ->
        val brSec = "${student.branch}-${student.section}"
        student.subjects.forEach { sm ->
            val key = "${sm.subjectCode} ($brSec)"
            mapCombos.getOrPut(key) { mutableListOf() }.add(sm)
            detailsLookup[key] = Pair(sm.subjectCode, brSec)
        }
    }

    val rows = mapCombos.map { (key, marks) ->
        val total = marks.size
        val firstSm = marks.firstOrNull()
        val maxInt = firstSm?.maxInternal ?: 50.0
        val maxExt = firstSm?.maxExternal ?: 100.0
        val maxTot = maxInt + maxExt

        val avgInt = marks.map { it.internalMarks }.average().let { if (it.isNaN()) 0.0 else it }
        val avgExt = marks.map { it.externalMarks }.average().let { if (it.isNaN()) 0.0 else it }

        val highInt = marks.maxOfOrNull { it.internalMarks } ?: 0.0
        val highExt = marks.maxOfOrNull { it.externalMarks } ?: 0.0

        val lowInt = marks.minOfOrNull { it.internalMarks } ?: 0.0
        val lowExt = marks.minOfOrNull { it.externalMarks } ?: 0.0

        val intPassed = marks.count { !it.isInternalBacklog }
        val extPassed = marks.count { !it.isExternalBacklog }

        val intPassPercent = String.format(Locale.ROOT, "%.1f%%", if (total > 0) (intPassed.toDouble() / total) * 100 else 0.0)
        val extPassPercent = String.format(Locale.ROOT, "%.1f%%", if (total > 0) (extPassed.toDouble() / total) * 100 else 0.0)

        val pair = detailsLookup[key]
        val facultyName = if (pair != null) {
            val parts = pair.second.split("-")
            val b = parts.getOrNull(0) ?: ""
            val s = parts.getOrNull(1) ?: ""
            getFacultyName(pair.first, b, s)
        } else "Unknown"

        listOf(
            key,
            facultyName,
            total.toString(),
            String.format(Locale.ROOT, "%.0f", maxInt),
            String.format(Locale.ROOT, "%.0f", maxExt),
            String.format(Locale.ROOT, "%.0f", maxTot),
            String.format(Locale.ROOT, "%.1f", avgInt),
            String.format(Locale.ROOT, "%.1f", avgExt),
            String.format(Locale.ROOT, "%.1f", highInt),
            String.format(Locale.ROOT, "%.1f", highExt),
            String.format(Locale.ROOT, "%.1f", lowInt),
            String.format(Locale.ROOT, "%.1f", lowExt),
            intPassPercent,
            extPassPercent
        )
    }.sortedBy { it[0] }

    CompactTableView(headers = headers, rows = rows)
}

@Composable
fun StudentResultTable(filteredStudents: List<StudentPerformance>) {
    val headers = listOf(
        "Roll No", "Student Name", "Dept-Sec", "Percent", "Internal Sum", "External Sum",
        "Result Status", "SGPA", "Total Backs", "Int Backs", "Ext Backs"
    )

    val rows = filteredStudents.map { student ->
        val totalMarks = student.subjects.sumOf { it.internalMarks + it.externalMarks }
        val maxTotalMarks = student.subjects.sumOf { it.maxInternal + it.maxExternal }.let { if (it == 0.0) 100.0 else it }
        val percentage = String.format(Locale.ROOT, "%.1f%%", (totalMarks / maxTotalMarks) * 100)

        val internalSum = student.subjects.sumOf { it.internalMarks }
        val externalSum = student.subjects.sumOf { it.externalMarks }
        val statusStr = if (student.pass) "ALL PASS" else "BACKLOGS"

        listOf(
            student.studentId,
            student.name,
            "${student.branch}-${student.section}",
            percentage,
            String.format(Locale.ROOT, "%.1f", internalSum),
            String.format(Locale.ROOT, "%.1f", externalSum),
            statusStr,
            String.format(Locale.ROOT, "%.2f", student.sgpa),
            student.totalBacklogs.toString(),
            student.internalBacklogs.toString(),
            student.externalBacklogs.toString()
        )
    }

    CompactTableView(headers = headers, rows = rows)
}

@Composable
fun DetailedExternalMarksTable(filteredStudents: List<StudentPerformance>) {
    val headers = listOf(
        "Roll No", "Student Name", "Subject", "Int Mark / Max", "Ext Mark / Max", "Total / Max", "Paper Status"
    )

    val rows = filteredStudents.flatMap { student ->
        student.subjects.map { sm ->
            listOf(
                student.studentId,
                student.name,
                sm.subjectCode,
                if (sm.maxInternal > 0.0) "${String.format(Locale.ROOT, "%.1f", sm.internalMarks)} / ${String.format(Locale.ROOT, "%.0f", sm.maxInternal)}" else "N/A",
                if (sm.maxExternal > 0.0) "${String.format(Locale.ROOT, "%.1f", sm.externalMarks)} / ${String.format(Locale.ROOT, "%.0f", sm.maxExternal)}" else "N/A",
                "${String.format(Locale.ROOT, "%.1f", sm.internalMarks + sm.externalMarks)} / ${String.format(Locale.ROOT, "%.0f", sm.maxInternal + sm.maxExternal)}",
                if (sm.isTotalBacklog) "FAIL" else "PASS"
            )
        }
    }

    CompactTableView(headers = headers, rows = rows)
}
