package com.kutchmuslim.enterprise.features.jobs

import androidx.compose.runtime.saveable.listSaver

/** UI contract. The presentation layer never needs Firebase documents. */
internal data class JobsFilters(
    val type: String = "",
    val location: String = "",
    val salary: String = ""
)

/** Only query text is saved; directory rows, contacts and authorization stay out of saved state. */
internal val jobsFiltersSaver = listSaver<JobsFilters, String>(
    save = { listOf(it.type, it.location, it.salary) },
    restore = { values ->
        values.takeIf { it.size == 3 }?.let { JobsFilters(it[0], it[1], it[2]) }
    }
)

internal data class JobListing(
    val id: String,
    val title: String,
    val company: String,
    val location: String,
    val type: String,
    val salary: String,
    val qualification: String,
    val description: String,
    val contact: String
)
