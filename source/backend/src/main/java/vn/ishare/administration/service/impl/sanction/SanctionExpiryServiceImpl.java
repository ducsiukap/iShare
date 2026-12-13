package vn.ishare.administration.service.impl.sanction;

import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import vn.ishare.administration.repository.sanction.BanRepository;
import vn.ishare.administration.service.sanction.SanctionPolicy;
import vn.ishare.administration.service.sanction.SanctionPolicy.Standing;
import vn.ishare.user.dto.response.WarningStatusView;
import vn.ishare.user.enums.AccountStatus;
import vn.ishare.user.service.interfaces.AccountService;
import vn.ishare.administration.service.interfaces.sanction.SanctionExpiryService;

@Service
public class SanctionExpiryServiceImpl implements SanctionExpiryService {

	private static final Logger LOG = LoggerFactory.getLogger(SanctionExpiryServiceImpl.class);

	private final TransactionTemplate tx;
	private final BanRepository bans;
	private final AccountService accounts;

	public SanctionExpiryServiceImpl(TransactionTemplate tx, BanRepository bans, AccountService accounts) {
		this.tx = tx;
		this.bans = bans;
		this.accounts = accounts;
	}

	@Override
	public int expireProbations(Instant now) {
		int changed = 0;
		for (long userId : accounts.findUserIdsWithLapsedProbation(now)) {
			try {
				Boolean done = tx.execute(status -> {
					// Re-read under the lock: a warning may have restarted the probation since the scan.
					WarningStatusView stored = accounts.getWarningStatusForUpdate(userId);
					Standing next = SanctionPolicy.decay(stored.warningCount(), stored.probationEndsAt(), now);
					if (next.count() == stored.warningCount()) return false;
					accounts.applyWarningStatus(userId, next.count(), next.probationEndsAt());
					return true;
				});
				if (Boolean.TRUE.equals(done)) changed++;
			} catch (RuntimeException failure) {
				LOG.warn("probation expiry failed for one account");
			}
		}
		return changed;
	}

	@Override
	public int expireTemporaryBans(Instant now) {
		int changed = 0;
		for (long banId : bans.findDueTemporaryBanIds(now)) {
			try {
				Boolean done = tx.execute(status -> {
					var ban = bans.findById(banId).orElse(null);
					if (ban == null || !ban.expire()) return false;
					long userId = ban.getBannedUser().getId();
					accounts.getWarningStatusForUpdate(userId);
					accounts.changeStatus(userId, AccountStatus.ACTIVE, null);
					return true;
				});
				if (Boolean.TRUE.equals(done)) changed++;
			} catch (RuntimeException failure) {
				LOG.warn("ban expiry failed for one ban");
			}
		}
		return changed;
	}
}
