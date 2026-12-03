package sams.security.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class PagingTest {
    private val all = (1..120).toList()

    @Test fun pagesSplitTheListInOrder() {
        val first = Paging.page(all, 0)
        assertEquals(3, first.count)
        assertEquals((1..50).toList(), first.items)
        assertEquals((101..120).toList(), Paging.page(all, 2).items)
    }

    @Test fun outOfRangePagesAreClampedSoAShrunkenLogStillShowsSomething() {
        assertEquals(2, Paging.page(all, 9).index)
        assertEquals(0, Paging.page(all, -1).index)
        val empty = Paging.page(emptyList<Int>(), 3)
        assertEquals(1, empty.count)
        assertEquals(emptyList<Int>(), empty.items)
    }
}
