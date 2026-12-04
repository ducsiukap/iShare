package vn.ishare.common.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.ishare.common.entity.ConfigSwitch;
import vn.ishare.common.enums.ConfigSwitchName;

public interface ConfigSwitchRepository extends JpaRepository<ConfigSwitch, Long> {
	Optional<ConfigSwitch> findByName(ConfigSwitchName name);
}
