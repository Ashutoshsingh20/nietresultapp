package com.example.data

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.util.Log
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfExporter {
    private const val TAG = "PdfExporter"

    private class SubjectRowData(
        val subjectCode: String,
        val subjectName: String,
        val section: String,
        val faculty: String,
        val total: Int,
        val passed: Int,
        val passPercent: Double,
        val overallPassPercent: Double,
        val lowPerf: Int,
        val avgPerf: Int,
        val highPerf: Int,
        val highest: Double,
        val maxMark: Double,
        val average: Double,
        val backlog: Int
    )

    private class SectionRowData(
        val sec: String,
        val total: Int,
        val promoted: Int,
        val passPercent: Double,
        val overallPassPercent: Double,
        val lowCount: Int,
        val avgCount: Int,
        val highCount: Int,
        val oneB: Int,
        val twoB: Int,
        val moreB: Int,
        val intBacks: Int
    )

    private fun getSubjectName(code: String): String {
        return when (code.trim().uppercase(Locale.ROOT)) {
            "BCS0551" -> "Cloud Architecture and Infrastructure"
            "BCSAI0519" -> "Business Intelligence and Data Visualization"
            "BCSCC0501" -> "Design Thinking-II"
            "BCSDS0511" -> "Data Analytics"
            "BCSE0502" -> "Computer Networks"
            "BCSE0512" -> "Python Web Development with Django"
            "BCSE0514" -> "Design Patterns"
            "BCSE0552" -> "Computer Networks Lab"
            "BCSE0555" -> "Web Technologies"
            "BCSE0559" -> "Internship Assessment -II"
            "BNC0501" -> "Constitution of India, Law and Engineering"
            else -> code
        }
    }

    private fun getSubjectNameLines(code: String, name: String): List<String> {
        return when (code.trim().uppercase(Locale.ROOT)) {
            "BCS0551" -> listOf("Cloud Architecture and", "Infrastructure", "BCS0551")
            "BCSAI0519" -> listOf("Business Intelligence and Data", "Visualization", "BCSAI0519")
            "BCSCC0501" -> listOf("Design Thinking-II", "BCSCC0501")
            "BCSDS0511" -> listOf("Data Analytics", "BCSDS0511")
            "BCSE0502" -> listOf("Computer Networks", "BCSE0502")
            "BCSE0512" -> listOf("Python Web Development with", "Django", "BCSE0512")
            "BCSE0514" -> listOf("Design Patterns", "BCSE0514")
            "BCSE0552" -> listOf("Computer Networks Lab", "BCSE0552")
            "BCSE0555" -> listOf("Web Technologies", "BCSE0555")
            "BCSE0559" -> listOf("Internship Assessment -II", "BCSE0559")
            "BNC0501" -> listOf("Constitution of India, Law and", "Engineering", "BNC0501")
            else -> {
                if (name.length > 25) {
                    val half = name.length / 2
                    val splitIdx = name.indexOf(' ', half).let { if (it == -1) half else it }
                    listOf(name.substring(0, splitIdx).trim(), name.substring(splitIdx).trim(), code)
                } else {
                    listOf(name, code)
                }
            }
        }
    }

    private fun getFacultyLines(faculty: String): List<String> {
        val trimmed = faculty.trim()
        val parts = trimmed.split(" ")
        if (parts.isEmpty()) return listOf("")
        if (parts.size == 1) return listOf(trimmed)
        
        val firstWord = parts[0]
        val prefixList = listOf("Mr.", "Mrs.", "Ms.", "Dr.", "mr.", "mrs.", "ms.", "dr.")
        val isPrefix = prefixList.any { firstWord.equals(it, ignoreCase = true) }
        
        val lines = mutableListOf<String>()
        if (isPrefix) {
            val line1 = "$firstWord " + (parts.getOrNull(1) ?: "")
            val line2 = parts.drop(2).joinToString(" ")
            lines.add(line1)
            if (line2.isNotEmpty()) lines.add(line2)
        } else {
            val line1 = firstWord
            val line2 = parts.drop(1).joinToString(" ")
            lines.add(line1)
            if (line2.isNotEmpty()) lines.add(line2)
        }
        return lines
    }

    fun exportReport(
        context: Context, 
        summary: AnalyticsSummary, 
        getFacultyName: (String, String, String) -> String
    ): Uri? {
        val pdfDocument = PdfDocument()
        try {
            val pageWidth = 595 // A4 width
            val pageHeight = 842 // A4 height

            // Paints Styling
            val headerTitlePaint = Paint().apply {
                color = Color.parseColor("#1E3A8A") // Navy Blue
                textSize = 15f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }

            val headerReportPaint = Paint().apply {
                color = Color.parseColor("#475569") // Slate Gray
                textSize = 10f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }

            val headerSubPaint = Paint().apply {
                color = Color.parseColor("#475569") // Slate Gray
                textSize = 8f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                textAlign = Paint.Align.CENTER
            }

            val headerMetaPaint = Paint().apply {
                color = Color.parseColor("#1E3A8A") // Navy metadata
                textSize = 8.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }

            val sectionHeaderPaint = Paint().apply {
                color = Color.parseColor("#0F172A") // Off-black
                textSize = 12f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }

            val italicSubtitlePaint = Paint().apply {
                color = Color.parseColor("#64748B") // Muted Slate Gray
                textSize = 9f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
            }

            val bodyPaint = Paint().apply {
                color = Color.parseColor("#1E293B")
                textSize = 7.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            }

            val bodyBoldPaint = Paint().apply {
                color = Color.parseColor("#1E293B")
                textSize = 7.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }

            val headerBgPaint = Paint().apply {
                color = Color.parseColor("#F1F5F9") // Light Slate
                style = Paint.Style.FILL
            }

            val accentGoldPaint = Paint().apply {
                color = Color.parseColor("#D97706") // Gold/amber line
                strokeWidth = 1.5f
                style = Paint.Style.STROKE
            }

            val gridLinePaint = Paint().apply {
                color = Color.parseColor("#CBD5E1") // Delicate Border
                strokeWidth = 0.5f
                style = Paint.Style.STROKE
            }

            val footerTextPaint = Paint().apply {
                color = Color.parseColor("#64748B")
                textSize = 8f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            }

            val dateFormatted = SimpleDateFormat("d MMMM yyyy", Locale.ROOT).format(Date())

            // Compile Section Data
            val overallPassPercent = summary.overallPassPercent
            val groupedSections = summary.allPerformers.groupBy { it.section }
            val sectionRows = groupedSections.map { (sec, list) ->
                val total = list.size
                val promoted = list.count { it.pass }
                val passPercentValue = if (total > 0) (promoted.toDouble() / total) * 100.0 else 0.0
                val lowCount = list.count { it.sgpa < 4.0 }
                val avgCount = list.count { it.sgpa in 4.0..7.5 }
                val highCount = list.count { it.sgpa > 7.5 }
                val oneB = list.count { it.totalBacklogs == 1 }
                val twoB = list.count { it.totalBacklogs == 2 }
                val moreB = list.count { it.totalBacklogs > 2 }
                val intBacks = list.sumOf { it.internalBacklogs }

                SectionRowData(
                    sec = sec,
                    total = total,
                    promoted = promoted,
                    passPercent = passPercentValue,
                    overallPassPercent = overallPassPercent,
                    lowCount = lowCount,
                    avgCount = avgCount,
                    highCount = highCount,
                    oneB = oneB,
                    twoB = twoB,
                    moreB = moreB,
                    intBacks = intBacks
                )
            }.sortedBy { it.sec }

            // Compile Subject Data
            val allSubjectCodes = summary.allPerformers
                .flatMap { it.subjects.map { s -> s.subjectCode } }
                .distinct()
                .sorted()

            val subjectRows = mutableListOf<SubjectRowData>()
            for (subCode in allSubjectCodes) {
                val subjectSections = summary.allPerformers
                    .filter { s -> s.subjects.any { it.subjectCode.equals(subCode, ignoreCase = true) } }
                    .map { it.section }
                    .distinct()
                    .sorted()
                for (sec in subjectSections) {
                    val sectionStudents = summary.allPerformers.filter { it.section.equals(sec, ignoreCase = true) }
                    val marks = sectionStudents.flatMap { s -> s.subjects.filter { it.subjectCode.equals(subCode, ignoreCase = true) } }
                    if (marks.isNotEmpty()) {
                        val total = marks.size
                        val passed = marks.count { !it.isInternalBacklog && !it.isExternalBacklog && !it.isTotalBacklog }
                        val passPercent = if (total > 0) (passed.toDouble() / total) * 100.0 else 0.0

                        val overallMetrics = summary.subjectMetrics.firstOrNull { it.subjectCode.equals(subCode, ignoreCase = true) }
                        val subjectOverallPass = overallMetrics?.passPercent ?: passPercent

                        val lowPerf = marks.count { (it.internalMarks + it.externalMarks) < (it.maxInternal + it.maxExternal) * 0.40 }
                        val avgPerf = marks.count { (it.internalMarks + it.externalMarks) in ((it.maxInternal + it.maxExternal) * 0.40)..((it.maxInternal + it.maxExternal) * 0.75) }
                        val highPerf = marks.count { (it.internalMarks + it.externalMarks) > (it.maxInternal + it.maxExternal) * 0.75 }

                        val highest = marks.maxOfOrNull { it.internalMarks + it.externalMarks } ?: 0.0
                        val maxMark = marks.firstOrNull()?.let { it.maxInternal + it.maxExternal } ?: 150.0
                        val avgTotalMark = marks.map { it.internalMarks + it.externalMarks }.average().let { if (it.isNaN()) 0.0 else it }
                        val backlog = total - passed

                        val studentBranch = sectionStudents.firstOrNull()?.branch ?: "Computer Science"
                        val facultyName = getFacultyName(subCode, studentBranch, sec)

                        subjectRows.add(
                            SubjectRowData(
                                subjectCode = subCode,
                                subjectName = getSubjectName(subCode),
                                section = sec,
                                faculty = facultyName,
                                total = total,
                                passed = passed,
                                passPercent = passPercent,
                                overallPassPercent = subjectOverallPass,
                                lowPerf = lowPerf,
                                avgPerf = avgPerf,
                                highPerf = highPerf,
                                highest = highest,
                                maxMark = maxMark,
                                average = avgTotalMark,
                                backlog = backlog
                            )
                        )
                    }
                }
            }

            // Table Column X Coordinates (Usable width = 535)
            val secCols = FloatArray(13)
            var tempSecX = 30f
            val secWidths = floatArrayOf(30f, 35f, 50f, 55f, 85f, 35f, 60f, 45f, 35f, 35f, 35f, 35f)
            for (i in 0..11) {
                secCols[i] = tempSecX
                tempSecX += secWidths[i]
            }
            secCols[12] = tempSecX // 565f

            val subjCols = FloatArray(15)
            var tempSubjX = 30f
            val subjWidths = floatArrayOf(
                125f, // Subject Name
                15f,  // Sec
                65f,  // Faculty
                25f,  // Total
                25f,  // Passed
                40f,  // % Result
                40f,  // Overall % Pass
                25f,  // <40%
                30f,  // 40% to 75%
                25f,  // >75%
                30f,  // Highest
                25f,  // Max
                35f,  // Average
                30f   // Back Log
            )
            for (i in 0..13) {
                subjCols[i] = tempSubjX
                tempSubjX += subjWidths[i]
            }
            subjCols[14] = tempSubjX // 565f

            // Helper: Draw Footers
            fun drawPageFooter(canvas: Canvas, pageNumber: Int) {
                footerTextPaint.textAlign = Paint.Align.LEFT
                canvas.drawText("Noida Institute of Engineering and Technology", 30f, pageHeight - 35f, footerTextPaint)
                
                footerTextPaint.textAlign = Paint.Align.CENTER
                canvas.drawText(dateFormatted, pageWidth / 2f, pageHeight - 35f, footerTextPaint)
                
                footerTextPaint.textAlign = Paint.Align.RIGHT
                canvas.drawText("Page $pageNumber", pageWidth - 30f, pageHeight - 35f, footerTextPaint)
            }

            // ================= PAGE 1 =================
            val pageInfo1 = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
            val page1 = pdfDocument.startPage(pageInfo1)
            val canvas1: Canvas = page1.canvas

            // Centered Header Blocks
            canvas1.drawText("Noida Institute of Engineering and Technology", pageWidth / 2f, 50f, headerTitlePaint)
            canvas1.drawText("RESULT ANALYSIS REPORT", pageWidth / 2f, 68f, headerReportPaint)
            canvas1.drawText("(AN AUTONOMOUS INSTITUTE) • Affiliated to Dr. A.P.J. Abdul Kalam Technical University, Uttar Pradesh, Lucknow", pageWidth / 2f, 82f, headerSubPaint)
            
            val firstBranchName = summary.allPerformers.firstOrNull()?.branch ?: "Computer Science"
            val headerBranchName = if (firstBranchName.uppercase(Locale.ROOT) == "CS") "Computer Science" else firstBranchName
            canvas1.drawText("Branch: $headerBranchName  |  Session: 2025-2026  |  Date: $dateFormatted", pageWidth / 2f, 98f, headerMetaPaint)

            // Accent division line under header
            canvas1.drawLine(30f, 110f, pageWidth - 30f, 110f, accentGoldPaint)

            // I. Section-wise Performance Summary
            canvas1.drawText("Section-wise Performance Summary", 30f, 137f, sectionHeaderPaint)
            canvas1.drawText("Pass rates, score bands, and backlog counts by section", 30f, 150f, italicSubtitlePaint)

            // Section Map Table
            var yPos = 165f
            val secHeight = 18f
            val secHeaders = listOf(
                "Sec", "Total", "Promoted", "Pass %", "Overall <1BL%", "<40%", 
                "40% to 75%", ">75%", "1 BL", "2 BL", ">2 BL", "Int. BL"
            )

            // Header Background
            canvas1.drawRect(secCols[0], yPos, secCols[12], yPos + secHeight, headerBgPaint)
            for (c in 0..11) {
                val centerCol = (secCols[c] + secCols[c+1]) / 2f
                canvas1.drawText(
                    secHeaders[c], 
                    centerCol, 
                    yPos + 12f, 
                    Paint(bodyBoldPaint).apply { 
                        textSize = 7.5f
                        textAlign = Paint.Align.CENTER 
                        color = Color.parseColor("#0F172A")
                    }
                )
            }
            canvas1.drawRect(secCols[0], yPos, secCols[12], yPos + secHeight, gridLinePaint)

            // Section Rows
            yPos += secHeight
            for (row in sectionRows) {
                canvas1.drawRect(secCols[0], yPos, secCols[12], yPos + secHeight, gridLinePaint)
                for (c in 0..11) {
                    val centerCol = (secCols[c] + secCols[c+1]) / 2f
                    val paintToUse = Paint(bodyPaint).apply {
                        textSize = 7.5f
                        textAlign = Paint.Align.CENTER
                    }

                    val valStr = when (c) {
                        0 -> row.sec
                        1 -> row.total.toString()
                        2 -> row.promoted.toString()
                        3 -> String.format(Locale.ROOT, "%.2f%%", row.passPercent)
                        4 -> String.format(Locale.ROOT, "%.2f%%", row.overallPassPercent)
                        5 -> row.lowCount.toString()
                        6 -> row.avgCount.toString()
                        7 -> row.highCount.toString()
                        8 -> row.oneB.toString()
                        9 -> row.twoB.toString()
                        10 -> row.moreB.toString()
                        11 -> row.intBacks.toString()
                        else -> ""
                    }

                    // Aesthetic Colors and Typefaces as per design specifications
                    if (c == 0) {
                        paintToUse.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    } else if (c == 3 || c == 4) {
                        paintToUse.color = Color.parseColor("#15803D") // bold green
                        paintToUse.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    } else if (c == 7) {
                        paintToUse.color = Color.parseColor("#15803D") // green
                        paintToUse.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    } else if (c in 8..11) {
                        val backVal = valStr.toIntOrNull() ?: 0
                        if (backVal > 0) {
                            paintToUse.color = Color.parseColor("#D97706") // bold amber
                            paintToUse.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                        } else {
                            paintToUse.color = Color.parseColor("#94A3B8") // Slate Gray
                        }
                    } else if (c == 5) {
                        val lowVal = valStr.toIntOrNull() ?: 0
                        if (lowVal > 0) {
                            paintToUse.color = Color.parseColor("#CD1A1A") // soft red
                            paintToUse.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                        } else {
                            paintToUse.color = Color.parseColor("#94A3B8")
                        }
                    }

                    canvas1.drawText(valStr, centerCol, yPos + 12f, paintToUse)
                }
                yPos += secHeight
            }

            // Draw Vertical grid borders for Section Summary
            for (c in 0..12) {
                canvas1.drawLine(secCols[c], 165f, secCols[c], yPos, gridLinePaint)
            }

            yPos += 25f

            // II. Subject-wise Performance Analysis
            canvas1.drawText("Subject-wise Performance Analysis", 30f, yPos, sectionHeaderPaint)
            canvas1.drawText("Subject-level performance by section", 30f, yPos + 13f, italicSubtitlePaint)

            yPos += 28f
            val subjHeaders = listOf(
                "Subject Name", "Sec", "Faculty", "Total", "Passed", "% Result", "Overall % Pass", 
                "<40%", "40% to 75%", ">75%", "Highest", "Max", "Average", "Back Log"
            )

            // Helper to draw Subject Table Header Row
            fun drawSubjectTableHeader(canvas: Canvas, yStart: Float) {
                canvas.drawRect(subjCols[0], yStart, subjCols[14], yStart + 22f, headerBgPaint)
                for (c in 0..13) {
                    val centerCol = (subjCols[c] + subjCols[c+1]) / 2f
                    val txtPaint = Paint(bodyBoldPaint).apply {
                        textSize = 6.8f
                        textAlign = Paint.Align.CENTER
                        color = Color.parseColor("#0F172A")
                    }
                    
                    // Wrap long headers slightly to fit nicely
                    val headerText = subjHeaders[c]
                    if (headerText == "Overall % Pass") {
                        canvas.drawText("Overall %", centerCol, yStart + 9f, txtPaint)
                        canvas.drawText("Pass", centerCol, yStart + 18f, txtPaint)
                    } else if (headerText == "Subject Name") {
                        txtPaint.textAlign = Paint.Align.LEFT
                        canvas.drawText("Subject Name", subjCols[0] + 5f, yStart + 14f, txtPaint)
                    } else if (headerText == "40% to 75%") {
                        canvas.drawText("40% to", centerCol, yStart + 9f, txtPaint)
                        canvas.drawText("75%", centerCol, yStart + 18f, txtPaint)
                    } else {
                        canvas.drawText(headerText, centerCol, yStart + 14f, txtPaint)
                    }
                }
                canvas.drawRect(subjCols[0], yStart, subjCols[14], yStart + 22f, gridLinePaint)
            }

            // Draw Subject Headers on Page 1
            val subjTableStartPage1Y = yPos
            drawSubjectTableHeader(canvas1, yPos)
            yPos += 22f

            val rowHeight = 32f
            val maxDrawY = pageHeight - 100f

            // Pagination tracking
            var activeCanvas = canvas1
            var activePage = page1
            var pageNumber = 1
            var tableVerticalLinesStart = subjTableStartPage1Y

            for (row in subjectRows) {
                // Check overflow
                if (yPos + rowHeight > maxDrawY) {
                    // Draw vertical grid lines for the finished page block
                    for (c in 0..14) {
                        activeCanvas.drawLine(subjCols[c], tableVerticalLinesStart, subjCols[c], yPos, gridLinePaint)
                    }

                    // Draw Footer and commit current page
                    drawPageFooter(activeCanvas, pageNumber)
                    pdfDocument.finishPage(activePage)

                    // Start Next Page dynamically
                    val nextPageNum = pageNumber + 1
                    val nextPageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, nextPageNum).create()
                    val nextPage = pdfDocument.startPage(nextPageInfo)
                    
                    activePage = nextPage
                    activeCanvas = nextPage.canvas
                    pageNumber = nextPageNum
                    
                    // Reset table bounds on new page
                    yPos = 40f
                    tableVerticalLinesStart = yPos
                    drawSubjectTableHeader(activeCanvas, yPos)
                    yPos += 22f
                }

                // Draw single row content
                activeCanvas.drawRect(subjCols[0], yPos, subjCols[14], yPos + rowHeight, gridLinePaint)

                // Col 0: Multi-line Subject Name with embedded Code
                val subLines = getSubjectNameLines(row.subjectCode, row.subjectName)
                var textDeltaY = yPos + 8.5f
                val namePaint = Paint(bodyBoldPaint).apply {
                    textSize = 6f
                    color = Color.parseColor("#0F172A")
                }
                for (line in subLines) {
                    activeCanvas.drawText(line, subjCols[0] + 5f, textDeltaY, namePaint)
                    textDeltaY += 7.5f
                }

                // Col 1: Section Letter - Centered
                val secCenterCol = (subjCols[1] + subjCols[2]) / 2f
                activeCanvas.drawText(
                    row.section,
                    secCenterCol,
                    yPos + 18f,
                    Paint(bodyBoldPaint).apply {
                        textSize = 7.5f
                        color = Color.parseColor("#334155")
                        textAlign = Paint.Align.CENTER
                    }
                )

                // Col 2: Multi-line wrapped Faculty
                val facLines = getFacultyLines(row.faculty)
                var facDeltaY = yPos + if (facLines.size == 1) 18f else 13f
                val facPaint = Paint(bodyPaint).apply {
                    textSize = 6.2f
                    color = Color.parseColor("#334155")
                    textAlign = Paint.Align.CENTER
                }
                for (line in facLines) {
                    activeCanvas.drawText(line, (subjCols[2] + subjCols[3]) / 2f, facDeltaY, facPaint)
                    facDeltaY += 7.5f
                }

                // Columns 3 to 13: Numeric data cells
                for (c in 3..13) {
                    val centerCol = (subjCols[c] + subjCols[c+1]) / 2f
                    val numPaint = Paint(bodyPaint).apply {
                        textSize = 7f
                        textAlign = Paint.Align.CENTER
                    }

                    val numericValStr = when (c) {
                        3 -> row.total.toString()
                        4 -> row.passed.toString()
                        5 -> String.format(Locale.ROOT, "%.2f%%", row.passPercent)
                        6 -> String.format(Locale.ROOT, "%.2f%%", row.overallPassPercent)
                        7 -> row.lowPerf.toString()
                        8 -> row.avgPerf.toString()
                        9 -> row.highPerf.toString()
                        10 -> String.format(Locale.ROOT, "%.0f", row.highest)
                        11 -> String.format(Locale.ROOT, "%.0f", row.maxMark)
                        12 -> String.format(Locale.ROOT, "%.2f", row.average)
                        13 -> row.backlog.toString()
                        else -> ""
                    }

                    // Precise visual colors according to Material 3 UX guidelines
                    if (c == 5 || c == 6) {
                        numPaint.color = Color.parseColor("#15803D") // bold success green
                        numPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    } else if (c == 9) {
                        numPaint.color = Color.parseColor("#15803D") // success green for >75% achievements
                        numPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    } else if (c == 13) {
                        val valInt = numericValStr.toIntOrNull() ?: 0
                        if (valInt > 0) {
                            numPaint.color = Color.parseColor("#D97706") // amber orange for backlogs
                            numPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                        } else {
                            numPaint.color = Color.parseColor("#94A3B8") // light slate for 0 status
                        }
                    } else if (c == 7) {
                        val valInt = numericValStr.toIntOrNull() ?: 0
                        if (valInt > 0) {
                            numPaint.color = Color.parseColor("#CD1A1A") // soft error red for fails
                            numPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                        } else {
                            numPaint.color = Color.parseColor("#94A3B8")
                        }
                    } else if (c == 8) {
                        val valInt = numericValStr.toIntOrNull() ?: 0
                        if (valInt > 0) {
                            numPaint.color = Color.parseColor("#D97706") // warning amber for average bounds
                            numPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                        } else {
                            numPaint.color = Color.parseColor("#94A3B8")
                        }
                    }

                    activeCanvas.drawText(numericValStr, centerCol, yPos + 18f, numPaint)
                }

                yPos += rowHeight
            }

            // Draw final vertical lines for the current page block
            for (c in 0..14) {
                activeCanvas.drawLine(subjCols[c], tableVerticalLinesStart, subjCols[c], yPos, gridLinePaint)
            }

            // Close last open page
            drawPageFooter(activeCanvas, pageNumber)
            pdfDocument.finishPage(activePage)

            // Write content to cached file descriptor out
            val outputDir = File(context.cacheDir, "reports")
            if (!outputDir.exists()) {
                outputDir.mkdirs()
            }
            val file = File(outputDir, "NIET_Result_Analysis_Report.pdf")

            val fos = FileOutputStream(file)
            pdfDocument.writeTo(fos)
            pdfDocument.close()
            fos.close()
            Log.i(TAG, "Successfully exported PDF academic report file: ${file.absolutePath}")
            return FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to generate or export PDF academic report file", e)
            try {
                pdfDocument.close()
            } catch (closeEx: Throwable) {
                // Ignore
            }
            return null
        }
    }
}
