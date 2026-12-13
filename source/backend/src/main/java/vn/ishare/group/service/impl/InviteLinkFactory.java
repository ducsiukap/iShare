package vn.ishare.group.service.impl;

import java.security.SecureRandom;
import java.util.Base64;
import org.springframework.stereotype.Component;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.group.repository.GroupRepository;

@Component
public class InviteLinkFactory {

	private static final SecureRandom RANDOM = new SecureRandom();
	private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();
	private static final int MAX_ATTEMPTS = 5;

	private final GroupRepository groupRepo;

	public InviteLinkFactory(GroupRepository groupRepo) {
		this.groupRepo = groupRepo;
	}

	public String newPermanentCode() {
		byte[] bytes = new byte[32];
		for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
			RANDOM.nextBytes(bytes);
			String candidate = ENCODER.encodeToString(bytes);
			if (!groupRepo.existsByInviteLink(candidate)) {
				return candidate;
			}
		}
		throw new BusinessException(CommonErrorCode.INTERNAL_ERROR, "Không thể tạo mã mời duy nhất");
	}
}
