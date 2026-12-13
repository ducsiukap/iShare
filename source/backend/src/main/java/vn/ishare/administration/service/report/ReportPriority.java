package vn.ishare.administration.service.report;

import java.util.Collection;

import vn.ishare.administration.enums.ReportReason;

/** Queue priority = heaviest reason weight + 2 per report (BR-M08-06). */
public final class ReportPriority {

	private ReportPriority() { }

	public static int weight(ReportReason reason) {
		return switch (reason) {
			case VIOLENCE, SEXUAL, HATE, HARASSMENT, SYSTEMATIC_HARASSMENT, FAKE_GROUP -> 10;
			case MISINFORMATION, PLAGIARISM -> 5;
			case SPAM, OTHER -> 2;
		};
	}

	public static int of(int maxWeight, long reportCount) {
		return Math.toIntExact(maxWeight + 2 * reportCount);
	}

	public static int of(Collection<ReportReason> reasons) {
		int max = 0;
		for (ReportReason reason : reasons) max = Math.max(max, weight(reason));
		return of(max, reasons.size());
	}
}
