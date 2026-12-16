package io.github.eslamasabry.oc.feature.settings.presentation

import io.github.eslamasabry.oc.engine.analytics.health.ProblemReportContent

/**
 * Settings › Help › Report a problem (R1, 2026-11-09; one flow for the old Report a problem and B-190's Send a problem
 * report). The host builds the report's facts and redacts the person's words; [send] sends exactly the text the person
 * could read under "What's included", only when they tap Send report, and answers the report code.
 */
public interface ProblemReportSender {
    /** The report's facts, already redacted, with no words yet. Reading them sends nothing. Never throws. */
    public suspend fun build(): ProblemReportContent

    /** The person's [text] as it would leave the phone: passwords, keys and addresses taken out. */
    public fun words(text: String): String

    /** This build can send a report (the vendor is built in). Without it, Copy text leads the page. */
    public val canSend: Boolean

    /** True when the host uses structured report submission with explicit server acceptance/quota outcomes. */
    public val usesStructuredSubmit: Boolean get() = false

    /** Sends [text] once; the report code, or null when it could not be sent. Never throws. */
    public suspend fun send(text: String): String?

    /** Sends a structured problem report with [requestId] idempotency key. Never throws. */
    public suspend fun sendStructured(
        message: String,
        fallbackContentText: String,
        requestId: String,
    ): ProblemReportSubmitResult {
        val code = send(fallbackContentText)
        return if (code == null) ProblemReportSubmitResult.Failed else ProblemReportSubmitResult.Sent(code)
    }

    /** "Report code" in Settings › About, or null without a vendor. */
    public suspend fun reportCode(): String?

    /** How many errors this phone has kept (nothing is sent from here). */
    public fun errorsKept(): Int = 0

    /** The kept errors as redacted text, for Copy error log. Empty when there are none. */
    public fun errorLogText(): String = ""

    /** Clears the kept errors; false when storage refused. */
    public suspend fun clearErrors(): Boolean = true

    /** The plain-text timing report (names and timings only), for Copy timing report. Empty when nothing was measured. */
    public fun timingReport(): String = ""

    public fun clearTimings() {}
}

public sealed interface ProblemReportSubmitResult {
    public data class Sent(val code: String) : ProblemReportSubmitResult

    public data class RateLimited(val message: String? = null) : ProblemReportSubmitResult

    public data class Rejected(val code: String? = null, val message: String? = null) : ProblemReportSubmitResult

    public data object Failed : ProblemReportSubmitResult
}

public enum class ReportToastKind {
    Sent,
    DailyLimitReached,
    EmojiBlocked,
    SendFailed,
}

public data class ReportToastEvent(val id: Long, val kind: ReportToastKind)

/** Where the person is on Report a problem. Only Send report sends; leaving the page sends nothing. */
public sealed interface ReportStage {
    public data object Writing : ReportStage

    public data object Sending : ReportStage

    /** The send did not go through: one plain line, and Send report again. */
    public data object Failed : ReportStage

    /** Daily quota (3/day) rejected by the server until midnight BRT. */
    public data class RateLimited(val message: String? = null) : ReportStage

    public data class Sent(val code: String) : ReportStage
}

/**
 * Report a problem's state: what the report holds ([content], null while it is read), whether this build sends it,
 * the stage, and the two things that open over the page ("What's included" and the public-post question).
 */
public data class ReportUi(
    val content: ProblemReportContent? = null,
    val canSend: Boolean = false,
    val stage: ReportStage = ReportStage.Writing,
    val showIncluded: Boolean = false,
    val confirmPublic: Boolean = false,
    /** What this phone kept, for the "On this phone" lines (Copy error log, Clear errors, timing report). */
    val errorsKept: Int = 0,
    val errorLog: String = "",
    val timingReport: String = "",
    val confirmClearErrors: Boolean = false,
    val clearFailed: Boolean = false,
    val toast: ReportToastEvent? = null,
)
