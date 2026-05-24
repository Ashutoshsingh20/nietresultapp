package com.example.data

import java.util.Locale

object AnalyticsEngine {

    fun process(
        studentRows: List<Map<String, String>>,
        facultyRows: List<Map<String, String>>,
        resultRows: List<Map<String, String>>,
        studentMap: Map<String, String>,
        facultyMap: Map<String, String>,
        resultMap: Map<String, String>,
        lowThreshold: Double = 40.0,
        highThreshold: Double = 75.0,
        internalPassingPercent: Double = 40.0,
        externalPassingPercent: Double = 40.0,
        displayMode: String = "percentage",
        cgpaScale: String = "10",
        customMaxCgpa: Double = 10.0,
        subjectSpecificPassingPercent: Map<String, Double> = emptyMap()
    ): AnalyticsSummary {

        // 1. Map Student Rows
        val stdIdCol = studentMap["student_id"] ?: ""
        val stdNameCol = studentMap["name"] ?: ""
        val stdBranchCol = studentMap["branch"] ?: ""
        val stdSecCol = studentMap["section"] ?: ""
        val stdYrCol = studentMap["year"] ?: ""
        val stdSemCol = studentMap["semester"] ?: ""

        val students = studentRows.mapNotNull { row ->
            val id = row[stdIdCol]?.trim() ?: ""
            if (id.isEmpty()) return@mapNotNull null
            Student(
                studentId = id,
                name = row[stdNameCol]?.trim() ?: "Unknown Student",
                branch = row[stdBranchCol]?.trim()?.uppercase(Locale.ROOT) ?: "CS",
                section = row[stdSecCol]?.trim()?.uppercase(Locale.ROOT) ?: "A",
                year = row[stdYrCol]?.trim() ?: "3",
                semester = row[stdSemCol]?.trim() ?: "5"
            )
        }.associateBy { it.studentId }

        // 2. Map Faculty Rows
        val facIdCol = facultyMap["faculty_id"] ?: ""
        val facNameCol = facultyMap["name"] ?: ""
        val facSubCol = facultyMap["subject"] ?: ""
        val facBranchCol = facultyMap["branch"] ?: ""
        val facSecCol = facultyMap["section"] ?: ""

        val faculties = facultyRows.mapNotNull { row ->
            val id = row[facIdCol]?.trim() ?: ""
            if (id.isEmpty()) return@mapNotNull null
            Faculty(
                facultyId = id,
                name = row[facNameCol]?.trim() ?: "Unknown Faculty",
                subject = row[facSubCol]?.trim()?.uppercase(Locale.ROOT) ?: "",
                branch = row[facBranchCol]?.trim()?.uppercase(Locale.ROOT) ?: "",
                section = row[facSecCol]?.trim()?.uppercase(Locale.ROOT) ?: ""
            )
        }

        // 3. Map Result Rows
        val resStdIdCol = resultMap["student_id"] ?: ""
        val resSubCol = resultMap["subject"] ?: ""
        val resIntCol = resultMap["internal_marks"] ?: ""
        val resExtCol = resultMap["external_marks"] ?: ""
        val resMaxIntCol = resultMap["max_internal"] ?: ""
        val resMaxExtCol = resultMap["max_external"] ?: ""

        val resultRecords = resultRows.mapNotNull { row ->
            val stdId = row[resStdIdCol]?.trim() ?: ""
            val sub = row[resSubCol]?.trim()?.uppercase(Locale.ROOT) ?: ""
            if (stdId.isEmpty() || sub.isEmpty()) return@mapNotNull null

            val internal = row[resIntCol]?.toDoubleOrNull() ?: 0.0
            val external = row[resExtCol]?.toDoubleOrNull() ?: 0.0
            
            var maxInt = row[resMaxIntCol]?.toDoubleOrNull() ?: 50.0
            if (maxInt < 0.0) maxInt = 50.0

            var maxExt = row[resMaxExtCol]?.toDoubleOrNull() ?: 100.0
            if (maxExt < 0.0) maxExt = 100.0

            val remarksValue = row["Remarks"]
                ?: row["remarks"]
                ?: row["REMARKS"]
                ?: row[resultMap["remarks"] ?: ""]
                ?: ""

            ResultRecord(
                studentId = stdId,
                subject = sub,
                internalMarks = internal,
                externalMarks = external,
                maxInternal = maxInt,
                maxExternal = maxExt,
                remarks = remarksValue
            )
        }

        // Group results by Student ID
        val resultsByStudent = resultRecords.groupBy { it.studentId }

        // Compile Student performance
        val studentList = resultsByStudent.mapNotNull { (stdId, records) ->
            // Match with Student Master, or fabricate metadata if not found
            val masterStudent = students[stdId]
            
            val studentName = masterStudent?.name ?: "Student ($stdId)"
            val branch = masterStudent?.branch ?: "CS"
            val section = masterStudent?.section ?: "A"

            var intBacklogs = 0
            var extBacklogs = 0
            var totBacklogs = 0

            val studentRemarks = records.firstOrNull { it.remarks.isNotEmpty() }?.remarks ?: ""
            val constraint = parseRemarks(studentRemarks)

            val candidates = records.map { rec ->
                val totalPercentage = if (rec.maxInternal + rec.maxExternal > 0.0) {
                    ((rec.internalMarks + rec.externalMarks) / (rec.maxInternal + rec.maxExternal)) * 100.0
                } else 0.0

                val internalPercentage = if (rec.maxInternal > 0.0) {
                    (rec.internalMarks / rec.maxInternal) * 100.0
                } else 0.0

                val externalPercentage = if (rec.maxExternal > 0.0) {
                    (rec.externalMarks / rec.maxExternal) * 100.0
                } else 0.0

                val subjectInternalPassingMarks = subjectSpecificPassingPercent[rec.subject.uppercase(Locale.ROOT)]
                    ?: subjectSpecificPassingPercent[rec.subject]
                    ?: internalPassingPercent

                val subjectExternalPassingMarks = if (rec.maxExternal == 50.0 || rec.maxExternal == 100.0) {
                    30.0
                } else {
                    externalPassingPercent
                }

                val hasInternalFailure = if (rec.maxInternal > 0.0) (internalPercentage < subjectInternalPassingMarks) else false
                val hasExternalFailure = if (rec.maxExternal > 0.0) ((externalPercentage < subjectExternalPassingMarks) || (totalPercentage < lowThreshold)) else false
                val hasTotalFailure = hasInternalFailure || hasExternalFailure || (totalPercentage < lowThreshold)

                val internalShortfall = if (rec.maxInternal > 0.0) Math.max(0.0, subjectInternalPassingMarks - internalPercentage) else 0.0
                val externalShortfall = if (rec.maxExternal > 0.0) Math.max(0.0, subjectExternalPassingMarks - externalPercentage) else 0.0
                val totalShortfall = Math.max(0.0, lowThreshold - totalPercentage)
                val severity = internalShortfall + externalShortfall + totalShortfall

                CandidateRecord(
                    rec = rec,
                    totalPercentage = totalPercentage,
                    internalPercentage = internalPercentage,
                    externalPercentage = externalPercentage,
                    hasInternalFailure = hasInternalFailure,
                    hasExternalFailure = hasExternalFailure,
                    hasTotalFailure = hasTotalFailure,
                    severity = severity
                )
            }

            val actualBacklogFlags = mutableMapOf<String, Triple<Boolean, Boolean, Boolean>>() // subjectCode -> (isIntBack, isExtBack, isTotBack)

            if (constraint.cpSubjectCodes.isNotEmpty()) {
                for (cand in candidates) {
                    val recSub = cand.rec.subject
                    val isTotBack = constraint.cpSubjectCodes.any { cpCode ->
                        cpCode.equals(recSub, ignoreCase = true) ||
                        recSub.contains(cpCode, ignoreCase = true) ||
                        cpCode.contains(recSub, ignoreCase = true)
                    }
                    if (isTotBack) {
                        var intB = cand.hasInternalFailure
                        var extB = cand.hasExternalFailure
                        if (!intB && !extB) {
                            extB = true
                        }
                        actualBacklogFlags[recSub] = Triple(intB, extB, true)
                    } else {
                        actualBacklogFlags[recSub] = Triple(false, false, false)
                    }
                }
            } else if (constraint.expectedBacklogCount != null) {
                val n = constraint.expectedBacklogCount
                val sortedCandidates = candidates.sortedWith(
                    compareByDescending<CandidateRecord> { it.hasTotalFailure }
                        .thenByDescending { it.severity }
                )
                val backloggedSubjects = sortedCandidates.take(n).map { it.rec.subject }.toSet()

                for (cand in candidates) {
                    val recSub = cand.rec.subject
                    if (backloggedSubjects.contains(recSub)) {
                        var intB = cand.hasInternalFailure
                        var extB = cand.hasExternalFailure
                        if (!intB && !extB) {
                            if (cand.internalPercentage < cand.externalPercentage) {
                                intB = true
                            } else {
                                extB = true
                            }
                        }
                        actualBacklogFlags[recSub] = Triple(intB, extB, true)
                    } else {
                        actualBacklogFlags[recSub] = Triple(false, false, false)
                    }
                }
            } else if (constraint.hasCpRemark) {
                val numFailedCandidates = candidates.count { it.hasTotalFailure }
                val backloggedSubjects = if (numFailedCandidates > 0) {
                    candidates.filter { it.hasTotalFailure }.map { it.rec.subject }.toSet()
                } else {
                    val worst = candidates.maxByOrNull { it.severity }
                    if (worst != null) setOf(worst.rec.subject) else emptySet()
                }

                for (cand in candidates) {
                    val recSub = cand.rec.subject
                    if (backloggedSubjects.contains(recSub)) {
                        var intB = cand.hasInternalFailure
                        var extB = cand.hasExternalFailure
                        if (!intB && !extB) {
                            extB = true
                        }
                        actualBacklogFlags[recSub] = Triple(intB, extB, true)
                    } else {
                        actualBacklogFlags[recSub] = Triple(false, false, false)
                    }
                }
            } else {
                if (constraint.hasExplicitPass) {
                    for (cand in candidates) {
                        actualBacklogFlags[cand.rec.subject] = Triple(false, false, false)
                    }
                } else {
                    for (cand in candidates) {
                        actualBacklogFlags[cand.rec.subject] = Triple(cand.hasInternalFailure, cand.hasExternalFailure, cand.hasTotalFailure)
                    }
                }
            }

            val subjectsList = candidates.map { cand ->
                val rec = cand.rec
                val totalPercentage = cand.totalPercentage
                val flags = actualBacklogFlags[rec.subject] ?: Triple(false, false, false)
                var isIntBack = flags.first
                var isExtBack = flags.second
                var isTotBack = flags.third

                val (defaultGradePoint, defaultGradeLetter) = when (cgpaScale) {
                    "4" -> {
                        when {
                            totalPercentage >= 90.0 -> Pair(4.0, "O")
                            totalPercentage >= 80.0 -> Pair(3.7, "A+")
                            totalPercentage >= 70.0 -> Pair(3.3, "A")
                            totalPercentage >= 60.0 -> Pair(3.0, "B")
                            totalPercentage >= 50.0 -> Pair(2.7, "C")
                            totalPercentage >= 40.0 -> Pair(2.0, "P")
                            else -> Pair(0.0, "F")
                        }
                    }
                    "custom" -> {
                        val letter = when {
                            totalPercentage >= 90.0 -> "O"
                            totalPercentage >= 80.0 -> "A+"
                            totalPercentage >= 70.0 -> "A"
                            totalPercentage >= 60.0 -> "B"
                            totalPercentage >= 50.0 -> "C"
                            totalPercentage >= 40.0 -> "P"
                            else -> "F"
                        }
                        val relativeGP = if (letter == "F") 0.0 else Math.max(1.0, (totalPercentage / 100.0) * customMaxCgpa)
                        Pair(relativeGP, letter)
                    }
                    else -> { // "10"
                        when {
                            totalPercentage >= 90.0 -> Pair(10.0, "O")
                            totalPercentage >= 80.0 -> Pair(9.0, "A+")
                            totalPercentage >= 70.0 -> Pair(8.0, "A")
                            totalPercentage >= 60.0 -> Pair(7.0, "B")
                            totalPercentage >= 50.0 -> Pair(6.0, "C")
                            totalPercentage >= 40.0 -> Pair(5.0, "P")
                            else -> Pair(0.0, "F")
                        }
                    }
                }

                var finalGradeLetter = defaultGradeLetter
                var finalGradePoint = defaultGradePoint

                if (isTotBack || defaultGradeLetter == "F") {
                    isTotBack = true
                    finalGradeLetter = "F"
                    finalGradePoint = 0.0
                    if (cand.hasInternalFailure) {
                        isIntBack = true
                    }
                    if (cand.hasExternalFailure) {
                        isExtBack = true
                    }
                    if (!isIntBack && !isExtBack) {
                        isExtBack = true
                    }
                }

                if (isIntBack) intBacklogs++
                if (isExtBack) extBacklogs++
                if (isTotBack) totBacklogs++

                SubjectMark(
                    subjectCode = rec.subject,
                    internalMarks = rec.internalMarks,
                    externalMarks = rec.externalMarks,
                    maxInternal = rec.maxInternal,
                    maxExternal = rec.maxExternal,
                    isInternalBacklog = isIntBack,
                    isExternalBacklog = isExtBack,
                    isTotalBacklog = isTotBack,
                    gradePoint = finalGradePoint,
                    gradeLetter = finalGradeLetter
                )
            }

            // Simple average of subject grade points as SGPA
            val sgpa = if (subjectsList.isNotEmpty()) {
                val sumPoints = subjectsList.sumOf { it.gradePoint }
                sumPoints / subjectsList.size
            } else {
                0.0
            }

            StudentPerformance(
                studentId = stdId,
                name = studentName,
                branch = branch,
                section = section,
                sgpa = String.format(Locale.ROOT, "%.2f", sgpa).toDoubleOrNull() ?: sgpa,
                pass = totBacklogs == 0,
                internalBacklogs = intBacklogs,
                externalBacklogs = extBacklogs,
                totalBacklogs = totBacklogs,
                subjects = subjectsList
            )
        }

        val totalStudentsCount = studentList.size
        val passingStudents = studentList.count { it.pass }
        val overallPassPercent = if (totalStudentsCount > 0) {
            (passingStudents.toDouble() / totalStudentsCount) * 100.0
        } else {
            0.0
        }

        val overallAvgSgpa = if (totalStudentsCount > 0) {
            studentList.sumOf { it.sgpa } / totalStudentsCount
        } else {
            0.0
        }

        val totalIntBack = studentList.sumOf { it.internalBacklogs }
        val totalExtBack = studentList.sumOf { it.externalBacklogs }
        val totalCombinedBack = studentList.sumOf { it.totalBacklogs }

        // Grade distribution count across standard subjects
        val gradeDist = mutableMapOf(
            "O" to 0, "A+" to 0, "A" to 0, "B" to 0, "C" to 0, "P" to 0, "F" to 0
        )
        studentList.flatMap { it.subjects }.forEach { subj ->
            val cur = gradeDist[subj.gradeLetter] ?: 0
            gradeDist[subj.gradeLetter] = cur + 1
        }

        // BranchWise metrics
        val branchMetrics = studentList.groupBy { it.branch }.map { (branchName, stds) ->
            val branchStdsCount = stds.size
            val branchPassCount = stds.count { it.pass }
            val branchPassRate = if (branchStdsCount > 0) (branchPassCount.toDouble() / branchStdsCount) * 100.0 else 0.0
            val branchAvgSgpa = if (branchStdsCount > 0) stds.sumOf { it.sgpa } / branchStdsCount else 0.0
            BranchMetrics(
                branch = branchName,
                totalStudents = branchStdsCount,
                passPercent = String.format(Locale.ROOT, "%.1f", branchPassRate).toDoubleOrNull() ?: 0.0,
                averageSgpa = String.format(Locale.ROOT, "%.2f", branchAvgSgpa).toDoubleOrNull() ?: 0.0
            )
        }.sortedByDescending { it.passPercent }

        // SectionWise metrics
        val sectionMetrics = studentList.groupBy { "${it.branch}-${it.section}" }.map { (brSec, stds) ->
            val secStdsCount = stds.size
            val secPassCount = stds.count { it.pass }
            val secPassRate = if (secStdsCount > 0) (secPassCount.toDouble() / secStdsCount) * 100.0 else 0.0
            val secAvgSgpa = if (secStdsCount > 0) stds.sumOf { it.sgpa } / secStdsCount else 0.0
            SectionMetrics(
                branchSection = brSec,
                totalStudents = secStdsCount,
                passPercent = String.format(Locale.ROOT, "%.1f", secPassRate).toDoubleOrNull() ?: 0.0,
                averageSgpa = String.format(Locale.ROOT, "%.2f", secAvgSgpa).toDoubleOrNull() ?: 0.0
            )
        }.sortedBy { it.branchSection }

        // Subject & Faculty correlation analysis
        val resultsBySubject = resultRecords.groupBy { it.subject }
        val subjectMetrics = resultsBySubject.map { (subjCode, recs) ->
            // Find faculty who teaches this subject and matches branch/section parameters of student results
            val associatedFacultyNames = recs.mapNotNull { rec ->
                val stud = students[rec.studentId] ?: return@mapNotNull null
                val match = faculties.firstOrNull { fac ->
                    fac.subject.equals(subjCode, ignoreCase = true) &&
                    fac.branch.equals(stud.branch, ignoreCase = true) &&
                    fac.section.equals(stud.section, ignoreCase = true)
                }
                match?.name
            }.distinct()

            val facultyName = if (associatedFacultyNames.isNotEmpty()) {
                associatedFacultyNames.joinToString(", ")
            } else {
                // Secondary fallback - match faculty by subject name broadly
                faculties.firstOrNull { it.subject.equals(subjCode, ignoreCase = true) }?.name ?: "Unassigned Faculty"
            }

            val totalSubStds = recs.size
            val totalSubPass = recs.count { r ->
                val totalPercent = if (r.maxInternal + r.maxExternal > 0.0) {
                    ((r.internalMarks + r.externalMarks) / (r.maxInternal + r.maxExternal)) * 100.0
                } else 0.0

                val internalPercent = if (r.maxInternal > 0.0) {
                    (r.internalMarks / r.maxInternal) * 100.0
                } else 0.0

                val externalPercent = if (r.maxExternal > 0.0) {
                    (r.externalMarks / r.maxExternal) * 100.0
                } else 0.0

                val subjectInternalPassingMarks = subjectSpecificPassingPercent[subjCode.uppercase(Locale.ROOT)]
                    ?: subjectSpecificPassingPercent[subjCode]
                    ?: internalPassingPercent

                val subjectExternalPassingMarks = if (r.maxExternal == 50.0 || r.maxExternal == 100.0) {
                    30.0
                } else {
                    externalPassingPercent
                }

                val isIntBack = if (r.maxInternal > 0.0) (internalPercent < subjectInternalPassingMarks) else false
                val isExtBack = if (r.maxExternal > 0.0) ((externalPercent < subjectExternalPassingMarks) || (totalPercent < lowThreshold)) else false
                val isTotBack = isIntBack || isExtBack || (totalPercent < lowThreshold)
                !isTotBack
            }
            val subPassRate = if (totalSubStds > 0) (totalSubPass.toDouble() / totalSubStds) * 100.0 else 0.0
            val subAvgPercentage = if (totalSubStds > 0) {
                recs.sumOf { r ->
                    val combinedMax = r.maxInternal + r.maxExternal
                    if (combinedMax > 0.0) {
                        ((r.internalMarks + r.externalMarks) / combinedMax) * 100.0
                    } else {
                        0.0
                    }
                } / totalSubStds
            } else {
                0.0
            }

            SubjectMetrics(
                subjectCode = subjCode,
                facultyName = facultyName,
                totalStudents = totalSubStds,
                passPercent = String.format(Locale.ROOT, "%.1f", subPassRate).toDoubleOrNull() ?: 0.0,
                averageMarks = String.format(Locale.ROOT, "%.1f", subAvgPercentage).toDoubleOrNull() ?: 0.0
            )
        }.sortedByDescending { it.passPercent }

        // Top Performers based on SGPA descending
        val topStds = studentList.sortedByDescending { it.sgpa }.take(5)

        // Bottom Performers specifically for faculty focus to provide remedial classes
        val bottomStds = studentList.sortedBy { it.sgpa }.take(5)

        return AnalyticsSummary(
            totalStudents = totalStudentsCount,
            totalFaculty = faculties.map { it.facultyId }.distinct().size,
            totalSubjectsCount = resultsBySubject.size,
            overallPassPercent = String.format(Locale.ROOT, "%.1f", overallPassPercent).toDoubleOrNull() ?: overallPassPercent,
            overallAverageSgpa = String.format(Locale.ROOT, "%.2f", overallAvgSgpa).toDoubleOrNull() ?: overallAvgSgpa,
            totalInternalBacklogs = totalIntBack,
            totalExternalBacklogs = totalExtBack,
            totalBacklogs = totalCombinedBack,
            gradeDistribution = gradeDist,
            branchMetrics = branchMetrics,
            sectionMetrics = sectionMetrics,
            subjectMetrics = subjectMetrics,
            topPerformers = topStds,
            bottomPerformers = bottomStds,
            allPerformers = studentList.sortedByDescending { it.sgpa }
        )
    }

    private class RemarksConstraint(
        val hasCpRemark: Boolean,
        val hasExplicitPass: Boolean,
        val expectedBacklogCount: Int?,
        val cpSubjectCodes: List<String>
    )

    private class CandidateRecord(
        val rec: ResultRecord,
        val totalPercentage: Double,
        val internalPercentage: Double,
        val externalPercentage: Double,
        val hasInternalFailure: Boolean,
        val hasExternalFailure: Boolean,
        val hasTotalFailure: Boolean,
        val severity: Double
    )

    private fun parseRemarks(remarks: String): RemarksConstraint {
        val clean = remarks.uppercase(Locale.ROOT).trim()
        val hasCp = clean.contains("CP") || clean.contains("PCP")
        val hasPass = clean.contains("PASS") || clean.contains("PASSED")

        val cpParenPattern = "(P?CP)\\(([^\\)]+)\\)".toRegex()
        val match = cpParenPattern.find(clean)

        if (match != null) {
            val content = match.groupValues[2].trim()
            val numericCount = content.toIntOrNull()
            if (numericCount != null) {
                return RemarksConstraint(
                    hasCpRemark = true,
                    hasExplicitPass = hasPass,
                    expectedBacklogCount = numericCount,
                    cpSubjectCodes = emptyList()
                )
            } else {
                val codes = content.split(",", ";", "/").map { it.trim() }.filter { it.isNotEmpty() }
                val isCountOnly = codes.size == 1 && codes[0].all { it.isDigit() }
                if (isCountOnly) {
                    return RemarksConstraint(
                        hasCpRemark = true,
                        hasExplicitPass = hasPass,
                        expectedBacklogCount = codes[0].toInt(),
                        cpSubjectCodes = emptyList()
                    )
                } else {
                    return RemarksConstraint(
                        hasCpRemark = true,
                        hasExplicitPass = hasPass,
                        expectedBacklogCount = codes.size,
                        cpSubjectCodes = codes
                    )
                }
            }
        }

        val cpNoParenPattern = "(P?CP)\\s*-?\\s*(\\d+)".toRegex()
        val noParenMatch = cpNoParenPattern.find(clean)
        if (noParenMatch != null) {
            val count = noParenMatch.groupValues[2].toIntOrNull()
            if (count != null) {
                return RemarksConstraint(
                    hasCpRemark = true,
                    hasExplicitPass = hasPass,
                    expectedBacklogCount = count,
                    cpSubjectCodes = emptyList()
                )
            }
        }

        if (hasCp) {
            return RemarksConstraint(
                hasCpRemark = true,
                hasExplicitPass = hasPass,
                expectedBacklogCount = null,
                cpSubjectCodes = emptyList()
            )
        }

        return RemarksConstraint(
            hasCpRemark = false,
            hasExplicitPass = hasPass,
            expectedBacklogCount = if (hasPass) 0 else null,
            cpSubjectCodes = emptyList()
        )
    }
}
