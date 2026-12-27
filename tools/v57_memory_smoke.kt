package com.kutchmuslim.enterprise.features.shared

import com.kutchmuslim.enterprise.features.shared.MemoryPressurePolicy.Action
import com.kutchmuslim.enterprise.features.shared.MemoryPressurePolicy.CacheKind

fun main() {
    fun test(name: String, block: () -> Unit) { block(); println("PASS: $name") }
    val p = MemoryPressurePolicy
    test("ordinary UI hidden keeps authorized bitmaps") { check(p.action(20, CacheKind.BITMAP_KIB) == Action.KEEP) }
    test("ordinary UI hidden halves optional decoded copies") { check(p.action(20, CacheKind.DECODED_ROWS) == Action.HALF) }
    test("explicit low memory halves both caches") { for (level in listOf(10,40)) for (kind in CacheKind.entries) check(p.action(level,kind)==Action.HALF) }
    test("critical memory clears redundant cache entries") { for (level in listOf(15,60,80)) for (kind in CacheKind.entries) check(p.action(level,kind)==Action.CLEAR) }
    test("unknown and running-moderate levels keep caches") { for (level in listOf(-1,0,5,21,99)) for (kind in CacheKind.entries) check(p.action(level,kind)==Action.KEEP) }
    test("target math") { check(p.target(0,Action.HALF)==0); check(p.target(5,Action.HALF)==2); check(p.target(8,Action.KEEP)==8); check(p.target(8,Action.CLEAR)==0) }
    var viewer = "A"
    val r = LocalDirectoryRepository<String,List<String>>(4) { viewer }
    for(i in 1..4) r.remember(viewer,"p$i","j$i",listOf("second","first"))
    test("half trim retains most recently used entries") {
        check(r.lookup(viewer,"p1","j1")!=null)
        check(r.trim(Action.HALF)==(4 to 2)); check(r.lookup(viewer,"p2","j2")==null); check(r.lookup(viewer,"p3","j3")==null)
        check(r.lookup(viewer,"p1","j1")==listOf("second","first")); check(r.lookup(viewer,"p4","j4")!=null)
    }
    test("retained snapshot exact identity") { check(r.lookup(viewer,"p1","changed")==null) }
    test("strong trim removes redundant copies only") {
        val held=r.lookup(viewer,"p1","j1")!!; check(r.trim(Action.CLEAR)==(2 to 0)); check(held==listOf("second","first")); check(r.lookup(viewer,"p1","j1")==null)
    }
    test("repopulates original capacity and order") {
        for(i in 1..4) r.remember(viewer,"p$i","j$i",listOf("$i")); check(r.trim(Action.KEEP)==(4 to 4)); check(r.lookup(viewer,"p1","j1")==listOf("1"))
    }
    test("account changes still reject old entries") { viewer="B"; check(r.lookup("A","p1","j1")==null); check(r.lookup("B","p1","j1")==null); check(r.trim(Action.CLEAR)==(0 to 0)) }
    test("empty trim is harmless") { check(r.trim(Action.HALF)==(0 to 0)); check(r.trim(Action.CLEAR)==(0 to 0)) }
}
