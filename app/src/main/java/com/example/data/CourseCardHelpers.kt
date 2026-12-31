package com.example.data

import kotlin.math.roundToInt

/**
 * Pure helpers for HSC Home Page course card discount badge, Bengali numeral formatting,
 * and dynamic student counts.
 */
object CourseCardHelpers {

    private val bengaliDigits = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')

    fun toBengaliDigits(value: Long): String {
        val raw = value.coerceAtLeast(0L).toString()
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            if (ch in '0'..'9') sb.append(bengaliDigits[ch - '0']) else sb.append(ch)
        }
        return sb.toString()
    }

    fun toBengaliDigits(value: Int): String = toBengaliDigits(value.toLong())

    fun isHscCourse(category: String, sectionTitle: String = ""): Boolean =
        category.contains("HSC", ignoreCase = true) || sectionTitle.contains("HSC", ignoreCase = true)

    /**
     * Calculates rounded discount percentage from originalPrice and offerPrice.
     * Returns null when no valid discount exists.
     */
    fun calculateDiscountPercent(originalPrice: Double, offerPrice: Double): Int? {
        if (originalPrice <= 0.0 || offerPrice < 0.0 || offerPrice >= originalPrice) return null
        val pct = (((originalPrice - offerPrice) / originalPrice) * 100.0).roundToInt()
        return if (pct in 1..100) pct else null
    }

    /**
     * Effective displayed offer price for HSC course cards.
     * Prefers explicit offer_price (> 0), otherwise falls back to course.price.
     */
    fun effectiveOfferPrice(course: Course): Double =
        if (course.offer_price > 0.0) course.offer_price else course.price

    /**
     * Resolves discount badge text using:
     * Method A: Manual discount_text if non-blank.
     * Method B: Automatic percentage from originalPrice and offer_price (or price if offer_price is unset).
     * Returns null if no valid discount exists (badge hidden).
     */
    fun resolveDiscountBadgeText(
        discountText: String,
        originalPrice: Double,
        offerPrice: Double,
        fallbackPrice: Double = 0.0,
        isFree: Boolean = false,
    ): String? {
        val manual = discountText.trim()
        if (manual.isNotEmpty()) return manual

        val effectiveOffer = when {
            offerPrice > 0.0 -> offerPrice
            !isFree && fallbackPrice > 0.0 -> fallbackPrice
            else -> return null
        }
        val pct = calculateDiscountPercent(originalPrice, effectiveOffer) ?: return null
        return "${toBengaliDigits(pct)}% ছাড়"
    }

    fun resolveDiscountBadgeText(course: Course): String? =
        resolveDiscountBadgeText(
            discountText = course.discount_text,
            originalPrice = course.originalPrice,
            offerPrice = course.offer_price,
            fallbackPrice = course.price,
            isFree = course.freeCourse,
        )

    fun totalStudents(baseStudents: Long, enrolledCount: Long): Long =
        baseStudents.coerceAtLeast(0L) + enrolledCount.coerceAtLeast(0L)

    fun totalStudents(course: Course): Long =
        totalStudents(course.base_students, course.enrolled_count)

    fun formatBengaliStudentCount(total: Long): String =
        "${toBengaliDigits(total.coerceAtLeast(0L))} জন শিক্ষার্থী"

    fun formatBengaliStudentCount(course: Course): String =
        formatBengaliStudentCount(totalStudents(course))
}
