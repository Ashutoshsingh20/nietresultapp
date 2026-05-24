package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPasteSearch
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.BranchMetrics
import com.example.data.StudentPerformance
import java.util.Locale

@Composable
fun GradeDistributionDonutChart(
    gradeDistribution: Map<String, Int>,
    modifier: Modifier = Modifier
) {
    val nonZeroGrades = gradeDistribution.filter { it.value > 0 }
    val total = nonZeroGrades.values.sum()
    
    val colors = listOf(
        "O" to Color(0xFF10B981),   // Green
        "A+" to Color(0xFF3B82F6),  // Blue
        "A" to Color(0xFF6366F1),   // Indigo
        "B" to Color(0xFF8B5CF6),   // Purple
        "C" to Color(0xFFEC4899),   // Pink
        "P" to Color(0xFFF59E0B),   // Amber
        "F" to Color(0xFFEF4444)    // Red
    ).toMap()

    Card(
        modifier = modifier.testTag("grade_distribution_chart_card"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)),
        shape = RoundedCornerShape(16.dp),
        border = CardDefaults.outlinedCardBorder()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Grades Breakout (All Papers)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            
            Spacer(modifier = Modifier.height(16.dp))

            if (total == 0) {
                Box(
                    modifier = Modifier.height(140.dp).fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text("No score data available", style = MaterialTheme.typography.bodyMedium)
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    // Donut Canvas
                    Box(
                        modifier = Modifier.size(130.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.size(120.dp)) {
                            var startAngle = -90f
                            nonZeroGrades.forEach { (grade, count) ->
                                val sweepAngle = (count.toFloat() / total) * 360f
                                val color = colors[grade] ?: Color.Gray
                                drawArc(
                                    color = color,
                                    startAngle = startAngle,
                                    sweepAngle = sweepAngle,
                                    useCenter = false,
                                    size = Size(size.width, size.height),
                                    style = Stroke(width = 24.dp.toPx())
                                )
                                startAngle += sweepAngle
                            }
                        }
                        
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = total.toString(),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Grades",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Legend Panel
                    Column(
                        modifier = Modifier.padding(start = 16.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        colors.forEach { (grade, color) ->
                            val count = gradeDistribution[grade] ?: 0
                            if (count > 0) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(vertical = 3.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .background(color, RoundedCornerShape(2.dp))
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "$grade: $count",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BranchAvgSgpaBarChart(
    branchMetrics: List<BranchMetrics>,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.testTag("branch_pass_metrics_card"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)),
        shape = RoundedCornerShape(16.dp),
        border = CardDefaults.outlinedCardBorder()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Department Average Passing Rates (%)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            
            Spacer(modifier = Modifier.height(20.dp))

            if (branchMetrics.isEmpty()) {
                Box(
                    modifier = Modifier.height(140.dp).fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text("No branch records", style = MaterialTheme.typography.bodyMedium)
                }
            } else {
                val gridColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)
                val primaryColor = MaterialTheme.colorScheme.primary

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(145.dp)
                        .padding(horizontal = 8.dp)
                ) {
                    val canvasWidth = size.width
                    val canvasHeight = size.height
                    
                    val leftAxisPadding = 45f
                    val bottomAxisPadding = 50f
                    
                    val chartWidth = canvasWidth - leftAxisPadding
                    val chartHeight = canvasHeight - bottomAxisPadding

                    // Draw basic Y axes grid lines (0%, 50%, 100%)
                    drawLine(
                        color = gridColor,
                        start = Offset(leftAxisPadding, 0f),
                        end = Offset(canvasWidth, 0f),
                        strokeWidth = 1f
                    )
                    drawLine(
                        color = gridColor,
                        start = Offset(leftAxisPadding, chartHeight / 2),
                        end = Offset(canvasWidth, chartHeight / 2),
                        strokeWidth = 1f
                    )
                    drawLine(
                        color = gridColor,
                        start = Offset(leftAxisPadding, chartHeight),
                        end = Offset(canvasWidth, chartHeight),
                        strokeWidth = 2f
                    )

                    // Draw vertical Y axis
                    drawLine(
                        color = gridColor,
                        start = Offset(leftAxisPadding, 0f),
                        end = Offset(leftAxisPadding, chartHeight),
                        strokeWidth = 2f
                    )

                    val barWidth = 44f
                    val spaceBetween = (chartWidth - (branchMetrics.size * barWidth)) / (branchMetrics.size + 1)

                    branchMetrics.forEachIndexed { i, metric ->
                        val x = leftAxisPadding + spaceBetween + i * (barWidth + spaceBetween)
                        
                        // Pass % is from 0 to 100
                        val barHeight = (metric.passPercent.toFloat() / 100f) * chartHeight
                        val y = chartHeight - barHeight

                        drawRect(
                            color = primaryColor,
                            topLeft = Offset(x, y),
                            size = Size(barWidth, barHeight)
                        )
                        
                        // Values on top of bars
                        drawContext.canvas.nativeCanvas.apply {
                            val paint = android.graphics.Paint().apply {
                                color = android.graphics.Color.GRAY
                                textSize = 24f
                                textAlign = android.graphics.Paint.Align.CENTER
                            }
                            drawText(
                                "${metric.passPercent.toInt()}%",
                                x + barWidth / 2,
                                y - 10f,
                                paint
                            )
                            
                            // Labels below bars
                            paint.color = android.graphics.Color.DKGRAY
                            paint.typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
                            drawText(
                                metric.branch,
                                x + barWidth / 2,
                                chartHeight + 35f,
                                paint
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StudentDetailDialog(
    student: StudentPerformance,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                // Header Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = student.name,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Univ Roll: ${student.studentId}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close detailed sheet",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Divider(modifier = Modifier.padding(vertical = 12.dp))

                // Detail Scroll area
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    // KPI Metadata Blocks
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Card(
                            modifier = Modifier.weight(1f),
                            colors = CardDefaults.cardColors(
                                containerColor = if (student.pass) Color(0xFFD1FAE5) else Color(0xFFFEE2E2)
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = if (student.pass) Icons.Default.School else Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = if (student.pass) Color(0xFF047857) else Color(0xFFB91C1C)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = if (student.pass) "Passed" else "Has Backlogs",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (student.pass) Color(0xFF047857) else Color(0xFFB91C1C)
                                )
                            }
                        }

                        Card(
                            modifier = Modifier.weight(1f),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "SGPA Metric",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = String.format(Locale.ROOT, "%.2f", student.sgpa),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Black,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }

                    // Metadata Text Rows
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Branch: ${student.branch} | Section: ${student.section}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Backlogs: ${student.totalBacklogs} Total",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (student.pass) Color(0xFF047857) else Color(0xFFB91C1C)
                        )
                    }

                    Text(
                        text = "Subject Marks Breakdown:",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )

                    // Subjects scorecards
                    student.subjects.forEach { subj ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (subj.isTotalBacklog) {
                                    Color(0xFFFEF2F2)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                }
                            ),
                            border = if (subj.isTotalBacklog) {
                                CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(Color(0xFFFCA5A5)))
                            } else null
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = subj.subjectCode,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (subj.isTotalBacklog) Color(0xFFB91C1C) else MaterialTheme.colorScheme.onSurface
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier
                                            .background(
                                                color = if (subj.isTotalBacklog) Color(0xFFEF4444) else Color(0xFF10B981),
                                                shape = RoundedCornerShape(4.dp)
                                            )
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        if (subj.isTotalBacklog) {
                                            Icon(
                                                imageVector = Icons.Default.Warning,
                                                contentDescription = "Failed subject",
                                                tint = Color.White,
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                        Text(
                                            text = subj.gradeLetter,
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text("Internal: sessional", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                                        Text(
                                            text = if (subj.maxInternal > 0.0) "${subj.internalMarks.toInt()} / ${subj.maxInternal.toInt()}" else "N/A",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (subj.maxInternal > 0.0 && subj.isInternalBacklog) Color(0xFFCD1A1A) else if (subj.maxInternal > 0.0) MaterialTheme.colorScheme.onSurface else Color.Gray
                                        )
                                    }

                                    Column {
                                        Text("External: Uni Exam", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                                        Text(
                                            text = if (subj.maxExternal > 0.0) "${subj.externalMarks.toInt()} / ${subj.maxExternal.toInt()}" else "N/A",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (subj.maxExternal > 0.0 && subj.isExternalBacklog) Color(0xFFCD1A1A) else if (subj.maxExternal > 0.0) MaterialTheme.colorScheme.onSurface else Color.Gray
                                        )
                                    }

                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("Combined", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                                        Text(
                                            text = "${(subj.internalMarks + subj.externalMarks).toInt()} / ${(subj.maxInternal + subj.maxExternal).toInt()}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (subj.isTotalBacklog) Color(0xFFCD1A1A) else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Close Report Card")
                }
            }
        }
    }
}
