package vn.ishare;

import static org.assertj.core.api.Assertions.assertThat;

import lombok.Builder;
import lombok.Getter;
import lombok.Setter;
import org.junit.jupiter.api.Test;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;
import org.mapstruct.factory.Mappers;

/**
 * Verifies that Lombok accessors/builders and MapStruct processing work together.
 * The models here are test fixtures, not business DTOs or entities.
 */
class MappingToolchainTests {

	@Test
	void mapsLombokAccessorsIntoALombokBuilder() {
		Source source = new Source();
		source.setUsername("demo_user");

		Target target = Mappers.getMapper(LombokFixtureMapper.class).toTarget(source);

		assertThat(target.getUsername()).isEqualTo("demo_user");
	}

	@Getter
	@Setter
	static class Source {
		private String username;
	}

	@Getter
	@Builder
	static class Target {
		private final String username;
	}
}

@Mapper(unmappedTargetPolicy = ReportingPolicy.ERROR)
interface LombokFixtureMapper {
	MappingToolchainTests.Target toTarget(MappingToolchainTests.Source source);
}
