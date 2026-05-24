package com.example

import com.example.data.AnalyticsEngine
import com.example.data.DemoData
import org.junit.Assert.*
import org.junit.Test

/**
 * Example local unit test, which will execute on the development machine (host).
 *
 * See [testing documentation](http://d.android.com/tools/testing).
 */
class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun testAnalyticsEngine_withDemoData_worksCorrectly() {
    val summary = AnalyticsEngine.process(
      studentRows = DemoData.studentRows,
      facultyRows = DemoData.facultyRows,
      resultRows = DemoData.resultRows,
      studentMap = DemoData.studentMapping,
      facultyMap = DemoData.facultyMapping,
      resultMap = DemoData.resultMap
    )

    assertNotNull(summary)
    assertTrue("Total student count should be greater than zero", summary.totalStudents > 0)
    assertTrue("Overall pass percentage should be reasonable", summary.overallPassPercent in 0.0..100.0)
    assertTrue("Overall average SGPA should be reasonable", summary.overallAverageSgpa in 0.0..10.0)
    assertTrue("Should have top performers", summary.topPerformers.isNotEmpty())
    assertTrue("Should have branch metrics", summary.branchMetrics.isNotEmpty())
  }
}
