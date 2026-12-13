package vn.ishare.administration.dto.response;

/** What the reporter gets back: a thank-you, never the outcome (BR-M08-12). */
public record ReportReceipt(long reportId, long caseId) { }
