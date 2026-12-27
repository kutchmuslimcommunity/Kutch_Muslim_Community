package com.kutchmuslim.enterprise.features.profile

import org.junit.Assert.*
import org.junit.Test

class ProfileDateLogicTest {
    @Test fun `valid leap day accepted`() = assertNotNull(parseDate("29/02/2024"))
    @Test fun `invalid leap day rejected`() = assertNull(parseDate("29/02/2023"))
    @Test fun `future date rejected`() = assertNull(parseDate("01/01/2999"))
    @Test fun `date digits formatting unchanged`() = assertEquals("01/02/2000", dateFromDigits("01022000"))
}
