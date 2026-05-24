package com.example.data

object DemoData {

    val studentHeaders = listOf("Student ID", "Name", "Branch", "Section", "Year", "Semester")
    val studentRows = listOf(
        mapOf("Student ID" to "2021CS001", "Name" to "Rahul Sharma", "Branch" to "CSE", "Section" to "A", "Year" to "3", "Semester" to "5"),
        mapOf("Student ID" to "2021CS002", "Name" to "Priya Patel", "Branch" to "CSE", "Section" to "A", "Year" to "3", "Semester" to "5"),
        mapOf("Student ID" to "2021CS003", "Name" to "Amit Singh", "Branch" to "CSE", "Section" to "B", "Year" to "3", "Semester" to "5"),
        mapOf("Student ID" to "2021CS004", "Name" to "Ananya Sen", "Branch" to "CSE", "Section" to "B", "Year" to "3", "Semester" to "5"),
        mapOf("Student ID" to "2021EC001", "Name" to "Rohan Das", "Branch" to "ECE", "Section" to "A", "Year" to "3", "Semester" to "5"),
        mapOf("Student ID" to "2021EC002", "Name" to "sneha Reddy", "Branch" to "ECE", "Section" to "A", "Year" to "3", "Semester" to "5"),
        mapOf("Student ID" to "2021ME001", "Name" to "Vikram Malhotra", "Branch" to "ME", "Section" to "A", "Year" to "3", "Semester" to "5"),
        mapOf("Student ID" to "2021ME002", "Name" to "Aditya Verma", "Branch" to "ME", "Section" to "A", "Year" to "3", "Semester" to "5"),
        mapOf("Student ID" to "2021CS005", "Name" to "Sunita Rao", "Branch" to "CSE", "Section" to "A", "Year" to "3", "Semester" to "5"),
        mapOf("Student ID" to "2021CS006", "Name" to "Sandeep Gupta", "Branch" to "CSE", "Section" to "B", "Year" to "3", "Semester" to "5")
    )

    val facultyHeaders = listOf("Faculty ID", "Name", "Subject", "Branch", "Section")
    val facultyRows = listOf(
        mapOf("Faculty ID" to "FAC001", "Name" to "Dr. Priya Singh", "Subject" to "CS301", "Branch" to "CSE", "Section" to "A"),
        mapOf("Faculty ID" to "FAC001", "Name" to "Dr. Priya Singh", "Subject" to "CS301", "Branch" to "CSE", "Section" to "B"),
        mapOf("Faculty ID" to "FAC002", "Name" to "Prof. Anil Kumar", "Subject" to "CS302", "Branch" to "CSE", "Section" to "A"),
        mapOf("Faculty ID" to "FAC003", "Name" to "Dr. Ritu Verma", "Subject" to "CS302", "Branch" to "CSE", "Section" to "B"),
        mapOf("Faculty ID" to "FAC004", "Name" to "Prof. S. Chakrabarti", "Subject" to "EC301", "Branch" to "ECE", "Section" to "A"),
        mapOf("Faculty ID" to "FAC005", "Name" to "Dr. Rajesh Mehra", "Subject" to "ME301", "Branch" to "ME", "Section" to "A")
    )

    val resultHeaders = listOf("Student ID", "Subject", "Internal Marks", "External Marks", "Max Internal", "Max External")
    val resultRows = listOf(
        // CSE Student 1 CS301 (Pass)
        mapOf("Student ID" to "2021CS001", "Subject" to "CS301", "Internal Marks" to "42", "External Marks" to "82", "Max Internal" to "50", "Max External" to "100"),
        // CSE Student 1 CS302 (Pass)
        mapOf("Student ID" to "2021CS001", "Subject" to "CS302", "Internal Marks" to "45", "External Marks" to "78", "Max Internal" to "50", "Max External" to "100"),
        
        // CSE Student 2 CS301 (Pass)
        mapOf("Student ID" to "2021CS002", "Subject" to "CS301", "Internal Marks" to "38", "External Marks" to "72", "Max Internal" to "50", "Max External" to "100"),
        // CSE Student 2 CS302 (External Fail / Backlog)
        mapOf("Student ID" to "2021CS002", "Subject" to "CS302", "Internal Marks" to "35", "External Marks" to "25", "Max Internal" to "50", "Max External" to "100"),
        
        // CSE Student 3 CS301 (Pass)
        mapOf("Student ID" to "2021CS003", "Subject" to "CS301", "Internal Marks" to "44", "External Marks" to "88", "Max Internal" to "50", "Max External" to "100"),
        // CSE Student 3 CS302 (Pass)
        mapOf("Student ID" to "2021CS003", "Subject" to "CS302", "Internal Marks" to "41", "External Marks" to "80", "Max Internal" to "50", "Max External" to "100"),
        
        // CSE Student 4 CS301 (Pass)
        mapOf("Student ID" to "2021CS004", "Subject" to "CS301", "Internal Marks" to "39", "External Marks" to "68", "Max Internal" to "50", "Max External" to "100"),
        // CSE Student 4 CS302 (Internal Fail / Backlog)
        mapOf("Student ID" to "2021CS004", "Subject" to "CS302", "Internal Marks" to "15", "External Marks" to "75", "Max Internal" to "50", "Max External" to "100"),
        
        // ECE Student 1 EC301 (Pass)
        mapOf("Student ID" to "2021EC001", "Subject" to "EC301", "Internal Marks" to "40", "External Marks" to "70", "Max Internal" to "50", "Max External" to "100"),
        
        // ECE Student 2 EC301 (Pass)
        mapOf("Student ID" to "2021EC002", "Subject" to "EC301", "Internal Marks" to "43", "External Marks" to "81", "Max Internal" to "50", "Max External" to "100"),
        
        // ME Student 1 ME301 (Pass)
        mapOf("Student ID" to "2021ME001", "Subject" to "ME301", "Internal Marks" to "35", "External Marks" to "65", "Max Internal" to "50", "Max External" to "100"),
        
        // ME Student 2 ME301 (Combined Fail / Backlog)
        mapOf("Student ID" to "2021ME002", "Subject" to "ME301", "Internal Marks" to "18", "External Marks" to "38", "Max Internal" to "50", "Max External" to "100"),
        
        // CSE Student 5 (Pass - High performer)
        mapOf("Student ID" to "2021CS005", "Subject" to "CS301", "Internal Marks" to "48", "External Marks" to "95", "Max Internal" to "50", "Max External" to "100"),
        mapOf("Student ID" to "2021CS005", "Subject" to "CS302", "Internal Marks" to "49", "External Marks" to "93", "Max Internal" to "50", "Max External" to "100"),
        
        // CSE Student 6 (Pass)
        mapOf("Student ID" to "2021CS006", "Subject" to "CS301", "Internal Marks" to "37", "External Marks" to "60", "Max Internal" to "50", "Max External" to "100"),
        mapOf("Student ID" to "2021CS006", "Subject" to "CS302", "Internal Marks" to "36", "External Marks" to "58", "Max Internal" to "50", "Max External" to "100")
    )

    val studentMapping = mapOf(
        "student_id" to "Student ID",
        "name" to "Name",
        "branch" to "Branch",
        "section" to "Section",
        "year" to "Year",
        "semester" to "Semester"
    )

    val facultyMapping = mapOf(
        "faculty_id" to "Faculty ID",
        "name" to "Name",
        "subject" to "Subject",
        "branch" to "Branch",
        "section" to "Section"
    )

    val resultMap = mapOf(
        "student_id" to "Student ID",
        "subject" to "Subject",
        "internal_marks" to "Internal Marks",
        "external_marks" to "External Marks",
        "max_internal" to "Max Internal",
        "max_external" to "Max External"
    )
}
