package com.example.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CourseCardHelpersTest {

    @Test
    fun toBengaliDigits_convertsStandardAndClampsNegative() {
        assertEquals("০", CourseCardHelpers.toBengaliDigits(0))
        assertEquals("৩৩", CourseCardHelpers.toBengaliDigits(33))
        assertEquals("৪৩", CourseCardHelpers.toBengaliDigits(43))
        assertEquals("৫০১", CourseCardHelpers.toBengaliDigits(501))
        assertEquals("১৬০০", CourseCardHelpers.toBengaliDigits(1600L))
        assertEquals("০", CourseCardHelpers.toBengaliDigits(-5L))
    }

    @Test
    fun calculateDiscountPercent_validAndInvalidCases() {
        assertEquals(43, CourseCardHelpers.calculateDiscountPercent(350.0, 199.0))
        assertEquals(33, CourseCardHelpers.calculateDiscountPercent(300.0, 200.0))
        assertEquals(100, CourseCardHelpers.calculateDiscountPercent(500.0, 0.0))
        assertNull(CourseCardHelpers.calculateDiscountPercent(0.0, 100.0))
        assertNull(CourseCardHelpers.calculateDiscountPercent(-100.0, 50.0))
        assertNull(CourseCardHelpers.calculateDiscountPercent(300.0, 300.0))
        assertNull(CourseCardHelpers.calculateDiscountPercent(300.0, 350.0))
        assertNull(CourseCardHelpers.calculateDiscountPercent(300.0, -10.0))
    }

    @Test
    fun resolveDiscountBadgeText_manualOverridesAutoAndHidesInvalid() {
        // Method A: Manual override takes precedence
        assertEquals(
            "ঈদ অফার",
            CourseCardHelpers.resolveDiscountBadgeText(
                discountText = "  ঈদ অফার  ",
                originalPrice = 350.0,
                offerPrice = 199.0
            )
        )

        // Method B: Blank manual falls back to auto calculation
        assertEquals(
            "৪৩% ছাড়",
            CourseCardHelpers.resolveDiscountBadgeText(
                discountText = "",
                originalPrice = 350.0,
                offerPrice = 199.0
            )
        )

        // Invalid prices with blank manual hides badge
        assertNull(
            CourseCardHelpers.resolveDiscountBadgeText(
                discountText = "",
                originalPrice = 0.0,
                offerPrice = 199.0
            )
        )
        assertNull(
            CourseCardHelpers.resolveDiscountBadgeText(
                discountText = "   ",
                originalPrice = 200.0,
                offerPrice = 250.0
            )
        )

        // Course overload falls back to course.price when offer_price == 0.0
        val courseFallback = Course(
            id = "c1",
            title = "HSC Physics",
            price = 200.0,
            originalPrice = 300.0,
            offer_price = 0.0,
            discount_text = "",
            freeCourse = false
        )
        assertEquals(200.0, CourseCardHelpers.effectiveOfferPrice(courseFallback), 0.001)
        assertEquals("৩৩% ছাড়", CourseCardHelpers.resolveDiscountBadgeText(courseFallback))

        val courseExplicitOffer = Course(
            id = "c2",
            title = "HSC Chemistry",
            price = 350.0,
            originalPrice = 350.0,
            offer_price = 199.0,
            discount_text = "",
            freeCourse = false
        )
        assertEquals(199.0, CourseCardHelpers.effectiveOfferPrice(courseExplicitOffer), 0.001)
        assertEquals("৪৩% ছাড়", CourseCardHelpers.resolveDiscountBadgeText(courseExplicitOffer))
    }

    @Test
    fun totalStudents_andBengaliFormatting() {
        assertEquals(501L, CourseCardHelpers.totalStudents(500L, 1L))
        assertEquals(0L, CourseCardHelpers.totalStudents(-10L, -5L))
        assertEquals("৫০১ জন শিক্ষার্থী", CourseCardHelpers.formatBengaliStudentCount(501L))
        assertEquals("০ জন শিক্ষার্থী", CourseCardHelpers.formatBengaliStudentCount(0L))
        val hscCourse = Course(
            id = "c_hsc",
            title = "HSC Math",
            base_students = 500L,
            enrolled_count = 1L
        )
        assertEquals("৫০১ জন শিক্ষার্থী", CourseCardHelpers.formatBengaliStudentCount(hscCourse))
    }

    @Test
    fun isHscCourse_matchesCategoryOrSectionCaseInsensitive() {
        assertTrue(CourseCardHelpers.isHscCourse("HSC", "General"))
        assertTrue(CourseCardHelpers.isHscCourse("Physics", "HSC Books"))
        assertTrue(CourseCardHelpers.isHscCourse("hsc 2026", "Other"))
        assertFalse(CourseCardHelpers.isHscCourse("SSC", "SSC Courses"))
        assertFalse(CourseCardHelpers.isHscCourse("IELTS", "Language"))
    }
}
