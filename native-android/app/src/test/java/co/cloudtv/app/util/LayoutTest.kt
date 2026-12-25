package co.cloudtv.app.util

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.util.Locale

class LayoutTest {

    @Test
    fun phonesUseTwoColumnsTabletsThreeAndTvFour() {
        assertThat(gridColumnsForWidthDp(320)).isEqualTo(2)
        assertThat(gridColumnsForWidthDp(411)).isEqualTo(2)
        assertThat(gridColumnsForWidthDp(599)).isEqualTo(2)
        assertThat(gridColumnsForWidthDp(600)).isEqualTo(3)
        assertThat(gridColumnsForWidthDp(899)).isEqualTo(3)
        assertThat(gridColumnsForWidthDp(900)).isEqualTo(4)
        assertThat(gridColumnsForWidthDp(1920)).isEqualTo(4)
    }

    @Test
    fun channelCountUsesLocaleGrouping() {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.US)
            assertThat(formatCount(6)).isEqualTo("6")
            assertThat(formatCount(11445)).isEqualTo("11,445")
        } finally {
            Locale.setDefault(previous)
        }
    }
}
