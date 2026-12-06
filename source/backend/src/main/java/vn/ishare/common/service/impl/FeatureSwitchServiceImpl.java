package vn.ishare.common.service.impl;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.ishare.common.entity.ConfigSwitch;
import vn.ishare.common.enums.ConfigSwitchName;
import vn.ishare.common.enums.SwitchStatus;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.repository.ConfigSwitchRepository;
import vn.ishare.common.service.interfaces.FeatureSwitchService;

/** One-instance committed snapshot cache. Transaction-scoped reads never use or populate it. */
@Service
public class FeatureSwitchServiceImpl implements FeatureSwitchService {
	private final ConfigSwitchRepository repository;
	private final AtomicReference<CacheState> cache = new AtomicReference<>(new CacheState(0, null));

	public FeatureSwitchServiceImpl(ConfigSwitchRepository repository) { this.repository = repository; }

	@Override public Map<ConfigSwitchName, Boolean> snapshot() {
		if (TransactionSynchronizationManager.isActualTransactionActive()) return loadSnapshot();
		while (true) {
			CacheState observed = cache.get();
			if (observed.snapshot() != null) return observed.snapshot();
			Map<ConfigSwitchName, Boolean> loaded = loadSnapshot();
			// A commit or another loader may have advanced the state while the query ran.
			// Retry rather than publish or return an obsolete load.
			if (cache.compareAndSet(observed, new CacheState(observed.generation(), loaded))) return loaded;
		}
	}

	private Map<ConfigSwitchName, Boolean> loadSnapshot() {
		Map<ConfigSwitchName, ConfigSwitch> stored = storedRows();
		if (stored.size() != ConfigSwitchName.values().length) {
			throw new IllegalStateException("Config switch inventory is incomplete; reference initialization is required");
		}
		Map<ConfigSwitchName, Boolean> result = new EnumMap<>(ConfigSwitchName.class);
		stored.forEach((name, row) -> result.put(name, row.getStatus() == SwitchStatus.ON));
		return Collections.unmodifiableMap(result);
	}

	@Override public boolean isOn(ConfigSwitchName name) {
		return snapshot().get(Objects.requireNonNull(name));
	}

	@Override public boolean isAiOn(ConfigSwitchName feature) {
		if (feature == null || !feature.isAiFeature()) throw new IllegalArgumentException("Expected an AI feature switch");
		Map<ConfigSwitchName, Boolean> values = snapshot();
		return values.get(ConfigSwitchName.AI_ENABLED) && values.get(feature);
	}

	@Override public Map<ConfigSwitchName, Boolean> publicConfig() {
		Map<ConfigSwitchName, Boolean> result = new EnumMap<>(snapshot());
		if (!result.get(ConfigSwitchName.AI_ENABLED)) {
			for (ConfigSwitchName name : ConfigSwitchName.values()) if (name.isAiFeature()) result.put(name, false);
		}
		return Collections.unmodifiableMap(result);
	}

	@Override @Transactional public void set(ConfigSwitchName name, SwitchStatus status) {
		Objects.requireNonNull(name);
		Objects.requireNonNull(status);
		ConfigSwitch row = repository.findByName(name)
			.orElseThrow(() -> new IllegalStateException("Missing config switch: " + name));
		row.changeStatus(status);
		repository.save(row);
		invalidateAfterCommit();
	}

	@Override public void requireOn(ConfigSwitchName name) {
		if (!isOn(name)) throw new BusinessException(CommonErrorCode.FEATURE_DISABLED);
	}

	@Override @Transactional public void initializeDefaults() {
		Map<ConfigSwitchName, ConfigSwitch> existing = storedRows();
		List<ConfigSwitch> missing = new ArrayList<>();
		for (ConfigSwitchName name : ConfigSwitchName.values()) {
			if (!existing.containsKey(name)) missing.add(new ConfigSwitch(name, name.initialStatus()));
		}
		if (!missing.isEmpty()) repository.saveAll(missing);
		// Bootstrap also validates an existing inventory; refresh a previous committed snapshot.
		invalidateAfterCommit();
	}

	private void invalidateAfterCommit() {
		if (!TransactionSynchronizationManager.isActualTransactionActive()) {
			// Direct/unproxied use: repository writes have already completed their own transaction.
			invalidate();
			return;
		}
		if (!TransactionSynchronizationManager.isSynchronizationActive()) {
			throw new IllegalStateException("Config writes require transaction synchronization for cache invalidation");
		}
		TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
			@Override public void afterCommit() { invalidate(); }
		});
	}

	private void invalidate() {
		// Never publish a writer's captured values: commit callbacks can arrive out of order.
		cache.updateAndGet(previous -> new CacheState(previous.generation() + 1, null));
	}

	private record CacheState(long generation, Map<ConfigSwitchName, Boolean> snapshot) { }

	private Map<ConfigSwitchName, ConfigSwitch> storedRows() {
		Map<ConfigSwitchName, ConfigSwitch> rows = new EnumMap<>(ConfigSwitchName.class);
		for (ConfigSwitch row : repository.findAll()) {
			if (row.getName() == null || row.getStatus() == null || rows.put(row.getName(), row) != null) {
				throw new IllegalStateException("Invalid or duplicate config switch data");
			}
		}
		return rows;
	}
}
