package de.exit.artnet2view.ui.opengl;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class StageShadersTest {

    @Test
    @DisplayName("Floor fragment shader applies ACES filmic tone mapping")
    void floorShaderUsesAcesToneMapping() {
        assertThat(StageShaders.FLOOR_FRAGMENT_SHADER)
                .contains("acesFilm")
                .contains("pow(acesFilm, vec3(1.0 / 2.2))");
    }

    @Test
    @DisplayName("Beam fragment shader uses soft core falloff, haze density, and low-dimmer fade")
    void beamShaderUsesSoftCoreFalloff() {
        assertThat(StageShaders.BEAM_FRAGMENT_SHADER)
                .contains("uHazeDensity")
                .contains("coreGlow")
                .contains("softEdge")
                .contains("lowDimmerFade");
    }
}
