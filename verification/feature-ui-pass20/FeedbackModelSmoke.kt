package com.kutchmuslim.enterprise.features.feedback
import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText
fun main() {
    val original = BilingualText.fromInput("We are reviewing your feedback")
    val bilingual = original.withManualCounterpart("અમે તમારા પ્રતિસાદની સમીક્ષા કરી રહ્યા છીએ")
    check(bilingual.display("en") == "We are reviewing your feedback")
    check(bilingual.display("gu") == "અમે તમારા પ્રતિસાદની સમીક્ષા કરી રહ્યા છીએ")
    val ticket = FeedbackTicket("ticket-one", "Suggestion", "In Progress",
        "Please improve local services", listOf(FeedbackReply(bilingual)))
    check(ticket.replies.size == 1)
    check(ticket.replies[0].bilingualMessage.display("gu").contains("પ્રતિસાદ"))
    check(FeedbackPolicy.valid("Suggestion", "Please improve local services"))
    check(!FeedbackPolicy.valid("Admin", "Please improve local services"))
    println("Feedback pure Kotlin smoke: 6/6 checks passed")
}
