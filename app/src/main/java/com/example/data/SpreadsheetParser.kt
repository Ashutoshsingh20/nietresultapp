package com.example.data

import android.content.Context
import android.net.Uri
import org.apache.poi.ss.usermodel.Cell
import org.apache.poi.ss.usermodel.CellType
import org.apache.poi.ss.usermodel.WorkbookFactory
import org.apache.poi.ss.util.CellRangeAddress
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader

data class ParsedSheet(
    val fileName: String,
    val headers: List<String>,
    val rows: List<Map<String, String>>
)

object SpreadsheetParser {

    fun parse(context: Context, uri: Uri, isResults: Boolean = false): ParsedSheet {
        val contentResolver = context.contentResolver
        val fileName = getFileName(context, uri)
        val inputStream = contentResolver.openInputStream(uri) ?: throw Exception("Could not open file input stream")

        return try {
            if (fileName.endsWith(".csv", ignoreCase = true)) {
                parseCsv(inputStream, fileName)
            } else {
                parseExcel(inputStream, fileName, isResults)
            }
        } catch (e: Exception) {
            // Log error or fallback
            // Try CSV parser as raw fallback if excel fails
            try {
                val fallbackStream = contentResolver.openInputStream(uri) ?: throw e
                parseCsv(fallbackStream, fileName)
            } catch (fallbackEx: Exception) {
                throw Exception("Failed to parse $fileName: ${e.message}", e)
            }
        }
    }

    private fun getFileName(context: Context, uri: Uri): String {
        var name = "uploaded_file.xlsx"
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (index != -1) {
                    name = cursor.getString(index)
                }
            }
        }
        return name
    }

    private fun parseCsv(inputStream: InputStream, fileName: String): ParsedSheet {
        val reader = BufferedReader(InputStreamReader(inputStream))
        val rows = mutableListOf<Map<String, String>>()
        var headers = emptyList<String>()

        reader.use { br ->
            var line = br.readLine()
            if (line != null) {
                headers = parseCsvLine(line)
            }

            while (br.readLine().also { line = it } != null) {
                val cells = parseCsvLine(line!!)
                if (cells.isNotEmpty() && headers.isNotEmpty()) {
                    val rowMap = mutableMapOf<String, String>()
                    headers.forEachIndexed { index, header ->
                        val value = cells.getOrNull(index) ?: ""
                        rowMap[header] = value
                    }
                    rows.add(rowMap)
                }
            }
        }
        return ParsedSheet(fileName, headers, rows)
    }

    private fun parseCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            if (c == '\"') {
                inQuotes = !inQuotes
            } else if (c == ',' && !inQuotes) {
                result.add(current.toString().trim().removeSurrounding("\""))
                current.setLength(0)
            } else {
                current.append(c)
            }
            i++
        }
        result.add(current.toString().trim().removeSurrounding("\""))
        return result
    }

    private fun parseExcel(inputStream: InputStream, fileName: String, isResults: Boolean): ParsedSheet {
        val workbook = WorkbookFactory.create(inputStream)
        val sheet = workbook.getSheetAt(0)
        val evaluator = workbook.creationHelper.createFormulaEvaluator()

        if (isResults) {
            val wideSheet = try {
                tryTransformWideToLong(sheet, evaluator, fileName)
            } catch (e: Exception) {
                null
            }
            if (wideSheet != null) {
                workbook.close()
                return wideSheet
            }
        }

        val headerRow = sheet.getRow(sheet.firstRowNum) ?: throw Exception("Spreadsheet is empty")
        
        val headers = mutableListOf<String>()
        for (colIdx in headerRow.firstCellNum until headerRow.lastCellNum) {
            val cell = headerRow.getCell(colIdx)
            val headerVal = getCellValueAsString(cell, evaluator).trim()
            if (headerVal.isNotEmpty()) {
                headers.add(headerVal)
            } else {
                headers.add("Column_${colIdx}")
            }
        }

        val rows = mutableListOf<Map<String, String>>()
        for (rowIndex in (sheet.firstRowNum + 1)..sheet.lastRowNum) {
            val row = sheet.getRow(rowIndex) ?: continue
            val rowMap = mutableMapOf<String, String>()
            var hasData = false
            
            headers.forEachIndexed { colIdx, header ->
                val cell = row.getCell(colIdx)
                val cellValue = getCellValueAsString(cell, evaluator)
                if (cellValue.isNotEmpty()) {
                    hasData = true
                }
                rowMap[header] = cellValue
            }
            if (hasData) {
                rows.add(rowMap)
            }
        }
        workbook.close()
        return ParsedSheet(fileName, headers, rows)
    }

    private fun tryTransformWideToLong(
        sheet: org.apache.poi.ss.usermodel.Sheet,
        evaluator: org.apache.poi.ss.usermodel.FormulaEvaluator,
        fileName: String
    ): ParsedSheet? {
        val numRows = sheet.physicalNumberOfRows
        if (numRows < 2) return null

        var studentIdColIdx = -1
        var studentNameColIdx = -1

        val scanLimitRow = Math.min(15, sheet.lastRowNum + 1)
        var maxCols = 0
        for (r in 0 until scanLimitRow) {
            val row = sheet.getRow(r) ?: continue
            if (row.lastCellNum > maxCols) {
                maxCols = row.lastCellNum.toInt()
            }
        }

        // 1. Locate student ID and name column indices across all scan headers
        for (c in 0 until maxCols) {
            for (r in 0 until scanLimitRow) {
                val row = sheet.getRow(r) ?: continue
                val cell = row.getCell(c)
                val valStr = getCellValueAsString(cell, evaluator).trim()
                if (studentIdColIdx == -1 && isStudentIdCandidate(valStr)) {
                    studentIdColIdx = c
                }
                if (studentNameColIdx == -1 && isNameCandidate(valStr)) {
                    studentNameColIdx = c
                }
            }
        }

        if (studentIdColIdx == -1) {
            // Cannot find a student ID (Roll No) column
            return null
        }

        // 2. Locate Data Labels Row Index (e.g. contains "Maximum marks" / "Obtained marks")
        var labelsRowIndex = -1
        for (r in 0 until scanLimitRow) {
            val row = sheet.getRow(r) ?: continue
            var obtainedCount = 0
            var maximumCount = 0
            for (c in 0 until row.lastCellNum) {
                val valStr = getCellValueAsString(row.getCell(c), evaluator).trim().lowercase()
                if (valStr.contains("obtained") || valStr.contains("obt") || valStr == "ob") {
                    obtainedCount++
                }
                if (valStr.contains("maximum") || valStr.contains("max")) {
                    maximumCount++
                }
            }
            if (obtainedCount >= 2 && maximumCount >= 2) {
                labelsRowIndex = r
                break
            }
        }

        if (labelsRowIndex == -1) {
            // Cannot locate data labels row (such as Max / Obt marks)
            return null
        }

        // 3. Locate Subject Code Row and Name Row indices
        var codeRowIndex = -1
        var nameRowIndex = -1

        if (labelsRowIndex >= 2) {
            val rowMinus2 = labelsRowIndex - 2
            val rowMinus3 = labelsRowIndex - 3

            var rowMinus2CodeCount = 0
            var rowMinus3CodeCount = 0

            val checkRow2 = sheet.getRow(rowMinus2)
            if (checkRow2 != null) {
                for (c in 0 until checkRow2.lastCellNum) {
                    val valStr = getMergedCellValue(sheet, rowMinus2, c, evaluator)
                    if (isSubjectCode(valStr)) {
                        rowMinus2CodeCount++
                    }
                }
            }

            if (rowMinus3 >= 0) {
                val checkRow3 = sheet.getRow(rowMinus3)
                if (checkRow3 != null) {
                    for (c in 0 until checkRow3.lastCellNum) {
                        val valStr = getMergedCellValue(sheet, rowMinus3, c, evaluator)
                        if (isSubjectCode(valStr)) {
                            rowMinus3CodeCount++
                        }
                    }
                }
            }

            if (rowMinus3CodeCount > rowMinus2CodeCount) {
                codeRowIndex = rowMinus3
                nameRowIndex = rowMinus2
            } else {
                codeRowIndex = rowMinus2
                nameRowIndex = if (rowMinus3 >= 0) rowMinus3 else rowMinus2
            }
        } else if (labelsRowIndex == 1) {
            codeRowIndex = 0
            nameRowIndex = 0
        }

        if (codeRowIndex == -1) {
            return null
        }

        val detailHeaderRow = sheet.getRow(labelsRowIndex) ?: return null
        val maxColIdx = detailHeaderRow.lastCellNum - 1

        // 4. Identify horizontal subject blocks
        val subjectBlocks = mutableListOf<SubjectBlock>()
        val ignoredHeaders = setOf(
            "course", "branch", "grand total", "sgpa", "cgpa",
            "ygpa", "semester wise result status", "annual result status",
            "remarks", "result", "status", "signature"
        )

        var colIdx = 0
        while (colIdx <= maxColIdx) {
            if (colIdx == studentIdColIdx || colIdx == studentNameColIdx) {
                colIdx++
                continue
            }

            val codeVal = getMergedCellValue(sheet, codeRowIndex, colIdx, evaluator)
            if (codeVal.isNotEmpty() && isSubjectCode(codeVal) && !ignoredHeaders.contains(codeVal.lowercase())) {
                val firstCol = colIdx
                var lastCol = firstCol
                
                // Get the end of this subject's merged range at codeRowIndex
                val mergedRange = getMergedColumnRange(sheet, codeRowIndex, colIdx)
                if (mergedRange.last > lastCol) {
                    lastCol = mergedRange.last
                }
                
                // Also scan forward to find the actual width of this subject block by checking when the next subject starts
                var scanCol = colIdx + 1
                while (scanCol <= maxColIdx) {
                    val rawVal = getCellValueAsString(sheet.getRow(codeRowIndex)?.getCell(scanCol), evaluator).trim()
                    if (rawVal.isNotEmpty()) {
                        if (isSubjectCode(rawVal) && rawVal != codeVal) {
                            break
                        }
                        if (ignoredHeaders.contains(rawVal.lowercase())) {
                            break
                        }
                    }
                    if (scanCol == studentIdColIdx || scanCol == studentNameColIdx) {
                        break
                    }
                    lastCol = scanCol
                    scanCol++
                }

                // Now classify each column within firstCol..lastCol to map sub-column components
                var internalMaxIdx = -1
                var internalMarksIdx = -1
                var externalMaxIdx = -1
                var externalMarksIdx = -1
                var totalMaxIdx = -1
                var totalMarksIdx = -1

                for (c in firstCol..lastCol) {
                    val labelType = getCellValueAsString(detailHeaderRow.getCell(c), evaluator).lowercase()
                    val labelComp = if (labelsRowIndex - 1 >= 0) {
                        getMergedCellValue(sheet, labelsRowIndex - 1, c, evaluator).lowercase()
                    } else ""

                    val isMax = labelType.contains("max") || labelType.contains("limit") || labelType.contains("full") ||
                                labelComp.contains("max") || labelComp.contains("limit") || labelComp.contains("full")
                    
                    val isObt = labelType.contains("obtained") || labelType.contains("obt") || labelType.contains("ob") ||
                                labelType.contains("marks") || labelType == "m" || labelType.contains("mark") || labelType.contains("sec") ||
                                labelComp.contains("obtained") || labelComp.contains("obt") || labelComp.contains("ob") ||
                                labelComp.contains("marks") || labelComp.contains("sec") || labelComp.contains("mark")

                    val hasIntWord = { s: String ->
                        s.contains("internal") || s.contains("int") || s.contains("sess") ||
                        s.contains("ia") || s.contains("class") || s.contains("mid") ||
                        s.contains("term") || s.contains("unit") || s.contains("test") ||
                        s.contains("quiz") || s.contains("assign") || s.contains("ca") ||
                        s.contains("coll") || s.contains("inst") || s.contains("period")
                    }
                    
                    val hasExtWord = { s: String ->
                        s.contains("external") || s.contains("ext") || s.contains("end") ||
                        s.contains("ese") || s.contains("univ") || s.contains("theory") ||
                        s.contains("sem") || s.contains("exam") || s.contains("written") ||
                        s.contains("board") || s.contains("main") || s.contains("publ")
                    }
                    
                    val hasTotWord = { s: String ->
                        s.contains("total") || s.contains("tot") || s.contains("grand") || s.contains("final") || s.contains("sum")
                    }

                    val isInternal = hasIntWord(labelComp) || hasIntWord(labelType)
                    val isExternal = hasExtWord(labelComp) || hasExtWord(labelType)
                    val isTotal = hasTotWord(labelComp) || hasTotWord(labelType)

                    if (isInternal) {
                        if (isMax) {
                            internalMaxIdx = c
                        } else if (isObt || internalMarksIdx == -1) {
                            internalMarksIdx = c
                        }
                    } else if (isExternal) {
                        if (isMax) {
                            externalMaxIdx = c
                        } else if (isObt || externalMarksIdx == -1) {
                            externalMarksIdx = c
                        }
                    } else if (isTotal) {
                        if (isMax) {
                            totalMaxIdx = c
                        } else if (isObt || totalMarksIdx == -1) {
                            totalMarksIdx = c
                        }
                    }
                }

                // Fallback to sequential index positions under this block if classifications were incomplete
                val blockWidth = lastCol - firstCol + 1
                if (blockWidth == 6) {
                    if (internalMaxIdx == -1) internalMaxIdx = firstCol + 0
                    if (internalMarksIdx == -1) internalMarksIdx = firstCol + 1
                    if (externalMaxIdx == -1) externalMaxIdx = firstCol + 2
                    if (externalMarksIdx == -1) externalMarksIdx = firstCol + 3
                    if (totalMaxIdx == -1) totalMaxIdx = firstCol + 4
                    if (totalMarksIdx == -1) totalMarksIdx = firstCol + 5
                } else if (blockWidth == 4) {
                    if (internalMaxIdx == -1) internalMaxIdx = firstCol + 0
                    if (internalMarksIdx == -1) internalMarksIdx = firstCol + 1
                    if (externalMaxIdx == -1) externalMaxIdx = firstCol + 2
                    if (externalMarksIdx == -1) externalMarksIdx = firstCol + 3
                } else if (blockWidth == 3) {
                    if (internalMarksIdx == -1) internalMarksIdx = firstCol + 0
                    if (externalMarksIdx == -1) externalMarksIdx = firstCol + 1
                    if (totalMarksIdx == -1) totalMarksIdx = firstCol + 2
                } else {
                    var idx = firstCol
                    if (internalMaxIdx == -1 && idx <= lastCol) internalMaxIdx = idx++
                    if (internalMarksIdx == -1 && idx <= lastCol) internalMarksIdx = idx++
                    if (externalMaxIdx == -1 && idx <= lastCol) externalMaxIdx = idx++
                    if (externalMarksIdx == -1 && idx <= lastCol) externalMarksIdx = idx++
                    if (totalMaxIdx == -1 && idx <= lastCol) totalMaxIdx = idx++
                    if (totalMarksIdx == -1 && idx <= lastCol) totalMarksIdx = idx++
                }

                val block = SubjectBlock(
                    code = codeVal,
                    name = getMergedCellValue(sheet, nameRowIndex, firstCol, evaluator),
                    internalMaxIdx = internalMaxIdx,
                    internalMarksIdx = internalMarksIdx,
                    externalMaxIdx = externalMaxIdx,
                    externalMarksIdx = externalMarksIdx,
                    totalMaxIdx = totalMaxIdx,
                    totalMarksIdx = totalMarksIdx
                )
                subjectBlocks.add(block)
                colIdx = lastCol + 1
            } else {
                colIdx++
            }
        }

        if (subjectBlocks.isEmpty()) {
            return null
        }

        // Get optional remarks column index
        var remarksColIdx = -1
        for (c in 0 until detailHeaderRow.lastCellNum) {
            val h = getCellValueAsString(detailHeaderRow.getCell(c), evaluator).trim().lowercase()
            if (h.contains("remark") || h == "result" || h == "status") {
                remarksColIdx = c
            }
        }

        // Generate flattened Long data rows
        val longRows = mutableListOf<Map<String, String>>()
        val startDataRowIndex = labelsRowIndex + 1

        for (r in startDataRowIndex..sheet.lastRowNum) {
            val row = sheet.getRow(r) ?: continue
            val sId = getMergedCellValue(sheet, r, studentIdColIdx, evaluator)
            if (sId.isEmpty() || isStudentIdCandidate(sId) || isResultAnalysisOrStatsRow(sId) || sId.lowercase().contains("roll") || sId.lowercase().contains("max") || sId.lowercase().contains("total")) continue

            val sName = if (studentNameColIdx != -1) getMergedCellValue(sheet, r, studentNameColIdx, evaluator) else ""
            val remarksVal = if (remarksColIdx != -1) getMergedCellValue(sheet, r, remarksColIdx, evaluator) else "PASS"

            for (sub in subjectBlocks) {
                val intStr = if (sub.internalMarksIdx != -1) getCellValueAsString(row.getCell(sub.internalMarksIdx), evaluator) else ""
                val intMaxStr = if (sub.internalMaxIdx != -1) getCellValueAsString(row.getCell(sub.internalMaxIdx), evaluator) else ""
                val extStr = if (sub.externalMarksIdx != -1) getCellValueAsString(row.getCell(sub.externalMarksIdx), evaluator) else ""
                val extMaxStr = if (sub.externalMaxIdx != -1) getCellValueAsString(row.getCell(sub.externalMaxIdx), evaluator) else ""
                val totStr = if (sub.totalMarksIdx != -1) getCellValueAsString(row.getCell(sub.totalMarksIdx), evaluator) else ""
                val totMaxStr = if (sub.totalMaxIdx != -1) getCellValueAsString(row.getCell(sub.totalMaxIdx), evaluator) else ""

                var intMarks = parseNumericCell(intStr)
                var intMax = parseNumericCell(intMaxStr)
                var extMarks = parseNumericCell(extStr)
                var extMax = parseNumericCell(extMaxStr)
                var totMarks = parseNumericCell(totStr)
                var totMax = parseNumericCell(totMaxStr)

                // Skip subject if absolutely no marks entered
                if (intMarks == null && extMarks == null && totMarks == null) {
                    continue
                }

                // Determine layout clues from the subject block definition to avoid incorrect default assumptions
                val isInternalOnly = (sub.externalMarksIdx == -1 && sub.externalMaxIdx == -1 && sub.totalMarksIdx == -1 && sub.totalMaxIdx == -1)
                val isExternalOnly = (sub.internalMarksIdx == -1 && sub.internalMaxIdx == -1 && sub.totalMarksIdx == -1 && sub.totalMaxIdx == -1)

                // Apply derivation formulas
                if (extMarks == null && totMarks != null && intMarks != null) {
                    extMarks = Math.max(0.0, totMarks - intMarks)
                }
                if (extMax == null && totMax != null && intMax != null) {
                    extMax = Math.max(0.0, totMax - intMax)
                }
                if (totMarks == null) {
                    totMarks = (intMarks ?: 0.0) + (extMarks ?: 0.0)
                }
                if (totMax == null) {
                    val fallbackIntMax = if (isExternalOnly) 0.0 else (intMax ?: 50.0)
                    val fallbackExtMax = if (isInternalOnly) 0.0 else (extMax ?: 100.0)
                    totMax = fallbackIntMax + fallbackExtMax
                }

                // Set default fallbacks for missing component fields
                if (intMarks == null) intMarks = 0.0
                if (intMax == null) {
                    intMax = if (isExternalOnly) 0.0 else 50.0
                }
                if (extMarks == null) extMarks = 0.0
                if (extMax == null) {
                    extMax = if (isInternalOnly) 0.0 else 100.0
                }

                val record = mapOf(
                    "Student ID" to sId,
                    "Name" to sName,
                    "Subject" to sub.code,
                    "Internal Marks" to intMarks.toString(),
                    "External Marks" to extMarks.toString(),
                    "Max Internal" to intMax.toString(),
                    "Max External" to extMax.toString(),
                    "Remarks" to remarksVal
                )
                longRows.add(record)
            }
        }

        val resultHeaders = listOf("Student ID", "Name", "Subject", "Internal Marks", "External Marks", "Max Internal", "Max External", "Remarks")
        return ParsedSheet(fileName, resultHeaders, longRows)
    }

    private fun getMergedCellValue(
        sheet: org.apache.poi.ss.usermodel.Sheet,
        rowIdx: Int,
        colIdx: Int,
        evaluator: org.apache.poi.ss.usermodel.FormulaEvaluator
    ): String {
        val row = sheet.getRow(rowIdx) ?: return ""
        val cell = row.getCell(colIdx)

        val numMerged = sheet.numMergedRegions
        for (i in 0 until numMerged) {
            val region = sheet.getMergedRegion(i)
            if (region.isInRange(rowIdx, colIdx)) {
                val firstRow = sheet.getRow(region.firstRow) ?: continue
                val firstCell = firstRow.getCell(region.firstColumn)
                return getCellValueAsString(firstCell, evaluator).trim()
            }
        }
        return getCellValueAsString(cell, evaluator).trim()
    }

    private fun getMergedColumnRange(
        sheet: org.apache.poi.ss.usermodel.Sheet,
        rowIdx: Int,
        colIdx: Int
    ): IntRange {
        val numMerged = sheet.numMergedRegions
        for (i in 0 until numMerged) {
            val region = sheet.getMergedRegion(i)
            if (region.isInRange(rowIdx, colIdx)) {
                return region.firstColumn..region.lastColumn
            }
        }
        return colIdx..colIdx
    }

    private fun isStudentIdCandidate(s: String): Boolean {
        val clean = s.trim().lowercase()
        if (clean.contains("roll no") || clean.contains("rollno") || clean.contains("enrol") || clean.contains("regis") || clean.contains("student id") || clean.contains("univ roll")) {
            return true
        }
        val rx = "^(roll|student|enrollment|registration|admission|usn|id|regno)\\s*(no|number|id)?$".toRegex(RegexOption.IGNORE_CASE)
        return rx.matches(clean)
    }

    private fun isResultAnalysisOrStatsRow(s: String): Boolean {
        val clean = s.trim().lowercase()
        return clean.contains("result analysis") ||
                clean.contains("no. of") ||
                clean.contains("no of") ||
                clean.contains("pass percentage") ||
                clean.contains("ufm") ||
                clean.contains("average") ||
                clean.contains("maximum") ||
                clean.contains("minimum") ||
                clean.contains("grade") ||
                clean.contains("appeared") ||
                clean.contains("failed") ||
                clean.contains("passed") ||
                clean.contains("absent") ||
                clean.contains("registered") ||
                clean.contains("total students")
    }

    private fun isNameCandidate(s: String): Boolean {
        val clean = s.trim().lowercase()
        if (clean.contains("student name") || clean.contains("candidate name") || clean.contains("full name") || clean == "name" || clean.contains("name of student")) {
            return true
        }
        val rx = "^(name|student\\s*name|candidate\\s*name|full\\s*name)$".toRegex(RegexOption.IGNORE_CASE)
        return rx.matches(clean)
    }

    private fun isSubjectCode(s: String): Boolean {
        val clean = s.trim().uppercase()
        if (clean.isEmpty()) return false
        val rx = "^[A-Z]{1,5}\\d{2,4}[A-Z0-9]*$".toRegex()
        return rx.matches(clean) || (clean.length in 3..10 && clean.any { it.isLetter() } && clean.any { it.isDigit() })
    }

    private fun parseNumericCell(cellValue: String): Double? {
        val clean = cellValue.trim().lowercase()
        if (clean.isEmpty() || clean == "-" || clean == "--" || clean == "na" || clean == "n/a") return null
        return clean.toDoubleOrNull()
    }

    data class SubjectBlock(
        val code: String,
        val name: String,
        var internalMaxIdx: Int = -1,
        var internalMarksIdx: Int = -1,
        var externalMaxIdx: Int = -1,
        var externalMarksIdx: Int = -1,
        var totalMaxIdx: Int = -1,
        var totalMarksIdx: Int = -1
    )

    private fun getCellValueAsString(cell: Cell?, evaluator: org.apache.poi.ss.usermodel.FormulaEvaluator): String {
        if (cell == null) return ""
        return when (cell.cellType) {
            CellType.STRING -> cell.stringCellValue.trim()
            CellType.NUMERIC -> {
                val num = cell.numericCellValue
                if (num == num.toLong().toDouble()) {
                    num.toLong().toString()
                } else {
                    num.toString()
                }
            }
            CellType.BOOLEAN -> cell.booleanCellValue.toString()
            CellType.FORMULA -> {
                try {
                    val value = evaluator.evaluate(cell)
                    when (value?.cellType) {
                        CellType.STRING -> value.stringValue.trim()
                        CellType.NUMERIC -> {
                            val num = value.numberValue
                            if (num == num.toLong().toDouble()) num.toLong().toString() else num.toString()
                        }
                        CellType.BOOLEAN -> value.booleanValue.toString()
                        else -> ""
                    }
                } catch (e: Exception) {
                    try {
                        cell.stringCellValue.trim()
                    } catch (ex: Exception) {
                        cell.toString().trim()
                    }
                }
            }
            else -> cell.toString().trim()
        }
    }
}
