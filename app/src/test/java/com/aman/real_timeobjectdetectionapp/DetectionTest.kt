package com.aman.real_timeobjectdetectionapp

import detection.Detection
import detection.suppressDuplicates
import org.junit.Assert.assertEquals
import org.junit.Test

class DetectionTest {
    @Test
    fun overlappingClassesSurviveWhileDuplicateBoxesAreRemoved() {
        val person = Detection(0f, 0f, 100f, 100f, .9f, 0, "person")
        val bike = person.copy(classId = 1, className = "bicycle", score = .8f)
        val weakerPerson = person.copy(left = 2f, score = .7f)
        val distantPerson = person.copy(left = 120f, right = 220f, score = .6f)

        assertEquals(
            listOf(person, bike, distantPerson),
            suppressDuplicates(listOf(weakerPerson, bike, distantPerson, person), .45f)
        )
    }
}
