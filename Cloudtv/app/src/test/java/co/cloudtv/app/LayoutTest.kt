package co.cloudtv.app

import com.google.common.truth.Truth.assertThat
import co.cloudtv.app.util.Layout
import org.junit.Test

/** Responsive grid column choice across phone, tablet and TV widths. */
class LayoutTest {

    @Test
    fun `phone stays at two columns like the reference`() {
        assertThat(Layout.gridColumns(360)).isEqualTo(2)
        assertThat(Layout.gridColumns(430)).isEqualTo(2)
        assertThat(Layout.gridColumns(599)).isEqualTo(2)
    }

    @Test
    fun `tablet adds columns`() {
        assertThat(Layout.gridColumns(600)).isEqualTo(3)
        assertThat(Layout.gridColumns(720)).isEqualTo(3)
    }

    @Test
    fun `tv landscape gets four columns`() {
        assertThat(Layout.gridColumns(840)).isEqualTo(4)
        assertThat(Layout.gridColumns(1280)).isEqualTo(4)
    }
}
