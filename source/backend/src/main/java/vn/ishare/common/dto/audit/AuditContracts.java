package vn.ishare.common.dto.audit;

import java.time.Instant;
import org.jspecify.annotations.Nullable;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;

/** Shape checks only: no identity lookup, authorization, caller transaction or retention policy. */
final class AuditContracts {
	static final int DEFAULT_SIZE = 20;
	static final int MAX_SIZE = 100;

	private AuditContracts() {}

	static void require(boolean valid, String message) {
		if (!valid) throw new BusinessException(CommonErrorCode.BAD_REQUEST, message);
	}

	static void references(@Nullable Long... ids) {
		for (Long id : ids) {
			require(id == null || id > 0, "ID tham chiếu nhật ký phải là số dương");
		}
	}

	static void query(@Nullable Instant fromInclusive, @Nullable Instant toExclusive, int page, int size) {
		require(page >= 0, "Chỉ số trang nhật ký không được âm");
		require(size >= 1 && size <= MAX_SIZE, "Kích thước trang nhật ký phải từ 1 đến " + MAX_SIZE);
		require((long) page * size <= Integer.MAX_VALUE, "Vị trí trang nhật ký vượt phạm vi hỗ trợ");
		require(fromInclusive == null || toExclusive == null || fromInclusive.isBefore(toExclusive),
			"Mốc bắt đầu lọc nhật ký phải trước mốc kết thúc");
	}
}
