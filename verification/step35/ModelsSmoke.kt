import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText
import com.kutchmuslim.enterprise.features.help.AmbulanceBilingualPolicy
import com.kutchmuslim.enterprise.features.help.AmbulanceRequestDraft
import com.kutchmuslim.enterprise.features.help.HelpRequestPolicy
import com.kutchmuslim.enterprise.features.feedback.FeedbackTicket
import com.kutchmuslim.enterprise.features.polls.PollQuestion

fun main() {
    val patient = BilingualText.fromInput("Patient One").withManualCounterpart("દર્દી એક")
    val draft = AmbulanceRequestDraft("Patient One", "9876543210", "Bhuj", "Hospital", "14:00", "Help now")
    check(HelpRequestPolicy.valid(draft))
    check(AmbulanceBilingualPolicy.payload(draft, mapOf("patientName" to patient))?.get("patientName")?.get("nameGu") == "દર્દી એક")
    check(AmbulanceBilingualPolicy.payload(draft, mapOf("mobile" to patient)) == null)
    check(AmbulanceBilingualPolicy.payload(draft, mapOf("patientName" to patient.withManualCounterpart("English"))) == null)
    val ticket = FeedbackTicket("ticket", "Suggestion", "New", "Hello member", emptyList(),
        BilingualText.fromInput("Hello member").withSuggestion("નમસ્તે સભ્ય"))
    check(ticket.bilingualMessage.display("gu") == "નમસ્તે સભ્ય")
    val poll = PollQuestion("id", "Which one?", listOf("Yes", "No"), "Active", true, false, true, false,
        optionBilingual = mapOf("Yes" to BilingualText.fromInput("Yes").withManualCounterpart("હા")))
    check(poll.options[0] == "Yes")
    check(poll.optionBilingual["Yes"]?.display("gu") == "હા")
    println("Step35 Kotlin domain smoke checks passed")
}
