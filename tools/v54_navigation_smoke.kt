package com.kutchmuslim.enterprise.app.navigation

import com.kutchmuslim.enterprise.features.home.HomeFeatureCatalog

fun main() {
    var now = 100L
    val events = mutableListOf<String>()
    val timer = NavigationVisitTimer({ now }, { events.add(it) })
    timer.request("jobs", 4, 27)
    check(events.single() == "route=jobs stage=request home_index=4 home_offset=27")
    timer.commit("home", 0, 0)
    check(events.size == 1)
    now = 140L
    timer.commit("jobs", null, null)
    check(events.last() == "route=jobs stage=commit elapsed_ms=40 home_index=-1 home_offset=-1")
    timer.commit("jobs", null, null)
    check(events.size == 2)
    timer.request("home", null, null)
    now += 12
    timer.commit("home", 4, 27)
    check(events.last() == "route=home stage=commit elapsed_ms=12 home_index=4 home_offset=27")
    timer.request("jobs", null, null)
    timer.request("private-route", null, null)
    timer.commit("jobs", null, null)
    check(events.size == 5)
    val newSession = NavigationVisitTimer({ now }, { events.add(it) })
    newSession.commit("jobs", null, null)
    check(events.size == 5)
    check(HomeFeatureCatalog.rows.size == 5)
    check(HomeFeatureCatalog.rows.flatten() == HomeFeatureCatalog.all)
    check(HomeFeatureCatalog.rows.flatten().map { it.id } == listOf("jobs", "matrimonial", "emergency", "assistance", "family", "publish", "masjid", "members", "loans", "donation"))
    println("V54 timer and feature row behavior checks passed (10 assertions)")
}
