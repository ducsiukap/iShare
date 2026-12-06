package vn.ishare.common.entity;

import java.util.Objects;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import vn.ishare.common.enums.ConfigSwitchName;
import vn.ishare.common.enums.SwitchStatus;

@Entity
@Table(name = "config_switches")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ConfigSwitch {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Enumerated(EnumType.STRING)
	@Column(name = "name", nullable = false, unique = true, length = 30)
	private ConfigSwitchName name;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 30)
	private SwitchStatus status;

	public ConfigSwitch(ConfigSwitchName name, SwitchStatus status) {
		this.name = Objects.requireNonNull(name);
		this.status = Objects.requireNonNull(status);
	}

	public void changeStatus(SwitchStatus status) { this.status = Objects.requireNonNull(status); }
}
