package com.kutchmuslim.enterprise.features.profile

import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText

internal data class Dependent(
    val memberId: String = "",
    val name: String = "",
    val relation: String = "",
    val registered: Boolean = false,
    val givenName: String = "",
    val surname: String = "",
    val givenDraft: BilingualText? = null,
    val surnameDraft: BilingualText? = null
)
