package dev.mh.seerahpori

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Read-only Android HTTPS smoke. No account, form, submission, or media request. */
@RunWith(AndroidJUnit4::class)
class PublicCourseCategoryDeviceTest {
    @Test fun opensTheCatalogAndItsAdvertisedCategoryPagesOnAndroid() {
        val root=PublicCourseCategories.load(Site.CATALOG)
        val published=root.filters.filter { it.url!=Site.CATALOG }
        assertTrue("No live category to check",published.isNotEmpty())
        // Bound public requests, and verify the refreshed page's own counts if the catalog changes.
        published.take(2).forEach { filter ->
            val page=PublicCourseCategories.load(filter.url)
            assertEquals(page.filters.single { it.url==filter.url }.count,page.items.count { !it.bundle })
            assertTrue(page.items.all { PublicCourseRoutes.detail(it.url)==it.url })
        }
    }
}
