package com.kutchmuslim.enterprise.features.shared

import kotlinx.coroutines.*
import java.util.concurrent.atomic.AtomicInteger

fun main() = runBlocking {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    try {
        val reads = InFlightReads<String, Int>(scope)
        val calls = AtomicInteger()
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val joined = CompletableDeferred<Unit>()
        val a = async { reads.read("A/page1") { calls.incrementAndGet(); started.complete(Unit); release.await(); 42 } }
        started.await()
        val b = async { reads.read("A/page1", { joined.complete(Unit) }) { error("duplicate operation") } }
        joined.await()
        release.complete(Unit)
        check(a.await() == 42 && b.await() == 42 && calls.get() == 1)
        println("PASS: overlapping same-key reads share one operation")
        check(reads.read("A/page1") { calls.incrementAndGet(); 43 } == 43 && calls.get() == 2)
        println("PASS: completed reads never replay")
        val gate = CompletableDeferred<Unit>()
        val enter = CompletableDeferred<Unit>()
        val first = async { reads.read("A/page1") { enter.complete(Unit); gate.await(); 1 } }
        enter.await()
        check(reads.read("B/page1") { 2 } == 2)
        check(reads.read("A/page2") { 3 } == 3)
        gate.complete(Unit)
        check(first.await() == 1)
        println("PASS: different accounts or pages do not join")
        val cancelGate = CompletableDeferred<Unit>()
        val cancelEnter = CompletableDeferred<Unit>()
        val join2 = CompletableDeferred<Unit>()
        val cancelled = async { reads.read("cancel") { cancelEnter.complete(Unit); cancelGate.await(); 7 } }
        cancelEnter.await()
        val survivor = async { reads.read("cancel", { join2.complete(Unit) }) { error("duplicate operation") } }
        join2.await(); cancelled.cancelAndJoin(); cancelGate.complete(Unit)
        check(survivor.await() == 7)
        println("PASS: cancelling one waiter does not cancel another")
        val failGate = CompletableDeferred<Unit>()
        val failEnter = CompletableDeferred<Unit>()
        val failJoin = CompletableDeferred<Unit>()
        val failure = IllegalStateException("denied")
        val f1 = async { runCatching { reads.read("error") { failEnter.complete(Unit); failGate.await(); throw failure } } }
        failEnter.await()
        val f2 = async { runCatching { reads.read("error", { failJoin.complete(Unit) }) { error("duplicate operation") } } }
        failJoin.await(); failGate.complete(Unit)
        check(f1.await().exceptionOrNull()?.message == "denied" && f2.await().exceptionOrNull()?.message == "denied")
        check(reads.read("error") { 9 } == 9)
        println("PASS: shared failure propagates and subsequent request starts fresh")
    } finally { scope.cancel() }
}
